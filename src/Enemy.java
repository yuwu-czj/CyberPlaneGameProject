import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

class Enemy {
    double x, y;
    int width, height, maxHp, hp, damage;
    boolean isMelee, isSplitShot, isBoss, isBomber, isSpin = false, isExploded = false;
    int shieldHits = 0, shieldMax = 0;
    BufferedImage img, moveImg;
    boolean isMoving = false;
    long spawnTime, lastAttackTime = 0;

    // 僅供 Boss 使用：每受擊 2～4 次隨機觸發 1 次叫聲
    private int bossHitCountForRoar = 0;
    private int nextBossRoarThreshold = 2 + (int) (Math.random() * 3); // 2, 3, 4

    double moveTargetX, moveTargetY;
    long nextMoveChangeTime = 0;

    boolean bomberNearWarning = false;

    double spinCycleCd = 1.8, spinSec = 0, spinTick = 0, spinAngle = 0;
    double bossBulletAngleOffset = 0;

    int chargeState = 0;
    long chargeStateStartTime = System.currentTimeMillis();
    double chargeDirX = -1, chargeDirY = 0;
    List<Point> chargeTrail = new ArrayList<>();

    int stage4BossState = 0;
    long stage4StateTimer = System.currentTimeMillis();
    boolean bossFromLeft = false;
    float bossAlpha = 1.0f;
    int stage4AttackPattern = 0;

    public Enemy(int x, int y, int hp, int dmg, boolean isMelee, boolean isSplit, boolean isBoss,
                 boolean isBomber, int shieldHits, BufferedImage img, BufferedImage moveImg) {
        this.x = x; this.y = y;
        this.maxHp = hp; this.hp = hp; this.damage = dmg;
        this.isMelee = isMelee; this.isSplitShot = isSplit; this.isBoss = isBoss;
        this.isBomber = isBomber; this.shieldHits = shieldHits; this.shieldMax = shieldHits;
        this.img = img; this.moveImg = moveImg;
        this.spawnTime = System.currentTimeMillis();
        this.width = isBoss ? 120 : 56;
        this.height = isBoss ? 120 : 56;
        this.chargeStateStartTime = this.spawnTime;
        this.stage4StateTimer = this.spawnTime;

        pickRightHalfTarget();
    }

    private void pickRightHalfTarget() {
        double minX = GamePanel.WIDTH / 2.0 + 10;
        double maxX = GamePanel.WIDTH - width - 25;
        double minY = 72;
        double maxY = GamePanel.HEIGHT - height - 45;
        this.moveTargetX = minX + Math.random() * Math.max(10, maxX - minX);
        this.moveTargetY = minY + Math.random() * Math.max(10, maxY - minY);
        this.nextMoveChangeTime = System.currentTimeMillis() + 1400 + (long) (Math.random() * 1100);
    }

    public boolean isBossTargetable() {
        if (!isBoss) return true;
        return !(stage4BossState == 3 || (stage4BossState == 2 && bossAlpha < 0.25f));
    }

    public boolean isOnScreen() {
        return (x + width) > 0 && x < GamePanel.WIDTH && (y + height) > 0 && y < GamePanel.HEIGHT;
    }

    public boolean isFullyVisible() {
        return x >= 0 && (x + width) <= GamePanel.WIDTH && y >= 62 && (y + height) <= GamePanel.HEIGHT;
    }

    public boolean consumeBossHitRoarTrigger() {
        if (!isBoss || !isBossTargetable() || !isFullyVisible()) return false;
        bossHitCountForRoar++;
        if (bossHitCountForRoar >= nextBossRoarThreshold) {
            bossHitCountForRoar = 0;
            nextBossRoarThreshold = 2 + (int) (Math.random() * 3); // 2, 3, 4 次隨機
            return true;
        }
        return false;
    }

    public void takeDamage(int dmg) {
        if (shieldHits > 0) {
            shieldHits--;
        } else {
            hp -= dmg;
        }
    }

    public void update(Player p, List<EnemyBullet> bullets, int stage, List<Enemy> allEnemies, GamePanel panel) {
        double oldX = x, oldY = y;
        updateBehavior(p, bullets, stage, allEnemies, panel);
        isMoving = (Math.hypot(x - oldX, y - oldY) > 0.05);
    }

