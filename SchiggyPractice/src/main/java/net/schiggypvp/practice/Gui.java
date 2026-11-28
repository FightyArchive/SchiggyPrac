package net.schiggypvp.practice;

import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.InventoryHolder;

public interface Gui extends InventoryHolder {
    void click(Player p, InventoryClickEvent e);
}
