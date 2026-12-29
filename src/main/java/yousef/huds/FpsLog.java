package yousef.huds;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;

/**
 * The FPS reports one game has sent in the last five minutes, two a second. Only touched on the player's Geyser thread.
 *
 * <p>The pack is told which ready-made pieces to switch on, because Bedrock doesn't draw numbers sent as text here:
 * "Z0" to "Z8" are words, and each digit is a letter for its place followed by the digit, so "B1C8D0" is 180.
 */
final class FpsLog {
    static final String NOTHING = "off";
    private static final long SECOND = 1_000_000_000L;
    private static final long KEEP_NANOS = 300 * SECOND;
    /** The average follows what is happening now. The lows need all the reports they can get. */
    private static final long AVERAGE_NANOS = 30 * SECOND;
    private static final long FRESH_NANOS = 5 * SECOND;
    /** Games report twice a second. Should one ever report more often, this keeps the number readable. */
    private static final long CHANGE_NANOS = SECOND * 2 / 5;
    /** The average and the lows change more slowly. */
    private static final long OTHERS_NANOS = SECOND * 95 / 100;
    /** The game crawls while the world loads, which would be the lowest number for minutes. */
    private static final long LOADING_NANOS = 10 * SECOND;

    private record Report(long time, float fps) {}

    private final Deque<Report> reports = new ArrayDeque<>();
    private volatile int received;
    private volatile long testUntil;
    private Report newest;
    private long started;
    private String line = NOTHING;
    private FpsChoice drawn;
    private Report shown;
    private long changed;
    private String others = "";
    private long othersChanged;

    /** How many reports have come in, good or bad. */
    int received() {
        return received;
    }

    /** Shows a line for a while even without reports, to tell "no reports" and "not drawn" apart. */
    void test(long now) {
        testUntil = now + 20 * SECOND;
    }

    void add(float fps, long now) {
        received++;
        if (!Float.isFinite(fps) || fps <= 0 || fps >= 10_000) {
            return;
        }
        if (newest == null) {
            started = now;
        }
        newest = new Report(now, fps);
        if (now - started >= LOADING_NANOS) {
            reports.addLast(newest);
        }
    }

    /** What to show. The FPS follow each report, and the average and lows change about once a second. */
    String line(FpsChoice choice, long now) {
        while (!reports.isEmpty() && now - reports.peekFirst().time() > KEEP_NANOS) {
            reports.pollFirst();
        }
        if (!choice.on() || choice.nothing()) {
            return NOTHING;
        }
        if (newest == null || now - newest.time() > FRESH_NANOS) {
            // Turned off in the game's settings, or this game never reports
            drawn = null;
            return testUntil != 0 && testUntil - now > 0 ? "T1" : NOTHING;
        }
        boolean same = choice.equals(drawn);
        if (!same || now - othersChanged >= OTHERS_NANOS) {
            others = others(choice, now);
            othersChanged = now;
        } else if (newest == shown || now - changed < CHANGE_NANOS) {
            return line;
        }
        if (!same || newest != shown && now - changed >= CHANGE_NANOS) {
            shown = newest;
            changed = now;
        }
        line = build(choice);
        drawn = choice;
        return line;
    }

    private String build(FpsChoice choice) {
        StringBuilder out = new StringBuilder("Z0");
        if (choice.now()) {
            digits(out, shown.fps(), 'A');
            out.append("Z1");
        }
        return out.append(others).toString();
    }

    private String others(FpsChoice choice, long now) {
        double[] sorted = reports.isEmpty() ? new double[] {newest.fps()} : reports.stream().mapToDouble(Report::fps).sorted().toArray();
        StringBuilder out = new StringBuilder();
        boolean brackets = choice.now() && (choice.average() || choice.low1() || choice.low01());
        if (brackets) {
            out.append("Z2");
        }
        if (choice.average()) {
            out.append("Z3");
            digits(out, reports.stream().filter(r -> now - r.time() <= AVERAGE_NANOS).mapToDouble(Report::fps).average().orElse(newest.fps()), 'E');
        }
        if (choice.low1()) {
            out.append(choice.average() ? "Z4Z5" : "Z5");
            digits(out, worst(sorted, 100), 'I');
        }
        if (choice.low01()) {
            out.append(choice.average() || choice.low1() ? "Z6Z7" : "Z7");
            digits(out, worst(sorted, 1000), 'M');
        }
        if (brackets) {
            out.append("Z8");
        }
        return out.toString();
    }

    /** The average of the lowest one in so many reports, and at least one. */
    private static double worst(double[] sorted, int oneIn) {
        int count = Math.max(1, sorted.length / oneIn);
        return Arrays.stream(sorted, 0, count).average().orElseThrow();
    }

    /** A number of up to 1999, the most the pack has pieces for. Its places are named from the given letter on, thousands first. */
    private static void digits(StringBuilder out, double value, char thousands) {
        String text = Long.toString(Math.clamp(Math.round(value), 0, 1999));
        for (int i = 0; i < text.length(); i++) {
            out.append((char) (thousands + 4 - text.length() + i)).append(text.charAt(i));
        }
    }
}
