import javax.swing.*;

public class PlaneGame extends JFrame {
    public PlaneGame() {
        setTitle("JAVA 期末作業 - 賽博飛機大戰");
        setSize(960, 540);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        setResizable(false);
        add(new GamePanel());
        setVisible(true);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(PlaneGame::new);
    }
}