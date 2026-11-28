package net.schiggypvp.practice;

import io.papermc.paper.event.player.AsyncChatEvent;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;

import java.util.List;
import java.util.Locale;

/** Setzt Bans (beim Login) und Mutes (Chat + Befehle) durch. */
public final class PunishmentListener implements Listener {
    private final SchiggyPractice plugin;

    public PunishmentListener(SchiggyPractice plugin) { this.plugin = plugin; }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPreLogin(AsyncPlayerPreLoginEvent e) {
        PunishmentManager pm = plugin.punishments();
        Punishment b = pm.active(e.getUniqueId(), "BAN");
        if (b == null && plugin.getConfig().getBoolean("punishments.ip-check", false)) {
            b = pm.activeBanByIp(e.getAddress().getHostAddress());
        }
        if (b != null) e.disallow(AsyncPlayerPreLoginEvent.Result.KICK_BANNED, pm.banScreen(b));
    }

    private void tellMuted(Player p, Punishment m) {
        long rem = m.remaining(System.currentTimeMillis());
        Text.send(p, "<red>Du bist gemutet. <gray>Grund: <white>" + Text.escape(m.reason) + " <gray>| "
                + (rem < 0 ? "Permanent" : "noch " + PunishmentManager.formatDuration(rem)));
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncChatEvent e) {
        Punishment m = plugin.punishments().active(e.getPlayer().getUniqueId(), "MUTE");
        if (m == null) return;
        e.setCancelled(true);
        tellMuted(e.getPlayer(), m);
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent e) {
        Player p = e.getPlayer();
        Punishment m = plugin.punishments().active(p.getUniqueId(), "MUTE");
        if (m == null) return;

        String[] parts = e.getMessage().substring(1).split(" ");
        String label = parts[0].toLowerCase(Locale.ROOT);
        if (label.contains(":")) label = label.substring(label.indexOf(':') + 1);

        List<String> blocked = plugin.getConfig().getStringList("punishments.blocked-mute-commands");
        boolean partyChat = (label.equals("party") || label.equals("p")) && parts.length > 1
                && parts[1].equalsIgnoreCase("chat");
        if (blocked.contains(label) || partyChat) {
            e.setCancelled(true);
            tellMuted(p, m);
        }
    }
}
