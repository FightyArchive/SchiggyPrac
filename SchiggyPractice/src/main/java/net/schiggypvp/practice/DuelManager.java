package net.schiggypvp.practice;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class DuelManager {
    public record Request(UUID from, String kit, String arena, long expires) {}

    private final SchiggyPractice plugin;
    private final Set<Duel> active = new HashSet<>();
    /** Kaempfer UND Zuschauer. */
    private final Map<UUID, Duel> byPlayer = new HashMap<>();
    private final Map<UUID, Request> requests = new HashMap<>();

    public DuelManager(SchiggyPractice plugin) { this.plugin = plugin; }

    public Duel of(Player p) { return byPlayer.get(p.getUniqueId()); }

    public int playersInMatches() {
        int n = 0;
        for (Duel d : active) n += d.teamA.size() + d.teamB.size();
        return n;
    }

    public Duel start(List<Player> a, List<Player> b, Kit kit, boolean ranked) {
        return start(a, b, kit, ranked, null);
    }

    /** arenaName == null: zufaellige freie Arena. */
    public Duel start(List<Player> a, List<Player> b, Kit kit, boolean ranked, String arenaName) {
        Arena arena = plugin.arenas().acquire(kit, arenaName);
        if (arena == null) return null;
        List<UUID> ia = new ArrayList<>();
        List<UUID> ib = new ArrayList<>();
        for (Player p : a) ia.add(p.getUniqueId());
        for (Player p : b) ib.add(p.getUniqueId());
        Duel d = new Duel(plugin, arena, kit, ranked, ia, ib);
        active.add(d);
        for (UUID id : ia) byPlayer.put(id, d);
        for (UUID id : ib) byPlayer.put(id, d);
        d.start();
        return d;
    }

    public void remove(Duel d) {
        active.remove(d);
        byPlayer.values().removeIf(x -> x == d);
    }

    public void forget(Player p) { byPlayer.remove(p.getUniqueId()); }

    // ---------------------------------------------------------------- Zuschauen

    public void spectate(Player p, Player target) {
        if (!plugin.state().is(p, Mode.LOBBY)) {
            Text.send(p, "<red>Das geht gerade nicht.");
            return;
        }
        Duel d = of(target);
        if (d == null || d.state == Duel.State.ENDED) {
            Text.send(p, "<red>" + target.getName() + " ist in keinem laufenden Duell.");
            return;
        }
        plugin.queue().leave(p, false);
        byPlayer.put(p.getUniqueId(), d);
        d.addSpectator(p);
    }

    public void leaveSpectate(Player p) {
        Duel d = of(p);
        if (!plugin.state().is(p, Mode.SPECTATE) || d == null) {
            Text.send(p, "<red>Du schaust gerade niemandem zu.");
            return;
        }
        d.removeSpectator(p);
        byPlayer.remove(p.getUniqueId());
        plugin.state().restore(p);
    }

    // ---------------------------------------------------------------- Anfragen

    public void request(Player from, Player to, Kit kit) { request(from, to, kit, null); }

    public void request(Player from, Player to, Kit kit, String arenaName) {
        if (!KitManager.ready(kit)) {
            Text.send(from, "<red>Dieses Kit ist noch nicht eingerichtet.");
            return;
        }
        if (arenaName != null) {
            Arena ar = plugin.arenas().get(arenaName);
            if (ar == null || !ar.complete() || !ar.allows(kit)) {
                Text.send(from, "<red>Diese Arena gibt es nicht oder sie passt nicht zum Kit.");
                return;
            }
        }
        if (from.equals(to)) {
            Text.send(from, "<red>Du kannst dich nicht selbst herausfordern.");
            return;
        }
        if (!plugin.state().is(from, Mode.LOBBY) || !plugin.state().is(to, Mode.LOBBY)) {
            Text.send(from, "<red>Beide Spieler muessen in der Lobby sein.");
            return;
        }
        Party pf = plugin.parties().of(from);
        Party pt = plugin.parties().of(to);
        if (pf != null && !pf.isLeader(from)) {
            Text.send(from, "<red>Nur der Party-Leader kann Party-Duelle starten.");
            return;
        }
        if (pt != null && !pt.isLeader(to)) {
            Text.send(from, "<red>" + to.getName() + " ist in einer Party - frage den Leader: <white>"
                    + plugin.stats().name(pt.leader));
            return;
        }
        long expire = plugin.getConfig().getLong("duel.request-expire-seconds", 30) * 1000L;
        requests.put(to.getUniqueId(), new Request(from.getUniqueId(), kit.name, arenaName, System.currentTimeMillis() + expire));

        String type = (pf != null || pt != null) ? " <light_purple>(Party-Duell)" : "";
        if (arenaName != null) type += " <gray>Arena: <white>" + arenaName;
        Text.send(from, "<green>Herausforderung an <white>" + to.getName() + "<green> gesendet. <gray>Kit: " + kit.display + type);
        to.sendMessage(Text.mm(Text.PREFIX + "<white>" + from.getName() + "<gray> fordert dich heraus! Kit: " + kit.display + type
                + " <click:run_command:'/duel accept " + from.getName() + "'><green><bold>[Annehmen]</bold></click>"
                + " <click:run_command:'/duel deny " + from.getName() + "'><red><bold>[Ablehnen]</bold></click>"));
    }

    public void deny(Player to, Player from) {
        Request r = requests.get(to.getUniqueId());
        if (r == null || !r.from().equals(from.getUniqueId())) {
            Text.send(to, "<red>Keine Anfrage von diesem Spieler.");
            return;
        }
        requests.remove(to.getUniqueId());
        Text.send(to, "<gray>Anfrage abgelehnt.");
        Text.send(from, "<red>" + to.getName() + " hat deine Herausforderung abgelehnt.");
    }

    public void accept(Player to, Player from) {
        Request r = requests.get(to.getUniqueId());
        if (r == null || !r.from().equals(from.getUniqueId()) || r.expires() < System.currentTimeMillis()) {
            Text.send(to, "<red>Keine (gueltige) Anfrage von diesem Spieler.");
            return;
        }
        requests.remove(to.getUniqueId());
        Kit kit = plugin.kits().get(r.kit());
        if (kit == null) {
            Text.send(to, "<red>Dieses Kit existiert nicht mehr.");
            return;
        }
        List<Player> a = team(from);
        List<Player> b = team(to);
        if (a == null || b == null) {
            Text.send(to, "<red>Nicht alle Spieler sind bereit (alle muessen in der Lobby sein).");
            Text.send(from, "<red>Nicht alle Spieler sind bereit (alle muessen in der Lobby sein).");
            return;
        }
        for (Player p : a) plugin.queue().leave(p, false);
        for (Player p : b) plugin.queue().leave(p, false);
        Duel d = start(a, b, kit, false, r.arena());
        if (d == null) {
            Text.send(to, "<red>Die Arena ist belegt oder es ist keine freie Arena verfuegbar.");
            Text.send(from, "<red>Die Arena ist belegt oder es ist keine freie Arena verfuegbar.");
        }
    }

    /** Team eines Leaders: Party-Mitglieder oder nur er selbst. Null, wenn jemand nicht in der Lobby ist. */
    private List<Player> team(Player leader) {
        List<Player> out = new ArrayList<>();
        Party party = plugin.parties().of(leader);
        if (party == null) {
            out.add(leader);
        } else {
            for (UUID id : party.members) {
                Player m = Bukkit.getPlayer(id);
                if (m != null) out.add(m);
            }
        }
        for (Player p : out) if (!plugin.state().is(p, Mode.LOBBY)) return null;
        return out;
    }

    /** Beim Abschalten: alle laufenden Duelle sauber beenden. */
    public void shutdown() {
        for (Duel d : new ArrayList<>(active)) d.finish();
    }
}
