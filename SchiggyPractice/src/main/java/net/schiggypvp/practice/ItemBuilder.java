package net.schiggypvp.practice;

import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.Arrays;

public final class ItemBuilder {
    private ItemBuilder() {}

    public static ItemStack of(Material m, String name, String... lore) {
        ItemStack it = new ItemStack(m);
        it.editMeta(meta -> {
            meta.displayName(Text.noItalic(name));
            if (lore.length > 0) meta.lore(Arrays.stream(lore).map(Text::noItalic).toList());
        });
        return it;
    }

    /** Item mit eingebauter Aktion (Rechtsklick fuehrt Actions.run aus). */
    public static ItemStack action(Material m, String name, String action, String... lore) {
        ItemStack it = of(m, name, lore);
        it.editMeta(meta -> meta.getPersistentDataContainer()
                .set(Keys.ITEM_ACTION, PersistentDataType.STRING, action));
        return it;
    }

    public static String actionOf(ItemStack it) {
        if (it == null || !it.hasItemMeta()) return null;
        return it.getItemMeta().getPersistentDataContainer().get(Keys.ITEM_ACTION, PersistentDataType.STRING);
    }

    public static ItemStack head(OfflinePlayer op, String name, String... lore) {
        ItemStack it = new ItemStack(Material.PLAYER_HEAD);
        it.editMeta(SkullMeta.class, meta -> {
            meta.setOwningPlayer(op);
            meta.displayName(Text.noItalic(name));
            if (lore.length > 0) meta.lore(Arrays.stream(lore).map(Text::noItalic).toList());
        });
        return it;
    }
}
