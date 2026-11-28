package net.schiggypvp.practice;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class Duel {
    public enum State { COUNTDOWN, FIGHTING, ENDED }

    private final SchiggyPractice plugin;
    public final Arena arena;
    public final Kit kit;
    public final boolean ranked;
    public final List<UUID> teamA;
    public final List<UUID> teamB;
    public final Set<UUID> alive = new HashSet<>();
    public final Set<UUID> spectators = new HashSet<>();
    public final Map<UUID, UUID> lastDamager = new HashMap<>();
    public final long createdAt = System.currentTimeMillis();
    public State state = State.COUNTDOWN;

    public Duel(SchiggyPractice plugin, Arena arena, Kit kit, boolean ranked, List<UUID> a, List<UUID> b) {
        this.plugin = plugin;
        this.arena = arena;
        this.kit = kit;
        this.ranked = ranked;
        this.teamA = a;
        this.teamB = b;
    }

    // ---------------------------------------------------------------- Abfragen

    public boolean isFighter(Player p) { return teamA.contains(p.getUniqueId()) || teamB.contains(p.getUniqueId()); }

    public boolean isAlive(Player p) { return alive.contains(p.getUniqueId()); }

    public boolean sameTeam(Player x, Player y) {
        return (teamA.contains(x.getUniqueId()) && teamA.contains(y.getUniqueId()))
                || (teamB.contains(x.getUniqueId()) && teamB.contains(y.getUniqueId()));
    }

    public Player killerOf(Player victim) {
        UUID id = lastDamager.get(victim.getUniqueId());
        return id == null ? null : Bukkit.getPlayer(id);
    }

    public String opponentNames(Player p) {
        List<UUID> other = teamA.contains(p.getUniqueId()) ? teamB : teamA;
        if (other.size() == 1) return plugin.stats().name(other.get(0));
        return "Team (" + other.size() + ")";
    }

    private List<Player> participants() {
        List<Player> out = new ArrayList<>();
        for (UUID id : teamA) { Player p = Bukkit.getPlayer(id); if (p != null) out.add(p); }
        for (UUID id : teamB) { Player p = Bukkit.getPlayer(id); if (p != null) out.add(p); }
        for (UUID id : spectators) { Player p = Bukkit.getPlayer(id); if (p != null) out.add(p); }
        return out;
    }

    public void broadcast(String mm) {
        for (Player p : participants()) Text.send(p, mm);
    }

    // ---------------------------------------------------------------- Start

    public void start() {
        for (UUID id : teamA) setup(id, arena.spawn1);
        for (UUID id : teamB) setup(id, arena.spawn2);
        broadcast("<green>Duell gestartet! <gray>Kit: " + kit.display + (ranked ? " <gold>(Ranked)" : ""));

        final int[] t = {plugin.getConfig().getInt("duel.countdown", 5)};
        new BukkitRunnable() {
            @Override
            public void run() {
                if (state == State.ENDED) {
                    cancel();
                    return;
                }
                if (t[0] <= 0) {
                    state = State.FIGHTING;
                    for (Player p : participants()) {
                        Text.title(p, "<green><bold>LOS!", "<gray>Viel Erfolg!");
                        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.2f);
                    }
                    cancel();
                    return;
                }
                for (Player p : participants()) {
                    Text.title(p, "<yellow><bold>" + t[0], "<gray>Mach dich bereit");
                    p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1f, 1f);
                }
                t[0]--;
            }
        }.runTaskTimer(plugin, 0L, 20L);
    }

    private void setup(UUID id, Location spawn) {
        Player p = Bukkit.getPlayer(id);
        if (p == null) return;
        plugin.state().enter(p, Mode.DUEL);
        StateManager.reset(p);
        plugin.kits().apply(p, kit);
        p.teleport(spawn);
        alive.add(id);
    }

    // ---------------------------------------------------------------- Spectator

    public void addSpectator(Player p) {
        plugin.state().enter(p, Mode.SPECTATE);
        StateManager.reset(p);
        p.setGameMode(GameMode.SPECTATOR);
        Location l = arena.spectator != null ? arena.spectator : arena.spawn1;
        p.teleport(l);
        spectators.add(p.getUniqueId());
        broadcast("<gray>" + p.getName() + " schaut jetzt zu.");
    }

    public void removeSpectator(Player p) {
        spectators.remove(p.getUniqueId());
    }

    // ---------------------------------------------------------------- Ablauf

    public void eliminate(Player victim, Player killer) {
        if (state == State.ENDED || !alive.remove(victim.getUniqueId())) return;

        plugin.stats().addDeath(victim);
        if (killer != null && !killer.equals(victim)) {
            plugin.stats().addKill(killer);
            broadcast("<red>" + victim.getName() + " <gray>wurde von <green>" + killer.getName() + "<gray> besiegt.");
        } else {
            broadcast("<red>" + victim.getName() + " <gray>ist ausgeschieden.");
        }

        victim.getWorld().strikeLightningEffect(victim.getLocation());
        StateManager.reset(victim);
        victim.setGameMode(GameMode.SPECTATOR);
        if (victim.getLocation().getY() < arena.minY() && arena.spectator != null) victim.teleport(arena.spectator);

        boolean aAlive = teamA.stream().anyMatch(alive::contains);
        boolean bAlive = teamB.stream().anyMatch(alive::contains);
        if (!aAlive) end(false);
        else if (!bAlive) end(true);
    }

    public void handleQuit(Player p) {
        if (spectators.contains(p.getUniqueId())) {
            removeSpectator(p);
            return;
        }
        if (state != State.ENDED && alive.contains(p.getUniqueId())) {
            eliminate(p, killerOf(p));
        }
    }

    private void end(boolean aWins) {
        if (state == State.ENDED) return;
        state = State.ENDED;

        List<UUID> winners = aWins ? teamA : teamB;
        List<UUID> losers = aWins ? teamB : teamA;

        int change = 0;
        if (ranked && teamA.size() == 1 && teamB.size() == 1) {
            UUID w = winners.get(0);
            UUID l = losers.get(0);
            int rw = plugin.stats().elo(w, kit.name);
            int rl = plugin.stats().elo(l, kit.name);
            double expected = 1.0 / (1.0 + Math.pow(10.0, (rl - rw) / 400.0));
            int k = plugin.getConfig().getInt("duel.elo-k", 32);
            change = Math.max(1, (int) Math.round(k * (1.0 - expected)));
            plugin.stats().setElo(w, kit.name, rw + change);
            plugin.stats().setElo(l, kit.name, Math.max(0, rl - change));
        }
        for (UUID id : winners) plugin.stats().recordWin(id, kit.name);
        for (UUID id : losers) plugin.stats().recordLoss(id, kit.name);

        StringBuilder wn = new StringBuilder();
        for (UUID id : winners) wn.append(wn.length() > 0 ? ", " : "").append(plugin.stats().name(id));
        StringBuilder ln = new StringBuilder();
        for (UUID id : losers) ln.append(ln.length() > 0 ? ", " : "").append(plugin.stats().name(id));

        for (Player p : participants()) {
            Text.raw(p, "<gradient:#00c6ff:#0072ff><bold>━━━━━ Duell beendet ━━━━━");
            Text.raw(p, "<gray>Gewinner: <green>" + wn);
            Text.raw(p, "<gray>Verlierer: <red>" + ln);
            Text.raw(p, "<gray>Kit: " + kit.display);
            if (change > 0) Text.raw(p, "<gray>Elo: <green>+" + change + " <gray>/ <red>-" + change);
            p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
        }
        for (UUID id : winners) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) Text.title(p, "<green><bold>SIEG!", "<gray>Gut gekaempft");
        }
        for (UUID id : losers) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) Text.title(p, "<red><bold>NIEDERLAGE", "<gray>Naechstes Mal!");
        }

        long delay = plugin.getConfig().getLong("duel.end-delay-seconds", 4) * 20L;
        Bukkit.getScheduler().runTaskLater(plugin, this::finish, delay);
    }

    /** Alle Spieler zurueck in den Normal-Modus, Arena freigeben. */
    public void finish() {
        state = State.ENDED;
        List<Player> all = participants();
        for (Player p : all) {
            Mode m = plugin.state().mode(p);
            if (m == Mode.DUEL || m == Mode.SPECTATE) plugin.state().restore(p);
        }
        plugin.arenas().release(arena);
        plugin.duels().remove(this);
    }
}
