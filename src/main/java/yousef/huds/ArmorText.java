package yousef.huds;

import java.util.Map;
import org.geysermc.geyser.inventory.GeyserItemStack;
import org.geysermc.geyser.inventory.PlayerInventory;
import org.geysermc.mcprotocollib.protocol.data.game.item.component.DataComponentTypes;
import org.geysermc.mcprotocollib.protocol.data.game.item.component.ItemEnchantments;

/**
 * The text the resource pack turns into armour boxes. "s1" shows them, and "s2" moves them over to the hotbar
 * while there is no offhand box. Each worn piece adds its place and picture ("Ha" is a leather helmet), if damaged its
 * place and the length of its durability bar ("H07"), and if enchanted its place and the number of its shining picture ("H20" for
 * leather, "H24" for diamond).
 */
final class ArmorText {
    static final String NOTHING = "s0";
    private static final Map<String, Character> PICTURES = Map.of("leather", 'a', "chainmail", 'b', "iron", 'c', "golden", 'd',
        "diamond", 'e', "netherite", 'f', "copper", 'g', "turtle", 'h', "elytra", 'i', "carved", 'j');
    private static final char OTHER = 'k';
    /** Everything up to the elytra has a glint picture. */
    private static final char LAST_GLINT = 'i';
    private static final char EMPTY = 'z';
    /** Helmet, chestplate, leggings, boots, which are slots 5 to 8 of the inventory. */
    private static final String PLACES = "HCLB";
    private static final int FIRST_SLOT = 5;

    /** One worn piece. The name is without "minecraft:". */
    record Piece(String name, int damage, int maxDamage, boolean glint) {}

    private ArmorText() {}

    static String build(PlayerInventory inventory) {
        Piece[] pieces = new Piece[PLACES.length()];
        for (int i = 0; i < pieces.length; i++) {
            GeyserItemStack stack = inventory.getItem(FIRST_SLOT + i);
            pieces[i] = stack.isEmpty() ? null : new Piece(name(stack), stack.isDamageable() ? stack.getDamage() : 0, stack.getMaxDamage(), glint(stack));
        }
        return build(pieces, !inventory.getOffhand().isEmpty());
    }

    static String build(Piece[] pieces, boolean offhand) {
        StringBuilder out = new StringBuilder();
        boolean any = false;
        for (int i = 0; i < pieces.length; i++) {
            Piece piece = pieces[i];
            char place = PLACES.charAt(i);
            out.append(place);
            if (piece == null) {
                out.append(EMPTY);
                continue;
            }
            any = true;
            int end = piece.name.indexOf('_');
            char picture = PICTURES.getOrDefault(end < 0 ? piece.name : piece.name.substring(0, end), OTHER);
            out.append(picture);
            if (piece.damage > 0 && piece.maxDamage > 0) {
                // Same rounding as the bar in Java's inventory
                int length = Math.clamp(Math.round(13f - piece.damage * 13f / piece.maxDamage), 0, 13);
                out.append(place).append((char) ('0' + length / 10)).append((char) ('0' + length % 10));
            }
            if (picture <= LAST_GLINT && piece.glint) {
                out.append(place).append('2').append((char) ('0' + picture - 'a'));
            }
        }
        return any ? (offhand ? "s1" : "s1s2") + out : NOTHING;
    }

    /** From "item.minecraft.iron_helmet". The item's key itself is of a class that has another name on some platforms. */
    private static String name(GeyserItemStack stack) {
        String key = stack.asItem().translationKey();
        return key.substring(key.lastIndexOf('.') + 1);
    }

    private static boolean glint(GeyserItemStack stack) {
        Boolean override = stack.getComponent(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE);
        if (override != null) {
            return override;
        }
        ItemEnchantments enchantments = stack.getComponent(DataComponentTypes.ENCHANTMENTS);
        return enchantments != null && !enchantments.getEnchantments().isEmpty();
    }
}
