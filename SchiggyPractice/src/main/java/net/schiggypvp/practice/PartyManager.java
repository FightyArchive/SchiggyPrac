package net.schiggypvp.practice;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

public final class PartyManager {
    private final SchiggyPractice plugin;
    private final Map<UUID, Party> byMember = new HashMap<>();
    /** Eingeladener -> (Leader -> Ablaufzeit). */
    private final Map<UUID, Map<UUID, Long>> invites = new HashMap<>();

    public PartyManager(SchiggyPractice plugin) { this.plugin = plugin; }

    public Party of(Player p) { return byMember.get(p.getUniqueId()); }

    public int maxSize(Player leader) { return plugin.ranks().partySize(leader); }

    public void broadcast(Party party, String msg) {
        for (UUID id : party.members) {
            Player m = Bukkit.getPlayer(id);
            if (m != null) Text.raw(m, "<light_purple>[Party] <gray>" + msg);
        }
    }

    public void create(Player p) {
        if (of(p) != null) {
            Text.send(p, "<red>Du bist bereits in einer Party.");
            return;
        }
        byMember.put(p.getUniqueId(), new Party(p.getUniqueId()));
        Text.send(p, "<green>Party erstellt. <gray>Lade Spieler ein mit <white>/party invite [Name]<gray>.");
    }

    public void invite(Player leader, Player target) {
        if (target.equals(leader)) {
            Text.send(leader, "<red>Du kannst dich nicht selbst einladen.");
            return;
        }
        Party party = of(leader);
        if (party == null) {
            create(leader);
            party = of(leader);
        }
        if (!party.isLeader(leader)) {
            Text.send(leader, "<red>Nur der Party-Leader kann einladen.");
            return;
        }
        if (of(target) != null) {
            Text.send(leader, "<red>" + target.getName() + " ist bereits in einer Party.");
            return;
        }
        if (party.size() >= maxSize(leader)) {
            Text.send(leader, "<red>Deine Party ist voll <gray>(max. " + maxSize(leader) + " - hoeherer Rang = groessere Party).");
            return;
        }
        invites.computeIfAbsent(target.getUniqueId(), k -> new HashMap<>())
                .put(leader.getUniqueId(), System.currentTimeMillis() + 60_000L);
        Text.send(leader, "<green>Einladung an <white>" + target.getName() + "<green> gesendet.");
        Component msg = Text.mm(Text.PREFIX + "<white>" + leader.getName() + "<gray> laedt dich in seine Party ein. "
                + "<click:run_command:'/party accept " + leader.getName() + "'><green><bold>[Annehmen]</bold></click>");
        target.sendMessage(msg);
    }

    public void accept(Player p, String leaderName) {
        if (of(p) != null) {
            Text.send(p, "<red>Du bist bereits in einer Party.");
            return;
        }
        Map<UUID, Long> inv = invites.get(p.getUniqueId());
        Player leader = leaderName == null ? null : Bukkit.getPlayerExact(leaderName);
        if (inv == null || leader == null || !inv.containsKey(leader.getUniqueId())
                || inv.get(leader.getUniqueId()) < System.currentTimeMillis()) {
            Text.send(p, "<red>Keine gueltige Einladung von diesem Spieler.");
            return;
        }
        Party party = of(leader);
        if (party == null || !party.isLeader(leader)) {
            Text.send(p, "<red>Diese Party existiert nicht mehr.");
            return;
        }
        if (party.size() >= maxSize(leader)) {
            Text.send(p, "<red>Die Party ist voll.");
            return;
        }
        invites.remove(p.getUniqueId());
        party.members.add(p.getUniqueId());
        byMember.put(p.getUniqueId(), party);
        broadcast(party, "<white>" + p.getName() + "<gray> ist der Party beigetreten.");
    }

    public void leave(Player p) {
        Party party = of(p);
        if (party == null) {
            Text.send(p, "<red>Du bist in keiner Party.");
            return;
        }
        remove(p, party, "hat die Party verlassen.");
        Text.send(p, "<gray>Du hast die Party verlassen.");
    }

