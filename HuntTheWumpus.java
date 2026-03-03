import java.util.*;

/**
 * Classic text-based Hunt the Wumpus.
 *
 * Rules summary:
 * - 20-room cave with fixed connections.
 * - Hazards: 1 Wumpus, 2 bottomless pits, 2 super bats.
 * - You can move or shoot crooked arrows through adjacent rooms.
 * - Nearby hazards give warnings (draft/bats/smell).
 */
public class HuntTheWumpus {
    private static final int ROOM_COUNT = 20;
    private static final int STARTING_ARROWS = 5;
    private static final int PIT_COUNT = 2;
    private static final int BAT_COUNT = 2;

    // 1-based room indexing for easier UX.
    private static final int[][] TUNNELS = {
        {},
        {2, 5, 8},    // 1
        {1, 3, 10},   // 2
        {2, 4, 12},   // 3
        {3, 5, 14},   // 4
        {1, 4, 6},    // 5
        {5, 7, 15},   // 6
        {6, 8, 17},   // 7
        {1, 7, 9},    // 8
        {8, 10, 18},  // 9
        {2, 9, 11},   // 10
        {10, 12, 19}, // 11
        {3, 11, 13},  // 12
        {12, 14, 20}, // 13
        {4, 13, 15},  // 14
        {6, 14, 16},  // 15
        {15, 17, 20}, // 16
        {7, 16, 18},  // 17
        {9, 17, 19},  // 18
        {11, 18, 20}, // 19
        {13, 16, 19}  // 20
    };

    private final Scanner scanner;
    private final Random random;

    private int playerRoom;
    private int wumpusRoom;
    private int arrows;

    private final Set<Integer> pitRooms = new HashSet<>();
    private final Set<Integer> batRooms = new HashSet<>();

    public HuntTheWumpus() {
        this(new Scanner(System.in), new Random());
    }

    public HuntTheWumpus(Scanner scanner, Random random) {
        this.scanner = scanner;
        this.random = random;
    }

    public static void main(String[] args) {
        HuntTheWumpus game = new HuntTheWumpus();
        game.run();
    }

    public void run() {
        printIntro();

        boolean playAgain = true;
        while (playAgain) {
            setupNewGame();
            boolean gameOver = false;
            while (!gameOver) {
                printStatus();
                gameOver = takeTurn();
            }
            playAgain = askYesNo("Play again? (Y/N): ");
        }

        System.out.println("Thanks for playing Hunt the Wumpus.");
    }

    private void printIntro() {
        System.out.println("=== HUNT THE WUMPUS ===");
        System.out.println("You are in a cave of 20 rooms.");
        System.out.println("Each room has 3 tunnels.");
        System.out.println("Hazards: 1 Wumpus, 2 pits, 2 bat rooms.");
        System.out.println("You have 5 arrows to hunt the Wumpus.");
        System.out.println();
        System.out.println("On each turn choose:");
        System.out.println("  M - Move to an adjacent room");
        System.out.println("  S - Shoot a crooked arrow through 1 to 5 rooms");
        System.out.println();
    }

    private void setupNewGame() {
        arrows = STARTING_ARROWS;
        pitRooms.clear();
        batRooms.clear();

        List<Integer> rooms = new ArrayList<>();
        for (int i = 1; i <= ROOM_COUNT; i++) {
            rooms.add(i);
        }
        Collections.shuffle(rooms, random);

        // Assign unique rooms for all entities.
        int index = 0;
        playerRoom = rooms.get(index++);
        wumpusRoom = rooms.get(index++);
        for (int i = 0; i < PIT_COUNT; i++) {
            pitRooms.add(rooms.get(index++));
        }
        for (int i = 0; i < BAT_COUNT; i++) {
            batRooms.add(rooms.get(index++));
        }
    }

    private void printStatus() {
        System.out.println();
        System.out.println("You are in room " + playerRoom + ".");
        System.out.print("Tunnels lead to ");
        int[] exits = TUNNELS[playerRoom];
        System.out.println(exits[0] + ", " + exits[1] + ", " + exits[2] + ".");
        printWarnings();
        System.out.println("Arrows left: " + arrows);
    }

    private void printWarnings() {
        boolean smell = false;
        boolean draft = false;
        boolean bats = false;

        for (int adjacent : TUNNELS[playerRoom]) {
            if (adjacent == wumpusRoom) {
                smell = true;
            }
            if (pitRooms.contains(adjacent)) {
                draft = true;
            }
            if (batRooms.contains(adjacent)) {
                bats = true;
            }
        }

        if (smell) {
            System.out.println("You smell a Wumpus!");
        }
        if (draft) {
            System.out.println("You feel a draft.");
        }
        if (bats) {
            System.out.println("You hear bats nearby.");
        }
    }

