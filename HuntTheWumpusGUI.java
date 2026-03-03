import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.*;

/**
 * GUI version of Hunt the Wumpus using Java Swing.
 */
public class HuntTheWumpusGUI extends JFrame {
    private static final int ROOM_COUNT = 20;
    private static final int STARTING_ARROWS = 5;
    private static final int PIT_COUNT = 2;
    private static final int BAT_COUNT = 2;

    // 1-based indexing for room numbers.
    private static final int[][] TUNNELS = {
        {},
        {2, 5, 8},
        {1, 3, 10},
        {2, 4, 12},
        {3, 5, 14},
        {1, 4, 6},
        {5, 7, 15},
        {6, 8, 17},
        {1, 7, 9},
        {8, 10, 18},
        {2, 9, 11},
        {10, 12, 19},
        {3, 11, 13},
        {12, 14, 20},
        {4, 13, 15},
        {6, 14, 16},
        {15, 17, 20},
        {7, 16, 18},
        {9, 17, 19},
        {11, 18, 20},
        {13, 16, 19}
    };

    private final Random random = new Random();

    private int playerRoom;
    private int wumpusRoom;
    private int arrows;
    private boolean gameOver;

    private boolean shotSelectionMode;
    private int expectedShotLength;
    private int lastArrowStartRoom;

    private final Set<Integer> pitRooms = new HashSet<>();
    private final Set<Integer> batRooms = new HashSet<>();
    private final java.util.List<Integer> selectedShotPath = new ArrayList<>();
    private final java.util.List<Integer> lastArrowTrace = new ArrayList<>();

    private final JLabel roomLabel = new JLabel();
    private final JLabel exitsLabel = new JLabel();
    private final JLabel arrowsLabel = new JLabel();
    private final JLabel warningLabel = new JLabel();
    private final JLabel shootModeLabel = new JLabel();

    private final JTextArea logArea = new JTextArea(10, 44);
    private final MapPanel mapPanel = new MapPanel();

    private final JButton moveButton = new JButton("Move");
    private final JButton shootButton = new JButton("Shoot");
    private final JButton restartButton = new JButton("New Game");

    public HuntTheWumpusGUI() {
        super("Hunt the Wumpus (GUI)");
        buildUi();
        startNewGame();
    }

