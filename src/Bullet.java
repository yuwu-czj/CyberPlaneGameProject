import java.awt.*;
import java.awt.image.BufferedImage;

class Bullet {
    double x, y, vx, vy;
    int size = 8, damage;
    BufferedImage img;
    public Bullet(double x, double y, double vx, double vy, int dmg) {
        this(x, y, vx, vy, dmg, null);
    }
    public Bullet(double x, double y, double vx, double vy, int dmg, BufferedImage img) {
        this.x = x; this.y = y; this.vx = vx; this.vy = vy; this.damage = dmg; this.img = img;
    }
    public void update() { x += vx; y += vy; }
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
            g.setColor(Color.YELLOW);
            g.fillOval((int) x, (int) y, size, size);
        }
    }
}