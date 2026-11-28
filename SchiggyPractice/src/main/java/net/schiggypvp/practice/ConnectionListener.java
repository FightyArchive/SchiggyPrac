package net.schiggypvp.practice;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public final class ConnectionListener implements Listener {
    private final SchiggyPractice plugin;

    public ConnectionListener(SchiggyPractice plugin) { this.plugin = plugin; }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        plugin.stats().get(p); // legt Eintrag an + merkt Namen
        e.joinMessage(Text.mm("<dark_gray>[<green>+<dark_gray>] <gray>" + p.getName()));
        plugin.state().forget(p);
        if (p.getAddress() != null) {
            plugin.punishments().rememberIp(p.getUniqueId(), p.getAddress().getAddress().getHostAddress());
        }
        plugin.vanish().applyOnJoin(p);

        if (plugin.getConfig().getBoolean("lobby.reset-on-join", true)) {
            StateManager.reset(p);
            LobbyItems.lobby(p);
        }
        Location spawn = plugin.data().get("spawn");
        if (spawn != null) p.teleport(spawn);

        plugin.board().create(p);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            plugin.board().update(p);
            plugin.board().refreshTab();
        }, 5L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        Player p = e.getPlayer();
        e.quitMessage(Text.mm("<dark_gray>[<red>-<dark_gray>] <gray>" + p.getName()));

        if (plugin.vanish().isVanished(p)) e.quitMessage(null);
        plugin.vanish().remove(p);

        Duel d = plugin.duels().of(p);
        if (d != null) d.handleQuit(p);
        plugin.duels().forget(p);
        plugin.practice().handleQuit(p);
        plugin.queue().leave(p, false);
        plugin.editor().handleQuit(p);
        plugin.parties().handleQuit(p);
        if (plugin.state().hasSnapshot(p)) plugin.state().restore(p);
        plugin.state().forget(p);
        plugin.board().remove(p);

        Bukkit.getScheduler().runTaskLater(plugin, plugin.board()::refreshTab, 5L);
    }
}
