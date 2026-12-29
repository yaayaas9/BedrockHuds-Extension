package yousef.huds;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.OptionalInt;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;
import org.geysermc.mcprotocollib.protocol.data.game.command.CommandNode;
import org.geysermc.mcprotocollib.protocol.data.game.command.CommandType;

/**
 * The commands of the Fabric mods. An extension can only have one main command, so these are added to the server's own
 * list on its way to the player, and caught before the server would get them.
 */
enum OldCommands {
    CORDSHUD(true, Player::cords),
    FPSHUD(true, Player::fps),
    ARMORHUD(false, Player::armor),
    TURNALL(false, Player::all);

    final String word = name().toLowerCase(Locale.ROOT);
    private final List<String> choices;
    private final BiConsumer<Player, String> run;

    OldCommands(boolean menu, BiConsumer<Player, String> run) {
        this.choices = menu ? List.of("custom", "cus", "on", "off") : List.of("on", "off");
        this.run = run;
    }

    /** The names the server already uses for something of its own. Those stay the server's. */
    static Set<String> taken(CommandNode[] nodes, int root) {
        return Arrays.stream(nodes[root].getChildIndices()).mapToObj(i -> nodes[i].getName()).collect(Collectors.toSet());
    }

    /** A new list, because on some platforms the server hands every player the same one. */
    static CommandNode[] add(CommandNode[] nodes, int root) {
        Set<String> taken = taken(nodes, root);
        List<CommandNode> all = new ArrayList<>(Arrays.asList(nodes));
        List<Integer> top = new ArrayList<>();
        Arrays.stream(nodes[root].getChildIndices()).forEach(top::add);
        for (OldCommands command : values()) {
            if (taken.contains(command.word)) {
                continue;
            }
            int[] children = new int[command.choices.size()];
            for (int i = 0; i < children.length; i++) {
                children[i] = all.size();
                all.add(literal(command.choices.get(i), new int[0]));
            }
            top.add(all.size());
            all.add(literal(command.word, children));
        }
        CommandNode old = nodes[root];
        all.set(root, new CommandNode(old.getType(), old.isExecutable(), old.isAllowsRestricted(), top.stream().mapToInt(i -> i).toArray(),
            old.getRedirectIndex(), old.getName(), old.getParser(), old.getProperties(), old.getSuggestionType(), old.getLiteralSuggestions()));
        return all.toArray(new CommandNode[0]);
    }

    private static CommandNode literal(String name, int[] children) {
        return new CommandNode(CommandType.LITERAL, true, false, children, OptionalInt.empty(), name, null, null, null, null);
    }

    /** True if it was one of these, so the server doesn't need to see it. */
    static boolean run(Player player, String line) {
        String[] words = line.trim().split(" +");
        for (OldCommands command : values()) {
            if (!command.word.equals(words[0]) || player.taken.contains(command.word)) {
                continue;
            }
            String choice = words.length == 1 ? "" : words[1];
            if (words.length > 2 || !choice.isEmpty() && !command.choices.contains(choice)) {
                player.session.sendMessage("Use /" + command.word + (command.choices.contains("cus") ? " with on, off or cus." : " with on or off."));
            } else {
                player.session.ensureInEventLoop(() -> command.run.accept(player, choice.equals("custom") ? "cus" : choice));
            }
            return true;
        }
        return false;
    }
}
