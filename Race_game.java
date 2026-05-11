package javaRacingGame;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.Random;

import javax.imageio.ImageIO;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.Timer;

public class JavaRacingGame extends JPanel implements ActionListener, KeyListener {
    // --- ゲームの状態 ---
    enum State { TITLE, RUNNING, GAME_OVER }
    enum Stage {
        GRASS("GREEN FIELD", new Color(34, 139, 34), new Color(16, 80, 16), 0.1, 1.0),
        DESERT("SAND DUNES", new Color(237, 201, 175), new Color(180, 140, 100), 0.05, 0.8),
        SNOW("ICE ROAD", new Color(240, 248, 255), new Color(180, 200, 220), 0.02, 0.4);

        final String name; final Color color, darkColor; final double friction, grip;
        Stage(String n, Color c, Color dc, double f, double g) { 
            name=n; color=c; darkColor=dc; friction=f; grip=g; 
        }
    }

    private final int WIDTH = 500, HEIGHT = 700;
    private State currentState = State.TITLE;
    private Stage currentStage = Stage.GRASS;
    private Timer timer;
    private Random rand = new Random();

    private double speed = 0, carX = 230;
    private final double MAX_SPEED = 15.0, ACCEL = 0.25;
    private int score = 0, health = 3, invincibilityFrame = 0;
    private double trackOffset = 0, curveIntensity = 0, targetCurve = 0;

    private boolean keyUp, keyLeft, keyRight;
    private ArrayList<Enemy> enemies = new ArrayList<>();
    private BufferedImage playerImg, enemyImg;

    public JavaRacingGame() {
        setPreferredSize(new Dimension(WIDTH, HEIGHT));
        setFocusable(true);
        addKeyListener(this);
        loadAssets();
        timer = new Timer(16, this); // 約60FPS
        timer.start();
    }

    private void loadAssets() {
        try {
            playerImg = ImageIO.read(new File("player.png"));
            enemyImg = ImageIO.read(new File("enemy.png"));
        } catch (Exception e) { System.out.println("Images not found. Using vectors."); }
    }

    private void resetGame() {
        speed = 0; carX = WIDTH/2 - 20; score = 0; health = 3; 
        enemies.clear(); trackOffset = 0; invincibilityFrame = 0;
        currentStage = Stage.GRASS;
        currentState = State.RUNNING;
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        if (currentState != State.RUNNING) return;

        // 1. 加減速とカーブ処理
        if (keyUp) speed += ACCEL; else speed -= currentStage.friction;
        speed = Math.max(0, Math.min(speed, MAX_SPEED));

        // 自然なカーブの変化
        if (rand.nextInt(100) < 2) targetCurve = (rand.nextDouble() - 0.5) * 15;
        curveIntensity += (targetCurve - curveIntensity) * 0.02;

        // 2. 位置更新
        trackOffset += curveIntensity * (speed / 10.0);
        if (keyLeft) carX -= 6 * currentStage.grip;
        if (keyRight) carX += 6 * currentStage.grip;
        
        // 遠心力：スピードが出ているほど外側に振られる
        carX -= curveIntensity * (speed / 20.0);

        // コースアウト判定（減速）
        if (carX < 100 + getCurveOffset(550) || carX > 360 + getCurveOffset(550)) {
            speed *= 0.95;
            if (speed > 3) speed -= 0.5;
        }

        // 3. 敵生成とステージ進行
        score += (int)speed;
        if (score > 15000) currentStage = Stage.SNOW;
        else if (score > 7000) currentStage = Stage.DESERT;

        if (rand.nextInt(100) < 4 && speed > 2) {
            enemies.add(new Enemy(150 + rand.nextInt(150), -100, 3 + rand.nextDouble() * 4));
        }

        // 4. 衝突判定と無敵時間
        if (invincibilityFrame > 0) invincibilityFrame--;
        Rectangle pRect = new Rectangle((int)carX + 5, 550, 30, 60);
        
        for (int i = 0; i < enemies.size(); i++) {
            Enemy en = enemies.get(i);
            en.update(speed, curveIntensity);
            if (invincibilityFrame == 0 && pRect.intersects(en.getBounds())) {
                health--;
                invincibilityFrame = 60; // 1秒間無敵
                speed *= 0.4;
                if (health <= 0) currentState = State.GAME_OVER;
            }
            if (en.y > HEIGHT) enemies.remove(i);
        }
        repaint();
    }