    private boolean takeTurn() {
        while (true) {
            System.out.print("Move or Shoot? (M/S): ");
            String input = scanner.nextLine().trim().toUpperCase(Locale.ROOT);

            if (input.equals("M") || input.equals("MOVE")) {
                return doMove();
            }
            if (input.equals("S") || input.equals("SHOOT")) {
                return doShoot();
            }

            System.out.println("Please enter M or S.");
        }
    }

    private boolean doMove() {
        int target = readRoom("Where to? ");
        if (!isAdjacent(playerRoom, target)) {
            System.out.println("You can't move there; no tunnel.");
            return false;
        }

        playerRoom = target;
        return resolvePlayerRoom();
    }

    private boolean resolvePlayerRoom() {
        if (playerRoom == wumpusRoom) {
            System.out.println("You walked into the Wumpus. You are eaten!");
            return true;
        }

        if (pitRooms.contains(playerRoom)) {
            System.out.println("You fell into a bottomless pit!");
            return true;
        }

        if (batRooms.contains(playerRoom)) {
            System.out.println("Super bats whisk you away!");
            playerRoom = randomRoom();
            System.out.println("...you are dropped in room " + playerRoom + ".");
            // Landing room can contain any hazard, including bats again.
            return resolvePlayerRoom();
        }

        return false;
    }

    private boolean doShoot() {
        if (arrows <= 0) {
            System.out.println("You have no arrows left!");
            return true;
        }

        int length = readNumberInRange("How many rooms (1-5)? ", 1, 5);
        List<Integer> path = new ArrayList<>();
        for (int i = 1; i <= length; i++) {
            int room = readRoom("Room " + i + " in path: ");
            path.add(room);
        }

        int arrowRoom = playerRoom;
        for (int desired : path) {
            if (isAdjacent(arrowRoom, desired)) {
                arrowRoom = desired;
            } else {
                // If invalid, arrow picks a random adjacent room.
                int[] exits = TUNNELS[arrowRoom];
                arrowRoom = exits[random.nextInt(exits.length)];
            }

            if (arrowRoom == wumpusRoom) {
                System.out.println("Thwack! You killed the Wumpus!");
                return true;
            }

            if (arrowRoom == playerRoom) {
                System.out.println("The arrow loops back and hits you!");
                return true;
            }
        }

        arrows--;
        System.out.println("Missed.");
        if (arrows == 0) {
            System.out.println("You are out of arrows. You lose.");
            return true;
        }

        moveWumpusAfterNoise();

        if (wumpusRoom == playerRoom) {
            System.out.println("The Wumpus moved into your room and ate you!");
            return true;
        }

        return false;
    }

    private void moveWumpusAfterNoise() {
        // 75% chance the Wumpus moves, 25% chance it stays.
        int roll = random.nextInt(4);
        if (roll == 0) {
            return;
        }
        int[] exits = TUNNELS[wumpusRoom];
        wumpusRoom = exits[random.nextInt(exits.length)];
    }

    private int readRoom(String prompt) {
        return readNumberInRange(prompt, 1, ROOM_COUNT);
    }

    private int readNumberInRange(String prompt, int min, int max) {
        while (true) {
            System.out.print(prompt);
            String raw = scanner.nextLine().trim();
            try {
                int value = Integer.parseInt(raw);
                if (value >= min && value <= max) {
                    return value;
                }
            } catch (NumberFormatException ignored) {
                // Keep prompting.
            }
            System.out.println("Enter a number from " + min + " to " + max + ".");
        }
    }

    private boolean isAdjacent(int roomA, int roomB) {
        for (int neighbor : TUNNELS[roomA]) {
            if (neighbor == roomB) {
                return true;
            }
        }
        return false;
    }

    private int randomRoom() {
        return 1 + random.nextInt(ROOM_COUNT);
    }

    private boolean askYesNo(String prompt) {
        while (true) {
            System.out.print(prompt);
            String raw = scanner.nextLine().trim().toUpperCase(Locale.ROOT);
            if (raw.equals("Y") || raw.equals("YES")) {
                return true;
            }
            if (raw.equals("N") || raw.equals("NO")) {
                return false;
            }
            System.out.println("Please enter Y or N.");
        }
    }
}
