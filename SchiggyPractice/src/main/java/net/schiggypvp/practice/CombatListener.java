package net.schiggypvp.practice;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.EnderCrystal;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.PlayerInventory;

import org.bukkit.Bukkit;

/**
 * Herzstueck des Kampfes: Es gibt keinen "echten" Tod in Duellen/Practice.
 * Toetlicher Schaden wird abgefangen, der Spieler wird sofort ausgeschieden bzw. respawnt.
 */
public final class CombatListener implements Listener {
    private final SchiggyPractice plugin;

    public CombatListener(SchiggyPractice plugin) { this.plugin = plugin; }

    // ---------------------------------------------------------------- Helfer

    private Player resolveAttacker(EntityDamageEvent e, Player victim) {
        Entity causing = e.getDamageSource().getCausingEntity();
        if (causing instanceof Player pl) return pl;
        if (e instanceof EntityDamageByEntityEvent ee) {
            Entity d = ee.getDamager();
            if (d instanceof Player pl) return pl;
            if (d instanceof Projectile pr && pr.getShooter() instanceof Player pl2) return pl2;
            if (d instanceof EnderCrystal || d instanceof TNTPrimed) return nearestEnemy(victim, d.getLocation());
        }
        return null;
    }

    /** Fuer Crystal-Explosionen ohne bekannten Verursacher: naechster Gegner im selben Modus. */
    private Player nearestEnemy(Player victim, Location at) {
        Mode m = plugin.state().mode(victim);
        Duel vd = plugin.duels().of(victim);
        Player best = null;
        double bestD = 12 * 12;
        for (Player o : victim.getWorld().getPlayers()) {
            if (o.equals(victim) || plugin.state().mode(o) != m) continue;
            if (m == Mode.DUEL) {
                Duel od = plugin.duels().of(o);
                if (vd == null || od != vd || vd.sameTeam(victim, o) || !vd.isAlive(o)) continue;
            }
            double d = o.getLocation().distanceSquared(at);
            if (d < bestD) {
                bestD = d;
                best = o;
            }
        }
        return best;
    }

    private boolean lethal(Player p, EntityDamageEvent e) {
        if (p.getHealth() - e.getFinalDamage() > 0) return false;
        PlayerInventory inv = p.getInventory();
        return inv.getItemInMainHand().getType() != Material.TOTEM_OF_UNDYING
                && inv.getItemInOffHand().getType() != Material.TOTEM_OF_UNDYING;
    }

    // ---------------------------------------------------------------- Schaden

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        Mode m = plugin.state().mode(p);
        Player attacker = resolveAttacker(e, p);

