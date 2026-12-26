import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.io.*;
import java.util.*;
import java.util.List;

class GamePanel extends JPanel implements ActionListener, KeyListener, MouseListener, MouseMotionListener {
    public static final int WIDTH = 960;
    public static final int HEIGHT = 540;

    enum GameState { LOGIN, MAP, PLAYING, QTE_INTRO, QTE_PLAYING, ENHANCE_GAME, STAGE_CLEAR, GAME_OVER }
    private GameState state = GameState.LOGIN;

    private SaveData saveData = new SaveData();
    private SoundManager soundManager = new SoundManager();
    private boolean wasSuper = false;

    // 圖片素材（保留原本檔名與取用名稱，統一放 assets/images/）
    private BufferedImage bgLogin, bgMap, bgEnhance, bgClear, bgInput;
    private BufferedImage[] btnStages = new BufferedImage[4];
    private BufferedImage[] bgImages = new BufferedImage[4];
    private BufferedImage progressFrameImg, progressFillImg, progressPlaneImg;
    private BufferedImage playerImg, playerMoveImg, planeNormalImg, planeUpImg, planeDownImg;
    private BufferedImage batImg, batMoveImg, beeImg, beeMoveImg, jellyImg, jellyMoveImg, fruitImg, fruitMoveImg;
    private BufferedImage[][] fruitFrames = new BufferedImage[3][3]; // [0]=G, [1]=S, [2]=L
    private BufferedImage boss1Img, boss1MoveImg, boss2Img, boss2MoveImg, boss3Img, boss3MoveImg, boss4Img, boss4MoveImg;
    private BufferedImage roundImg, round2Img; // 玩家子彈與擊中閃光
    private BufferedImage[] enemyBulletImgs      = new BufferedImage[3]; // mbullet / mbullet2 / mbullet3
    private BufferedImage[] enemyHitFlashImgs    = new BufferedImage[3]; // bullet / bullet2 / bullet3

    // 關卡地圖按鈕位置與切換玩家按鈕
    private Rectangle[] mapNodes = new Rectangle[4];
    private Rectangle switchPlayerBtn = new Rectangle(WIDTH - 235, 25, 200, 38);

    // 通關畫面漸變與互動按鈕
    private static final float CLEAR_FADE_DURATION_MS = 1500.0f;
    private float clearFadeAlpha = 0.0f;
    private long clearStartTime = 0;
    private boolean justFinishedEnhance = false;
    private int lastEnhanceScore = 0;
    private int lastGainedDmg = 0;
    private int lastGainedHp = 0;
    private Rectangle clearEnhanceBtn, clearNextBtn, clearReplayBtn, clearMapBtn;
    private Point mousePos = new Point(-1, -1);

    // 背景捲動與進度條
    private int bgX1 = 0, bgX2 = WIDTH, scrollSpeed = 2;
    private int scrollDistance = 0, targetDistance = WIDTH * 2;
    private boolean bossSpawned = false;

    // 戰鬥狀態
    private int currentStage = 1;
    private int score = 0;
    private long stageStartTime = 0;
    private long lastStageElapsedSec = 0;

    private Player player;
    private List<Enemy> enemies = new ArrayList<>();
    private Enemy currentBoss = null;
    private List<Bullet> playerBullets = new ArrayList<>();
    private List<EnemyBullet> enemyBullets = new ArrayList<>();
    private List<HitFlash> hitFlashes = new ArrayList<>();

    // 神秘果實（隨機時間與隨機位置）
    private MysteryFruit mysteryFruit = null;
    private long nextFruitSpawnTime = 0;

    private long lastSpawnTime = 0;
    private Random rand = new Random();

    // 神秘果實 QTE
    private int[] qteSequence = new int[4];
    private int qteIndex = 0;
    private long qteEndTime = 0;

    // 增強小遊戲 (上下左右鍵控制移動 + A~Z 打字，避免 WASD 衝突)
    private int enhanceScore = 0;
    private long enhanceEndTime = 0;
    private int plateX = WIDTH / 2 - 50;
    private int plateY = HEIGHT - 75;
    private int plateW = 100, plateH = 18;
    private List<FallingLetter> fallingLetters = new ArrayList<>();
    private Character caughtLetter = null;
    private long lastLetterSpawn = 0;

    // 按鍵狀態（分開管理遊戲戰鬥按鍵與方向鍵）
    private boolean up, down, left, right, shoot, aimLeft, aimRight;
    private boolean arrowUp, arrowDown, arrowLeft, arrowRight;
    private long lastShootTime = 0;
    private javax.swing.Timer timer;

    public GamePanel() {
        setFocusable(true);
        addKeyListener(this);
        addMouseListener(this);
        addMouseMotionListener(this);
        loadAssets();

        mapNodes[0] = new Rectangle(40, 200, 200, 112);
        mapNodes[1] = new Rectangle(265, 200, 200, 112);
        mapNodes[2] = new Rectangle(490, 200, 200, 112);
        mapNodes[3] = new Rectangle(715, 200, 200, 112);

        timer = new javax.swing.Timer(16, this);
        timer.start();

        state = GameState.LOGIN;
        playSceneMusicForState();
        SwingUtilities.invokeLater(this::promptLogin);
    }

    private void playSceneMusicForState() {
        switch (state) {
            case LOGIN -> soundManager.playBgm(
                    "login",
                    AssetPaths.MUSIC_DIR + "/bgm_login.wav",
                    AssetPaths.MUSIC_DIR + "/login.wav",
                    AssetPaths.MUSIC_DIR + "/bgm_login.au"
            );
            case MAP -> soundManager.playBgm(
                    "map",
                    AssetPaths.MUSIC_DIR + "/bgm_map.wav",
                    AssetPaths.MUSIC_DIR + "/map.wav",
                    AssetPaths.MUSIC_DIR + "/bgm_map.au"
            );
            case ENHANCE_GAME -> soundManager.playBgm(
                    "enhance",
                    AssetPaths.MUSIC_DIR + "/bgm_enhance.wav",
                    AssetPaths.MUSIC_DIR + "/enhance.wav",
                    AssetPaths.MUSIC_DIR + "/bgm_enhance.au"
            );
            case STAGE_CLEAR -> soundManager.playBgm(
                    "clear",
                    AssetPaths.MUSIC_DIR + "/bgm_clear.wav",
                    AssetPaths.MUSIC_DIR + "/clear.wav"
            );
            case GAME_OVER -> soundManager.playBgm(
                    "gameover",
                    AssetPaths.MUSIC_DIR + "/bgm_gameover.wav",
                    AssetPaths.MUSIC_DIR + "/gameover.wav"
            );
            case PLAYING, QTE_INTRO, QTE_PLAYING -> playStageMusic(currentStage);
        }
    }

    private void playStageMusic(int stage) {
        soundManager.playBgm(
                "stage_" + stage,
                AssetPaths.MUSIC_DIR + "/bgm_stage" + stage + ".wav",
                AssetPaths.MUSIC_DIR + "/stage" + stage + ".wav",
                AssetPaths.MUSIC_DIR + "/bgm_stage" + stage + ".au"
        );
    }

    void playEnemyShootSfx(int stage) {
        int s = Math.min(Math.max(stage, 1), 3);
        soundManager.playSfx("sfx_enemy_shoot" + s + ".wav");
    }

    BufferedImage getEnemyBulletImage(int stage) {
        return enemyBulletImgs[Math.min(Math.max(stage - 1, 0), enemyBulletImgs.length - 1)];
    }

