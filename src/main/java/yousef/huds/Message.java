package yousef.huds;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;

/**
 * The one message a Bedrock player's HUD packs read. The packs remember their newest message by copying the text on
 * screen when they notice it, and once more a moment later. If another message is there by then, they copy that one and
 * go blank. So all HUDs and Geyser's cooldown bar share one message: whichever one gets copied, everything is in it.
 *
 * <p>It is "crs:", "htb:" or "non:" and a number from 10 to 26 for the cooldown bar, then every HUD's tokens, each with
 * that HUD's own letter in front, dots up to 320 characters, and last the coordinates.
 *
 * <p>Only touched on the player's Geyser thread. Times are in milliseconds.
 */
final class Message {
    static final String KEY = "cooldown";
    /** What Geyser puts in front of the key, and what it sends for its own cooldown bar. */
    static final String PREFIX = "geyseropt:" + KEY + ":";
    private static final int TOKENS = 320;
    private static final long EVERY = 140;
    private static final long AGAIN = 2000;
    /** The message that hides the bar is repeated, because if the game missed it the bar would stay on screen. */
    private static final long[] HIDE_AGAIN = {200, 500};
    /** Just after joining, messages get lost while the screen loads. */
    private static final long EARLY = 20000;
    private static final long EARLY_AGAIN = 1000;

    private record Part(String tokens, String text) {}

    private final Consumer<String> out;
    private final Map<String, Part> parts = new TreeMap<>();
    private String cooldown = "non:10";
    private String shown = "";
    private String shownCooldown = "";
    private String built;
    private long sent = -1_000_000;
    private long ready = -1;
    private long hiddenAt;
    private int hides = HIDE_AGAIN.length;

    Message(Consumer<String> out) {
        this.out = out;
    }

    /**
     * What a HUD shows. The tokens must already have the HUD's own letter in front of each one. Text is for a HUD that
     * draws the pack's characters; only one can.
     */
    void set(String hud, String tokens, String text) {
        Part part = new Part(tokens, text);
        if (!part.equals(parts.put(hud, part))) {
            built = null;
        }
    }

    /** Geyser's own cooldown message, without the prefix: "crs:" or "htb:" and a number up to 16, or "non". */
    void cooldown(String value, long now) {
        int number = 0;
        for (int i = 4; i < value.length() && Character.isDigit(value.charAt(i)); i++) {
            number = Math.min(number * 10 + value.charAt(i) - '0', 16);
        }
        String kind = value.length() < 3 ? "non" : value.substring(0, 3);
        cooldown = kind + ":" + (10 + number);
        built = null;
        pump(now);
    }

    /** Sends the message if it is time to. Call every tick while the player's packs can read it. */
    void pump(long now) {
        if (ready < 0) {
            ready = now;
        }
        String text = text();
        boolean due = !text.equals(shown) || hides < HIDE_AGAIN.length && now - hiddenAt >= HIDE_AGAIN[hides]
            || now - sent >= (now - ready < EARLY ? EARLY_AGAIN : AGAIN);
        // Every step of the bar goes out at once. Skipping one that came a little early shows as a hitch
        boolean step = !cooldown.equals(shownCooldown);
        if (!due || !step && now - sent < EVERY) {
            return;
        }
        if (step) {
            hiddenAt = now;
            hides = cooldown.startsWith("non") ? 0 : HIDE_AGAIN.length;
        } else if (hides < HIDE_AGAIN.length && now - hiddenAt >= HIDE_AGAIN[hides]) {
            hides++;
        }
        shown = text;
        shownCooldown = cooldown;
        sent = now;
        out.accept(text);
    }

    /** This is asked for every tick, so it is only put together again after something changed. */
    private String text() {
        if (built != null) {
            return built;
        }
        StringBuilder all = new StringBuilder(TOKENS + 64).append(cooldown);
        List<String> last = new ArrayList<>(1);
        for (Part part : parts.values()) {
            all.append(part.tokens);
            if (!part.text.isEmpty()) {
                last.add(part.text);
            }
        }
        // Without coordinates the dots aren't needed, and a short message is less work for a weak device
        if (!last.isEmpty() && all.length() <= TOKENS) {
            all.repeat('.', TOKENS - all.length());
            last.forEach(all::append);
        }
        built = all.toString();
        return built;
    }
}
