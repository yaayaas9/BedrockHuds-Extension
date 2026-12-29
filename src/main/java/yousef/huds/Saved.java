package yousef.huds;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import org.geysermc.geyser.api.extension.ExtensionLogger;

/**
 * One value per player in a text file: the player's id, then the value. The files look the same as those of the Fabric
 * mods, so theirs can be copied over. Players are on different threads, so everything here can be used from any.
 */
final class Saved<T> {
    private final Path file;
    private final Function<T, String> write;
    private final ExtensionLogger log;
    private final Map<UUID, T> values = new ConcurrentHashMap<>();

    /** Reading gets the line without the id, and throws an IllegalArgumentException if it makes no sense. */
    Saved(Path file, Function<String, T> read, Function<T, String> write, ExtensionLogger log) {
        this.file = file;
        this.write = write;
        this.log = log;
        if (!Files.exists(file)) {
            return;
        }
        try {
            for (String line : Files.readAllLines(file)) {
                String[] parts = line.trim().split(" ", 2);
                try {
                    if (!line.isBlank()) {
                        values.put(UUID.fromString(parts[0]), read.apply(parts.length > 1 ? parts[1] : ""));
                    }
                } catch (IllegalArgumentException e) {
                    log.warning("Skipping a line I can't read in " + file.getFileName() + ": " + line);
                }
            }
        } catch (IOException e) {
            log.error("Could not read " + file, e);
        }
    }

    T get(UUID id, T otherwise) {
        return values.getOrDefault(id, otherwise);
    }

    /** Null forgets the player. */
    void set(UUID id, T value) {
        T old = value == null ? values.remove(id) : values.put(id, value);
        if (value == null ? old != null : !value.equals(old)) {
            save();
        }
    }

    private synchronized void save() {
        try {
            Files.createDirectories(file.getParent());
            Path temp = file.resolveSibling(file.getFileName() + ".tmp");
            Files.write(temp, values.entrySet().stream().map(e -> (e.getKey() + " " + write.apply(e.getValue())).trim()).sorted().toList());
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            log.error("Could not save " + file, e);
        }
    }
}
