package dev.irwan.donuteco;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

/** Taruh item di dalam, tutup menu = otomatis terjual. Item yang tidak laku dikembalikan. */
public final class SellMenu extends Menu {
    private static final int BTN = 49;

    public SellMenu(DonutEco plugin) {
        super(plugin);
        create(54, "&6&lXaero SMP &8| &2Jual Item");
        fill(45, 54);
        updateButton();
    }

    private double total() {
        double total = 0;
        for (int i = 0; i < 45; i++) {
            ItemStack s = inv.getItem(i);
            if (s == null || s.hasItemMeta()) continue;
            total += plugin.shop().sellPrice(s.getType()) * s.getAmount();
        }
        return total;
    }

    private void updateButton() {
        ItemStack btn = icon(Material.LIME_CONCRETE, "&a&lJUAL SEKARANG",
                "&7Estimasi: &a" + Money.format(total()),
                "",
                "&eKlik untuk jual & tutup");
        inv.setItem(BTN, btn);
    }

    private void refreshSoon() {
        Bukkit.getScheduler().runTask(plugin, this::updateButton);
    }

    @Override
    public void onClick(InventoryClickEvent e) {
        int raw = e.getRawSlot();
        if (raw >= 45 && raw < 54) {
            e.setCancelled(true);
            if (raw == BTN && e.getWhoClicked() instanceof Player p) p.closeInventory();
            return;
        }
        refreshSoon();
    }

    @Override
    public void onDrag(InventoryDragEvent e) {
        for (int raw : e.getRawSlots()) {
            if (raw >= 45 && raw < 54) {
                e.setCancelled(true);
                return;
            }
        }
        refreshSoon();
    }

    @Override
    public void onClose(InventoryCloseEvent e) {
        if (!(e.getPlayer() instanceof Player p)) return;
        double total = 0;
        int count = 0;
        List<ItemStack> back = new ArrayList<>();
        for (int i = 0; i < 45; i++) {
            ItemStack s = inv.getItem(i);
            if (s == null || s.getType().isAir()) continue;
            double price = s.hasItemMeta() ? 0 : plugin.shop().sellPrice(s.getType());
            if (price > 0) {
                total += price * s.getAmount();
                count += s.getAmount();
            } else {
                back.add(s);
            }
            inv.setItem(i, null);
        }
        if (total > 0) {
            plugin.economy().deposit(p.getUniqueId(), total);
            Util.send(p, "Kamu menjual &f" + count + " item &7dan dapat &a" + Money.format(total) + "&7.");
        }
        for (ItemStack b : back) Util.give(p, b);
        if (!back.isEmpty()) Util.send(p, "&eItem yang tidak bisa dijual sudah dikembalikan.");
    }
}
