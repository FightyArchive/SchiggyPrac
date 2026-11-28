package net.schiggypvp.practice;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** /prac: Practice-Modus mit Kits, RTP, Kill-Streaks und Combat-Tag. */
public final class PracticeManager {
    private static final class PState {
        Kit kit;
        long combatUntil;
        UUID lastAttacker;
        int streak;
        long lastRtp;
    }

    private record Temp(BlockData original, long token) {}

    private final SchiggyPractice plugin;
    private final Map<UUID, PState> states = new HashMap<>();
    private final Map<Location, Temp> temp = new HashMap<>();
    private long tokenCounter = 0;

    public PracticeManager(SchiggyPractice plugin) { this.plugin = plugin; }

    public Location spawn() { return plugin.data().get("practice-spawn"); }

    private PState st(Player p) { return states.computeIfAbsent(p.getUniqueId(), k -> new PState()); }

    public boolean inCombat(Player p) {
        PState s = states.get(p.getUniqueId());
        return s != null && s.combatUntil > System.currentTimeMillis();
    }

    public int streak(Player p) {
        PState s = states.get(p.getUniqueId());
        return s == null ? 0 : s.streak;
    }

    public Kit kitOf(Player p) {
        PState s = states.get(p.getUniqueId());
        return s == null ? null : s.kit;
    }

    public boolean inSpawnZone(Location l) {
        Location sp = spawn();
        if (sp == null || l.getWorld() == null || !l.getWorld().equals(sp.getWorld())) return false;
        double r = plugin.getConfig().getDouble("practice.spawn-protection-radius", 8);
        return sp.distanceSquared(l) <= r * r;
    }

    // ---------------------------------------------------------------- Betreten / Verlassen

    public void enter(Player p) {
        if (spawn() == null) {
            Text.send(p, "<red>Der Practice-Spawn ist noch nicht gesetzt. <gray>(Admin: /prac setspawn)");
            return;
        }
        if (!plugin.state().is(p, Mode.LOBBY)) {
            Text.send(p, "<red>Du bist gerade in einem anderen Modus.");
            return;
        }
        plugin.queue().leave(p, false);
        plugin.state().enter(p, Mode.PRACTICE);
        StateManager.reset(p);
        states.put(p.getUniqueId(), new PState());
        p.teleport(spawn());
        LobbyItems.practice(p);
        Text.send(p, "<green>Practice-Modus betreten! <gray>Mit <white>/prac leave<gray> kommst du zurueck.");
    }

    public void leave(Player p) {
        if (!plugin.state().is(p, Mode.PRACTICE)) {
            Text.send(p, "<red>Du bist nicht im Practice-Modus.");
            return;
        }
        PState s = st(p);
        if (s.combatUntil > System.currentTimeMillis()) {
            long left = (s.combatUntil - System.currentTimeMillis()) / 1000 + 1;
            Text.send(p, "<red>Du bist im Kampf! <gray>Noch " + left + "s.");
            return;
        }
        forceLeave(p);
        Text.send(p, "<gray>Du hast den Practice-Modus verlassen.");
    }

    public void forceLeave(Player p) {
        states.remove(p.getUniqueId());
        plugin.state().restore(p);
    }

    public void handleQuit(Player p) {
        if (!plugin.state().is(p, Mode.PRACTICE)) return;
        PState s = st(p);
        if (s.combatUntil > System.currentTimeMillis() && s.lastAttacker != null) {
            Player killer = Bukkit.getPlayer(s.lastAttacker);
            if (killer != null && plugin.state().is(killer, Mode.PRACTICE)) creditKill(p, killer, true);
        }
        states.remove(p.getUniqueId());
    }

    // ---------------------------------------------------------------- Kits

    public void openKitGui(Player p) {
        if (!plugin.state().is(p, Mode.PRACTICE)) {
            Text.send(p, "<red>Das geht nur im Practice-Modus. <gray>(/prac)");
            return;
        }
        List<Kit> list = plugin.kits().practiceKits();
        if (list.isEmpty()) {
            Text.send(p, "<red>Es gibt noch keine Practice-Kits.");
            return;
        }
        SimpleGui gui = new SimpleGui(Math.min(6, Math.max(1, (list.size() + 8) / 9)), "<red>Practice-Kits");
        for (int i = 0; i < list.size() && i < 54; i++) {
            Kit k = list.get(i);
            gui.set(i, ItemBuilder.of(k.icon, k.display, "<gray>Klicken zum Waehlen"), (pl, click) -> {
                pl.closeInventory();
                selectKit(pl, k);
            });
        }
        gui.open(p);
    }

    public void selectKit(Player p, Kit k) {
        if (!plugin.state().is(p, Mode.PRACTICE)) return;
        PState s = st(p);
        if (s.combatUntil > System.currentTimeMillis()) {
            Text.send(p, "<red>Im Kampf kannst du kein Kit wechseln.");
            return;
        }
        s.kit = k;
        StateManager.reset(p);
        plugin.kits().apply(p, k);
        Text.send(p, "<green>Kit erhalten: " + k.display);
    }

    // ---------------------------------------------------------------- RTP

