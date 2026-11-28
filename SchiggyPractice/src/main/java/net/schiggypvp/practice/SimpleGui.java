package net.schiggypvp.practice;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;

/** Einfaches Klick-Menue. */
public class SimpleGui implements Gui {
    private final Inventory inv;
    private final Map<Integer, BiConsumer<Player, ClickType>> actions = new HashMap<>();

    public SimpleGui(int rows, String title) {
        this.inv = Bukkit.createInventory(this, rows * 9, Text.mm(title));
    }

    public SimpleGui set(int slot, ItemStack item, BiConsumer<Player, ClickType> action) {
        inv.setItem(slot, item);
        if (action != null) actions.put(slot, action);
        return this;
    }

    public SimpleGui fill(Material m) {
        ItemStack pane = ItemBuilder.of(m, " ");
        for (int i = 0; i < inv.getSize(); i++) if (inv.getItem(i) == null) inv.setItem(i, pane);
        return this;
    }

    public void open(Player p) { p.openInventory(inv); }

    @Override
    public Inventory getInventory() { return inv; }

    @Override
    public void click(Player p, InventoryClickEvent e) {
        BiConsumer<Player, ClickType> a = actions.get(e.getRawSlot());
        if (a != null) a.accept(p, e.getClick());
    }
}
