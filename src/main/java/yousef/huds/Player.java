package yousef.huds;

import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import org.cloudburstmc.math.vector.Vector3d;
import org.geysermc.cumulus.form.CustomForm;
import org.geysermc.geyser.session.GeyserSession;
import org.geysermc.geyser.session.cache.PreferencesCache;
import org.geysermc.mcprotocollib.protocol.data.game.entity.player.GameMode;

/** One Bedrock player's HUDs. Only touched on that player's Geyser thread, unless it says otherwise. */
final class Player {
    private static final Pattern CORDS_TOKEN = Pattern.compile("[A-Z0-9]");
    private static final Pattern FPS_TOKEN = Pattern.compile("[A-Z][0-9]?");
    private static final Pattern ARMOR_TOKEN = Pattern.compile("[A-Zs](?:[a-z]|[0-9]+)");
    /** The chat screen has to close before a menu can open. */
    private static final int CHAT_CLOSES = 5;

    final GeyserSession session;
    private final UUID id;
    private final Settings settings;
    private final FpsLog log = new FpsLog();
    private final Message message;
    /** Commands the server has itself, which are left to it. */
    volatile Set<String> taken = Set.of();
    private volatile boolean sending;
    private final Where where = new Where();
    private Runnable menu;
    private int menuIn;
    private String armor = "";
    private String armorTokens = "";
    private String fps = "";
    private String fpsTokens = "";
    private String cords = "";
    private String cordsTokens = "";

    Player(GeyserSession session, Settings settings) {
        this.session = session;
        this.id = session.javaUuid();
        this.settings = settings;
        this.message = new Message(this::send);
        // Before the world loads, so Bedrock's own coordinates don't blink on while joining. Geyser starts everyone with them on
        session.getPreferencesCache().setPrefersShowCoordinates(settings.cords(id).bedrocks());
    }

    private void send(String text) {
        sending = true;
        try {
            session.sendJsonUIData(Message.KEY, text);
        } finally {
            sending = false;
        }
    }

    /** Any thread. A text packet is on its way to the player. True if it was Geyser's cooldown bar, which goes in our message instead. */
    boolean take(String text) {
        if (sending || !text.startsWith(Message.PREFIX)) {
            return false;
        }
        session.ensureInEventLoop(() -> {
            if (ready()) {
                message.cooldown(text.substring(Message.PREFIX.length()), now());
            }
        });
        return true;
    }

    /** Any thread. */
    void report(float value) {
        long time = System.nanoTime();
        session.ensureInEventLoop(() -> log.add(value, time));
    }

    /** Any thread. Where the server is told the player is. */
    void moved(double x, double y, double z) {
        where.told(Vector3d.from(x, y, z));
    }

    void tick() {
        if (!ready()) {
            return;
        }
        String line = place(log.line(settings.fps(id), System.nanoTime()), settings.fps(id).right());
        if (!line.equals(fps)) {
            fps = line;
            fpsTokens = line.equals(FpsLog.NOTHING) ? "" : FPS_TOKEN.matcher(line).replaceAll("w$0");
        }
        message.set("fpshud", fpsTokens, "");
        tickCords();
        String worn = !settings.armor(id) || session.getGameMode() == GameMode.SPECTATOR ? ArmorText.NOTHING : ArmorText.build(session.getPlayerInventory());
        if (!worn.equals(armor)) {
            armor = worn;
            armorTokens = ARMOR_TOKEN.matcher(worn).replaceAll("v$0");
        }
        message.set("armorhud", armorTokens, "");
        message.pump(now());
        if (menu != null && --menuIn <= 0) {
            Runnable open = menu;
            menu = null;
            open.run();
        }
    }

    private void tickCords() {
        // Geyser's own settings menu can change this too
        boolean bedrocks = session.getPreferencesCache().isPrefersShowCoordinates();
        CordsChoice choice = settings.cords(id);
        if (bedrocks != choice.bedrocks()) {
            choice = choice.withBedrocks(bedrocks);
            settings.cords(id, choice);
        }
        Vector3d at = where.now(session.playerEntity().position());
        String text = CordsText.build(choice, fps, at.getX(), at.getY(), at.getZ());
        if (text.equals(CordsText.NOTHING)) {
            message.set("cordshud", "", "");
            return;
        }
        String places = text.substring(0, CordsText.HEADER);
        if (!places.equals(cords)) {
            cords = places;
            cordsTokens = CORDS_TOKEN.matcher(places.replace(".", "")).replaceAll("y$0");
        }
        message.set("cordshud", cordsTokens, text.substring(CordsText.HEADER));
    }

