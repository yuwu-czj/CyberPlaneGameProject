import java.awt.*;
import java.awt.image.BufferedImage;

class Player {
    int x, y, width = 76, height = 42, speed = 5;
    int maxHp, hp, baseDamage;
    double aimAngle = 0;
    long buffEndTime = 0, lastHitTime = 0;
    boolean isMoving = false;
    int verticalDir = 0; // -1: 上升, 0: 平飛, 1: 下降
    BufferedImage normalImg, upImg, downImg, moveImg;
    private SoundManager soundManager;

    public Player(int x, int y, BufferedImage normalImg, BufferedImage upImg, BufferedImage downImg,
                  BufferedImage moveImg, int bonusHp, int bonusDmg, SoundManager soundManager) {
        this.x = x; this.y = y;
        this.normalImg = normalImg;
        this.upImg = upImg;
        this.downImg = downImg;
        this.moveImg = moveImg;
        this.maxHp = 100 + bonusHp;
        this.hp = this.maxHp;
        this.baseDamage = 25 + bonusDmg;
        this.soundManager = soundManager;
    }

    public void update(boolean up, boolean down, boolean left, boolean right, boolean aimLeft, boolean aimRight) {
        int oldX = x, oldY = y;
        verticalDir = 0;
        if (up && y > 65) { y -= speed; verticalDir = -1; }
        if (down && y < GamePanel.HEIGHT - height - 35) { y += speed; verticalDir = 1; }
        if (left && x > 0) x -= speed;
        if (right && x < GamePanel.WIDTH - width) x += speed;
        if (aimLeft) aimAngle -= 6;
        if (aimRight) aimAngle += 6;
        isMoving = (x != oldX || y != oldY);
    }

    public void activateBuff(long ms) { buffEndTime = System.currentTimeMillis() + ms; }
    public boolean isBuffActive() { return System.currentTimeMillis() < buffEndTime; }
    public int getDamage() { return isBuffActive() ? baseDamage * 2 : baseDamage; }

    public void takeDamage(int dmg) {
        if (isBuffActive()) {
            if (soundManager != null) soundManager.playSfx("sfx_shield_hit.wav");
            return;
        }
        if (System.currentTimeMillis() - lastHitTime > 750) {
            hp = Math.max(0, hp - dmg);
            lastHitTime = System.currentTimeMillis();
            if (soundManager != null) soundManager.playSfx("sfx_player_hit.wav");
        }
    }

    public Rectangle getBounds() { return new Rectangle(x, y, width, height); }

    public void draw(Graphics2D g) {
        int cx = x + width / 2, cy = y + height / 2;
        double rad = Math.toRadians(aimAngle);
        g.setColor(new Color(255, 255, 0, 120));
        g.drawLine(cx, cy, cx + (int) (Math.cos(rad) * 80), cy + (int) (Math.sin(rad) * 80));

        BufferedImage cur = normalImg;
        if (verticalDir < 0 && upImg != null) {
            cur = upImg;
        } else if (verticalDir > 0 && downImg != null) {
            cur = downImg;
        } else if (cur == null && moveImg != null) {
            cur = moveImg;
        }

        if (cur != null) {
            g.drawImage(cur, x, y, width, height, null);
        } else {
            g.setColor(Color.CYAN);
            g.fillPolygon(new int[]{x, x + width, x}, new int[]{y, y + height / 2, y + height}, 3);
        }
        if (isBuffActive()) {
            g.setColor(new Color(0, 255, 255, 90));
            g.fillOval(x - 10, y - 10, width + 20, height + 20);
        }
    }
}