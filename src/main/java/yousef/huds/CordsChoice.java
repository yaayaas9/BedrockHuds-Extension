package yousef.huds;

/** What one player picked. Bedrock's own Position line is separate from this mod's. */
record CordsChoice(boolean on, Place place, boolean bedrocks) {
    static final CordsChoice DEFAULT = new CordsChoice(true, Place.LEFT, false);

    CordsChoice withOn(boolean on) {
        return new CordsChoice(on, place, bedrocks);
    }

    CordsChoice withBedrocks(boolean bedrocks) {
        return new CordsChoice(on, place, bedrocks);
    }

    static CordsChoice read(String on, String place, boolean bedrocks) {
        return new CordsChoice(on.equals("on"), Place.read(place), bedrocks);
    }

    /** Bedrock's own coordinates are only written down when they are on, so older files stay readable. */
    @Override
    public String toString() {
        return (on ? "on " : "off ") + place + (bedrocks ? " bedrock" : "");
    }
}
