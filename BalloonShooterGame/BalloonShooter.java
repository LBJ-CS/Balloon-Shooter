import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.util.*;
import javax.swing.Timer;

public class BalloonShooter extends JFrame {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            BalloonShooter game = new BalloonShooter();
            game.setVisible(true);
        });
    }

    public BalloonShooter() {
        setTitle("Balloon Shooter");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setResizable(false);
        add(new GameEngine());
        pack();
        setLocationRelativeTo(null);
    }
}

enum GameState { TITLE, INSTRUCTIONS, MAP, GAMEPLAY, LEVEL_CLEAR }

class GameEngine extends JPanel implements ActionListener, MouseMotionListener, MouseListener {
    private final int WIDTH = 600, HEIGHT = 750;
    private final int RADIUS = 20, DIAMETER = RADIUS * 2;
    private final int ROWS = 16, COLS = 14;
    private final int HEADER_H = 60;

    private GameState currentState = GameState.TITLE;
    private int score = 0;
    private int currentLevel = 1;
    private int highestUnlockedLevel = 1;
    
    private Balloon[][] grid = new Balloon[ROWS][COLS];
    private Projectile activeBall;
    private Color nextColor;
    private Timer gameLoop;
    private Point mousePos = new Point(WIDTH/2, 0);

    public GameEngine() {
        setPreferredSize(new Dimension(WIDTH, HEIGHT));
        setBackground(new Color(10, 10, 25));
        addMouseMotionListener(this);
        addMouseListener(this);
        
        nextColor = getSmartColor();
        reloadCannon();
        
        gameLoop = new Timer(16, this);
        gameLoop.start();
    }

    private Color getSmartColor() {
        Color[] rgb = {Color.RED, Color.GREEN, Color.BLUE};
        return rgb[new Random().nextInt(3)];
    }

    private void reloadCannon() {
        Color loaded = (nextColor == null) ? getSmartColor() : nextColor;
        nextColor = getSmartColor();
        activeBall = new Projectile(WIDTH / 2, HEIGHT - 100, loaded);
    }

    private void initLevel(int level) {
        this.currentLevel = level;
        grid = new Balloon[ROWS][COLS];
        int fillRows = 3 + level;
        for (int r = 0; r < fillRows; r++) {
            for (int c = 0; c < COLS - (r % 2); c++) {
                grid[r][c] = new Balloon(getSmartColor());
            }
        }
        score = 0;
        currentState = GameState.GAMEPLAY;
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        if (currentState == GameState.GAMEPLAY && activeBall.isMoving) {
            activeBall.x += activeBall.dx;
            activeBall.y += activeBall.dy;

            if (activeBall.x - RADIUS <= 0 || activeBall.x + RADIUS >= WIDTH) {
                activeBall.dx *= -1;
                activeBall.x = Math.max(RADIUS, Math.min(WIDTH - RADIUS, activeBall.x));
            }

            if (activeBall.y - RADIUS <= HEADER_H || checkCollision()) {
                snapToGrid();
            }
            
            if (isLevelClear()) {
                currentState = GameState.LEVEL_CLEAR;
                if (currentLevel == highestUnlockedLevel && highestUnlockedLevel < 5) {
                    highestUnlockedLevel++;
                }
            }
        }
        repaint();
    }

