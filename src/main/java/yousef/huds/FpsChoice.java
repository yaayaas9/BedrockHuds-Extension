package yousef.huds;

/** What one player wants to see. */
record FpsChoice(boolean on, boolean now, boolean average, boolean low1, boolean low01, boolean right) {
    static final FpsChoice DEFAULT = new FpsChoice(true, true, true, true, true, false);

    boolean nothing() {
        return !now && !average && !low1 && !low01;
    }

    FpsChoice withOn(boolean on) {
        return new FpsChoice(on, now, average, low1, low01, right);
    }

    String write() {
        return (on ? "on" : "off") + " " + bit(now) + bit(average) + bit(low1) + bit(low01) + (right ? " right" : " left");
    }

    static FpsChoice read(String on, String parts, boolean right) {
        if (parts.length() != 4) {
            throw new IllegalArgumentException(parts);
        }
        return new FpsChoice(on.equals("on"), parts.charAt(0) == '1', parts.charAt(1) == '1', parts.charAt(2) == '1', parts.charAt(3) == '1', right);
    }

    private static char bit(boolean value) {
        return value ? '1' : '0';
    }
}
