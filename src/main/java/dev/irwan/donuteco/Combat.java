package dev.irwan.donuteco;

import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Combat tag: logout saat combat = mati, dan teleport diblokir. */
public final class Combat {
    private final DonutEco plugin;
    private final Map<UUID, Long> tagged = new HashMap<>();

    public Combat(DonutEco plugin) { this.plugin = plugin; }

    public void tag(Player p) {
        long secs = plugin.getConfig().getLong("combat.seconds", 20);
        boolean was = isTagged(p);
        tagged.put(p.getUniqueId(), System.currentTimeMillis() + secs * 1000);
        if (!was) Util.send(p, "&cKamu masuk combat! Jangan logout selama &e" + secs + " detik&c.");
    }

    public boolean isTagged(Player p) {
        Long t = tagged.get(p.getUniqueId());
        if (t == null) return false;
        if (t < System.currentTimeMillis()) {
            tagged.remove(p.getUniqueId());
            return false;
        }
        return true;
    }

    public void untag(Player p) { tagged.remove(p.getUniqueId()); }
}
