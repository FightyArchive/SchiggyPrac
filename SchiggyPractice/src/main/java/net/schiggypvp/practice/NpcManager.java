package net.schiggypvp.practice;

import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Eigene, leichte NPCs (Mobs ohne KI). Rechtsklick/Linksklick fuehrt eine Aktion aus.
 * Alternativ kannst du auch Citizens nutzen und als Aktion "cmd:..." eintragen.
 */
public final class NpcManager implements Listener {
    private final SchiggyPractice plugin;
    private final Set<UUID> npcs = new HashSet<>();
    private final Map<UUID, Long> cooldown = new HashMap<>();

    public NpcManager(SchiggyPractice plugin) {
        this.plugin = plugin;
        for (String s : plugin.data().cfg().getStringList("npcs")) {
            try {
                npcs.add(UUID.fromString(s));
            } catch (IllegalArgumentException ignored) {
            }
        }
        Bukkit.getScheduler().runTaskTimer(plugin, this::updateNames, 40L, 100L);
    }

    private void persist() {
        List<String> list = new ArrayList<>();
        for (UUID id : npcs) list.add(id.toString());
        plugin.data().cfg().set("npcs", list);
        plugin.data().save();
    }

    public int count() { return npcs.size(); }

    public Entity create(Location loc, EntityType type, String action, String nameTemplate) {
        if (!type.isAlive() || !type.isSpawnable()) return null;
        Entity ent = loc.getWorld().spawnEntity(loc, type);
        if (!(ent instanceof LivingEntity le)) {
            ent.remove();
            return null;
        }
        le.setAI(false);
        le.setInvulnerable(true);
        le.setSilent(true);
        le.setPersistent(true);
        le.setRemoveWhenFarAway(false);
        le.setCollidable(false);
        le.setCustomNameVisible(true);
        le.getPersistentDataContainer().set(Keys.NPC_ACTION, PersistentDataType.STRING, action);
        le.getPersistentDataContainer().set(Keys.NPC_NAME, PersistentDataType.STRING, nameTemplate);
        le.customName(Text.mm(fill(nameTemplate)));
        npcs.add(le.getUniqueId());
        persist();
        return le;
    }

    public boolean removeNearest(Location from, double maxDist) {
        Entity best = null;
        double bestD = maxDist * maxDist;
        for (UUID id : npcs) {
            Entity e = Bukkit.getEntity(id);
            if (e == null || !e.getWorld().equals(from.getWorld())) continue;
            double d = e.getLocation().distanceSquared(from);
            if (d < bestD) {
                bestD = d;
                best = e;
            }
        }
        if (best == null) return false;
        npcs.remove(best.getUniqueId());
        best.remove();
        persist();
        return true;
    }

    public List<String> describe() {
        List<String> out = new ArrayList<>();
        for (UUID id : npcs) {
            Entity e = Bukkit.getEntity(id);
            if (e == null) {
                out.add("<gray>" + id.toString().substring(0, 8) + " <dark_gray>(nicht geladen)");
                continue;
            }
            String a = e.getPersistentDataContainer().get(Keys.NPC_ACTION, PersistentDataType.STRING);
            Location l = e.getLocation();
            out.add("<white>" + e.getType().name() + " <gray>@ " + l.getBlockX() + "," + l.getBlockY() + "," + l.getBlockZ()
                    + " <yellow>" + Text.escape(String.valueOf(a)));
        }
        return out;
    }

    private String fill(String s) {
        return s.replace("%unranked%", String.valueOf(plugin.queue().waitingType(false)))
                .replace("%ranked%", String.valueOf(plugin.queue().waitingType(true)))
                .replace("%duels%", String.valueOf(plugin.duels().playersInMatches()))
                .replace("%practice%", String.valueOf(plugin.state().count(Mode.PRACTICE)))
                .replace("%online%", String.valueOf(Bukkit.getOnlinePlayers().size()));
    }

    private void updateNames() {
        for (UUID id : npcs) {
            Entity e = Bukkit.getEntity(id);
            if (e == null) continue;
            String t = e.getPersistentDataContainer().get(Keys.NPC_NAME, PersistentDataType.STRING);
            if (t != null) e.customName(Text.mm(fill(t)));
        }
    }

    private boolean trigger(Player p, Entity e) {
        String action = e.getPersistentDataContainer().get(Keys.NPC_ACTION, PersistentDataType.STRING);
        if (action == null) return false;
        long now = System.currentTimeMillis();
        if (now - cooldown.getOrDefault(p.getUniqueId(), 0L) > 400) {
            cooldown.put(p.getUniqueId(), now);
            Actions.run(plugin, p, action);
        }
        return true;
    }

    @EventHandler
    public void onInteract(PlayerInteractEntityEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        if (trigger(e.getPlayer(), e.getRightClicked())) e.setCancelled(true);
    }

    @EventHandler
    public void onAttack(PrePlayerAttackEntityEvent e) {
        if (trigger(e.getPlayer(), e.getAttacked())) e.setCancelled(true);
    }
}
