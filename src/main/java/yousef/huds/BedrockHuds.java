package yousef.huds;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;
import org.geysermc.event.subscribe.Subscribe;
import org.geysermc.geyser.api.command.Command;
import org.geysermc.geyser.api.connection.GeyserConnection;
import org.geysermc.geyser.api.event.bedrock.SessionDefineNetworkChannelsEvent;
import org.geysermc.geyser.api.event.bedrock.SessionDisconnectEvent;
import org.geysermc.geyser.api.event.lifecycle.GeyserDefineCommandsEvent;
import org.geysermc.geyser.api.event.lifecycle.GeyserDefineResourcePacksEvent;
import org.geysermc.geyser.api.event.lifecycle.GeyserPreInitializeEvent;
import org.geysermc.geyser.api.event.lifecycle.GeyserShutdownEvent;
import org.geysermc.geyser.api.extension.Extension;
import org.geysermc.geyser.api.network.PacketChannel;
import org.geysermc.geyser.api.network.message.MessageHandler;
import org.geysermc.geyser.api.pack.PackCodec;
import org.geysermc.geyser.api.pack.ResourcePack;
import org.geysermc.geyser.api.pack.exception.ResourcePackException;
import org.geysermc.geyser.session.GeyserSession;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.ClientboundCommandsPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.serverbound.ServerboundChatCommandSignedPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.serverbound.player.ServerboundMovePlayerPosPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.serverbound.player.ServerboundMovePlayerPosRotPacket;

/** Coordinates, FPS and worn armour for Bedrock players. /huds has the switches and settings. */
public final class BedrockHuds implements Extension {
    private static final long TICK = 50;
    private static final List<String> PACKS = List.of("cords", "fps", "armor");

    private final Map<GeyserConnection, Player> players = new ConcurrentHashMap<>();
    private ScheduledExecutorService timer;
    private Settings settings;
    private Packets packets;
    private volatile boolean off = true;

    @Override
    public String rootCommand() {
        return "huds";
    }

    @Subscribe
    public void onStart(GeyserPreInitializeEvent event) {
        if (fabricMods()) {
            logger().error("One of the Fabric HUD mods (Minimap, AppleSkin, Cords, FPS or Armor) is installed. They and this extension "
                + "would overwrite each other's messages, so this extension stays off.");
            return;
        }
        try {
            packets = new Packets();
            settings = new Settings(dataFolder(), logger());
            off = false;
        } catch (ReflectiveOperationException | LinkageError e) {
            logger().error("This Geyser version changed something the HUDs need, so they are off", e);
        }
    }