    private void updateBehavior(Player p, List<EnemyBullet> bullets, int stage, List<Enemy> allEnemies, GamePanel panel) {
        long now = System.currentTimeMillis();
        double dt = 0.016;
        double pcx = p.x + p.width / 2.0;
        double pcy = p.y + p.height / 2.0;
        double ecx = x + width / 2.0;
        double ecy = y + height / 2.0;
        BufferedImage ebImg = panel.getEnemyBulletImage(stage);

        if (isBoss) {
            if (stage == 1) {
                if (x > GamePanel.WIDTH - 210) x -= 2.5;
                y += Math.sin(now / 420.0) * 2.2;
                clampBossY();

                if (now - lastAttackTime > 1900) {
                    double baseAng = Math.atan2(pcy - ecy, pcx - ecx);
                    for (int i = -2; i <= 2; i++) {
                        double ang = baseAng + Math.toRadians(i * 15);
                        bullets.add(new EnemyBullet(ecx, ecy, Math.cos(ang) * 5.2, Math.sin(ang) * 5.2, damage, 0, ebImg));
                    }
                    panel.playEnemyShootSfx(stage);
                    lastAttackTime = now;
                }
                return;
            }

            if (stage == 2) {
                if (x > GamePanel.WIDTH - 210) x -= 2.5;
                y += Math.sin(now / 380.0) * 2.5;
                clampBossY();

                if (now - lastAttackTime > 1750) {
                    int count = 12;
                    for (int i = 0; i < count; i++) {
                        double ang = Math.toRadians(i * (360.0 / count) + bossBulletAngleOffset);
                        bullets.add(new EnemyBullet(ecx, ecy, Math.cos(ang) * 4.5, Math.sin(ang) * 4.5, damage, 1, ebImg));
                    }
                    panel.playEnemyShootSfx(stage);
                    bossBulletAngleOffset = (bossBulletAngleOffset + 15) % 360;
                    lastAttackTime = now;
                }
                return;
            }

            if (stage == 3) {
                if (chargeState == 0) {
                    chargeTrail.clear();
                    if (x > GamePanel.WIDTH - 205) x -= 3.0;
                    else if (x < GamePanel.WIDTH - 215) x += 3.0;
                    y += Math.sin(now / 360.0) * 2.6;
                    clampBossY();

                    if (now - lastAttackTime > 1550) {
                        int count = 14;
                        for (int i = 0; i < count; i++) {
                            double ang = Math.toRadians(i * (360.0 / count) + bossBulletAngleOffset);
                            bullets.add(new EnemyBullet(ecx, ecy, Math.cos(ang) * 4.8, Math.sin(ang) * 4.8, damage, 1, ebImg));
                        }
                        panel.playEnemyShootSfx(stage);
                        bossBulletAngleOffset = (bossBulletAngleOffset + 12) % 360;
                        lastAttackTime = now;
                    }

                    if (now - chargeStateStartTime > 4200 && x <= GamePanel.WIDTH - 190) {
                        chargeState = 1;
                        chargeStateStartTime = now;
                        double dx = pcx - ecx;
                        double dy = pcy - ecy;
                        double dist = Math.max(1.0, Math.hypot(dx, dy));
                        chargeDirX = dx / dist;
                        chargeDirY = dy / dist;
                    }
                } else if (chargeState == 1) {
                    if (now - chargeStateStartTime > 700) {
                        chargeState = 2;
                        chargeStateStartTime = now;
                    }
                } else if (chargeState == 2) {
                    chargeTrail.add(new Point((int) x, (int) y));
                    if (chargeTrail.size() > 7) chargeTrail.remove(0);

                    double dashSpeed = 14.5;
                    x += chargeDirX * dashSpeed;
                    y += chargeDirY * dashSpeed;

                    boolean hitWall = (x <= 18 && chargeDirX < 0)
                            || (x >= GamePanel.WIDTH - width - 18 && chargeDirX > 0)
                            || (y <= 68 && chargeDirY < 0)
                            || (y >= GamePanel.HEIGHT - height - 40 && chargeDirY > 0);
                    if (hitWall || now - chargeStateStartTime > 780) {
                        x = Math.max(18, Math.min(GamePanel.WIDTH - width - 18, x));
                        clampBossY();
                        chargeState = 3;
                        chargeStateStartTime = now;
                    }
                } else {
                    if (!chargeTrail.isEmpty()) chargeTrail.remove(0);
                    double homeX = GamePanel.WIDTH - 210;
                    double homeY = GamePanel.HEIGHT / 2.0 - height / 2.0;
                    double dx = homeX - x;
                    double dy = homeY - y;
                    double dist = Math.hypot(dx, dy);
                    if (dist < 10) {
                        x = homeX;
                        y = homeY;
                        chargeState = 0;
                        chargeStateStartTime = now;
                    } else {
                        x += (dx / dist) * 6.5;
                        y += (dy / dist) * 6.5;
                    }
                }
                return;
            }

            if (stage == 4) {
                double targetX = bossFromLeft ? 40 : (GamePanel.WIDTH - width - 40);

                if (stage4BossState == 0) {
                    bossAlpha = Math.min(1.0f, bossAlpha + 0.08f);
                    double dx = targetX - x;
                    if (Math.abs(dx) <= 7.0) {
                        x = targetX;
                        bossAlpha = 1.0f;
                        stage4BossState = 1;
                        stage4StateTimer = now;
                        lastAttackTime = now - 600;
                    } else {
                        x += Math.signum(dx) * 7.0;
                    }
                    return;
                }

                if (stage4BossState == 1) {
                    y += Math.sin(now / 340.0) * 3.0;
                    clampBossY();

                    if (now - lastAttackTime > 1300) {
                        if (stage4AttackPattern % 2 == 0) {
                            double sec = now / 1000.0;
                            double dirX = (pcx >= ecx) ? 1.0 : -1.0;
                            for (int k = -2; k <= 2; k++) {
                                double phase = k * 0.9 + sec * 2.0;
                                double vx = dirX * (5.0 + Math.sin(phase) * 1.2);
                                double vy = k * 1.05;
                                bullets.add(new EnemyBullet(ecx, ecy, vx, vy, damage, 0, true, phase, ebImg));
                            }
                        } else {
                            int count = 16;
                            for (int i = 0; i < count; i++) {
                                double ang = Math.toRadians(i * (360.0 / count) + bossBulletAngleOffset);
                                bullets.add(new EnemyBullet(ecx, ecy, Math.cos(ang) * 5.0, Math.sin(ang) * 5.0, damage, 1, ebImg));
                            }
                            bossBulletAngleOffset = (bossBulletAngleOffset + 11) % 360;
                        }
                        panel.playEnemyShootSfx(stage);
                        stage4AttackPattern++;
                        lastAttackTime = now;
                    }

                    if (now - stage4StateTimer > 4800) {
                        stage4BossState = 2;
                        stage4StateTimer = now;
                    }
                    return;
                }

                if (stage4BossState == 2) {
                    bossAlpha = Math.max(0.0f, bossAlpha - 0.055f);
                    x += bossFromLeft ? -4.5 : 4.5;
                    if (bossAlpha <= 0.0f) {
                        stage4BossState = 3;
                        stage4StateTimer = now;
                        bossFromLeft = Math.random() < 0.5;
                    }
                    return;
                }

                if (now - stage4StateTimer > 1000) {
                    x = bossFromLeft ? -width - 10 : GamePanel.WIDTH + 10;
                    y = 85 + Math.random() * (GamePanel.HEIGHT - height - 150);
                    bossAlpha = 0.2f;
                    stage4BossState = 0;
                    stage4StateTimer = now;
                    panel.spawnStage4Escort(bossFromLeft);
                    panel.spawnStage4Escort(bossFromLeft);
                }
                return;
            }
        }

        if (isSpin) {
            if (x > GamePanel.WIDTH * 0.55) {
                x -= 1.2;
            } else {
                x -= 0.5;
            }
            y += Math.sin(now / 380.0 + x * 0.01) * 1.1;
            if (y < 68) y = 68;
            if (y > GamePanel.HEIGHT - height - 36) y = GamePanel.HEIGHT - height - 36;
            spinCycleCd -= dt;
            if (spinCycleCd <= 0 && spinSec <= 0) {
                spinSec = 2.4;
                spinCycleCd = 4.8;
            }
            if (spinSec > 0) {
                spinSec -= dt;
                spinTick -= dt;
                spinAngle += 6.8 * dt;
                if (spinTick <= 0) {
                    spinTick = 0.16;
                    for (int s = 0; s < 2; s++) {
                        double a = spinAngle + s * Math.PI;
                        bullets.add(new EnemyBullet(ecx, ecy, Math.cos(a) * 4.5, Math.sin(a) * 4.5, damage, 0, ebImg));
                    }
                    panel.playEnemyShootSfx(stage);
                }
            }
            return;
        }

        if (isBomber) {
            double dx = pcx - ecx;
            double dy = pcy - ecy;
            double dist = Math.hypot(dx, dy);
            double chaseSpeed = (stage >= 4) ? 3.8 : 3.2;

            if (dist > 0) {
                x += (dx / dist) * chaseSpeed;
                y += (dy / dist) * chaseSpeed;
            }
            bomberNearWarning = (dist < 170);

            if (dist < 85) {
                int bulletCount = (stage >= 4) ? 14 : 12;
                double bulletSpd = (stage >= 4) ? 5.0 : 4.5;
                for (int i = 0; i < bulletCount; i++) {
                    double ang = Math.toRadians(i * (360.0 / bulletCount));
                    bullets.add(new EnemyBullet(ecx, ecy, Math.cos(ang) * bulletSpd, Math.sin(ang) * bulletSpd, damage, 0, ebImg));
                }
                panel.playEnemyShootSfx(stage);
                if (dist < 65) {
                    p.takeDamage(damage);
                }
                isExploded = true;
            }
            return;
        }

        if (isMelee) {
            double dx = pcx - ecx, dy = pcy - ecy;
            double dist = Math.hypot(dx, dy);
            if (dist > 0) {
                double spd = 1.7 + stage * 0.35;
                x += (dx / dist) * spd;
                y += (dy / dist) * spd;
            }
        } else {
            double moveSpd = 2.0 + stage * 0.3;
            double dx = moveTargetX - x;
            double dy = moveTargetY - y;
            double dist = Math.hypot(dx, dy);
            if (dist < 12 || now >= nextMoveChangeTime) {
                pickRightHalfTarget();
            } else {
                x += (dx / dist) * moveSpd;
                y += (dy / dist) * moveSpd;
            }

            if (x < GamePanel.WIDTH / 2.0) x = GamePanel.WIDTH / 2.0;
            if (y < 70) y = 70;
            if (y > GamePanel.HEIGHT - height - 40) y = GamePanel.HEIGHT - height - 40;

            int fireInterval = Math.max(1300, 2300 - stage * 220);
            if (now - lastAttackTime > fireInterval && x <= GamePanel.WIDTH - width) {
                double bulletSpd = 4.8 + stage * 0.4;
                if (stage >= 3) {
                    double ang = Math.atan2(pcy - ecy, pcx - ecx);
                    bullets.add(new EnemyBullet(ecx, ecy, Math.cos(ang) * bulletSpd, Math.sin(ang) * bulletSpd, damage, 0, ebImg));
                } else {
                    bullets.add(new EnemyBullet(x, ecy, -bulletSpd, 0, damage, 0, ebImg));
                }
                panel.playEnemyShootSfx(stage);
                lastAttackTime = now;
            }
        }
    }

