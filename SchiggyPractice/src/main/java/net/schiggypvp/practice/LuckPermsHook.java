package net.schiggypvp.practice;

import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.cacheddata.CachedMetaData;
import net.luckperms.api.event.user.UserDataRecalculateEvent;
import net.luckperms.api.model.group.Group;
import net.luckperms.api.model.user.User;
import net.luckperms.api.query.QueryOptions;
import org.bukkit.entity.Player;

/** Nur laden, wenn LuckPerms installiert ist! (Siehe RankService) */
final class LuckPermsHook {
    private final LuckPerms api = LuckPermsProvider.get();

    private User user(Player p) { return api.getPlayerAdapter(Player.class).getUser(p); }

    String prefix(Player p) {
        CachedMetaData meta = user(p).getCachedData().getMetaData();
        return meta.getPrefix();
    }

    String group(Player p) { return user(p).getPrimaryGroup(); }

    /** Hoechstes Gewicht (Prioritaet) aller Gruppen, die der Spieler besitzt oder erbt. */
    int weight(Player p) {
        int best = 0;
        for (Group g : user(p).getInheritedGroups(QueryOptions.nonContextual())) {
            best = Math.max(best, g.getWeight().orElse(0));
        }
        return best;
    }

    /** Wird aufgerufen, sobald sich Rechte/Raenge eines Spielers aendern. */
    void subscribe(SchiggyPractice plugin, Runnable onChange) {
        api.getEventBus().subscribe(plugin, UserDataRecalculateEvent.class, e -> onChange.run());
    }

    int metaInt(Player p, String key, int def) {
        String v = user(p).getCachedData().getMetaData().getMetaValue(key);
        if (v == null) return def;
        try {
            return Integer.parseInt(v.trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }
}
