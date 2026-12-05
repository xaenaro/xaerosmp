package dev.irwan.donuteco;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.*;

public final class Commands implements Cmd {
    private final DonutEco plugin;

    public Commands(DonutEco plugin) { this.plugin = plugin; }

    @Override
    public void run(String name, CommandSender s, String[] a) {
        switch (name) {
            case "bal" -> bal(s, a);
            case "pay" -> pay(s, a);
            case "baltop" -> baltop(s);
            case "eco" -> eco(s, a);
            case "shop" -> { if (s instanceof Player p) new ShopMenu(plugin).open(p); else Util.send(s, "Hanya untuk pemain."); }
            case "sell" -> { if (s instanceof Player p) new SellMenu(plugin).open(p); else Util.send(s, "Hanya untuk pemain."); }
            case "orders" -> orders(s, a);
            case "sb" -> { if (s instanceof Player p) plugin.board().toggle(p); else Util.send(s, "Hanya untuk pemain."); }
            case "ah" -> ah(s, a);
            default -> {}
        }
    }

    private OfflinePlayer find(String name) {
        Player on = Bukkit.getPlayerExact(name);
        if (on != null) return on;
        OfflinePlayer off = Bukkit.getOfflinePlayerIfCached(name);
        return (off != null && plugin.economy().known(off.getUniqueId())) ? off : null;
    }

    private void bal(CommandSender s, String[] a) {
        if (a.length == 0) {
            if (!(s instanceof Player p)) { Util.send(s, "Gunakan /bal <player>"); return; }
            Util.send(s, "Saldo kamu: &a" + Money.format(plugin.economy().get(p.getUniqueId())));
            return;
        }
        OfflinePlayer t = find(a[0]);
        if (t == null) { Util.send(s, "&cPemain tidak ditemukan."); return; }
        Util.send(s, "Saldo &f" + a[0] + "&7: &a" + Money.format(plugin.economy().get(t.getUniqueId())));
    }

    private void pay(CommandSender s, String[] a) {
        if (!(s instanceof Player p)) { Util.send(s, "Hanya untuk pemain."); return; }
        if (a.length < 2) { Util.send(s, "Gunakan /pay <player> <jumlah>"); return; }
        OfflinePlayer t = find(a[0]);
        if (t == null) { Util.send(s, "&cPemain tidak ditemukan."); return; }
        if (t.getUniqueId().equals(p.getUniqueId())) { Util.send(s, "&cTidak bisa kirim ke diri sendiri."); return; }
        double amt;
        try { amt = Money.parse(a[1]); } catch (NumberFormatException ex) { Util.send(s, "&cJumlah tidak valid (contoh: 500, 1k, 2.5m)."); return; }
        if (!plugin.economy().withdraw(p.getUniqueId(), amt)) { Util.send(s, "&cUang kamu kurang."); return; }
        plugin.economy().deposit(t.getUniqueId(), amt);
        Util.send(s, "Kamu mengirim &a" + Money.format(amt) + " &7ke &f" + a[0] + "&7.");
        Player tp = t.getPlayer();
        if (tp != null) Util.send(tp, "Kamu menerima &a" + Money.format(amt) + " &7dari &f" + p.getName() + "&7.");
    }

    private void baltop(CommandSender s) {
        Util.send(s, "&6&lTop 10 Saldo");
        int i = 1;
        for (Map.Entry<UUID, Double> e : plugin.economy().top(10)) {
            s.sendMessage(Util.c("&e#" + i++ + " &f" + plugin.economy().name(e.getKey()) + " &8- &a" + Money.format(e.getValue())));
        }
    }

    private void eco(CommandSender s, String[] a) {
        if (!s.hasPermission("donuteco.admin")) { Util.send(s, "&cKamu tidak punya izin."); return; }
        if (a.length == 1 && a[0].equalsIgnoreCase("reload")) {
            plugin.reload();
            Util.send(s, "Config & shop di-reload.");
            return;
        }
        if (a.length < 3) { Util.send(s, "Gunakan /eco <give|take|set> <player> <jumlah>"); return; }
        OfflinePlayer t = find(a[1]);
        if (t == null) { Util.send(s, "&cPemain tidak ditemukan."); return; }
        double amt;
        try { amt = Money.parse(a[2]); } catch (NumberFormatException ex) { Util.send(s, "&cJumlah tidak valid."); return; }
        UUID u = t.getUniqueId();
        switch (a[0].toLowerCase()) {
            case "give" -> plugin.economy().deposit(u, amt);
            case "take" -> plugin.economy().set(u, plugin.economy().get(u) - amt);
            case "set" -> plugin.economy().set(u, amt);
            default -> { Util.send(s, "Gunakan /eco <give|take|set> <player> <jumlah>"); return; }
        }
        Util.send(s, "Saldo &f" + a[1] + " &7sekarang &a" + Money.format(plugin.economy().get(u)));
    }