    private boolean isLevelClear() {
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                if (grid[r][c] != null) return false;
            }
        }
        return true;
    }

    private boolean checkCollision() {
        int r = (int) Math.round((activeBall.y - HEADER_H - RADIUS) / (DIAMETER * 0.866));
        int offset = (r % 2 == 1) ? RADIUS : 0;
        int c = (int) Math.round((activeBall.x - offset - RADIUS) / (double) DIAMETER);

        r = Math.max(0, Math.min(r, ROWS - 1));
        int maxCol = COLS - 1 - (r % 2);
        c = Math.max(0, Math.min(c, maxCol));

        if (grid[r][c] != null) return true;
        
        int[][] checks = {{-1,0},{1,0},{0,-1},{0,1}};
        for(int[] d : checks){
            int nr = r+d[0], nc = c+d[1];
            if(nr>=0 && nr<ROWS && nc>=0 && nc<COLS && grid[nr][nc]!=null) return true;
        }
        return false;
    }

    private void snapToGrid() {
        int r = (int) Math.round((activeBall.y - HEADER_H - RADIUS) / (DIAMETER * 0.866));
        int offset = (r % 2 == 1) ? RADIUS : 0;
        int c = (int) Math.round((activeBall.x - offset - RADIUS) / (double) DIAMETER);

        r = Math.max(0, Math.min(r, ROWS - 1));
        int maxCol = COLS - 1 - (r % 2);
        c = Math.max(0, Math.min(c, maxCol));

        if (grid[r][c] != null) {
            activeBall.isMoving = false;
            reloadCannon();
            return;
        }

        grid[r][c] = new Balloon(activeBall.color);
        activeBall.isMoving = false;
        
        handleMatches(r, c);
        handleFloating();

        if (r >= ROWS - 2 && currentState != GameState.LEVEL_CLEAR) {
            currentState = GameState.TITLE;
        } else if (currentState != GameState.LEVEL_CLEAR) {
            reloadCannon();
        }
    }

    private void handleMatches(int startR, int startC) {
        if (grid[startR][startC] == null) return;
        
        java.util.List<Point> cluster = new ArrayList<>();
        Color targetColor = grid[startR][startC].color;
        
        findCluster(startR, startC, targetColor, cluster);

        if (cluster.size() >= 3) { 
            for (Point p : cluster) {
                grid[p.x][p.y] = null;
            }
            score += cluster.size() * 100;
        }
    }

    private void findCluster(int r, int c, Color target, java.util.List<Point> cluster) {
        if (r < 0 || r >= ROWS || c < 0 || c >= COLS) return;
        if (grid[r][c] == null || !grid[r][c].color.equals(target)) return;
        if (cluster.contains(new Point(r, c))) return;

        cluster.add(new Point(r, c));

        int[][] dirs;
        if (r % 2 == 0) {
            dirs = new int[][]{{-1,0},{-1,1},{0,-1},{0,1},{1,0},{1,1}};
        } else {
            dirs = new int[][]{{-1,-1},{-1,0},{0,-1},{0,1},{1,-1},{1,0}};
        }

        for (int[] d : dirs) {
            findCluster(r + d[0], c + d[1], target, cluster);
        }
    }

    private void handleFloating() {
        boolean[][] connected = new boolean[ROWS][COLS];
        for (int c = 0; c < COLS; c++) {
            if (grid[0][c] != null) markConnected(0, c, connected);
        }
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                if (grid[r][c] != null && !connected[r][c]) {
                    grid[r][c] = null;
                    score += 50;
                }
            }
        }
    }

    private void markConnected(int r, int c, boolean[][] visited) {
        if (r < 0 || r >= ROWS || c < 0 || c >= COLS || grid[r][c] == null || visited[r][c]) return;
        visited[r][c] = true;
        int[][] dirs = (r % 2 == 0) ? 
            new int[][]{{-1,0},{-1,1},{0,-1},{0,1},{1,0},{1,1}} : 
            new int[][]{{-1,-1},{-1,0},{0,-1},{0,1},{1,-1},{1,0}};
        for (int[] d : dirs) markConnected(r + d[0], c + d[1], visited);
    }

    private Point getPixel(int r, int c) {
        int x = c * DIAMETER + RADIUS + ((r % 2 == 1) ? RADIUS : 0);
        int y = (int)(r * DIAMETER * 0.866) + HEADER_H + RADIUS;
        return new Point(x, y);
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g;
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        if (currentState == GameState.TITLE) drawTitle(g2);
        else if (currentState == GameState.INSTRUCTIONS) drawInstructions(g2);
        else if (currentState == GameState.MAP) drawMap(g2);
        else if (currentState == GameState.LEVEL_CLEAR) drawClearScreen(g2);
        else drawGameplay(g2);
    }

    private void drawTitle(Graphics2D g2) {
        g2.setColor(Color.WHITE);
        g2.setFont(new Font("Arial", Font.BOLD, 40));
        g2.drawString("BALLOON SHOOTER", 100, 200);
        drawButton(g2, "START GAME", 200, 350, Color.GREEN);
        drawButton(g2, "EXIT", 200, 450, Color.RED);
    }

    // --- NEW INSTRUCTIONS SCREEN ---
    private void drawInstructions(Graphics2D g2) {
        g2.setColor(Color.WHITE);
        g2.setFont(new Font("Arial", Font.BOLD, 35));
        g2.drawString("HOW TO PLAY", 150, 100);

        g2.setFont(new Font("Arial", Font.PLAIN, 20));
        g2.drawString("• Move your mouse to aim the cannon.", 50, 180);
        g2.drawString("• Click to shoot the balloon.", 50, 220);
        g2.drawString("• Match 3 or more balloons of the same", 50, 260);
        g2.drawString("  color to make them pop!", 50, 290);
        g2.drawString("• Watch out for the sides!", 50, 330);
        g2.drawString("• Clear all balloons to complete level.", 50, 370);

        drawButton(g2, "CONTINUE", 200, 500, Color.BLUE);
    }

    private void drawMap(Graphics2D g2) {
        g2.setColor(Color.WHITE);
        g2.setFont(new Font("Arial", Font.BOLD, 30));
        g2.drawString("LEVEL SELECT", 195, 100);
        
        for (int i = 1; i <= 5; i++) {
            Color btnColor;
            if (i < highestUnlockedLevel) {
                btnColor = new Color(50, 150, 255);
            } else if (i == highestUnlockedLevel) {
                btnColor = Color.WHITE;
            } else {
                btnColor = new Color(80, 80, 80);
            }
            drawButton(g2, "Level " + i, 200, 150 + (i * 80), btnColor);
        }
    }

    private void drawClearScreen(Graphics2D g2) {
        g2.setColor(Color.WHITE);
        g2.setFont(new Font("Arial", Font.BOLD, 50));
        String text = "LEVEL CLEARED!";
        FontMetrics fm = g2.getFontMetrics();
        g2.drawString(text, (WIDTH - fm.stringWidth(text)) / 2, HEIGHT/2);
        
        g2.setFont(new Font("Arial", Font.BOLD, 20));
        g2.drawString("Click to proceed to Level " + (currentLevel + 1), 150, HEIGHT/2 + 50);
    }

    private void drawGameplay(Graphics2D g2) {
        if (!activeBall.isMoving) {
            g2.setColor(new Color(255, 255, 255, 60));
            drawLaser(g2);
        }

        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                if (grid[r][c] != null) {
                    Point p = getPixel(r, c);
                    drawBall(g2, p.x, p.y, grid[r][c].color);
                }
            }
        }

        g2.setColor(new Color(20, 20, 40));
        g2.fillRect(0, 0, WIDTH, HEADER_H);
        g2.setColor(Color.WHITE);
        g2.drawString("SCORE: " + score, 20, 35);
        g2.drawString("LEVEL: " + currentLevel, WIDTH - 120, 35);

        drawBall(g2, (int)activeBall.x, (int)activeBall.y, activeBall.color);
        
        g2.drawString("NEXT: ", WIDTH - 100, HEIGHT - 80);
        drawBall(g2, WIDTH - 40, HEIGHT - 70, nextColor);
    }

    private void drawLaser(Graphics2D g2) {
        double curX = WIDTH/2.0, curY = HEIGHT - 100.0;
        double angle = Math.atan2(mousePos.y - curY, mousePos.x - curX);
        double dx = Math.cos(angle) * 10, dy = Math.sin(angle) * 10;
        
        for (int i = 0; i < 80; i++) {
            curX += dx; curY += dy;
            if (curX <= RADIUS || curX >= WIDTH - RADIUS) dx *= -1;
            if (curY <= HEADER_H) break;
            if (i % 2 == 0) g2.fillOval((int)curX, (int)curY, 3, 3);
        }
    }

    private void drawButton(Graphics2D g2, String text, int x, int y, Color c) {
        g2.setColor(c);
        g2.fillRoundRect(x, y, 200, 50, 15, 15);
        g2.setColor(Color.BLACK);
        g2.setFont(new Font("Arial", Font.BOLD, 18));
        FontMetrics fm = g2.getFontMetrics();
        g2.drawString(text, x + (200 - fm.stringWidth(text))/2, y + 32);
    }

    private void drawBall(Graphics2D g2, int x, int y, Color c) {
        g2.setColor(c);
        g2.fillOval(x - RADIUS, y - RADIUS, DIAMETER, DIAMETER);
        g2.setColor(new Color(255,255,255,80));
        g2.fillOval(x-8, y-8, 6, 4);
    }

    @Override
    public void mousePressed(MouseEvent e) {
        int mx = e.getX(), my = e.getY();
        
        if (currentState == GameState.TITLE) {
            if (mx >= 200 && mx <= 400) {
                if (my >= 350 && my <= 400) currentState = GameState.INSTRUCTIONS;
                else if (my >= 450 && my <= 500) System.exit(0);
            }
        } 
        else if (currentState == GameState.INSTRUCTIONS) {
            if (mx >= 200 && mx <= 400 && my >= 500 && my <= 550) {
                currentState = GameState.MAP;
            }
        }
        else if (currentState == GameState.MAP) {
            if (mx >= 200 && mx <= 400) {
                for (int i = 1; i <= 5; i++) {
                    int by = 150 + (i * 80);
                    if (my >= by && my <= by + 50) {
                        if (i <= highestUnlockedLevel) {
                            initLevel(i);
                        } else {
                            JOptionPane.showMessageDialog(this, "Level is not cleared! Clear previous level first.");
                        }
                        break;
                    }
                }
            }
        }
        else if (currentState == GameState.LEVEL_CLEAR) {
            if (currentLevel < 5) {
                initLevel(currentLevel + 1);
            } else {
                currentState = GameState.TITLE;
            }
        }
        else if (currentState == GameState.GAMEPLAY && !activeBall.isMoving) {
            double angle = Math.atan2(my - (HEIGHT - 100), mx - (WIDTH / 2));
            activeBall.dx = Math.cos(angle) * 16;
            activeBall.dy = Math.sin(angle) * 16;
            activeBall.isMoving = true;
        }
    }

    @Override public void mouseMoved(MouseEvent e) { mousePos = e.getPoint(); }
    @Override public void mouseDragged(MouseEvent e) { mousePos = e.getPoint(); }
    @Override public void mouseClicked(MouseEvent e) {}
    @Override public void mouseReleased(MouseEvent e) {}
    @Override public void mouseEntered(MouseEvent e) {}
    @Override public void mouseExited(MouseEvent e) {}

    class Balloon {
        Color color;
        public Balloon(Color c) { this.color = c; }
    }

    class Projectile {
        double x, y, dx, dy;
        Color color;
        boolean isMoving = false;

        public Projectile(double x, double y, Color color) {
            this.x = x; this.y = y; this.color = color;
        }
    }
}