    // 高さ（y）に応じた道の湾曲具合を計算
    private double getCurveOffset(int y) {
        double p = (double)(HEIGHT - y) / HEIGHT;
        return trackOffset * p * p; // 2次関数で奥に行くほど曲げる
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g;
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        // 背景（芝生など）
        g2.setColor(currentStage.color);
        g2.fillRect(0, 0, WIDTH, HEIGHT);

        // 道路の描画（スキャンライン風）
        for (int i = 0; i < HEIGHT; i += 4) {
            int y = HEIGHT - i;
            double p = (double)i / HEIGHT; // 0(手前) to 1(奥)
            int roadW = (int)(WIDTH * 0.8 - (i * 0.6));
            int x = (int)(WIDTH/2 - roadW/2 + getCurveOffset(y));

            // 路肩の縞々模様（スピード感）
            boolean stripe = ((int)(i + score) / 20) % 2 == 0;
            g2.setColor(stripe ? Color.RED : Color.WHITE);
            g2.fillRect(x - 10, y, roadW + 20, 4);

            g2.setColor(stripe ? Color.GRAY : Color.LIGHT_GRAY);
            g2.fillRect(x, y, roadW, 4);
        }

        // 敵の描画
        for (Enemy en : enemies) en.draw(g2, enemyImg);

        // 自機の描画（無敵時の点滅と傾き）
        if (invincibilityFrame % 4 < 2) {
            double tilt = (keyLeft ? -0.15 : (keyRight ? 0.15 : 0));
            AffineTransform at = AffineTransform.getTranslateInstance(carX, 550);
            at.rotate(tilt, 20, 35);
            if (playerImg != null) g2.drawImage(playerImg, at, null);
            else { 
                g2.setColor(Color.RED); 
                g2.setTransform(at);
                g2.fillRect(0, 0, 40, 70); 
                g2.setTransform(new AffineTransform());
            }
        }

        drawUI(g2);
    }

    private void drawUI(Graphics2D g) {
        g.setFont(new Font("Monospaced", Font.BOLD, 22));
        if (currentState == State.TITLE) {
            g.setColor(new Color(0,0,0,150));
            g.fillRect(0, 250, WIDTH, 100);
            g.setColor(Color.YELLOW);
            g.drawString("JAVA RACING PRO 3D", 120, 290);
            g.setFont(new Font("Arial", Font.PLAIN, 18));
            g.drawString("Press ENTER to Start", 155, 320);
        } else if (currentState == State.GAME_OVER) {
            g.setColor(new Color(255, 0, 0, 150));
            g.fillRect(0, 250, WIDTH, 100);
            g.setColor(Color.WHITE);
            g.drawString("GAME OVER", 185, 290);
            g.drawString("Score: " + score, 185, 320);
        } else {
            g.setColor(Color.BLACK);
            g.drawString("SCORE: " + score, 20, 40);
            g.drawString("STAGE: " + currentStage.name, 20, 70);
            g.setColor(Color.RED);
            String hp = ""; for(int i=0; i<health; i++) hp += "❤";
            g.drawString("HP: " + hp, 20, 100);
        }
    }

    class Enemy {
        double x, y, spd;
        Enemy(double x, double y, double s) { this.x=x; this.y=y; this.spd=s; }
        void update(double pSpd, double curve) { 
            y += (pSpd - spd); 
            // 敵も道路のカーブに合わせて流れる
            x += curve * (pSpd / 30.0);
        }
        void draw(Graphics2D g, BufferedImage img) {
            int drawX = (int)(x + getCurveOffset((int)y));
            if (img != null) g.drawImage(img, drawX, (int)y, 40, 70, null);
            else { g.setColor(Color.BLUE); g.fillRect(drawX, (int)y, 40, 70); }
        }
        Rectangle getBounds() { 
            return new Rectangle((int)(x + getCurveOffset((int)y)), (int)y, 40, 70); 
        }
    }

    public void keyPressed(KeyEvent e) {
        int k = e.getKeyCode();
        if (k == KeyEvent.VK_UP) keyUp = true;
        if (k == KeyEvent.VK_LEFT) keyLeft = true;
        if (k == KeyEvent.VK_RIGHT) keyRight = true;
        if (k == KeyEvent.VK_ENTER && currentState == State.TITLE) resetGame();
        if (k == KeyEvent.VK_R && currentState == State.GAME_OVER) resetGame();
    }
    public void keyReleased(KeyEvent e) {
        int k = e.getKeyCode();
        if (k == KeyEvent.VK_UP) keyUp = false;
        if (k == KeyEvent.VK_LEFT) keyLeft = false;
        if (k == KeyEvent.VK_RIGHT) keyRight = false;
    }
    public void keyTyped(KeyEvent e) {}

    public static void main(String[] args) {
        JFrame f = new JFrame("Java 2D Racing Pro 3D");
        f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        f.add(new JavaRacingGame());
        f.pack(); f.setLocationRelativeTo(null); f.setVisible(true);
    }
}