        switch (m) {
            case LOBBY -> {
                e.setCancelled(true);
                if (e.getCause() == EntityDamageEvent.DamageCause.VOID) toLobbySpawn(p);
            }
            case EDITOR, SPECTATE -> e.setCancelled(true);
            case DUEL -> duelDamage(e, p, attacker);
            case PRACTICE -> practiceDamage(e, p, attacker);
        }
    }

    private void duelDamage(EntityDamageEvent e, Player p, Player attacker) {
        Duel d = plugin.duels().of(p);
        if (d == null || !d.isFighter(p) || !d.isAlive(p) || d.state != Duel.State.FIGHTING) {
            e.setCancelled(true);
            return;
        }
        if (attacker != null && !attacker.equals(p)) {
            if (!d.isFighter(attacker) || !d.isAlive(attacker) || d.sameTeam(p, attacker)) {
                e.setCancelled(true);
                return;
            }
            d.lastDamager.put(p.getUniqueId(), attacker.getUniqueId());
        }
        if (d.kit.noDamage) {
            // Sumo: nur Knockback, kein Schaden
            if (attacker != null) e.setDamage(0);
            else e.setCancelled(true);
            return;
        }
        if (lethal(p, e)) {
            e.setCancelled(true);
            Player killer = attacker != null && !attacker.equals(p) ? attacker : d.killerOf(p);
            d.eliminate(p, killer);
        }
    }

    private void practiceDamage(EntityDamageEvent e, Player p, Player attacker) {
        if (plugin.practice().inSpawnZone(p.getLocation())) {
            e.setCancelled(true);
            return;
        }
        if (attacker != null && !attacker.equals(p)) {
            if (!plugin.state().is(attacker, Mode.PRACTICE) || plugin.practice().inSpawnZone(attacker.getLocation())) {
                e.setCancelled(true);
                return;
            }
            plugin.practice().tag(p, attacker);
        }
        if (lethal(p, e)) {
            e.setCancelled(true);
            plugin.practice().handleDeath(p, attacker);
        }
    }

    private void toLobbySpawn(Player p) {
        Location sp = plugin.data().get("spawn");
        if (sp != null) p.teleport(sp);
        p.setFallDistance(0f);
    }

    // ---------------------------------------------------------------- Bewegung

    @EventHandler(ignoreCancelled = true)
    public void onMove(PlayerMoveEvent e) {
        Location from = e.getFrom();
        Location to = e.getTo();
        if (to == null) return;
        Player p = e.getPlayer();
        Mode m = plugin.state().mode(p);

        if (m == Mode.DUEL) {
            Duel d = plugin.duels().of(p);
            if (d == null || !d.isFighter(p)) return;
            if (d.state == Duel.State.COUNTDOWN) {
                if (from.getX() != to.getX() || from.getY() != to.getY() || from.getZ() != to.getZ()) {
                    Location t = from.clone();
                    t.setYaw(to.getYaw());
                    t.setPitch(to.getPitch());
                    e.setTo(t);
                }
                return;
            }
            if (d.state != Duel.State.FIGHTING || !d.isAlive(p)) return;
            if (from.getBlockX() == to.getBlockX() && from.getBlockY() == to.getBlockY()
                    && from.getBlockZ() == to.getBlockZ()) return;
            if (d.kit.waterDeath && to.getBlock().getType() == Material.WATER) {
                d.eliminate(p, d.killerOf(p));
                return;
            }
            if (to.getY() < d.arena.minY() - 4) d.eliminate(p, d.killerOf(p));
        } else if (m == Mode.LOBBY) {
            if (to.getBlockY() < plugin.getConfig().getInt("lobby.void-y", -10)) toLobbySpawn(p);
        }
    }

    // ---------------------------------------------------------------- Fallback fuer "echte" Tode (z.B. /kill)

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        Player p = e.getEntity();
        Mode m = plugin.state().mode(p);
        if (m == Mode.LOBBY) {
            e.setKeepInventory(true);
            e.getDrops().clear();
            e.setShouldDropExperience(false);
            e.deathMessage(null);
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (p.isDead()) p.spigot().respawn();
            });
            return;
        }
        e.setKeepInventory(true);
        e.setKeepLevel(true);
        e.getDrops().clear();
        e.setShouldDropExperience(false);
        e.deathMessage(null);
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (p.isDead()) p.spigot().respawn();
        });
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        Player p = e.getPlayer();
        Mode m = plugin.state().mode(p);
        Location lobby = plugin.data().get("spawn");
        switch (m) {
            case DUEL -> {
                Duel d = plugin.duels().of(p);
                if (d != null) {
                    e.setRespawnLocation(d.arena.spectator != null ? d.arena.spectator : d.arena.spawn1);
                    Bukkit.getScheduler().runTask(plugin, () -> d.eliminate(p, d.killerOf(p)));
                }
            }
            case PRACTICE -> {
                Location sp = plugin.practice().spawn();
                if (sp != null) e.setRespawnLocation(sp);
                Bukkit.getScheduler().runTask(plugin, () -> plugin.practice().handleDeath(p, null));
            }
            default -> {
                if (lobby != null) e.setRespawnLocation(lobby);
            }
        }
    }
}
