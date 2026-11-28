package net.schiggypvp.practice;

import org.bukkit.GameMode;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Eingebaute Mini-Checks (Reach + AutoClicker). Keine Ersatz fuer einen echten Anticheat! */
public final class SusChecks implements Listener {
    private final SchiggyPractice plugin;
    private final Map<UUID, Deque<Long>> clicks = new HashMap<>();
    private final Map<UUID, Long> lastCpsFlag = new HashMap<>();

    public SusChecks(SchiggyPractice plugin) { this.plugin = plugin; }

    private boolean enabled() { return plugin.getConfig().getBoolean("sus.builtin-checks", true); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent e) {
        if (!enabled() || e.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK) return;
        if (!(e.getDamager() instanceof Player att) || !(e.getEntity() instanceof LivingEntity victim)) return;
        if (att.getGameMode() == GameMode.CREATIVE || att.getGameMode() == GameMode.SPECTATOR) return;

        BoundingBox bb = victim.getBoundingBox();
        Vector eye = att.getEyeLocation().toVector();
        double dx = Math.max(Math.max(bb.getMinX() - eye.getX(), 0), eye.getX() - bb.getMaxX());
        double dy = Math.max(Math.max(bb.getMinY() - eye.getY(), 0), eye.getY() - bb.getMaxY());
        double dz = Math.max(Math.max(bb.getMinZ() - eye.getZ(), 0), eye.getZ() - bb.getMaxZ());
        double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);

        // Ping-Toleranz: bei hohem Ping etwas grosszuegiger
        double limit = plugin.getConfig().getDouble("sus.reach", 3.8) + Math.min(0.6, att.getPing() / 1000.0);
        if (dist > limit) {
            plugin.sus().flag(att, "Reach", 1.0 + (dist - limit) * 2.0, String.format("%.2f Bloecke", dist));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onSwing(PlayerAnimationEvent e) {
        if (!enabled()) return;
        Player p = e.getPlayer();
        long now = System.currentTimeMillis();
        Deque<Long> q = clicks.computeIfAbsent(p.getUniqueId(), k -> new ArrayDeque<>());
        q.addLast(now);
        while (!q.isEmpty() && now - q.peekFirst() > 1000) q.removeFirst();

        int max = plugin.getConfig().getInt("sus.max-cps", 22);
        if (q.size() > max) {
            long last = lastCpsFlag.getOrDefault(p.getUniqueId(), 0L);
            if (now - last > 3000) {
                lastCpsFlag.put(p.getUniqueId(), now);
                plugin.sus().flag(p, "AutoClicker", 1.0, q.size() + " CPS");
            }
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        clicks.remove(e.getPlayer().getUniqueId());
        lastCpsFlag.remove(e.getPlayer().getUniqueId());
    }
}