    /** Adds "S" for the right side or "Q" for the left. */
    private static String place(String line, boolean right) {
        return line.equals(FpsLog.NOTHING) ? line : line + (right ? "S" : "Q");
    }

    /** Without Geyser's integrated pack the cooldown bar is an ordinary title, and nothing reads our message. */
    private boolean ready() {
        return !session.isClosed() && session.getUpstream().isInitialized() && session.isSpawned() && session.integratedPackActive();
    }

    private static long now() {
        return System.nanoTime() / 1_000_000;
    }

    void cords(String word) {
        if (word.equals("cus")) {
            open(this::cordsMenu);
            return;
        }
        boolean on = word.isEmpty() ? !settings.cords(id).on() : word.equals("on");
        settings.cords(id, settings.cords(id).withOn(on));
        say(on ? "Coordinates on. /huds cords cus changes where they are." : "Coordinates off.");
    }

    void fps(String word) {
        if (word.equals("cus")) {
            open(this::fpsMenu);
            return;
        }
        boolean on = word.isEmpty() ? !settings.fps(id).on() : word.equals("on");
        settings.fps(id, on);
        if (on) {
            log.test(System.nanoTime());
        }
        int reports = log.received();
        say(!on ? "FPS off." : reports > 0
            ? "FPS on. Your game has sent " + reports + " FPS reports. /huds fps cus changes what it shows."
            : "FPS on, but your game hasn't sent any FPS reports. Turn on Enable Client Diagnostics in Settings > Creator, then close the game completely and open it again.");
    }

    void armor(String word) {
        boolean on = word.isEmpty() ? !settings.armor(id) : word.equals("on");
        settings.armor(id, on);
        say(on ? "Armor HUD on." : "Armor HUD off.");
    }

    void all(String word) {
        boolean on = word.isEmpty() ? !settings.anyOn(id) : word.equals("on");
        say(on ? settings.allOn(id) : settings.allOff(id));
    }

    private void say(String words) {
        session.sendMessage(session.integratedPackActive() ? words
            : words + " The HUDs can't be shown, because Geyser's integrated pack is off or you didn't accept the server's packs.");
    }

    private void open(Runnable which) {
        menu = which;
        menuIn = CHAT_CLOSES;
    }

    private void cordsMenu() {
        CordsChoice old = settings.cords(id);
        session.sendForm(CustomForm.builder().title("Coordinates")
            .dropdown("Where to show them", old.place().ordinal(), Place.LEFT.words, Place.RIGHT.words, Place.BESIDE_FPS.words)
            .toggle("Also show Bedrock's own coordinates", old.bedrocks())
            .validResultHandler(response -> {
                CordsChoice picked = new CordsChoice(true, Place.values()[response.asDropdown(0)], response.asToggle(1));
                session.ensureInEventLoop(() -> {
                    PreferencesCache preferences = session.getPreferencesCache();
                    if (preferences.isPrefersShowCoordinates() != picked.bedrocks()) {
                        preferences.setPrefersShowCoordinates(picked.bedrocks());
                        preferences.updateShowCoordinates();
                    }
                    settings.cords(id, picked);
                });
            }).build());
    }

    private void fpsMenu() {
        FpsChoice old = settings.fps(id);
        session.sendForm(CustomForm.builder().title("FPS line")
            .dropdown("Where to show it", old.right() ? 1 : 0, "Left", "Right")
            .toggle("FPS now", old.now())
            .toggle("Average", old.average())
            .toggle("1% low", old.low1())
            .toggle("0.1% low", old.low01())
            .validResultHandler(response -> {
                FpsChoice picked = new FpsChoice(true, response.asToggle(1), response.asToggle(2), response.asToggle(3), response.asToggle(4),
                    response.asDropdown(0) == 1);
                settings.fps(id, picked.nothing() ? picked.withOn(false) : picked);
            }).build());
    }
}