    BufferedImage getEnemyHitFlashImage(int stage) {
        return enemyHitFlashImgs[Math.min(Math.max(stage - 1, 0), enemyHitFlashImgs.length - 1)];
    }

    private void resetKeys() {
        up = down = left = right = shoot = aimLeft = aimRight = false;
        arrowUp = arrowDown = arrowLeft = arrowRight = false;
    }

    private void promptLogin() {
        resetKeys();
        soundManager.stopQteBgm(false);
        soundManager.stopSuperBgm();
        state = GameState.LOGIN;
        playSceneMusicForState();

        String lastPlayer = saveData.getLastPlayerName();
        String defaultName = !saveData.playerName.isEmpty()
                ? saveData.playerName
                : (lastPlayer.isEmpty() ? "Player1" : lastPlayer);

        List<String> existing = saveData.listSavedPlayers();

        Window owner = SwingUtilities.getWindowAncestor(this);
        LoginDialog dialog = new LoginDialog(owner, bgInput, defaultName, existing);
        dialog.setVisible(true);

        String input = dialog.getEnteredName();
        String chosenName;
        if (input != null && !input.trim().isEmpty()) {
            chosenName = input.trim();
        } else if (!saveData.playerName.isEmpty()) {
            state = GameState.MAP;
            playSceneMusicForState();
            requestFocusInWindow();
            repaint();
            return;
        } else {
            chosenName = defaultName;
        }

        saveData.loadForPlayer(chosenName);
        state = GameState.MAP;
        playSceneMusicForState();
        requestFocusInWindow();
        repaint();
    }

    private void loadAssets() {
        bgInput = loadImage("input.png");
        bgLogin = loadImage("bg_login.jpg");
        bgMap = loadImage("bg_map.jpg");
        bgEnhance = loadImage("bg_enhance.jpg");
        bgClear = loadImage("bg_clear.jpg");
        if (bgClear == null) bgClear = loadImage("bg_clear.png");

        btnStages[0] = loadImage("btn_stage1.png");
        btnStages[1] = loadImage("btn_stage2.png");
        btnStages[2] = loadImage("btn_stage3.png");
        btnStages[3] = loadImage("btn_stage4.png");

        progressFrameImg = loadImage("progress_frame.png");
        progressFillImg  = loadImage("progress_fill.png");
        progressPlaneImg = loadImage("progress_plane.png");

        bgImages[0] = loadImage("bg_stage1.jpeg");
        bgImages[1] = loadImage("bg_stage2.jpeg");
        bgImages[2] = loadImage("bg_stage3.jpeg");
        bgImages[3] = loadImage("bg_stage4.jpeg");

        planeNormalImg = loadImage("planeNormal.jpg");
        if (planeNormalImg == null) planeNormalImg = loadImage("planeNormal.png");
        planeUpImg = loadImage("planeUp.jpg");
        if (planeUpImg == null) planeUpImg = loadImage("planeUp.png");
        planeDownImg = loadImage("planeDown.jpg");
        if (planeDownImg == null) planeDownImg = loadImage("planeDown.png");

        playerImg = loadImage("player.png");
        playerMoveImg = loadImage("playerm.png");

        batImg = loadImage("bat.png");
        batMoveImg = loadImage("batm.png");

        beeImg = loadImage("bee.png");
        beeMoveImg = loadImage("beem.png");

        jellyImg = loadImage("jelly.png");
        jellyMoveImg = loadImage("jellym.png");

        fruitImg = loadImage("fruit.png");
        fruitMoveImg = loadImage("fruitm.png");

        String[] fruitTypes = {"G", "S", "L"};
        for (int t = 0; t < fruitTypes.length; t++) {
            for (int f = 0; f < 3; f++) {
                String baseName = "Power" + fruitTypes[t] + (f + 1);
                BufferedImage img = loadImage(baseName + ".png");
                if (img == null) img = loadImage(baseName + ".jpg");
                if (img == null) img = loadImage(baseName + ".jpeg");
                fruitFrames[t][f] = img;
            }
        }

        boss1Img = loadImage("boss1.png");
        boss1MoveImg = loadImage("boss1m.png");
        boss2Img = loadImage("boss2.png");
        boss2MoveImg = loadImage("boss2m.png");
        boss3Img = loadImage("boss3.png");
        boss3MoveImg = loadImage("boss3m.png");
        boss4Img = loadImage("boss4.png");
        boss4MoveImg = loadImage("boss4m.png");

        roundImg  = loadImage("round.png");
        round2Img = loadImage("round2.png");

        enemyBulletImgs[0]   = loadImage("mbullet.png");
        enemyBulletImgs[1]   = loadImage("mbullet2.png");
        enemyBulletImgs[2]   = loadImage("mbullet3.png");

        enemyHitFlashImgs[0] = loadImage("bullet.png");
        enemyHitFlashImgs[1] = loadImage("bullet2.png");
        enemyHitFlashImgs[2] = loadImage("bullet3.png");
    }

    private BufferedImage loadImage(String path) {
        try {
            List<String> nameVariants = new ArrayList<>();
            nameVariants.add(path);
            if (path.endsWith(".jpg")) {
                nameVariants.add(path.substring(0, path.length() - 4) + ".jpeg");
                nameVariants.add(path.substring(0, path.length() - 4) + ".png");
            } else if (path.endsWith(".jpeg")) {
                nameVariants.add(path.substring(0, path.length() - 5) + ".jpg");
                nameVariants.add(path.substring(0, path.length() - 5) + ".png");
            } else if (path.endsWith(".png")) {
                nameVariants.add(path.substring(0, path.length() - 4) + ".jpg");
                nameVariants.add(path.substring(0, path.length() - 4) + ".jpeg");
            }

            for (String variant : nameVariants) {
                String[] candidates = {
                        AssetPaths.IMAGE_DIR + File.separator + variant,
                        "images" + File.separator + variant,
                        variant
                };
                for (String candidate : candidates) {
                    File f = new File(candidate);
                    if (f.exists()) return ImageIO.read(f);
                }
                String[] resourceCandidates = {
                        "/" + AssetPaths.IMAGE_DIR + "/" + variant,
                        "/images/" + variant,
                        "/" + variant
                };
                for (String res : resourceCandidates) {
                    java.net.URL url = getClass().getResource(res);
                    if (url != null) return ImageIO.read(url);
                }
            }
        } catch (Exception e) { /* ignore */ }
        return null;
    }

    private void scheduleNextFruit() {
        nextFruitSpawnTime = System.currentTimeMillis() + 4000 + rand.nextInt(8001);
    }

    private void spawnMysteryFruitRandomly() {
        int fx = 160 + rand.nextInt(WIDTH - 320);
        int fy = 100 + rand.nextInt(HEIGHT - 220);
        int typeIdx = rand.nextInt(3);
        BufferedImage[] selectedFrames = fruitFrames[typeIdx];
        boolean hasAnyFrame = (selectedFrames[0] != null || selectedFrames[1] != null || selectedFrames[2] != null);

        if (hasAnyFrame) {
            mysteryFruit = new MysteryFruit(fx, fy, selectedFrames);
        } else {
            mysteryFruit = new MysteryFruit(fx, fy, fruitImg, fruitMoveImg);
        }
    }