    private void clampBossY() {
        if (y < 68) y = 68;
        if (y > GamePanel.HEIGHT - height - 40) y = GamePanel.HEIGHT - height - 40;
    }

    public Rectangle getBounds() { return new Rectangle((int) x, (int) y, width, height); }

    public void draw(Graphics2D g) {
        if (isBoss && stage4BossState == 3) {
            long elapsed = System.currentTimeMillis() - stage4StateTimer;
            if (elapsed > 500 && (elapsed / 120) % 2 == 0) {
                g.setColor(new Color(255, 60, 120, 180));
                int warnX = bossFromLeft ? 12 : GamePanel.WIDTH - 36;
                g.fillRect(warnX, 75, 24, GamePanel.HEIGHT - 120);
                g.setColor(Color.WHITE);
                g.setFont(new Font("微軟正黑體", Font.BOLD, 16));
                g.drawString("⚠", warnX + 4, GamePanel.HEIGHT / 2);
            }
            return;
        }

        boolean useMoveFrame = (moveImg != null && isMoving && ((System.currentTimeMillis() / 180) % 2 == 1));
        BufferedImage cur = useMoveFrame ? moveImg : img;

        if (isBoss && chargeState == 1) {
            Graphics2D gLine = (Graphics2D) g.create();
            float[] dash = {12f, 8f};
            gLine.setStroke(new BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 0, dash, 0));
            gLine.setColor(new Color(255, 40, 40, 200));
            int sx = (int) (x + width / 2.0);
            int sy = (int) (y + height / 2.0);
            gLine.drawLine(sx, sy, (int) (sx + chargeDirX * 900), (int) (sy + chargeDirY * 900));
            gLine.dispose();
        }

