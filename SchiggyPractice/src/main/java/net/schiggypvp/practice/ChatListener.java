package net.schiggypvp.practice;

import io.papermc.paper.chat.ChatRenderer;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

/** Chat-Format mit LuckPerms-Prefix. */
public final class ChatListener implements Listener {
    private final SchiggyPractice plugin;

    public ChatListener(SchiggyPractice plugin) { this.plugin = plugin; }

    @EventHandler
    public void onChat(AsyncChatEvent e) {
        e.renderer(ChatRenderer.viewerUnaware((source, name, message) -> {
            Component prefix = plugin.ranks().prefix(source);
            return Component.empty()
                    .append(prefix)
                    .append(Text.mm("<white>" + source.getName() + " <dark_gray>» <gray>"))
                    .append(message);
        }));
    }
}