    private void startStage(int stage) {
        resetKeys();
        soundManager.stopQteBgm(false);
        soundManager.stopSuperBgm();
        wasSuper = false;
        currentStage = stage;
        state = GameState.PLAYING;
        playStageMusic(stage);
        soundManager.setBgmVolumeDb(SoundManager.BGM_NORMAL_DB);
        justFinishedEnhance = false;
        clearFadeAlpha = 0.0f;
        enemies.clear();
        playerBullets.clear();
        enemyBullets.clear();
        hitFlashes.clear();
        currentBoss = null;
        mysteryFruit = null;
        bossSpawned = false;
        score = 0;

        bgX1 = 0;
        bgX2 = WIDTH;
        scrollDistance = 0;
        targetDistance = switch (stage) {
            case 1 -> WIDTH * 2;
            case 2 -> (int) (WIDTH * 2.5);
            case 3 -> WIDTH * 3;
            default -> (int) (WIDTH * 3.5);
        };
        stageStartTime = System.currentTimeMillis();

        BufferedImage baseNormal = (planeNormalImg != null) ? planeNormalImg : playerImg;
        player = new Player(
                100, HEIGHT / 2 - 20,
                baseNormal, planeUpImg, planeDownImg, playerMoveImg,
                saveData.bonusMaxHp, saveData.bonusDamage, soundManager
        );
        lastSpawnTime = System.currentTimeMillis();

        if (stage >= 3) {
            scheduleNextFruit();
        } else {
            nextFruitSpawnTime = 0;
        }
        requestFocusInWindow();
    }

    private void startEnhanceGame() {
        resetKeys();
        soundManager.stopQteBgm(false);
        soundManager.stopSuperBgm();
        state = GameState.ENHANCE_GAME;
        playSceneMusicForState();
        enhanceScore = 0;
        enhanceEndTime = System.currentTimeMillis() + 15000;
        plateX = WIDTH / 2 - plateW / 2;
        plateY = HEIGHT - 75;
        fallingLetters.clear();
        caughtLetter = null;
        lastLetterSpawn = System.currentTimeMillis();
        requestFocusInWindow();
    }

    private void enterStageClearScreen(boolean fromEnhance) {
        resetKeys();
        soundManager.stopQteBgm(false);
        soundManager.stopSuperBgm();
        wasSuper = false;
        justFinishedEnhance = fromEnhance;
        clearFadeAlpha = 0.0f;
        clearStartTime = System.currentTimeMillis();
        layoutClearButtons();
        state = GameState.STAGE_CLEAR;
        playSceneMusicForState();
        requestFocusInWindow();
    }

    private void layoutClearButtons() {
        boolean canEnhance = !saveData.enhanceUsed[currentStage];
        int actionY = canEnhance ? 360 : 340;
        int actionH = canEnhance ? 44 : 48;

        clearEnhanceBtn = canEnhance ? new Rectangle(WIDTH / 2 - 155, 294, 310, 44) : null;

        if (currentStage < 4) {
            clearNextBtn = new Rectangle(235, actionY, 150, actionH);
            clearReplayBtn = new Rectangle(405, actionY, 150, actionH);
            clearMapBtn = new Rectangle(575, actionY, 150, actionH);
        } else {
            clearNextBtn = null;
            clearReplayBtn = new Rectangle(285, actionY, 180, actionH);
            clearMapBtn = new Rectangle(495, actionY, 180, actionH);
        }
    }

    private void leaveClearScreenTo(Runnable action) {
        if (!saveData.enhanceUsed[currentStage]) {
            saveData.enhanceUsed[currentStage] = true;
            saveData.save();
        }
        action.run();
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        if (state == GameState.QTE_PLAYING) {
            if (System.currentTimeMillis() > qteEndTime) {
                resetKeys();
                soundManager.stopQteBgm(true);
                state = GameState.PLAYING;
            }
            repaint();
            return;
        }

        if (state == GameState.ENHANCE_GAME) {
            updateEnhanceGame();
            repaint();
            return;
        }

        if (state == GameState.STAGE_CLEAR) {
            if (clearFadeAlpha < 1.0f) {
                clearFadeAlpha = Math.min(1.0f, (System.currentTimeMillis() - clearStartTime) / CLEAR_FADE_DURATION_MS);
            }
            repaint();
            return;
        }

        if (state != GameState.PLAYING) {
            repaint();
            return;
        }

        if (!bossSpawned) {
            bgX1 -= scrollSpeed;
            bgX2 -= scrollSpeed;
            scrollDistance += scrollSpeed;
            if (bgX1 <= -WIDTH) bgX1 = bgX2 + WIDTH;
            if (bgX2 <= -WIDTH) bgX2 = bgX1 + WIDTH;

            if (scrollDistance >= targetDistance) {
                scrollDistance = targetDistance;
                spawnBoss();
            } else {
                spawnEnemiesRandomly();
            }
        }

        player.update(up, down, left, right, aimLeft, aimRight);
        if (wasSuper && !player.isBuffActive()) {
            soundManager.stopSuperBgm();
        }
        wasSuper = player.isBuffActive();

        if (shoot && System.currentTimeMillis() - lastShootTime > 220) {
            double rad = Math.toRadians(player.aimAngle);
            playerBullets.add(new Bullet(
                    player.x + player.width / 2.0,
                    player.y + player.height / 2.0,
                    Math.cos(rad) * 11,
                    Math.sin(rad) * 11,
                    player.getDamage(),
                    roundImg
            ));
            soundManager.playSfx("sfx_player_shoot" + Math.min(currentStage, 3) + ".wav");
            lastShootTime = System.currentTimeMillis();
        }

        for (int i = playerBullets.size() - 1; i >= 0; i--) {
            Bullet b = playerBullets.get(i);
            b.update();
            if (b.x > WIDTH + 20 || b.x < -20 || b.y < 0 || b.y > HEIGHT) {
                playerBullets.remove(i);
                continue;
            }
            boolean hit = false;
            for (int j = enemies.size() - 1; j >= 0; j--) {
                Enemy en = enemies.get(j);
                if (en.isOnScreen() && b.getBounds().intersects(en.getBounds())) {
                    boolean hadShield = en.shieldHits > 0;
                    en.takeDamage(b.damage);
                    hitFlashes.add(new HitFlash(b.x + b.size / 2.0, b.y + b.size / 2.0, 46, round2Img, 140));
                    soundManager.playSfx(hadShield ? "sfx_shield_hit.wav" : "sfx_enemy_hit.wav");
                    hit = true;
                    if (en.hp <= 0) {
                        score += (en.shieldMax > 0 ? 220 : (en.isBomber ? 180 : (en.isMelee ? 150 : 100)));
                        soundManager.playSfxCandidates(
                                "sfx_enemy_die" + currentStage + ".wav",
                                "sfx_enemy_die.wav"
                        );
                        enemies.remove(j);
                    }
                    break;
                }
            }
            if (!hit && currentBoss != null && currentBoss.isBossTargetable() && currentBoss.isOnScreen()
                    && b.getBounds().intersects(currentBoss.getBounds())) {
                boolean hadShield = currentBoss.shieldHits > 0;
                currentBoss.takeDamage(b.damage);
                hitFlashes.add(new HitFlash(b.x + b.size / 2.0, b.y + b.size / 2.0, 56, round2Img, 140));
                soundManager.playSfx(hadShield ? "sfx_shield_hit.wav" : "sfx_enemy_hit.wav");
                if (currentBoss.consumeBossHitRoarTrigger()) {
                    soundManager.playSfxCandidates(
                            "sfx_boss_hit" + currentStage + ".wav",
                            "sfx_boss_hit.wav",
                            "sfx_elite_hit" + currentStage + ".wav",
                            "sfx_elite_hit.wav"
                    );
                }
                hit = true;
                if (currentBoss.hp <= 0) {
                    score += (currentStage == 4 ? 1200 : 500 + currentStage * 150);
                    soundManager.playSfxCandidates(
                            "sfx_boss_die.wav",
                            "sfx_boss_die" + currentStage + ".wav"
                    );
                    currentBoss = null;
                    playerBullets.remove(i);
                    onStageCleared();
                    repaint();
                    return;
                }
            }
            if (hit) playerBullets.remove(i);
        }

        for (int i = enemies.size() - 1; i >= 0; i--) {
            Enemy en = enemies.get(i);
            en.update(player, enemyBullets, currentStage, enemies, this);
            if (en.isMelee && !en.isSpin && en.getBounds().intersects(player.getBounds())) {
                player.takeDamage(en.damage);
            }
            if (en.isExploded || en.x < -120) {
                enemies.remove(i);
            }
        }

        if (currentBoss != null) {
            currentBoss.update(player, enemyBullets, currentStage, enemies, this);
            if (currentBoss.isBossTargetable() && currentBoss.getBounds().intersects(player.getBounds())) {
                player.takeDamage(currentBoss.damage);
            }
        }

        for (int i = enemyBullets.size() - 1; i >= 0; i--) {
            EnemyBullet eb = enemyBullets.get(i);
            eb.update();
            if (eb.isDead()) {
                enemyBullets.remove(i);
                continue;
            }
            if (eb.getBounds().intersects(player.getBounds())) {
                player.takeDamage(eb.damage);
                hitFlashes.add(new HitFlash(
                        eb.x + eb.size / 2.0,
                        eb.y + eb.size / 2.0,
                        54,
                        getEnemyHitFlashImage(currentStage),
                        160
                ));
                enemyBullets.remove(i);
            }
        }

        hitFlashes.removeIf(HitFlash::isExpired);

        if (currentStage >= 3) {
            if (mysteryFruit == null || mysteryFruit.isGone) {
                if (nextFruitSpawnTime == 0) {
                    scheduleNextFruit();
                } else if (System.currentTimeMillis() >= nextFruitSpawnTime) {
                    spawnMysteryFruitRandomly();
                }
            } else {
                mysteryFruit.update();
                for (Enemy en : enemies) {
                    if (en.getBounds().intersects(mysteryFruit.getBounds())) {
                        mysteryFruit.onEnemyHit();
                        break;
                    }
                }
                if (mysteryFruit.isGone) {
                    scheduleNextFruit();
                } else if (player.getBounds().intersects(mysteryFruit.getBounds())) {
                    soundManager.playSfx("sfx_fruit_eat.wav");
                    soundManager.startQteBgm(
                            AssetPaths.MUSIC_DIR + "/bgm_qte.wav",
                            AssetPaths.MUSIC_DIR + "/qte.wav"
                    );
                    resetKeys();
                    prepareQTE();
                    state = GameState.QTE_INTRO;
                    mysteryFruit.isGone = true;
                    scheduleNextFruit();
                }
            }
        }

        if (player.hp <= 0) {
            resetKeys();
            soundManager.stopQteBgm(false);
            soundManager.stopSuperBgm();
            wasSuper = false;
            state = GameState.GAME_OVER;
            playSceneMusicForState();
        }

        repaint();
    }

