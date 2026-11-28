package net.schiggypvp.practice;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

/** Hotbar-Items fuer Lobby und Practice. Jedes Item hat eine Aktion (siehe Actions). */
public final class LobbyItems {
    private LobbyItems() {}

    public static void lobby(Player p) {
        PlayerInventory inv = p.getInventory();
        inv.clear();
        inv.setItem(0, ItemBuilder.action(Material.IRON_SWORD, "<green><bold>Unranked Queue", "queue:unranked",
                "<gray>Rechtsklick zum Oeffnen"));
        inv.setItem(1, ItemBuilder.action(Material.DIAMOND_SWORD, "<gold><bold>Ranked Queue", "queue:ranked",
                "<gray>Rechtsklick zum Oeffnen"));
        inv.setItem(2, ItemBuilder.action(Material.NAME_TAG, "<light_purple><bold>Party", "party",
                "<gray>Party-Infos & Befehle"));
        inv.setItem(4, ItemBuilder.action(Material.END_CRYSTAL, "<red><bold>Practice", "practice",
                "<gray>Betritt den Practice-Modus"));
        inv.setItem(6, ItemBuilder.action(Material.PAPER, "<yellow><bold>Statistiken", "stats",
                "<gray>Deine Stats"));
        inv.setItem(8, ItemBuilder.action(Material.BOOK, "<aqua><bold>Kit-Editor", "editor",
                "<gray>Eigene Kit-Anordnung"));
        spawnElytra(p);
        inv.setHeldItemSlot(0);
    }

    public static final String ELYTRA_PERMISSION = "schiggy.spawnelytra";
    public static final int WIND_SLOT = 7;

    public static ItemStack windCharges() {
        return ItemBuilder.of(Material.WIND_CHARGE, "<aqua><bold>Wind Charge", "<gray>Wirf sie auf den Boden und fliege los!");
    }

    /** Rang-Vorteil: Elytra + unendlich Wind Charges in der Lobby (Permission schiggy.spawnelytra). */
    public static void spawnElytra(Player p) {
        if (!p.hasPermission(ELYTRA_PERMISSION)) return;
        ItemStack elytra = ItemBuilder.of(Material.ELYTRA, "<aqua><bold>Spawn-Elytra", "<gray>Springe und druecke Leertaste zum Gleiten");
        elytra.editMeta(m -> m.setUnbreakable(true));
        p.getInventory().setChestplate(elytra);
        ItemStack wind = windCharges();
        wind.setAmount(64);
        p.getInventory().setItem(WIND_SLOT, wind);
    }

    /** Slot 8: Queue verlassen (waehrend Queue) oder Kit-Editor. */
    public static void queueSlot(Player p, boolean inQueue) {
        p.getInventory().setItem(8, inQueue
                ? ItemBuilder.action(Material.RED_DYE, "<red><bold>Queue verlassen", "queue:leave")
                : ItemBuilder.action(Material.BOOK, "<aqua><bold>Kit-Editor", "editor",
                "<gray>Eigene Kit-Anordnung"));
    }

    public static void practice(Player p) {
        PlayerInventory inv = p.getInventory();
        inv.clear();
        inv.setItem(0, ItemBuilder.action(Material.COMPASS, "<green><bold>Kit waehlen", "prac:kits",
                "<gray>Waehle dein Practice-Kit"));
        inv.setItem(1, ItemBuilder.action(Material.ENDER_EYE, "<aqua><bold>Random Teleport", "prac:rtp",
                "<gray>Zufaellige Stelle in der Welt"));
        inv.setItem(8, ItemBuilder.action(Material.RED_DYE, "<red><bold>Practice verlassen", "prac:leave"));
        inv.setHeldItemSlot(0);
    }
}
