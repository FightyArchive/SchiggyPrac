package net.schiggypvp.practice;

import org.bukkit.entity.Player;

/** Aktionen, die von Hotbar-Items und NPCs ausgeloest werden koennen. */
public final class Actions {
    private Actions() {}

    public static final String HELP =
            "queue:unranked, queue:ranked, queue:leave, practice, prac:kits, prac:rtp, prac:leave, "
                    + "editor, stats, party, spec:leave, cmd:<befehl>";

    public static void run(SchiggyPractice pl, Player p, String action) {
        if (action.startsWith("cmd:")) {
            p.performCommand(action.substring(4));
            return;
        }
        switch (action) {
            case "queue:unranked" -> pl.menus().queueMenu(p, false);
            case "queue:ranked" -> pl.menus().queueMenu(p, true);
            case "queue:leave" -> pl.queue().leave(p, true);
            case "practice" -> pl.practice().enter(p);
            case "prac:kits" -> pl.practice().openKitGui(p);
            case "prac:rtp" -> pl.practice().rtp(p);
            case "prac:leave" -> pl.practice().leave(p);
            case "editor" -> pl.menus().editorMenu(p);
            case "stats" -> pl.stats().show(p, p.getName());
            case "party" -> pl.parties().info(p);
            case "spec:leave" -> pl.duels().leaveSpectate(p);
            default -> Text.send(p, "<red>Unbekannte Aktion: " + Text.escape(action));
        }
    }
}