    private void onStageCleared() {
        resetKeys();
        enemies.clear();
        enemyBullets.clear();
        playerBullets.clear();
        hitFlashes.clear();

        lastStageElapsedSec = (System.currentTimeMillis() - stageStartTime) / 1000;
        if (score > saveData.bestScore[currentStage]) saveData.bestScore[currentStage] = score;
        if (lastStageElapsedSec < saveData.bestTimeSec[currentStage]) saveData.bestTimeSec[currentStage] = lastStageElapsedSec;
        if (currentStage >= saveData.unlockedStage && currentStage < 4) {
            saveData.unlockedStage = currentStage + 1;
        }
        saveData.save();

        enterStageClearScreen(false);
    }

    private void updateEnhanceGame() {
        if (arrowLeft) plateX -= 9;
        if (arrowRight) plateX += 9;
        if (arrowUp) plateY -= 7;
        if (arrowDown) plateY += 7;

        if (plateX < 0) plateX = 0;
        if (plateX > WIDTH - plateW) plateX = WIDTH - plateW;
        if (plateY < 115) plateY = 115;
        if (plateY > HEIGHT - 55) plateY = HEIGHT - 55;

        if (System.currentTimeMillis() - lastLetterSpawn > 1250) {
            char c = (char) ('A' + rand.nextInt(26));
            fallingLetters.add(new FallingLetter(60 + rand.nextInt(WIDTH - 120), 65, c));
            lastLetterSpawn = System.currentTimeMillis();
        }

        Rectangle plateRect = new Rectangle(plateX, plateY, plateW, plateH);
        for (int i = fallingLetters.size() - 1; i >= 0; i--) {
            FallingLetter fl = fallingLetters.get(i);
            fl.y += 3.5;

            if (plateRect.intersects(fl.getBounds())) {
                if (caughtLetter != null) enhanceScore -= 1;
                caughtLetter = fl.ch;
                fallingLetters.remove(i);
            } else if (fl.y > HEIGHT - 25) {
                enhanceScore -= 1;
                fallingLetters.remove(i);
            }
        }

        if (System.currentTimeMillis() >= enhanceEndTime) {
            resetKeys();
            lastEnhanceScore = enhanceScore;
            lastGainedDmg = Math.max(0, enhanceScore / 5);
            lastGainedHp = Math.max(0, enhanceScore / 2);
            saveData.bonusDamage += lastGainedDmg;
            saveData.bonusMaxHp += lastGainedHp;
            saveData.save();

            enterStageClearScreen(true);
        }
    }

    Enemy createStage4Enemy(int spawnX, int spawnY) {
        double roll = rand.nextDouble();
        boolean isSpin = false, isBomber = false, isMelee = false;
        if (roll < 0.25) isSpin = true;
        else if (roll < 0.50) isBomber = true;
        else if (roll < 0.78) isMelee = true;

        int shieldHits = (isMelee || rand.nextDouble() < 0.30) ? 3 : 0;
        int hp = 150;
        int dmg = 26;

        BufferedImage img;
        BufferedImage moveImg;
        if (isSpin) {
            img = (jellyImg != null) ? jellyImg : beeImg;
            moveImg = (jellyImg != null) ? jellyMoveImg : beeMoveImg;
        } else if (isBomber) {
            img = beeImg;
            moveImg = beeMoveImg;
        } else if (isMelee) {
            img = batImg;
            moveImg = batMoveImg;
        } else {
            img = (jellyImg != null) ? jellyImg : beeImg;
            moveImg = (jellyImg != null) ? jellyMoveImg : beeMoveImg;
        }

        Enemy en = new Enemy(spawnX, spawnY, hp, dmg, isMelee, false, false, isBomber, shieldHits, img, moveImg);
        en.isSpin = isSpin;
        en.shieldMax = shieldHits;
        return en;
    }

    void spawnStage4Escort(boolean fromLeft) {
        if (enemies.size() < 9) {
            int sy = 85 + rand.nextInt(HEIGHT - 190);
            int sx = fromLeft ? 30 : WIDTH - 70;
            Enemy en = createStage4Enemy(sx, sy);
            en.hp = 95;
            en.maxHp = 95;
            enemies.add(en);
        }
    }

