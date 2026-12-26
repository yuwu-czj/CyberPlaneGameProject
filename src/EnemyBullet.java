import java.awt.*;
import java.awt.image.BufferedImage;

class EnemyBullet {
    double x, y, vx, vy;
    int size = 12, damage, bounceCount = 0;
    int maxBounces;
    boolean wave = false;
    double age = 0, phase = 0;
    BufferedImage img;

    public EnemyBullet(double x, double y, double vx, double vy, int dmg, int maxBounces) {
        this(x, y, vx, vy, dmg, maxBounces, false, 0, null);
    }

    public EnemyBullet(double x, double y, double vx, double vy, int dmg, int maxBounces, BufferedImage img) {
        this(x, y, vx, vy, dmg, maxBounces, false, 0, img);
    }

    public EnemyBullet(double x, double y, double vx, double vy, int dmg, int maxBounces, boolean wave, double phase) {
        this(x, y, vx, vy, dmg, maxBounces, wave, phase, null);
    }

    public EnemyBullet(double x, double y, double vx, double vy, int dmg, int maxBounces, boolean wave, double phase, BufferedImage img) {
        this.x = x; this.y = y; this.vx = vx; this.vy = vy;
        this.damage = dmg; this.maxBounces = maxBounces;
        this.wave = wave; this.phase = phase; this.img = img;
    }

    public void update() {
        age += 0.016;
        if (wave) {
            x += vx;
            y += vy + Math.cos(age * 7.5 + phase) * 3.8;
        } else {
            x += vx; y += vy;
        }
        if (bounceCount < maxBounces) {
            if (x <= 0) { x = 0; vx = Math.abs(vx); bounceCount++; }
            else if (x >= GamePanel.WIDTH - size) { x = GamePanel.WIDTH - size; vx = -Math.abs(vx); bounceCount++; }
        }
        if (bounceCount < maxBounces) {
            if (y <= 62) { y = 62; vy = Math.abs(vy); bounceCount++; }
            else if (y >= GamePanel.HEIGHT - size - 35) { y = GamePanel.HEIGHT - size - 35; vy = -Math.abs(vy); bounceCount++; }
        }
    }

    public boolean isDead() {
        return (age > 8.5) || (bounceCount >= maxBounces &&
               (x < -size || x > GamePanel.WIDTH + size || y < 0 || y > GamePanel.HEIGHT + size));
    }

    public Rectangle getBounds() { return new Rectangle((int) x, (int) y, size, size); }

    public void draw(Graphics2D g) {
        if (img != null) {
            int drawW = 28, drawH = 18;
            double ang = Math.atan2(vy, vx);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.translate(x + size / 2.0, y + size / 2.0);
            g2.rotate(ang);
            g2.drawImage(img, -drawW / 2, -drawH / 2, drawW, drawH, null);
            g2.dispose();
        } else {
            g.setColor(wave ? new Color(80, 255, 180) : (bounceCount < maxBounces ? Color.ORANGE : new Color(255, 70, 0)));
            g.fillOval((int) x, (int) y, size, size);
        }
    }
}