import java.awt.*;
import java.awt.image.BufferedImage;

class HitFlash {
    double x, y;
    int size;
    BufferedImage img;
    long expireTime;

    public HitFlash(double x, double y, int size, BufferedImage img, long durationMs) {
        this.x = x;
        this.y = y;
        this.size = size;
        this.img = img;
        this.expireTime = System.currentTimeMillis() + durationMs;
    }

    public boolean isExpired() {
        return System.currentTimeMillis() >= expireTime;
    }

    public void draw(Graphics2D g) {
        if (img != null) {
            g.drawImage(img, (int) (x - size / 2.0), (int) (y - size / 2.0), size, size, null);
        } else {
            g.setColor(new Color(255, 240, 120, 200));
            g.fillOval((int) (x - size / 2.0), (int) (y - size / 2.0), size, size);
        }
    }
}