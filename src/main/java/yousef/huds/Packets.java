package yousef.huds;

import java.lang.reflect.Method;
import org.geysermc.geyser.session.UpstreamSession;

/**
 * The two Bedrock packets this needs. Their classes are called something else in Geyser-Fabric than in the other
 * versions of Geyser, so they are looked up next to a class that Geyser itself uses.
 */
final class Packets {
    final Class<Object> text;
    final Class<Object> diagnostics;
    private final Method message;
    private final Method fps;

    Packets() throws ReflectiveOperationException {
        String home = UpstreamSession.class.getMethod("getSession").getReturnType().getPackageName() + ".packet.";
        text = find(home + "TextPacket");
        diagnostics = find(home + "ServerboundDiagnosticsPacket");
        message = text.getMethod("getMessage");
        fps = diagnostics.getMethod("getAvgFps");
    }

    @SuppressWarnings("unchecked")
    private static Class<Object> find(String name) throws ClassNotFoundException {
        return (Class<Object>) Class.forName(name, true, UpstreamSession.class.getClassLoader());
    }

    String message(Object packet) {
        return String.valueOf(get(message, packet));
    }

    float fps(Object packet) {
        return (float) get(fps, packet);
    }

    private static Object get(Method method, Object packet) {
        try {
            return method.invoke(packet);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