    /** All of those mods carry the same library, which reads every message of this kind as Geyser's cooldown bar. */
    private static boolean fabricMods() {
        try {
            Class.forName("yousef.hudshare.HudShare", false, GeyserSession.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException | LinkageError e) {
            return false;
        }
    }

    @Subscribe
    public void onPacks(GeyserDefineResourcePacksEvent event) {
        if (off) {
            return;
        }
        for (String name : PACKS) {
            try {
                event.register(ResourcePack.create(PackCodec.path(unpack(name + ".mcpack"))));
            } catch (ResourcePackException e) {
                if (e.cause() == ResourcePackException.Cause.DUPLICATE) {
                    logger().warning("The " + name + " pack is also in Geyser's packs folder. It can be removed there, this extension brings its own.");
                } else {
                    logger().error("Could not add the " + name + " pack", e);
                }
            } catch (IOException e) {
                logger().error("Could not unpack the " + name + " pack", e);
            }
        }
    }

    private Path unpack(String name) throws IOException {
        Path file = dataFolder().resolve("packs").resolve(name);
        try (InputStream in = BedrockHuds.class.getResourceAsStream("/packs/" + name)) {
            if (in == null) {
                throw new IOException(name + " is missing from the extension");
            }
            byte[] pack = in.readAllBytes();
            if (!Files.exists(file) || !Arrays.equals(pack, Files.readAllBytes(file))) {
                Files.createDirectories(file.getParent());
                Files.write(file, pack);
            }
        }
        return file;
    }

    @Subscribe
    public void onCommands(GeyserDefineCommandsEvent event) {
        command(event, "cords", "Coordinates: on, off or cus for the settings", true, Player::cords);
        command(event, "fps", "FPS line: on, off or cus for the settings", true, Player::fps);
        command(event, "armor", "Worn armor: on or off", false, Player::armor);
        command(event, "all", "Every HUD: on or off", false, Player::all);
    }

    private void command(GeyserDefineCommandsEvent event, String name, String description, boolean menu, BiConsumer<Player, String> run) {
        event.register(Command.<GeyserConnection>builder(this).source(GeyserConnection.class).name(name).description(description)
            .playerOnly(true).bedrockOnly(true)
            .executor((source, command, args) -> {
                Player player = players.get(source);
                if (off || player == null) {
                    source.sendMessage("The HUDs are off on this server. The server's log says why.");
                    return;
                }
                String word = args.length == 0 ? "" : args[0].equals("custom") ? "cus" : args[0];
                if (word.isEmpty() || word.equals("on") || word.equals("off") || menu && word.equals("cus")) {
                    player.session.ensureInEventLoop(() -> run.accept(player, word));
                } else {
                    source.sendMessage("Use /huds " + name + (menu ? " with on, off or cus." : " with on or off."));
                }
            }).build());
    }

    @Subscribe
    public void onJoin(SessionDefineNetworkChannelsEvent event) {
        if (off || event.state() != SessionDefineNetworkChannelsEvent.State.LOGGED_IN || !(event.connection() instanceof GeyserSession session)) {
            return;
        }
        Player player;
        try {
            player = new Player(session, settings);
        } catch (LinkageError e) {
            broken(e);
            return;
        }
        event.define(PacketChannel.bedrock(this, packets.text))
            .clientbound(message -> player.take(packets.message(message.packet())) ? MessageHandler.State.HANDLED : MessageHandler.State.UNHANDLED)
            .register();
        event.define(PacketChannel.bedrock(this, packets.diagnostics))
            .serverbound(message -> {
                player.report(packets.fps(message.packet()));
                return MessageHandler.State.UNHANDLED;
            })
            .register();
        event.define(PacketChannel.java(this, ClientboundCommandsPacket.class))
            .clientbound(message -> {
                ClientboundCommandsPacket packet = message.packet();
                player.taken = OldCommands.taken(packet.getNodes(), packet.getRootIndex());
                return message.replace(packet.withNodes(OldCommands.add(packet.getNodes(), packet.getRootIndex())));
            })
            .register();
        event.define(PacketChannel.java(this, ServerboundChatCommandSignedPacket.class))
            .serverbound(message -> !off && OldCommands.run(player, message.packet().getCommand())
                ? MessageHandler.State.HANDLED : MessageHandler.State.UNHANDLED)
            .register();
        event.define(PacketChannel.java(this, ServerboundMovePlayerPosPacket.class))
            .serverbound(message -> {
                ServerboundMovePlayerPosPacket packet = message.packet();
                player.moved(packet.getX(), packet.getY(), packet.getZ());
                return MessageHandler.State.UNHANDLED;
            })
            .register();
        event.define(PacketChannel.java(this, ServerboundMovePlayerPosRotPacket.class))
            .serverbound(message -> {
                ServerboundMovePlayerPosRotPacket packet = message.packet();
                player.moved(packet.getX(), packet.getY(), packet.getZ());
                return MessageHandler.State.UNHANDLED;
            })
            .register();
        players.put(session, player);
        startTimer();
    }

    private synchronized void startTimer() {
        if (timer == null) {
            timer = Executors.newSingleThreadScheduledExecutor(Thread.ofPlatform().name("Bedrock HUDs").daemon().factory());
            timer.scheduleAtFixedRate(this::tick, TICK, TICK, TimeUnit.MILLISECONDS);
        }
    }

    private void tick() {
        for (Player player : players.values()) {
            if (player.session.isClosed()) {
                players.remove(player.session);
                continue;
            }
            try {
                player.session.ensureInEventLoop(() -> {
                    try {
                        if (!off) {
                            player.tick();
                        }
                    } catch (LinkageError e) {
                        broken(e);
                    }
                });
            } catch (RuntimeException e) {
                logger().debug("Skipped a HUD tick: " + e); // the player's thread is shutting down
            }
        }
    }

    private synchronized void broken(LinkageError e) {
        if (!off) {
            off = true;
            players.clear();
            logger().error("This Geyser version changed something the HUDs need, so they are off", e);
        }
    }

    @Subscribe
    public void onLeave(SessionDisconnectEvent event) {
        players.remove(event.connection());
    }

    /** Not when Geyser only reloads: that disconnects everyone, and the timer goes on for the next player. */
    @Subscribe
    public synchronized void onStop(GeyserShutdownEvent event) {
        players.clear();
        if (timer != null) {
            timer.shutdownNow();
            timer = null;
        }
    }
}
