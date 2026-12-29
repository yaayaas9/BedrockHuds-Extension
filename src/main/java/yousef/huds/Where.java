package yousef.huds;

import org.cloudburstmc.math.vector.Vector3d;
import org.cloudburstmc.math.vector.Vector3f;

/**
 * The player's exact position. Geyser itself only keeps it as floats, which are off by more than the shown decimals far
 * from the middle of the world, but it tells the server the exact one.
 */
final class Where {
    private volatile Vector3d told;
    private Vector3d used;
    private Vector3f then;

    /** Any thread. */
    void told(Vector3d position) {
        told = position;
    }

    /** After a teleport or in a vehicle Geyser's own position moves on without the server being told, so that one is right then. */
    Vector3d now(Vector3f geysers) {
        Vector3d latest = told;
        if (latest != used) {
            used = latest;
            then = geysers;
        }
        return used != null && geysers.equals(then) ? used : Vector3d.from(exact(geysers.getX()), exact(geysers.getY()), exact(geysers.getZ()));
    }

    /** How Geyser turns them into Java's numbers too: 0.1 stays 0.1 instead of 0.10000000149. */
    private static double exact(float value) {
        return Double.parseDouble(Float.toString(value));
    }
}
