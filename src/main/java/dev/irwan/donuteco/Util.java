package dev.irwan.donuteco;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Map;

public final class Util {
    public static final String PREFIX = "&6&lXaero SMP &8» &7";
    private static final LegacyComponentSerializer L = LegacyComponentSerializer.legacyAmpersand();

    private Util() {}

    public static Component c(String s) {
        return L.deserialize(s).decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    public static void send(CommandSender to, String msg) {
        to.sendMessage(c(PREFIX + msg));
    }

    public static String duration(long ms) {
        long minutes = Math.max(0, ms / 60000);
        long hours = minutes / 60;
        long days = hours / 24;
        if (days > 0) return days + " hari " + (hours % 24) + " jam";
        if (hours > 0) return hours + " jam " + (minutes % 60) + " mnt";
        return minutes + " mnt";
    }

    /** Kasih item ke pemain; kalau inventory penuh, sisanya di-drop di kakinya. */
    public static void give(Player p, ItemStack item) {
        Map<Integer, ItemStack> left = p.getInventory().addItem(item.clone());
        for (ItemStack l : left.values()) {
            p.getWorld().dropItemNaturally(p.getLocation(), l);
        }
    }
}
