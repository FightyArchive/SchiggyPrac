package net.schiggypvp.practice;

import org.bukkit.NamespacedKey;
import org.bukkit.plugin.java.JavaPlugin;

public final class Keys {
    public static NamespacedKey ITEM_ACTION;
    public static NamespacedKey NPC_ACTION;
    public static NamespacedKey NPC_NAME;

    private Keys() {}

    public static void init(JavaPlugin plugin) {
        ITEM_ACTION = new NamespacedKey(plugin, "item_action");
        NPC_ACTION = new NamespacedKey(plugin, "npc_action");
        NPC_NAME = new NamespacedKey(plugin, "npc_name");
    }
}
