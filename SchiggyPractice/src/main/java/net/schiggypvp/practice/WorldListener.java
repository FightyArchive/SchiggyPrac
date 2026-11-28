package net.schiggypvp.practice;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.block.Block;
import org.bukkit.GameMode;

import java.util.List;
import java.util.Locale;

/** Regeln fuer Bloecke, Hunger, Drops, Explosionen und Befehle in den einzelnen Modi. */
public final class WorldListener implements Listener {
    private final SchiggyPractice plugin;

    public WorldListener(SchiggyPractice plugin) { this.plugin = plugin; }

    private boolean canBuild(Player p) {
        return p.hasPermission("schiggy.build") && p.getGameMode() == GameMode.CREATIVE;
    }

    // ---------------------------------------------------------------- Bloecke

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        Player p = e.getPlayer();
        Location loc = e.getBlock().getLocation();
        switch (plugin.state().mode(p)) {
            case LOBBY -> {
                if (!canBuild(p)) e.setCancelled(true);
            }
            case EDITOR, SPECTATE -> e.setCancelled(true);
            case DUEL -> {
                Duel d = plugin.duels().of(p);
                if (d == null || !d.isAlive(p) || d.state != Duel.State.FIGHTING || !d.kit.build
                        || !d.arena.contains(loc)) {
                    e.setCancelled(true);
                    return;
                }
                d.arena.record(loc, e.getBlockReplacedState().getBlockData());
                d.arena.markPlaced(loc);
            }
            case PRACTICE -> {
                if (!plugin.getConfig().getBoolean("practice.build", true) || plugin.practice().inSpawnZone(loc)) {
                    e.setCancelled(true);
                    return;
                }
                plugin.practice().trackPlace(loc, e.getBlockReplacedState().getBlockData());
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        Player p = e.getPlayer();
        Location loc = e.getBlock().getLocation();
        switch (plugin.state().mode(p)) {
            case LOBBY -> {
                if (!canBuild(p)) e.setCancelled(true);
            }
            case EDITOR, SPECTATE -> e.setCancelled(true);
            case DUEL -> {
                Duel d = plugin.duels().of(p);
                if (d == null || !d.isAlive(p) || d.state != Duel.State.FIGHTING || !d.kit.build
                        || !d.arena.isPlaced(loc)) {
                    e.setCancelled(true);
                    return;
                }
                d.arena.unmarkPlaced(loc);
            }
            case PRACTICE -> {
                if (!plugin.practice().isTracked(loc)) {
                    e.setCancelled(true);
                    return;
                }
                plugin.practice().untrack(loc);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBucketEmpty(PlayerBucketEmptyEvent e) {
        Player p = e.getPlayer();
        switch (plugin.state().mode(p)) {
            case LOBBY -> {
                if (!canBuild(p)) e.setCancelled(true);
            }
            case DUEL -> {
                Duel d = plugin.duels().of(p);
                Block b = e.getBlock();
                if (d == null || !d.isAlive(p) || d.state != Duel.State.FIGHTING || !d.kit.build
                        || !d.arena.contains(b.getLocation())) {
                    e.setCancelled(true);
                    return;
                }
                d.arena.record(b.getLocation(), b.getBlockData());
            }
            default -> e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBucketFill(PlayerBucketFillEvent e) {
        Player p = e.getPlayer();
        switch (plugin.state().mode(p)) {
            case LOBBY -> {
                if (!canBuild(p)) e.setCancelled(true);
            }
            case DUEL -> {
                Duel d = plugin.duels().of(p);
                Block b = e.getBlock();
                if (d == null || !d.isAlive(p) || d.state != Duel.State.FIGHTING || !d.kit.build
                        || !d.arena.contains(b.getLocation())) {
                    e.setCancelled(true);
                    return;
                }
                d.arena.record(b.getLocation(), b.getBlockData());
            }
            default -> e.setCancelled(true);
        }
    }

    /** Fluessigkeiten, die sich ausbreiten, werden mitgeschrieben und spaeter zurueckgesetzt. */
    @EventHandler(ignoreCancelled = true)
    public void onFlow(BlockFromToEvent e) {
        Arena a = plugin.arenas().at(e.getToBlock().getLocation());
        if (a == null) return;
        if (a.kit == null || !a.kit.build) {
            e.setCancelled(true);
            return;
        }
        a.record(e.getToBlock().getLocation(), e.getToBlock().getBlockData());
    }

    // ---------------------------------------------------------------- Explosionen

    @EventHandler(ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent e) {
        handleExplosion(e.getLocation(), e.blockList());
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent e) {
        handleExplosion(e.getBlock().getLocation(), e.blockList());
    }

    private void handleExplosion(Location at, List<Block> blocks) {
        Arena a = plugin.arenas().at(at);
        if (a != null) {
            if (a.kit == null || !a.kit.build) {
                blocks.clear();
                return;
            }
            for (Block b : blocks) a.record(b.getLocation(), b.getBlockData());
            return;
        }
        if (plugin.practice().worldIsPractice(at.getWorld())) {
            // nur selbst gesetzte Bloecke duerfen kaputtgehen
            blocks.removeIf(b -> !plugin.practice().isTracked(b.getLocation()));
            return;
        }
        blocks.clear();
    }

    // ---------------------------------------------------------------- Hunger / Regeneration

    @EventHandler(ignoreCancelled = true)
    public void onFood(FoodLevelChangeEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        if (e.getFoodLevel() >= p.getFoodLevel()) return; // Essen erlaubt
        if (plugin.state().is(p, Mode.DUEL)) {
            Duel d = plugin.duels().of(p);
            if (d != null && d.kit.hunger) return;
        }
        e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onRegen(EntityRegainHealthEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        if (e.getRegainReason() != EntityRegainHealthEvent.RegainReason.SATIATED
                && e.getRegainReason() != EntityRegainHealthEvent.RegainReason.REGEN) return;
        if (!plugin.state().is(p, Mode.DUEL)) return;
        Duel d = plugin.duels().of(p);
        if (d != null && !d.kit.regen) e.setCancelled(true);
    }

    // ---------------------------------------------------------------- Items

    @EventHandler(ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent e) {
        Player p = e.getPlayer();
        if (plugin.state().is(p, Mode.DUEL)) return;
        if (p.hasPermission("schiggy.bypass") && p.getGameMode() == GameMode.CREATIVE) return;
        e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        Mode m = plugin.state().mode(p);
        if (m == Mode.DUEL) {
            Duel d = plugin.duels().of(p);
            if (d == null || !d.isAlive(p)) e.setCancelled(true);
            return;
        }
        if (p.hasPermission("schiggy.bypass") && p.getGameMode() == GameMode.CREATIVE) return;
        e.setCancelled(true);
    }

    // ---------------------------------------------------------------- Befehle

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent e) {
        Player p = e.getPlayer();
        if (p.hasPermission("schiggy.bypass")) return;
        String label = e.getMessage().substring(1).split(" ")[0].toLowerCase(Locale.ROOT);
        if (label.contains(":")) label = label.substring(label.indexOf(':') + 1);

        Mode m = plugin.state().mode(p);
        List<String> allowed = null;
        switch (m) {
            case DUEL -> allowed = plugin.getConfig().getStringList("duel.allowed-commands");
            case PRACTICE -> {
                if (plugin.practice().inCombat(p)) allowed = plugin.getConfig().getStringList("practice.combat-allowed-commands");
            }
            case EDITOR -> allowed = List.of("kiteditor");
            default -> {
            }
        }
        if (allowed == null) return;
        if (!allowed.contains(label)) {
            e.setCancelled(true);
            Text.send(p, "<red>Diesen Befehl kannst du gerade nicht benutzen.");
        }
    }
}