    private void spawnEnemiesRandomly() {
        long now = System.currentTimeMillis();

        int maxEnemies = switch (currentStage) {
            case 1 -> 4;
            case 2 -> 6;
            case 3 -> 7;
            default -> 9;
        };
        int interval = switch (currentStage) {
            case 1 -> 1400 + rand.nextInt(800);
            case 2 -> 1150 + rand.nextInt(600);
            case 3 -> 950 + rand.nextInt(550);
            default -> 800 + rand.nextInt(500);
        };

        if (now - lastSpawnTime < interval) return;
        if (enemies.size() >= maxEnemies) return;

        int remaining = maxEnemies - enemies.size();
        int spawnCount = switch (currentStage) {
            case 1 -> 1 + rand.nextInt(2);
            case 2 -> 1 + rand.nextInt(2);
            case 3 -> 2 + rand.nextInt(2);
            default -> 2 + rand.nextInt(2);
        };
        spawnCount = Math.min(spawnCount, remaining);

        if (currentStage == 4) {
            for (int i = 0; i < spawnCount; i++) {
                int spawnY = 80 + rand.nextInt(HEIGHT - 180);
                enemies.add(createStage4Enemy(WIDTH + 20 + i * 55, spawnY));
            }
            lastSpawnTime = now;
            return;
        }

        int baseHp = switch (currentStage) {
            case 1 -> 50;
            case 2 -> 80;
            default -> 115;
        };
        int baseDmg = switch (currentStage) {
            case 1 -> 10;
            case 2 -> 15;
            default -> 20;
        };

        for (int i = 0; i < spawnCount; i++) {
            int spawnY = 80 + rand.nextInt(HEIGHT - 180);
            boolean isMelee = rand.nextBoolean();
            boolean isBomber = false;

            if (currentStage == 2) {
                int bomberCount = 0;
                for (Enemy en : enemies) {
                    if (en.isBomber) bomberCount++;
                }
                if (bomberCount < 2 && rand.nextDouble() < 0.38) {
                    isBomber = true;
                    isMelee = false;
                }
            }

            int hp = isBomber ? (baseHp - 10) : baseHp;
            int shieldHits = (currentStage == 3 && isMelee) ? 3 : 0;

            BufferedImage img;
            BufferedImage moveImg;
            if (isBomber) {
                img = beeImg;
                moveImg = beeMoveImg;
            } else if (isMelee) {
                img = batImg;
                moveImg = batMoveImg;
            } else {
                if (currentStage == 3 && jellyImg != null) {
                    img = jellyImg;
                    moveImg = jellyMoveImg;
                } else {
                    img = beeImg;
                    moveImg = beeMoveImg;
                }
            }

            enemies.add(new Enemy(WIDTH + 20 + i * 55, spawnY, hp, baseDmg, isMelee, false, false, isBomber, shieldHits, img, moveImg));
        }
        lastSpawnTime = now;
    }

    private void spawnBoss() {
        bossSpawned = true;
        int bossHp = switch (currentStage) {
            case 1 -> 450;
            case 2 -> 750;
            case 3 -> 1150;
            default -> 1650;
        };
        int bossDmg = switch (currentStage) {
            case 1 -> 16;
            case 2 -> 22;
            case 3 -> 28;
            default -> 35;
        };

        BufferedImage bImg;
        BufferedImage bMoveImg;
        switch (currentStage) {
            case 1 -> {
                bImg = boss1Img != null ? boss1Img : batImg;
                bMoveImg = boss1Img != null ? boss1MoveImg : batMoveImg;
            }
            case 2 -> {
                bImg = boss2Img != null ? boss2Img : beeImg;
                bMoveImg = boss2Img != null ? boss2MoveImg : beeMoveImg;
            }
            case 3 -> {
                if (boss3Img != null) {
                    bImg = boss3Img; bMoveImg = boss3MoveImg;
                } else if (jellyImg != null) {
                    bImg = jellyImg; bMoveImg = jellyMoveImg;
                } else {
                    bImg = batImg; bMoveImg = batMoveImg;
                }
            }
            default -> {
                if (boss4Img != null) {
                    bImg = boss4Img; bMoveImg = boss4MoveImg;
                } else if (boss3Img != null) {
                    bImg = boss3Img; bMoveImg = boss3MoveImg;
                } else if (jellyImg != null) {
                    bImg = jellyImg; bMoveImg = jellyMoveImg;
                } else {
                    bImg = batImg; bMoveImg = batMoveImg;
                }
            }
        }
        currentBoss = new Enemy(WIDTH + 20, HEIGHT / 2 - 70, bossHp, bossDmg, false, true, true, false, 0, bImg, bMoveImg);
    }

    private void prepareQTE() {
        qteIndex = 0;
        int[] keys = {KeyEvent.VK_UP, KeyEvent.VK_DOWN, KeyEvent.VK_LEFT, KeyEvent.VK_RIGHT};
        for (int i = 0; i < qteSequence.length; i++) qteSequence[i] = keys[rand.nextInt(4)];
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2d = (Graphics2D) g;

        if (state == GameState.LOGIN) {
            if (bgLogin != null) {
                g2d.drawImage(bgLogin, 0, 0, WIDTH, HEIGHT, null);
            } else {
                g2d.setColor(Color.DARK_GRAY);
                g2d.fillRect(0, 0, WIDTH, HEIGHT);
            }
            g2d.setColor(Color.WHITE);
            g2d.setFont(new Font("微軟正黑體", Font.BOLD, 28));
            g2d.drawString("載入登入介面中...", WIDTH / 2 - 120, HEIGHT / 2);
            return;
        }

        if (state == GameState.MAP) {
            drawMapWithImages(g2d);
            return;
        }

        if (state == GameState.ENHANCE_GAME) {
            drawEnhanceGame(g2d);
            return;
        }

        if (state == GameState.STAGE_CLEAR && justFinishedEnhance) {
            drawEnhanceGame(g2d);
            drawStageClear(g2d);
            return;
        }

        int bgIdx = Math.min(currentStage - 1, bgImages.length - 1);
        BufferedImage currentBg = bgImages[bgIdx] != null ? bgImages[bgIdx] : bgImages[0];
        if (currentBg != null) {
            g2d.drawImage(currentBg, bgX1, 0, WIDTH, HEIGHT, null);
            g2d.drawImage(currentBg, bgX2 + WIDTH, 0, -WIDTH, HEIGHT, null);
        } else {
            g2d.setColor(new Color(28, 32, 42));
            g2d.fillRect(0, 0, WIDTH, HEIGHT);
        }

        if (mysteryFruit != null && !mysteryFruit.isGone) mysteryFruit.draw(g2d);
        if (player != null) player.draw(g2d);
        for (Enemy en : enemies) en.draw(g2d);
        if (currentBoss != null) currentBoss.draw(g2d);
        for (Bullet b : playerBullets) b.draw(g2d);
        for (EnemyBullet eb : enemyBullets) eb.draw(g2d);
        for (HitFlash hf : hitFlashes) hf.draw(g2d);

        drawHUD(g2d);

        if (state == GameState.QTE_INTRO) {
            drawQTEIntro(g2d);
        } else if (state == GameState.QTE_PLAYING) {
            drawQTEPlaying(g2d);
        } else if (state == GameState.STAGE_CLEAR) {
            drawStageClear(g2d);
        } else if (state == GameState.GAME_OVER) {
            g2d.setColor(new Color(0, 0, 0, 190));
            g2d.fillRect(0, 0, WIDTH, HEIGHT);
            g2d.setColor(Color.RED);
            g2d.setFont(new Font("微軟正黑體", Font.BOLD, 44));
            g2d.drawString("戰機墜毀 - GAME OVER", WIDTH / 2 - 230, HEIGHT / 2 - 10);
            g2d.setColor(Color.WHITE);
            g2d.setFont(new Font("微軟正黑體", Font.PLAIN, 22));
            g2d.drawString("按 R 重玩本關  |  按 M 回到地圖", WIDTH / 2 - 165, HEIGHT / 2 + 45);
        }
    }

