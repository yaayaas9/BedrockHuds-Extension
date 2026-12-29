package yousef.huds;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.geysermc.geyser.api.extension.ExtensionLogger;

/** What every player picked, and the switch for all HUDs at once. */
final class Settings {
    private static final List<String> NAMES = List.of("armor", "coordinates", "fps");

    private final Saved<CordsChoice> cords;
    private final Saved<FpsChoice> fps;
    /** Only holds players who turned it off. */
    private final Saved<String> armorOff;
    /** What each player had on before turning everything off. */
    private final Saved<List<String>> before;

    Settings(Path folder, ExtensionLogger log) {
        cords = new Saved<>(folder.resolve("bedrock-cordshud.txt"), Settings::readCords, CordsChoice::toString, log);
        fps = new Saved<>(folder.resolve("bedrock-fpshud.txt"), Settings::readFps, FpsChoice::write, log);
        armorOff = new Saved<>(folder.resolve("bedrock-armorhud-off.txt"), line -> "", line -> line, log);
        before = new Saved<>(folder.resolve("bedrock-turnall.txt"), line -> List.of(line.split(",")), were -> String.join(",", were), log);
    }

    private static CordsChoice readCords(String line) {
        String[] parts = line.split(" ");
        if (parts.length != 2 && !(parts.length == 3 && parts[2].equals("bedrock"))) {
            throw new IllegalArgumentException(line);
        }
        return CordsChoice.read(parts[0], parts[1], parts.length == 3);
    }

    private static FpsChoice readFps(String line) {
        String[] parts = line.split(" ");
        if (parts.length < 2) {
            throw new IllegalArgumentException(line);
        }
        return FpsChoice.read(parts[0], parts[1], parts.length > 2 && parts[2].equals("right"));
    }

    CordsChoice cords(UUID id) {
        return cords.get(id, CordsChoice.DEFAULT);
    }

    void cords(UUID id, CordsChoice choice) {
        cords.set(id, choice);
    }

    FpsChoice fps(UUID id) {
        return fps.get(id, FpsChoice.DEFAULT);
    }

    /** With everything unticked it would be on and still show nothing. */
    void fps(UUID id, boolean on) {
        fps.set(id, on && fps(id).nothing() ? FpsChoice.DEFAULT : fps(id).withOn(on));
    }

    void fps(UUID id, FpsChoice choice) {
        fps.set(id, choice);
    }

    boolean armor(UUID id) {
        return armorOff.get(id, null) == null;
    }

    void armor(UUID id, boolean on) {
        armorOff.set(id, on ? null : "");
    }

    boolean anyOn(UUID id) {
        return NAMES.stream().anyMatch(name -> isOn(name, id));
    }

    String allOff(UUID id) {
        List<String> were = NAMES.stream().filter(name -> isOn(name, id)).toList();
        if (were.isEmpty()) {
            return "Everything is already off. /huds all on brings it back.";
        }
        before.set(id, were);
        were.forEach(name -> turn(name, id, false));
        return "HUDs off. /huds all on brings them back.";
    }

    String allOn(UUID id) {
        List<String> were = new ArrayList<>(before.get(id, List.of()));
        were.retainAll(NAMES);
        if (were.isEmpty()) {
            were.addAll(NAMES);
        }
        were.stream().filter(name -> !isOn(name, id)).forEach(name -> turn(name, id, true));
        before.set(id, null);
        return "HUDs back on. /huds all off hides them again.";
    }

    private boolean isOn(String name, UUID id) {
        return switch (name) {
            case "armor" -> armor(id);
            case "coordinates" -> cords(id).on();
            default -> fps(id).on();
        };
    }

    private void turn(String name, UUID id, boolean on) {
        switch (name) {
            case "armor" -> armor(id, on);
            case "coordinates" -> cords(id, cords(id).withOn(on));
            default -> fps(id, on);
        }
    }
}
