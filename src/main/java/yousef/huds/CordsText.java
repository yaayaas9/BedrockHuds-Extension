package yousef.huds;

import java.util.Locale;

/**
 * What the pack is told: which of its spaces to open, padded to 25 characters, then the coordinates in the pack's own
 * characters. Bedrock doesn't draw ordinary numbers sent this way, but it does draw a pack's characters.
 *
 * <p>"V" shows the line, "T" pushes it to the right side, "N" leaves room above for the FPS line,
 * and "S" moves the game's own Position line down. "A" to "I" are spaces of 1, 2, 4 up to 256 before the text, "0" to
 * "8" the same after it.
 */
final class CordsText {
    static final String NOTHING = "off";
    static final int HEADER = 25;
    private static final int BETWEEN = 8;
    private static final String CHARACTERS = "0123456789XYZ:,.-";
    private static final char FIRST = 0xF400;
    /** How wide the FPS line's "Z0" to "Z8" are, with the spaces around them. */
    private static final int[] FPS_WORDS = {0, 22, 8, 24, 14, 35, 14, 43, 4};
    private static final int FPS_WAITING = 163;
    private static final int DIGIT = 6;

    private CordsText() {}

    static String build(CordsChoice choice, String fpsLine, double x, double y, double z) {
        if (!choice.on()) {
            return NOTHING;
        }
        boolean fpsShown = !fpsLine.equals("off");
        boolean fpsRight = fpsLine.indexOf('S') >= 0;
        boolean beside = choice.place() == Place.BESIDE_FPS && fpsShown;
        boolean right = beside ? fpsRight : choice.place() == Place.RIGHT;
        StringBuilder out = new StringBuilder(80).append('V');
        if (right) {
            out.append('T');
        }
        if (beside) {
            if (right) {
                out.append('S'); // both lines in one row reach almost across the screen
            }
            int space = fpsWidth(fpsLine) + BETWEEN;
            for (int bit = 0; bit < 9; bit++) {
                if ((space >> bit & 1) != 0) {
                    out.append((char) ((right ? '0' : 'A') + bit));
                }
            }
        } else {
            if (fpsShown && fpsRight == right) {
                out.append('N');
            }
            if (!right) {
                out.append('S');
            }
        }
        out.repeat('.', HEADER - out.length());
        String text = String.format(Locale.ROOT, "X: %.2f, Y: %.2f, Z: %.2f", x, y, z).replaceAll("-(0\\.00)", "$1");
        for (int i = 0; i < text.length(); i++) {
            int at = CHARACTERS.indexOf(text.charAt(i));
            out.append(at < 0 ? text.charAt(i) : (char) (FIRST + at));
        }
        return out.toString();
    }

    /** Adds up the pieces the FPS pack was told to show: a letter from A to P and a digit is one digit on screen. */
    static int fpsWidth(String line) {
        int width = 0;
        for (int i = 0; i + 1 < line.length(); i++) {
            char piece = line.charAt(i);
            int number = line.charAt(i + 1) - '0';
            if (number < 0 || number > 9) {
                continue;
            }
            if (piece == 'Z' && number < FPS_WORDS.length) {
                width += FPS_WORDS[number];
            } else if (piece == 'T') {
                width += FPS_WAITING;
            } else if (piece >= 'A' && piece <= 'P') {
                width += DIGIT;
            }
        }
        return width;
    }
}
