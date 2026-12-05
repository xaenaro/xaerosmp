package dev.irwan.donuteco;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

public abstract class Menu implements InventoryHolder {
    protected final DonutEco plugin;
    protected Inventory inv;

    protected Menu(DonutEco plugin) { this.plugin = plugin; }

    protected void create(int size, String title) {
        inv = Bukkit.createInventory(this, size, Util.c(title));
    }

    @Override
    public Inventory getInventory() { return inv; }

    public void open(Player p) { p.openInventory(inv); }

    /** Default: semua klik dibatalkan. */
    public void onClick(InventoryClickEvent e) { e.setCancelled(true); }

    public void onDrag(InventoryDragEvent e) { e.setCancelled(true); }

    public void onClose(InventoryCloseEvent e) {}

    protected void fill(int from, int to) {
        ItemStack pane = icon(Material.GRAY_STAINED_GLASS_PANE, " ");
        for (int i = from; i < to; i++) {
            if (inv.getItem(i) == null) inv.setItem(i, pane);
        }
    }

    public static ItemStack icon(Material m, String name, String... lore) {
        ItemStack it = new ItemStack(m);
        ItemMeta meta = it.getItemMeta();
        meta.displayName(Util.c(name));
        if (lore.length > 0) {
            List<Component> l = new ArrayList<>();
            for (String s : lore) l.add(Util.c(s));
            meta.lore(l);
        }
        it.setItemMeta(meta);
        return it;
    }
}