        if (isBoss && !chargeTrail.isEmpty()) {
            Composite oldComp = g.getComposite();
            for (int i = 0; i < chargeTrail.size(); i++) {
                Point pt = chargeTrail.get(i);
                float a = 0.08f * (i + 1);
                g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Math.min(0.55f, a)));
                if (cur != null) {
                    g.drawImage(cur, pt.x, pt.y, width, height, null);
                } else {
                    g.setColor(new Color(255, 60, 80));
                    g.fillOval(pt.x, pt.y, width, height);
                }
            }
            g.setComposite(oldComp);
        }

        if (isBomber && bomberNearWarning) {
            g.setColor(new Color(255, 60, 40, 75));
            g.fillOval((int) x + width / 2 - 85, (int) y + height / 2 - 85, 170, 170);
            g.setColor(new Color(255, 100, 50, 190));
            g.drawOval((int) x + width / 2 - 85, (int) y + height / 2 - 85, 170, 170);
        }

        Composite origComp = g.getComposite();
        if (isBoss && bossAlpha < 1.0f) {
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Math.max(0.0f, bossAlpha)));
        }

        if (cur != null) {
            g.drawImage(cur, (int) x, (int) y, width, height, null);
        } else {
            Color c = isBoss ? new Color(160, 40, 120)
                    : (isSpin ? new Color(180, 90, 255)
                    : (isBomber ? Color.ORANGE
                    : (isMelee ? new Color(180, 60, 60) : new Color(200, 150, 40))));
            g.setColor(c);
            g.fillOval((int) x, (int) y, width, height);
        }

        if (isBoss && (chargeState == 1 || chargeState == 2)) {
            g.setColor(new Color(255, 40, 40, chargeState == 1 ? 110 : 80));
            g.fillOval((int) x - 6, (int) y - 6, width + 12, height + 12);
        }

        if (isBomber) {
            float pulse = bomberNearWarning ? (0.35f + 0.35f * (float) Math.abs(Math.sin(System.currentTimeMillis() / 90.0))) : 0.25f;
            g.setColor(new Color(1f, 0.15f, 0f, pulse));
            g.fillOval((int) x, (int) y, width, height);
        }

        if (shieldHits > 0) {
            g.setColor(new Color(0, 210, 255, 95));
            g.fillOval((int) x - 8, (int) y - 8, width + 16, height + 16);
            g.setColor(Color.CYAN);
            g.drawOval((int) x - 8, (int) y - 8, width + 16, height + 16);

            int pipW = 10, gap = 5;
            int totalW = shieldMax * pipW + (shieldMax - 1) * gap;
            int startX = (int) x + (width - totalW) / 2;
            int pipY = (int) y - 20;
            for (int i = 0; i < shieldMax; i++) {
                g.setColor(i < shieldHits ? Color.CYAN : new Color(60, 80, 95));
                g.fillOval(startX + i * (pipW + gap), pipY, pipW, pipW);
                g.setColor(Color.WHITE);
                g.drawOval(startX + i * (pipW + gap), pipY, pipW, pipW);
            }
        }

        g.setColor(Color.RED);
        g.fillRect((int) x, (int) y - 10, width, 6);
        g.setColor(Color.GREEN);
        g.fillRect((int) x, (int) y - 10, (int) (width * Math.max(0, (double) hp / maxHp)), 6);

        g.setComposite(origComp);
    }
}