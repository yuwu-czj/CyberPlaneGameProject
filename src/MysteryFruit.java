import java.awt.*;
import java.awt.image.BufferedImage;

class MysteryFruit {
    double x, y, vx = -1.1, vy = 0.9;
    int baseSize = 55, hitCount = 0;
    boolean isGone = false;
    long lastHitCooldown = 0;
    BufferedImage[] frames;
    long animStartTime = System.currentTimeMillis();
    int frameDurationMs = 180;

    public MysteryFruit(double x, double y, BufferedImage[] frames) {
        this.x = x;
        this.y = y;
        this.frames = frames;
        initVelocity();
    }

    public MysteryFruit(double x, double y, BufferedImage img, BufferedImage moveImg) {
        this.x = x;
        this.y = y;
        this.frames = new BufferedImage[]{img, moveImg, img};
        initVelocity();
    }

    private void initVelocity() {
        this.vx = (Math.random() > 0.5 ? 1 : -1) * (0.9 + Math.random() * 0.6);
        this.vy = (Math.random() > 0.5 ? 1 : -1) * (0.7 + Math.random() * 0.6);
    }

    public void update() {
        x += vx;
        y += vy;
        if (x < 80 || x > GamePanel.WIDTH - 100) vx = -vx;
        if (y < 80 || y > GamePanel.HEIGHT - 100) vy = -vy;
    }

    public void onEnemyHit() {
        if (System.currentTimeMillis() - lastHitCooldown < 1000) return;
        hitCount++;
        lastHitCooldown = System.currentTimeMillis();
        if (hitCount >= 3) isGone = true;
    }

    public int getSize() {
        return hitCount == 0 ? baseSize : (hitCount == 1 ? (int) (baseSize * 0.7) : (int) (baseSize * 0.45));
    }

    public Rectangle getBounds() {
        int s = getSize();
        return new Rectangle((int) x, (int) y, s, s);
    }

    private BufferedImage getCurrentFrame() {
        if (frames == null || frames.length == 0) return null;
        int idx = (int) ((System.currentTimeMillis() - animStartTime) / frameDurationMs) % frames.length;
        if (frames[idx] != null) return frames[idx];
        for (BufferedImage f : frames) {
            if (f != null) return f;
        }
        return null;
    }

    public void draw(Graphics2D g) {
        int s = getSize();
        BufferedImage cur = getCurrentFrame();
        if (cur != null) {
            g.drawImage(cur, (int) x, (int) y, s, s, null);
        } else {
            g.setColor(new Color(180, 80, 255));
            g.fillOval((int) x, (int) y, s, s);
        }
    }
}