    public void rtp(Player p) {
        if (!plugin.state().is(p, Mode.PRACTICE)) {
            Text.send(p, "<red>RTP gibt es nur im Practice-Modus.");
            return;
        }
        PState s = st(p);
        if (s.combatUntil > System.currentTimeMillis()) {
            Text.send(p, "<red>Im Kampf kein RTP.");
            return;
        }
        long cd = plugin.getConfig().getLong("practice.rtp-cooldown-seconds", 5) * 1000L;
        long wait = s.lastRtp + cd - System.currentTimeMillis();
        if (wait > 0) {
            Text.send(p, "<red>Bitte warte noch " + (wait / 1000 + 1) + "s.");
            return;
        }
        Location sp = spawn();
        World w = sp.getWorld();
        int r = plugin.getConfig().getInt("practice.rtp-radius", 400);
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        for (int i = 0; i < 25; i++) {
            int x = sp.getBlockX() + rnd.nextInt(-r, r + 1);
            int z = sp.getBlockZ() + rnd.nextInt(-r, r + 1);
            Block b = w.getHighestBlockAt(x, z);
            Material t = b.getType();
            if (b.isLiquid() || t == Material.LAVA || t == Material.CACTUS || t == Material.MAGMA_BLOCK
                    || t == Material.FIRE || t == Material.POWDER_SNOW || t.isAir()) continue;
            s.lastRtp = System.currentTimeMillis();
            p.teleport(new Location(w, x + 0.5, b.getY() + 1.0, z + 0.5, p.getLocation().getYaw(), 0f));
            Text.send(p, "<aqua>Random Teleport! <gray>(" + x + ", " + z + ")");
            return;
        }
        Text.send(p, "<red>Konnte keinen sicheren Ort finden - versuche es nochmal.");
    }

    // ---------------------------------------------------------------- Kampf

    public void tag(Player victim, Player attacker) {
        long until = System.currentTimeMillis() + plugin.getConfig().getLong("practice.combat-seconds", 10) * 1000L;
        PState v = st(victim);
        PState a = st(attacker);
        v.combatUntil = until;
        v.lastAttacker = attacker.getUniqueId();
        a.combatUntil = until;
    }

    /** Spieler ist im Practice gestorben (Schaden wurde abgefangen). */
    public void handleDeath(Player victim, Player killer) {
        PState vs = st(victim);
        if (killer == null && vs.lastAttacker != null && vs.combatUntil > System.currentTimeMillis()) {
            killer = Bukkit.getPlayer(vs.lastAttacker);
        }
        if (killer != null && killer.equals(victim)) killer = null;
        if (killer != null && !plugin.state().is(killer, Mode.PRACTICE)) killer = null;
        creditKill(victim, killer, false);

        // Spieler zuruecksetzen
        vs.kit = null;
        vs.combatUntil = 0;
        vs.lastAttacker = null;
        StateManager.reset(victim);
        Location sp = spawn();
        if (sp != null) victim.teleport(sp);
        LobbyItems.practice(victim);
    }

    private void creditKill(Player victim, Player killer, boolean quit) {
        PState vs = st(victim);
        StatsManager.PS vstats = plugin.stats().get(victim);
        vstats.pracDeaths++;
        vs.streak = 0;
        if (killer == null) {
            broadcast("<red>" + victim.getName() + " <gray>ist gestorben.");
            return;
        }
        PState ks = st(killer);
        StatsManager.PS kstats = plugin.stats().get(killer);
        kstats.pracKills++;
        ks.streak++;
        if (ks.streak > kstats.bestStreak) kstats.bestStreak = ks.streak;
        broadcast("<green>" + killer.getName() + " <gray>hat <red>" + victim.getName() + "<gray> "
                + (quit ? "(Combat-Logout) " : "") + "besiegt. <dark_gray>[<yellow>" + ks.streak + "<dark_gray>]");
        if (ks.streak % 5 == 0) broadcast("<aqua>" + killer.getName() + " hat eine " + ks.streak + "er Killstreak!");
        if (plugin.getConfig().getBoolean("practice.heal-on-kill", true)) {
            killer.setHealth(StateManager.maxHealth(killer));
            killer.setFoodLevel(20);
        }
        ks.combatUntil = 0;
    }

    private void broadcast(String msg) {
        for (Player p : plugin.state().in(Mode.PRACTICE)) Text.send(p, msg);
    }

    // ---------------------------------------------------------------- Bloecke

    public void trackPlace(Location loc, BlockData original) {
        Location key = loc.getBlock().getLocation();
        long token = ++tokenCounter;
        temp.put(key, new Temp(original, token));
        long ticks = plugin.getConfig().getLong("practice.block-lifetime-seconds", 15) * 20L;
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            Temp t = temp.get(key);
            if (t != null && t.token() == token) {
                temp.remove(key);
                key.getBlock().setBlockData(t.original(), false);
            }
        }, ticks);
    }

    public boolean isTracked(Location loc) { return temp.containsKey(loc.getBlock().getLocation()); }

    public void untrack(Location loc) { temp.remove(loc.getBlock().getLocation()); }

    public boolean worldIsPractice(World w) {
        Location sp = spawn();
        return sp != null && sp.getWorld() != null && sp.getWorld().equals(w);
    }

    /** Beim Abschalten: alle temporaeren Bloecke zuruecksetzen. */
    public void shutdown() {
        for (Map.Entry<Location, Temp> e : new ArrayList<>(temp.entrySet())) {
            e.getKey().getBlock().setBlockData(e.getValue().original(), false);
        }
        temp.clear();
    }
}