    private void orders(CommandSender s, String[] a) {
        if (!(s instanceof Player p)) { Util.send(s, "Hanya untuk pemain."); return; }
        if (a.length == 0) { new OrdersMenu(plugin, null, 0).open(p); return; }
        switch (a[0].toLowerCase()) {
            case "mine" -> new OrdersMenu(plugin, p.getUniqueId(), 0).open(p);
            case "create", "new" -> {
                if (a.length < 4) { Util.send(s, "Gunakan /orders create <item|hand> <jumlah> <harga per item>"); return; }
                Material m = a[1].equalsIgnoreCase("hand")
                        ? p.getInventory().getItemInMainHand().getType()
                        : Material.matchMaterial(a[1]);
                if (m == null || m.isAir() || !m.isItem()) { Util.send(s, "&cItem tidak valid."); return; }
                int amount;
                double price;
                try {
                    amount = (int) Math.round(Money.parse(a[2]));
                    price = Money.parse(a[3]);
                } catch (NumberFormatException ex) {
                    Util.send(s, "&cJumlah/harga tidak valid (contoh: 64 500 atau 1k 2.5k).");
                    return;
                }
                String err = plugin.orders().create(p, m, amount, price);
                if (err != null) { Util.send(s, "&c" + err); return; }
                Util.send(s, "Order dibuat: &f" + amount + "x " + m.name() + " &7@ &a" + Money.format(price)
                        + "&7/item (&a" + Money.format(amount * price) + " &7ditahan sampai terisi).");
            }
            default -> Util.send(s, "Gunakan /orders [create <item|hand> <jumlah> <harga>|mine]");
        }
    }

    private void ah(CommandSender s, String[] a) {
        if (!(s instanceof Player p)) { Util.send(s, "Hanya untuk pemain."); return; }
        if (a.length == 0) { new AuctionMenu(plugin, null, 0).open(p); return; }
        switch (a[0].toLowerCase()) {
            case "mine" -> new AuctionMenu(plugin, p.getUniqueId(), 0).open(p);
            case "sell" -> {
                if (a.length < 2) { Util.send(s, "Gunakan /ah sell <harga>"); return; }
                ItemStack hand = p.getInventory().getItemInMainHand();
                if (hand.getType().isAir()) { Util.send(s, "&cPegang item yang mau dijual."); return; }
                double price;
                try { price = Money.parse(a[1]); } catch (NumberFormatException ex) { Util.send(s, "&cHarga tidak valid (contoh: 500, 1k, 2.5m)."); return; }
                double min = plugin.getConfig().getDouble("auction.min-price", 1);
                if (price < min) { Util.send(s, "&cHarga minimal &a" + Money.format(min) + "&c."); return; }
                int max = plugin.getConfig().getInt("auction.max-listings-per-player", 10);
                if (plugin.auctions().mine(p.getUniqueId()).size() >= max) {
                    Util.send(s, "&cListing kamu sudah penuh (maks " + max + "). Ambil yang kedaluwarsa di &f/ah mine&c.");
                    return;
                }
                plugin.auctions().add(p, hand, price);
                p.getInventory().setItemInMainHand(null);
                Util.send(s, "Item kamu dilisting seharga &a" + Money.format(price) + "&7.");
            }
            default -> Util.send(s, "Gunakan /ah [sell <harga>|mine]");
        }
    }

    @Override
    public List<String> complete(String name, CommandSender s, String[] a) {
        List<String> out = new ArrayList<>();
        if (name.equals("ah") && a.length == 1) out.addAll(List.of("sell", "mine"));
        else if (name.equals("orders") && a.length == 1) out.addAll(List.of("create", "mine"));
        else if (name.equals("orders") && a.length == 2 && a[0].equalsIgnoreCase("create")) {
            out.add("hand");
            String pre = a[1].toLowerCase();
            for (Material m : Material.values()) {
                if (m.isLegacy() || !m.isItem() || m.isAir()) continue;
                if (m.name().toLowerCase().startsWith(pre)) out.add(m.name().toLowerCase());
                if (out.size() > 40) break;
            }
        }
        else if (name.equals("eco") && a.length == 1) out.addAll(List.of("give", "take", "set", "reload"));
        else if ((name.equals("pay") || name.equals("bal")) && a.length == 1
                || name.equals("eco") && a.length == 2) {
            for (Player p : Bukkit.getOnlinePlayers()) out.add(p.getName());
        }
        String last = a.length == 0 ? "" : a[a.length - 1].toLowerCase();
        out.removeIf(x -> !x.toLowerCase().startsWith(last));
        return out;
    }
}