    private void remove(Player p, Party party, String why) {
        party.members.remove(p.getUniqueId());
        byMember.remove(p.getUniqueId());
        if (party.members.isEmpty()) return;
        if (party.leader.equals(p.getUniqueId())) {
            party.leader = party.members.iterator().next();
            broadcast(party, "<white>" + plugin.stats().name(party.leader) + "<gray> ist jetzt Party-Leader.");
        }
        broadcast(party, "<white>" + p.getName() + "<gray> " + why);
        if (party.size() == 1) {
            // Einzelne Party aufloesen
            UUID last = party.members.iterator().next();
            byMember.remove(last);
            Player lp = Bukkit.getPlayer(last);
            if (lp != null) Text.send(lp, "<gray>Deine Party wurde aufgeloest.");
        }
    }

    public void kick(Player leader, String name) {
        Party party = of(leader);
        if (party == null || !party.isLeader(leader)) {
            Text.send(leader, "<red>Nur der Party-Leader kann kicken.");
            return;
        }
        Player t = Bukkit.getPlayerExact(name);
        if (t == null || !party.members.contains(t.getUniqueId()) || t.equals(leader)) {
            Text.send(leader, "<red>Dieser Spieler ist nicht in deiner Party.");
            return;
        }
        remove(t, party, "wurde aus der Party geworfen.");
        Text.send(t, "<red>Du wurdest aus der Party geworfen.");
    }

    public void promote(Player leader, String name) {
        Party party = of(leader);
        if (party == null || !party.isLeader(leader)) {
            Text.send(leader, "<red>Nur der Party-Leader kann das.");
            return;
        }
        Player t = Bukkit.getPlayerExact(name);
        if (t == null || !party.members.contains(t.getUniqueId())) {
            Text.send(leader, "<red>Dieser Spieler ist nicht in deiner Party.");
            return;
        }
        party.leader = t.getUniqueId();
        broadcast(party, "<white>" + t.getName() + "<gray> ist jetzt Party-Leader.");
    }

    public void disband(Player leader) {
        Party party = of(leader);
        if (party == null || !party.isLeader(leader)) {
            Text.send(leader, "<red>Nur der Party-Leader kann die Party aufloesen.");
            return;
        }
        broadcast(party, "<red>Die Party wurde aufgeloest.");
        for (Iterator<UUID> it = party.members.iterator(); it.hasNext(); ) {
            byMember.remove(it.next());
            it.remove();
        }
    }

    public void chat(Player p, String msg) {
        Party party = of(p);
        if (party == null) {
            Text.send(p, "<red>Du bist in keiner Party.");
            return;
        }
        Component line = Text.mm("<light_purple>[Party] <white>" + p.getName() + "<dark_gray>: <gray>")
                .append(Component.text(msg));
        for (UUID id : party.members) {
            Player m = Bukkit.getPlayer(id);
            if (m != null) m.sendMessage(line);
        }
    }

    public void info(Player p) {
        Party party = of(p);
        if (party == null) {
            Text.send(p, "<gray>Du bist in keiner Party. <white>/party create <gray>oder <white>/party invite [Name]");
            return;
        }
        StringBuilder sb = new StringBuilder();
        for (UUID id : party.members) {
            if (sb.length() > 0) sb.append("<gray>, ");
            sb.append(id.equals(party.leader) ? "<aqua>" : "<white>").append(plugin.stats().name(id));
        }
        Text.raw(p, "<light_purple>Party <gray>(" + party.size() + "/" + maxSize(Bukkit.getPlayer(party.leader) == null ? p
                : Bukkit.getPlayer(party.leader)) + "): " + sb);
    }

    public void handleQuit(Player p) {
        Party party = of(p);
        if (party != null) remove(p, party, "hat den Server verlassen.");
        invites.remove(p.getUniqueId());
    }
}