    private void drawStageClear(Graphics2D g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        float easedBg = 1.0f - (1.0f - clearFadeAlpha) * (1.0f - clearFadeAlpha);
        float contentAlpha = Math.max(0.0f, Math.min(1.0f, (clearFadeAlpha - 0.15f) / 0.85f));
        int slideY = (int) ((1.0f - contentAlpha) * 26);

        g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, easedBg));
        if (bgClear != null) {
            g2.drawImage(bgClear, 0, 0, WIDTH, HEIGHT, null);
            g2.setColor(new Color(8, 14, 28, 140));
            g2.fillRect(0, 0, WIDTH, HEIGHT);
        } else {
            GradientPaint gp = new GradientPaint(
                    0, 0, new Color(10, 18, 38, 225),
                    0, HEIGHT, new Color(16, 36, 66, 245)
            );
            g2.setPaint(gp);
            g2.fillRect(0, 0, WIDTH, HEIGHT);
        }

        if (contentAlpha > 0.01f) {
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, contentAlpha));

            int cardX = 160, cardY = 60 + slideY, cardW = 640, cardH = 415;
            g2.setColor(new Color(14, 24, 46, 230));
            g2.fillRoundRect(cardX, cardY, cardW, cardH, 24, 24);
            g2.setStroke(new BasicStroke(2.5f));
            g2.setColor(new Color(80, 210, 255));
            g2.drawRoundRect(cardX, cardY, cardW, cardH, 24, 24);

            drawCenteredString(g2, "★ STAGE " + currentStage + " CLEAR ★",
                    new Font("SansSerif", Font.BOLD, 34), new Color(255, 215, 80), WIDTH / 2, cardY + 60);
            drawCenteredString(g2, "恭喜通過第 " + currentStage + " 關！",
                    new Font("微軟正黑體", Font.BOLD, 22), new Color(220, 245, 255), WIDTH / 2, cardY + 98);

            g2.setColor(new Color(80, 210, 255, 110));
            g2.drawLine(cardX + 45, cardY + 118, cardX + cardW - 45, cardY + 118);

            String bestTimeStr = saveData.bestTimeSec[currentStage] >= 9999
                    ? "--" : saveData.bestTimeSec[currentStage] + " 秒";
            drawCenteredString(g2,
                    String.format("本次分數：%d   ｜   歷史最高：%d", score, saveData.bestScore[currentStage]),
                    new Font("微軟正黑體", Font.BOLD, 19), Color.WHITE, WIDTH / 2, cardY + 154);
            drawCenteredString(g2,
                    String.format("通關時間：%d 秒   ｜   最佳時間：%s", lastStageElapsedSec, bestTimeStr),
                    new Font("微軟正黑體", Font.PLAIN, 18), new Color(185, 225, 255), WIDTH / 2, cardY + 188);

            if (justFinishedEnhance) {
                drawCenteredString(g2,
                        String.format("增強小遊戲得分：%d  →  永久獲得 攻擊力 +%d / 最大血量 +%d",
                                lastEnhanceScore, lastGainedDmg, lastGainedHp),
                        new Font("微軟正黑體", Font.BOLD, 17), new Color(110, 255, 175), WIDTH / 2, cardY + 230);
            } else if (!saveData.enhanceUsed[currentStage]) {
                drawCenteredString(g2,
                        "★ 首度通關限定：可進入增強小遊戲（離開後將無法補進）",
                        new Font("微軟正黑體", Font.BOLD, 16), new Color(255, 210, 95), WIDTH / 2, cardY + 220);
            }

            boolean interactive = clearFadeAlpha >= 0.8f;
            if (clearEnhanceBtn != null) {
                drawClearButton(g2, clearEnhanceBtn, slideY, "進入增強小遊戲（限一次）",
                        new Color(210, 125, 25), new Color(245, 165, 45), interactive);
            }
            if (clearNextBtn != null) {
                drawClearButton(g2, clearNextBtn, slideY, "下一關",
                        new Color(35, 145, 105), new Color(55, 185, 135), interactive);
            }
            if (clearReplayBtn != null) {
                drawClearButton(g2, clearReplayBtn, slideY, "重玩本關",
                        new Color(45, 110, 195), new Color(70, 145, 235), interactive);
            }
            if (clearMapBtn != null) {
                drawClearButton(g2, clearMapBtn, slideY, "回到地圖",
                        new Color(85, 95, 120), new Color(115, 130, 160), interactive);
            }

            String shortcutHint = (currentStage < 4)
                    ? "快捷鍵：Enter 下一關  |  R 重玩本關  |  M 回到地圖"
                    : "快捷鍵：R 重玩本關  |  M 回到地圖";
            drawCenteredString(g2, shortcutHint,
                    new Font("微軟正黑體", Font.PLAIN, 13), new Color(160, 195, 225), WIDTH / 2, cardY + cardH - 18);
        }

        g2.dispose();
    }

    private void drawClearButton(Graphics2D g, Rectangle r, int slideY, String text,
                                 Color baseColor, Color hoverColor, boolean interactive) {
        Rectangle drawRect = new Rectangle(r.x, r.y + slideY, r.width, r.height);
        boolean hovered = interactive && r.contains(mousePos);
        g.setColor(hovered ? hoverColor : baseColor);
        g.fillRoundRect(drawRect.x, drawRect.y, drawRect.width, drawRect.height, 14, 14);
        g.setStroke(new BasicStroke(hovered ? 2.5f : 1.5f));
        g.setColor(hovered ? Color.WHITE : new Color(210, 235, 255));
        g.drawRoundRect(drawRect.x, drawRect.y, drawRect.width, drawRect.height, 14, 14);

        g.setFont(new Font("微軟正黑體", Font.BOLD, 18));
        FontMetrics fm = g.getFontMetrics();
        int tx = drawRect.x + (drawRect.width - fm.stringWidth(text)) / 2;
        int ty = drawRect.y + (drawRect.height + fm.getAscent() - fm.getDescent()) / 2;
        g.setColor(Color.WHITE);
        g.drawString(text, tx, ty);
    }

    private void drawCenteredString(Graphics2D g, String text, Font font, Color color, int cx, int y) {
        g.setFont(font);
        g.setColor(color);
        FontMetrics fm = g.getFontMetrics();
        g.drawString(text, cx - fm.stringWidth(text) / 2, y);
    }

    private void drawMapWithImages(Graphics2D g) {
        if (bgMap != null) {
            g.drawImage(bgMap, 0, 0, WIDTH, HEIGHT, null);
        } else {
            g.setColor(new Color(18, 28, 46));
            g.fillRect(0, 0, WIDTH, HEIGHT);
        }

        g.setColor(new Color(230, 245, 255));
        g.setFont(new Font("微軟正黑體", Font.BOLD, 32));
        g.drawString("關卡地圖 — 歡迎，" + saveData.playerName, 45, 60);

        String currentPlayer = (saveData.playerName == null || saveData.playerName.isEmpty())
                ? "Player1" : saveData.playerName;
        String switchLabel = "切換玩家 (" + currentPlayer + ")";

        g.setColor(new Color(40, 110, 190, 220));
        g.fillRoundRect(switchPlayerBtn.x, switchPlayerBtn.y, switchPlayerBtn.width, switchPlayerBtn.height, 12, 12);
        g.setColor(new Color(180, 230, 255));
        g.drawRoundRect(switchPlayerBtn.x, switchPlayerBtn.y, switchPlayerBtn.width, switchPlayerBtn.height, 12, 12);

        g.setColor(Color.WHITE);
        Font btnFont = new Font("微軟正黑體", Font.BOLD, 15);
        g.setFont(btnFont);
        FontMetrics fm = g.getFontMetrics(btnFont);

        int maxTextW = switchPlayerBtn.width - 20;
        String shownLabel = switchLabel;
        if (fm.stringWidth(shownLabel) > maxTextW) {
            String prefix = "切換玩家 (";
            String suffix = "…)";
            int avail = maxTextW - fm.stringWidth(prefix + suffix);
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < currentPlayer.length(); i++) {
                String candidate = sb.toString() + currentPlayer.charAt(i);
                if (fm.stringWidth(candidate) > avail) break;
                sb.append(currentPlayer.charAt(i));
            }
            shownLabel = prefix + sb + suffix;
        }

        int tx = switchPlayerBtn.x + (switchPlayerBtn.width - fm.stringWidth(shownLabel)) / 2;
        int ty = switchPlayerBtn.y + (switchPlayerBtn.height + fm.getAscent() - fm.getDescent()) / 2;
        g.drawString(shownLabel, tx, ty);

        g.setColor(new Color(170, 220, 255));
        g.setFont(new Font("微軟正黑體", Font.PLAIN, 15));
        g.drawString(String.format("累積永久增強：攻擊力 +%d  |  血量上限 +%d  （點擊按鈕進入關卡）",
                saveData.bonusDamage, saveData.bonusMaxHp), 45, 95);

        for (int i = 0; i < 4; i++) {
            int stageNum = i + 1;
            boolean unlocked = (stageNum <= saveData.unlockedStage);
            Rectangle r = mapNodes[i];

            if (btnStages[i] != null) {
                if (unlocked) {
                    g.drawImage(btnStages[i], r.x, r.y, r.width, r.height, null);
                } else {
                    g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.45f));
                    g.drawImage(btnStages[i], r.x, r.y, r.width, r.height, null);
                    g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 1.0f));

                    g.setColor(new Color(20, 25, 35, 160));
                    g.fillRoundRect(r.x, r.y, r.width, r.height, 12, 12);
                    g.setColor(Color.WHITE);
                    g.setFont(new Font("微軟正黑體", Font.BOLD, 18));
                    g.drawString("尚未解鎖", r.x + 62, r.y + 62);
                }
            } else {
                g.setColor(unlocked ? new Color(60, 140, 230) : new Color(90, 95, 105));
                g.fillRoundRect(r.x, r.y, r.width, r.height, 16, 16);
                g.setColor(Color.WHITE);
                g.setFont(new Font("微軟正黑體", Font.BOLD, 22));
                g.drawString("STAGE " + stageNum, r.x + 48, r.y + 62);
            }

            g.setColor(new Color(230, 240, 255));
            g.setFont(new Font("微軟正黑體", Font.BOLD, 13));
            g.drawString("最高分: " + saveData.bestScore[stageNum], r.x + 10, r.y + 135);
            String timeStr = saveData.bestTimeSec[stageNum] >= 9999 ? "--" : saveData.bestTimeSec[stageNum] + "秒";
            g.drawString("最佳時間: " + timeStr, r.x + 10, r.y + 155);
        }
    }

    private void drawEnhanceGame(Graphics2D g) {
        if (bgEnhance != null) {
            g.drawImage(bgEnhance, 0, 0, WIDTH, HEIGHT, null);
        } else {
            g.setColor(new Color(18, 28, 42));
            g.fillRect(0, 0, WIDTH, HEIGHT);
        }

        long leftSec = Math.max(0, (enhanceEndTime - System.currentTimeMillis()) / 1000 + 1);
        g.setColor(new Color(220, 245, 255));
        g.setFont(new Font("微軟正黑體", Font.BOLD, 21));
        g.drawString("增強小遊戲：用 ↑ ↓ ← → 方向鍵移動盤子接字母，再按鍵盤 A~Z 對應字母！", 36, 45);
        g.drawString("剩餘時間: " + leftSec + "s  |  得分: " + enhanceScore, 36, 80);

        g.setFont(new Font("SansSerif", Font.BOLD, 34));
        for (FallingLetter fl : fallingLetters) {
            g.setColor(new Color(255, 195, 70));
            g.drawString(String.valueOf(fl.ch), fl.x, (int) fl.y);
        }

        g.setColor(new Color(0, 190, 255));
        g.fillRoundRect(plateX, plateY, plateW, plateH, 10, 10);
        g.setColor(Color.WHITE);
        g.drawRoundRect(plateX, plateY, plateW, plateH, 10, 10);

        if (caughtLetter != null) {
            g.setColor(new Color(255, 160, 0));
            g.setFont(new Font("微軟正黑體", Font.BOLD, 32));
            g.drawString("快按 [" + caughtLetter + "] !", plateX - 15, plateY - 15);
        }
    }

    private void drawHUD(Graphics2D g) {
        g.setColor(new Color(0, 0, 0, 160));
        g.fillRect(10, 10, WIDTH - 20, 52);

        g.setColor(Color.WHITE);
        g.setFont(new Font("微軟正黑體", Font.BOLD, 16));
        g.drawString("第" + currentStage + "關 | HP:" + player.hp + "/" + player.maxHp + " | 分數:" + score, 22, 42);

        int barX = 330, barY = 18, barW = 300, barH = 32;
        double progress = Math.min(1.0, (double) scrollDistance / targetDistance);

        if (progressFrameImg != null && progressFillImg != null) {
            g.drawImage(progressFrameImg, barX, barY, barW, barH, null);

            int innerX = barX + 18;
            int innerY = barY + 8;
            int innerW = barW - 36;
            int innerH = barH - 16;
            int fillW = (int) (innerW * progress);
            if (fillW > 0) {
                int srcW = (int) (progressFillImg.getWidth() * progress);
                if (srcW > 0) {
                    g.drawImage(
                            progressFillImg,
                            innerX, innerY, innerX + fillW, innerY + innerH,
                            0, 0, srcW, progressFillImg.getHeight(),
                            null
                    );
                }
            }

            if (progressPlaneImg != null) {
                int planeSize = 28;
                int planeX = innerX + fillW - planeSize / 2;
                int planeY = barY + (barH - planeSize) / 2;
                g.drawImage(progressPlaneImg, planeX, planeY, planeSize, planeSize, null);
            }
        } else {
            g.setColor(Color.DARK_GRAY);
            g.fillRect(barX, barY + 5, barW, 22);
            g.setColor(bossSpawned ? Color.RED : Color.ORANGE);
            g.fillRect(barX, barY + 5, (int) (barW * progress), 22);
            g.setColor(Color.WHITE);
            g.drawRect(barX, barY + 5, barW, 22);
        }

        g.setColor(Color.WHITE);
        g.setFont(new Font("微軟正黑體", Font.BOLD, 12));
        g.drawString(bossSpawned ? "⚠ BOSS 戰" : "進度 " + (int) (progress * 100) + "%", barX + 115, barY + 21);

        g.setColor(Color.YELLOW);
        g.setFont(new Font("微軟正黑體", Font.PLAIN, 14));
        g.drawString("WASD移動 | 空白射擊 | ←/→轉角度", 660, 40);
    }

    private void drawQTEIntro(Graphics2D g) {
        g.setColor(new Color(0, 0, 0, 210));
        g.fillRect(160, 120, 640, 280);
        g.setColor(Color.YELLOW);
        g.drawRect(160, 120, 640, 280);
        g.setFont(new Font("微軟正黑體", Font.BOLD, 28));
        g.drawString("★ 神秘果實挑戰！ ★", 330, 185);
        g.setColor(Color.WHITE);
        g.setFont(new Font("微軟正黑體", Font.PLAIN, 20));
        g.drawString("5秒內依序按下上下左右方向鍵，獲得 5 秒護盾與雙倍攻擊！", 195, 255);
        g.setColor(Color.CYAN);
        g.drawString("按任意鍵開始", 415, 340);
    }

    private void drawQTEPlaying(Graphics2D g) {
        g.setColor(new Color(0, 0, 0, 210));
        g.fillRect(160, 120, 640, 280);
        g.setColor(Color.CYAN);
        g.drawRect(160, 120, 640, 280);
        long leftMs = Math.max(0, qteEndTime - System.currentTimeMillis());
        g.setFont(new Font("微軟正黑體", Font.BOLD, 24));
        g.setColor(Color.YELLOW);
        g.drawString(String.format("剩餘時間：%.1f 秒", leftMs / 1000.0), 375, 175);
        g.setFont(new Font("SansSerif", Font.BOLD, 48));
        for (int i = 0; i < qteSequence.length; i++) {
            g.setColor(i < qteIndex ? Color.GREEN : (i == qteIndex ? Color.CYAN : Color.GRAY));
            String arrow = switch (qteSequence[i]) {
                case KeyEvent.VK_UP -> "↑";
                case KeyEvent.VK_DOWN -> "↓";
                case KeyEvent.VK_LEFT -> "←";
                default -> "→";
            };
            g.drawString(arrow, 310 + i * 95, 290);
        }
    }

    @Override
    public void mouseClicked(MouseEvent e) {
        Point p = e.getPoint();

        if (state == GameState.MAP) {
            if (switchPlayerBtn.contains(p)) {
                promptLogin();
                return;
            }
            for (int i = 0; i < 4; i++) {
                if (mapNodes[i].contains(p) && (i + 1) <= saveData.unlockedStage) {
                    startStage(i + 1);
                    return;
                }
            }
            return;
        }

        if (state == GameState.STAGE_CLEAR && clearFadeAlpha >= 0.8f) {
            if (clearEnhanceBtn != null && clearEnhanceBtn.contains(p)) {
                saveData.enhanceUsed[currentStage] = true;
                saveData.save();
                startEnhanceGame();
            } else if (clearNextBtn != null && clearNextBtn.contains(p)) {
                leaveClearScreenTo(() -> startStage(currentStage + 1));
            } else if (clearReplayBtn != null && clearReplayBtn.contains(p)) {
                leaveClearScreenTo(() -> startStage(currentStage));
            } else if (clearMapBtn != null && clearMapBtn.contains(p)) {
                leaveClearScreenTo(() -> {
                    state = GameState.MAP;
                    playSceneMusicForState();
                });
            }
        }
    }

    @Override
    public void mouseMoved(MouseEvent e) {
        mousePos = e.getPoint();
    }

    @Override
    public void keyPressed(KeyEvent e) {
        int code = e.getKeyCode();

        if (state == GameState.STAGE_CLEAR) {
            if (clearFadeAlpha < 0.8f) return;
            if (code == KeyEvent.VK_ENTER && currentStage < 4) {
                leaveClearScreenTo(() -> startStage(currentStage + 1));
            } else if (code == KeyEvent.VK_R) {
                leaveClearScreenTo(() -> startStage(currentStage));
            } else if (code == KeyEvent.VK_M) {
                leaveClearScreenTo(() -> {
                    state = GameState.MAP;
                    playSceneMusicForState();
                });
            }
            return;
        }

        if (state == GameState.ENHANCE_GAME) {
            if (code == KeyEvent.VK_UP) arrowUp = true;
            if (code == KeyEvent.VK_DOWN) arrowDown = true;
            if (code == KeyEvent.VK_LEFT) arrowLeft = true;
            if (code == KeyEvent.VK_RIGHT) arrowRight = true;

            if (caughtLetter != null && code >= KeyEvent.VK_A && code <= KeyEvent.VK_Z) {
                char pressed = (char) ('A' + (code - KeyEvent.VK_A));
                if (pressed == caughtLetter) enhanceScore += 10;
                else enhanceScore -= 1;
                caughtLetter = null;
            }
            return;
        }

        if (state == GameState.QTE_INTRO) {
            qteEndTime = System.currentTimeMillis() + 5000;
            state = GameState.QTE_PLAYING;
            return;
        }
        if (state == GameState.QTE_PLAYING) {
            if (code == qteSequence[qteIndex]) {
                qteIndex++;
                if (qteIndex >= qteSequence.length) {
                    player.activateBuff(5000);
                    wasSuper = true;
                    soundManager.playSfx("sfx_shield_gain.wav");
                    soundManager.startSuperBgm(
                            AssetPaths.MUSIC_DIR + "/bgm_super.wav",
                            AssetPaths.MUSIC_DIR + "/super.wav"
                    );
                    resetKeys();
                    state = GameState.PLAYING;
                }
            } else if (code == KeyEvent.VK_UP || code == KeyEvent.VK_DOWN || code == KeyEvent.VK_LEFT || code == KeyEvent.VK_RIGHT) {
                qteIndex = 0;
            }
            return;
        }

        if (state == GameState.GAME_OVER) {
            if (code == KeyEvent.VK_R) startStage(currentStage);
            if (code == KeyEvent.VK_M) {
                state = GameState.MAP;
                playSceneMusicForState();
            }
            return;
        }

        if (code == KeyEvent.VK_W) up = true;
        if (code == KeyEvent.VK_S) down = true;
        if (code == KeyEvent.VK_A) left = true;
        if (code == KeyEvent.VK_D) right = true;
        if (code == KeyEvent.VK_SPACE) shoot = true;
        if (code == KeyEvent.VK_LEFT) aimLeft = true;
        if (code == KeyEvent.VK_RIGHT) aimRight = true;
    }

    @Override
    public void keyReleased(KeyEvent e) {
        int code = e.getKeyCode();
        if (code == KeyEvent.VK_W) up = false;
        if (code == KeyEvent.VK_S) down = false;
        if (code == KeyEvent.VK_A) left = false;
        if (code == KeyEvent.VK_D) right = false;
        if (code == KeyEvent.VK_SPACE) shoot = false;
        if (code == KeyEvent.VK_LEFT) { aimLeft = false; arrowLeft = false; }
        if (code == KeyEvent.VK_RIGHT) { aimRight = false; arrowRight = false; }
        if (code == KeyEvent.VK_UP) arrowUp = false;
        if (code == KeyEvent.VK_DOWN) arrowDown = false;
    }

    @Override public void keyTyped(KeyEvent e) {}
    @Override public void mousePressed(MouseEvent e) {}
    @Override public void mouseReleased(MouseEvent e) {}
    @Override public void mouseEntered(MouseEvent e) {}
    @Override public void mouseExited(MouseEvent e) {}
    @Override public void mouseDragged(MouseEvent e) {}
}