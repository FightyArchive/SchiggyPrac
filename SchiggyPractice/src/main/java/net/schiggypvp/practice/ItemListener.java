package net.schiggypvp.practice;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.entity.WindCharge;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Hotbar-Items (Rechtsklick), Menues (GUIs) und Schutz der Menue-Items. */
public final class ItemListener implements Listener {
    private final SchiggyPractice plugin;
    private final Map<UUID, Long> debounce = new HashMap<>();

    public ItemListener(SchiggyPractice plugin) { this.plugin = plugin; }

    @EventHandler(priority = EventPriority.HIGH)
    public void onUse(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        String action = ItemBuilder.actionOf(e.getItem());
        if (action == null) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        long now = System.currentTimeMillis();
        if (now - debounce.getOrDefault(p.getUniqueId(), 0L) < 300) return;
        debounce.put(p.getUniqueId(), now);
        Actions.run(plugin, p, action);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p)) return;

        // Menues
        if (e.getView().getTopInventory().getHolder() instanceof Gui gui) {
            e.setCancelled(true);
            if (e.getClickedInventory() != null && e.getClickedInventory().equals(e.getView().getTopInventory())) {
                gui.click(p, e);
            }
            return;
        }

        Mode m = plugin.state().mode(p);
        if (p.hasPermission("schiggy.bypass") && p.getGameMode() == org.bukkit.GameMode.CREATIVE) return;

        // Lobby: gar nichts verschieben
        if (m == Mode.LOBBY || m == Mode.SPECTATE) {
            e.setCancelled(true);
            return;
        }
        // Practice: nur Menue-Items sind fest
        if (m == Mode.PRACTICE) {
            if (ItemBuilder.actionOf(e.getCurrentItem()) != null || ItemBuilder.actionOf(e.getCursor()) != null) {
                e.setCancelled(true);
                return;
            }
            if (e.getClick() == ClickType.NUMBER_KEY) {
                ItemStack hot = p.getInventory().getItem(e.getHotbarButton());
                if (ItemBuilder.actionOf(hot) != null) e.setCancelled(true);
            }
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Gui) e.setCancelled(true);
    }

    /** Wind Charges in der Lobby sind unendlich (Rang-Elytra). */
    @EventHandler
    public void onWindCharge(ProjectileLaunchEvent e) {
        if (!(e.getEntity() instanceof WindCharge wc) || !(wc.getShooter() instanceof Player p)) return;
        if (!plugin.state().is(p, Mode.LOBBY) || !p.hasPermission(LobbyItems.ELYTRA_PERMISSION)) return;
        Bukkit.getScheduler().runTask(plugin, () -> {
            ItemStack w = LobbyItems.windCharges();
            w.setAmount(64);
            p.getInventory().setItem(LobbyItems.WIND_SLOT, w);
        });
    }

    @EventHandler
    public void onSwap(PlayerSwapHandItemsEvent e) {
        Mode m = plugin.state().mode(e.getPlayer());
        if (m == Mode.LOBBY || m == Mode.SPECTATE) e.setCancelled(true);
    }
}