    private void buildUi() {
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLayout(new BorderLayout(10, 10));

        JPanel topPanel = new JPanel(new GridLayout(5, 1));
        topPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 0, 10));
        topPanel.add(roomLabel);
        topPanel.add(exitsLabel);
        topPanel.add(arrowsLabel);
        topPanel.add(warningLabel);
        topPanel.add(shootModeLabel);
        add(topPanel, BorderLayout.NORTH);

        logArea.setEditable(false);
        logArea.setLineWrap(true);
        logArea.setWrapStyleWord(true);

        JScrollPane logScroll = new JScrollPane(logArea);
        logScroll.setBorder(BorderFactory.createTitledBorder("Game Log"));

        mapPanel.setBorder(BorderFactory.createTitledBorder("Cave Map (click adjacent room to move)"));

        JSplitPane splitPane = new JSplitPane(JSplitPane.VERTICAL_SPLIT, mapPanel, logScroll);
        splitPane.setResizeWeight(0.75);
        splitPane.setContinuousLayout(true);
        add(splitPane, BorderLayout.CENTER);

        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 10));
        buttonPanel.add(moveButton);
        buttonPanel.add(shootButton);
        buttonPanel.add(restartButton);
        add(buttonPanel, BorderLayout.SOUTH);

        moveButton.addActionListener(e -> onMove());
        shootButton.addActionListener(e -> onShoot());
        restartButton.addActionListener(e -> startNewGame());

        setSize(860, 720);
        setLocationRelativeTo(null);
        setVisible(true);
    }

    private void startNewGame() {
        arrows = STARTING_ARROWS;
        gameOver = false;
        shotSelectionMode = false;
        expectedShotLength = 0;
        selectedShotPath.clear();
        lastArrowTrace.clear();
        logArea.setText("");

        pitRooms.clear();
        batRooms.clear();

        java.util.List<Integer> rooms = new ArrayList<>();
        for (int i = 1; i <= ROOM_COUNT; i++) {
            rooms.add(i);
        }
        Collections.shuffle(rooms, random);

        int index = 0;
        playerRoom = rooms.get(index++);
        wumpusRoom = rooms.get(index++);
        for (int i = 0; i < PIT_COUNT; i++) {
            pitRooms.add(rooms.get(index++));
        }
        for (int i = 0; i < BAT_COUNT; i++) {
            batRooms.add(rooms.get(index++));
        }

        log("New game started.");
        log("Tip: Click any adjacent room on the map to move quickly.");
        updateView();
    }

    private void onMove() {
        if (gameOver || shotSelectionMode) {
            return;
        }

        int[] exits = TUNNELS[playerRoom];
        Integer target = (Integer) JOptionPane.showInputDialog(
            this,
            "Choose a connected room:",
            "Move",
            JOptionPane.QUESTION_MESSAGE,
            null,
            new Integer[]{exits[0], exits[1], exits[2]},
            exits[0]
        );
        if (target == null) {
            return;
        }

        moveToRoom(target);
    }

    private void moveToRoom(int target) {
        if (!isAdjacent(playerRoom, target)) {
            log("Room " + target + " is not connected to your current room.");
            return;
        }

        playerRoom = target;
        log("You move to room " + playerRoom + ".");
        resolvePlayerRoom();
        updateView();
    }

    private void onShoot() {
        if (gameOver) {
            return;
        }
        if (shotSelectionMode) {
            cancelShotSelection("Shot selection canceled.");
            return;
        }
        if (arrows <= 0) {
            endGame("You have no arrows left. You lose.");
            return;
        }

        String lengthText = JOptionPane.showInputDialog(
            this,
            "How many rooms should the arrow travel? (1-5)",
            "Shoot",
            JOptionPane.QUESTION_MESSAGE
        );
        if (lengthText == null) {
            return;
        }

        int length;
        try {
            length = Integer.parseInt(lengthText.trim());
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "Enter a number from 1 to 5.");
            return;
        }
        if (length < 1 || length > 5) {
            JOptionPane.showMessageDialog(this, "Enter a number from 1 to 5.");
            return;
        }

        shotSelectionMode = true;
        expectedShotLength = length;
        selectedShotPath.clear();
        log("Shot mode active: click " + length + " room(s) on the map for your arrow path.");
        updateView();
    }

    private void cancelShotSelection(String reason) {
        shotSelectionMode = false;
        expectedShotLength = 0;
        selectedShotPath.clear();
        log(reason);
        updateView();
    }

    private void onMapRoomClicked(int room) {
        if (gameOver) {
            return;
        }

        if (shotSelectionMode) {
            selectedShotPath.add(room);
            log("Shot step " + selectedShotPath.size() + " selected: room " + room + ".");
            updateView();
            if (selectedShotPath.size() >= expectedShotLength) {
                executeShot(new ArrayList<>(selectedShotPath));
            }
            return;
        }

        if (isAdjacent(playerRoom, room)) {
            moveToRoom(room);
        } else if (room != playerRoom) {
            log("Room " + room + " is not adjacent. Move to one of: "
                + TUNNELS[playerRoom][0] + ", " + TUNNELS[playerRoom][1] + ", " + TUNNELS[playerRoom][2] + ".");
        }
    }

    private void executeShot(java.util.List<Integer> path) {
        shotSelectionMode = false;
        expectedShotLength = 0;
        selectedShotPath.clear();

        lastArrowStartRoom = playerRoom;
        lastArrowTrace.clear();

        int arrowRoom = playerRoom;
        for (int desired : path) {
            if (isAdjacent(arrowRoom, desired)) {
                arrowRoom = desired;
            } else {
                int[] exits = TUNNELS[arrowRoom];
                int deflected = exits[random.nextInt(exits.length)];
                log("Arrow deflects from " + desired + " to " + deflected + " (no direct tunnel).");
                arrowRoom = deflected;
            }
            lastArrowTrace.add(arrowRoom);

            if (arrowRoom == wumpusRoom) {
                log("Thwack! You killed the Wumpus.");
                endGame("You win!");
                return;
            }
            if (arrowRoom == playerRoom) {
                log("The arrow loops back and hits you.");
                endGame("You lose.");
                return;
            }
        }

        arrows--;
        log("Missed shot. Arrows left: " + arrows + ".");
        if (arrows == 0) {
            endGame("You are out of arrows. You lose.");
            return;
        }

        moveWumpusAfterNoise();
        if (wumpusRoom == playerRoom) {
            log("The Wumpus moved into your room.");
            endGame("You were eaten. You lose.");
            return;
        }

        updateView();
    }

    private void resolvePlayerRoom() {
        if (playerRoom == wumpusRoom) {
            endGame("You walked into the Wumpus. You lose.");
            return;
        }
        if (pitRooms.contains(playerRoom)) {
            endGame("You fell into a bottomless pit. You lose.");
            return;
        }
        if (batRooms.contains(playerRoom)) {
            log("Super bats whisk you away!");
            playerRoom = randomRoom();
            log("You are dropped in room " + playerRoom + ".");
            resolvePlayerRoom();
        }
    }

    private void moveWumpusAfterNoise() {
        // 75% chance to move to a random adjacent room.
        if (random.nextInt(4) != 0) {
            int[] exits = TUNNELS[wumpusRoom];
            wumpusRoom = exits[random.nextInt(exits.length)];
        }
    }

    private void endGame(String message) {
        gameOver = true;
        shotSelectionMode = false;
        selectedShotPath.clear();
        log(message);
        updateView();
        JOptionPane.showMessageDialog(this, message + "\nClick 'New Game' to play again.");
    }

    private void updateView() {
        roomLabel.setText("You are in room: " + playerRoom);
        int[] exits = TUNNELS[playerRoom];
        exitsLabel.setText("Tunnels lead to: " + exits[0] + ", " + exits[1] + ", " + exits[2]);
        arrowsLabel.setText("Arrows left: " + arrows);
        warningLabel.setText("Warnings: " + currentWarnings());

        if (gameOver) {
            shootModeLabel.setText("Status: Game over");
        } else if (shotSelectionMode) {
            shootModeLabel.setText("Shot mode: click " + expectedShotLength + " room(s). Selected "
                + selectedShotPath.size() + ".");
        } else {
            shootModeLabel.setText("Status: Click adjacent rooms on map to move, or press Shoot.");
        }

        moveButton.setEnabled(!gameOver && !shotSelectionMode);
        shootButton.setEnabled(!gameOver);
        shootButton.setText(shotSelectionMode ? "Cancel Shot" : "Shoot");

        mapPanel.repaint();
    }

    private String currentWarnings() {
        java.util.List<String> warnings = new ArrayList<>();
        for (int adjacent : TUNNELS[playerRoom]) {
            if (adjacent == wumpusRoom && !warnings.contains("You smell a Wumpus")) {
                warnings.add("You smell a Wumpus");
            }
            if (pitRooms.contains(adjacent) && !warnings.contains("You feel a draft")) {
                warnings.add("You feel a draft");
            }
            if (batRooms.contains(adjacent) && !warnings.contains("You hear bats nearby")) {
                warnings.add("You hear bats nearby");
            }
        }
        if (warnings.isEmpty()) {
            return "None";
        }
        return String.join(" | ", warnings);
    }

    private boolean isAdjacent(int a, int b) {
        for (int neighbor : TUNNELS[a]) {
            if (neighbor == b) {
                return true;
            }
        }
        return false;
    }

    private int randomRoom() {
        return 1 + random.nextInt(ROOM_COUNT);
    }

    private void log(String line) {
        logArea.append(line + "\n");
        logArea.setCaretPosition(logArea.getDocument().getLength());
    }

    private class MapPanel extends JPanel {
        private static final int NODE_RADIUS = 18;
        private final Point[] roomPositions = new Point[ROOM_COUNT + 1];

        MapPanel() {
            setPreferredSize(new Dimension(820, 470));
            buildRoomPositions();

            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    int clickedRoom = findRoomAt(e.getX(), e.getY());
                    if (clickedRoom != -1) {
                        onMapRoomClicked(clickedRoom);
                    }
                }
            });
        }

        private void buildRoomPositions() {
            int centerX = 410;
            int centerY = 220;
            int outerRadius = 190;
            int innerRadius = 115;

            for (int room = 1; room <= 10; room++) {
                double angle = Math.toRadians(-90 + (room - 1) * 36);
                int x = centerX + (int) (outerRadius * Math.cos(angle));
                int y = centerY + (int) (outerRadius * Math.sin(angle));
                roomPositions[room] = new Point(x, y);
            }

            for (int room = 11; room <= 20; room++) {
                double angle = Math.toRadians(-72 + (room - 11) * 36);
                int x = centerX + (int) (innerRadius * Math.cos(angle));
                int y = centerY + (int) (innerRadius * Math.sin(angle));
                roomPositions[room] = new Point(x, y);
            }
        }

        private int findRoomAt(int x, int y) {
            for (int room = 1; room <= ROOM_COUNT; room++) {
                Point p = roomPositions[room];
                int dx = x - p.x;
                int dy = y - p.y;
                if (dx * dx + dy * dy <= NODE_RADIUS * NODE_RADIUS) {
                    return room;
                }
            }
            return -1;
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            drawTunnels(g2);
            drawArrowTrace(g2);
            drawSelectedShotPath(g2);
            drawRooms(g2);

            g2.dispose();
        }

        private void drawTunnels(Graphics2D g2) {
            for (int room = 1; room <= ROOM_COUNT; room++) {
                Point from = roomPositions[room];
                for (int neighbor : TUNNELS[room]) {
                    if (room < neighbor) {
                        Point to = roomPositions[neighbor];
                        if (room == playerRoom || neighbor == playerRoom) {
                            g2.setColor(new Color(80, 80, 80));
                            g2.setStroke(new BasicStroke(3f));
                        } else {
                            g2.setColor(new Color(190, 190, 190));
                            g2.setStroke(new BasicStroke(1.5f));
                        }
                        g2.drawLine(from.x, from.y, to.x, to.y);
                    }
                }
            }
        }

        private void drawArrowTrace(Graphics2D g2) {
            if (lastArrowTrace.isEmpty()) {
                return;
            }

            g2.setColor(new Color(200, 60, 50));
            g2.setStroke(new BasicStroke(3f));

            Point previous = roomPositions[lastArrowStartRoom];
            for (int room : lastArrowTrace) {
                Point next = roomPositions[room];
                g2.drawLine(previous.x, previous.y, next.x, next.y);
                previous = next;
            }
        }

        private void drawSelectedShotPath(Graphics2D g2) {
            if (selectedShotPath.isEmpty()) {
                return;
            }

            g2.setColor(new Color(230, 150, 40));
            g2.setStroke(new BasicStroke(2.5f));

            Point previous = roomPositions[playerRoom];
            for (int room : selectedShotPath) {
                Point next = roomPositions[room];
                g2.drawLine(previous.x, previous.y, next.x, next.y);
                previous = next;
            }
        }

        private void drawRooms(Graphics2D g2) {
            for (int room = 1; room <= ROOM_COUNT; room++) {
                Point p = roomPositions[room];

                Color fill;
                if (room == playerRoom) {
                    fill = new Color(110, 200, 120);
                } else if (shotSelectionMode && selectedShotPath.contains(room)) {
                    fill = new Color(245, 190, 90);
                } else if (isAdjacent(playerRoom, room)) {
                    fill = new Color(170, 210, 245);
                } else {
                    fill = new Color(235, 235, 235);
                }

                g2.setColor(fill);
                g2.fillOval(p.x - NODE_RADIUS, p.y - NODE_RADIUS, NODE_RADIUS * 2, NODE_RADIUS * 2);
                g2.setColor(Color.DARK_GRAY);
                g2.setStroke(new BasicStroke(1.5f));
                g2.drawOval(p.x - NODE_RADIUS, p.y - NODE_RADIUS, NODE_RADIUS * 2, NODE_RADIUS * 2);

                String label = Integer.toString(room);
                FontMetrics fm = g2.getFontMetrics();
                int tx = p.x - fm.stringWidth(label) / 2;
                int ty = p.y + fm.getAscent() / 2 - 2;
                g2.drawString(label, tx, ty);
            }
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(HuntTheWumpusGUI::new);
    }
}
