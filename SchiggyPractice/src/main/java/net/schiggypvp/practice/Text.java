package net.schiggypvp.practice;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.title.Title;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.time.Duration;

/** Kleine Helfer fuer Nachrichten (MiniMessage). */
public final class Text {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    public static final String PREFIX =
            "<gradient:#00c6ff:#0072ff><bold>SchiggyPVP</bold></gradient> <dark_gray>» <gray>";

    private Text() {}

    public static Component mm(String s) { return MM.deserialize(s); }

    public static Component noItalic(String s) { return MM.deserialize("<!italic>" + s); }

    public static Component legacy(String s) {
        return LegacyComponentSerializer.legacyAmpersand().deserialize(s);
    }

    public static String escape(String s) { return MM.escapeTags(s); }

    public static void send(CommandSender to, String msg) { to.sendMessage(mm(PREFIX + msg)); }

    public static void raw(CommandSender to, String msg) { to.sendMessage(mm(msg)); }

    public static void title(Player p, String title, String sub) {
        p.showTitle(Title.title(mm(title), mm(sub),
                Title.Times.times(Duration.ofMillis(100), Duration.ofMillis(900), Duration.ofMillis(200))));
    }

    public static String time(long seconds) {
        return String.format("%02d:%02d", seconds / 60, seconds % 60);
    }
}
