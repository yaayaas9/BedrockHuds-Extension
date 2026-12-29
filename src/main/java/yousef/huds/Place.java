package yousef.huds;

enum Place {
    LEFT("Left"), RIGHT("Right"), BESIDE_FPS("Next to the FPS");

    final String words;

    Place(String words) {
        this.words = words;
    }

    /** Also understands what version 1.0 saved. */
    static Place read(String name) {
        return switch (name) {
            case "BELOW_FPS" -> LEFT;
            case "BELOW_MINIMAP" -> RIGHT;
            default -> valueOf(name);
        };
    }
}
