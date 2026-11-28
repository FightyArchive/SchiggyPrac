package net.schiggypvp.practice;

import org.bukkit.entity.Player;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

public final class Party {
    public UUID leader;
    public final Set<UUID> members = new LinkedHashSet<>();

    public Party(UUID leader) {
        this.leader = leader;
        this.members.add(leader);
    }

    public int size() { return members.size(); }

    public boolean isLeader(Player p) { return p.getUniqueId().equals(leader); }
}
