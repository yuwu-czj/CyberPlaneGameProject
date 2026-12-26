import java.awt.*;

class FallingLetter {
    int x; double y; char ch;
    public FallingLetter(int x, double y, char ch) { this.x = x; this.y = y; this.ch = ch; }
    public Rectangle getBounds() { return new Rectangle(x, (int) y - 28, 28, 30); }
}