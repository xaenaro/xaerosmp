package dev.irwan.donuteco;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.block.Block;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.*;

public final class ExtraCommands implements Cmd {
    private static final Set<String> ADMIN = Set.of("setspawn", "setwarp", "delwarp", "heal", "feed", "fly",
            "keyall", "crate", "amethyst", "ac");

    private final DonutEco plugin;
    private final Map<UUID, UUID> lastMsg = new HashMap<>();

    public ExtraCommands(DonutEco plugin) { this.plugin = plugin; }

    private PlayerData.Data data(UUID u) { return plugin.playerData().get(u); }

    private static boolean validName(String n) { return n.matches("[a-zA-Z0-9_-]{1,16}"); }

    private OfflinePlayer find(String name) {
        Player on = Bukkit.getPlayerExact(name);
        if (on != null) return on;
        OfflinePlayer off = Bukkit.getOfflinePlayerIfCached(name);
        return (off != null && plugin.playerData().has(off.getUniqueId())) ? off : null;
    }

    @Override
    public void run(String name, CommandSender s, String[] a) {
        if (ADMIN.contains(name) && !s.hasPermission("donuteco.admin")) {
            Util.send(s, "&cKamu tidak punya izin.");
            return;
        }
        if (name.equals("ac")) { ac(s, a); return; }
        if (name.equals("top")) { top(s, a); return; }
        if (name.equals("keyall")) { keyall(s, a); return; }
        if (!(s instanceof Player p)) { Util.send(s, "Hanya untuk pemain."); return; }
        switch (name) {
            case "sethome" -> setHome(p, a);
            case "home" -> home(p, a);
            case "delhome" -> delHome(p, a);
            case "homes" -> homes(p);
            case "spawn" -> spawn(p);
            case "setspawn" -> {
                plugin.serverData().setSpawn(p.getLocation());
                Util.send(p, "Spawn server diset di lokasimu.");
            }
            case "tpa" -> tpa(p, a, false);
            case "tpahere" -> tpa(p, a, true);
            case "tpaccept" -> plugin.teleports().accept(p);
            case "tpdeny" -> plugin.teleports().deny(p);
            case "back" -> back(p);
            case "warp" -> warp(p, a);
            case "warps" -> warps(p);
            case "setwarp" -> setWarp(p, a);
            case "delwarp" -> delWarp(p, a);
            case "rtp" -> plugin.teleports().rtp(p);
            case "daily" -> daily(p);
            case "playtime" -> playtime(p, a);
            case "stats" -> stats(p, a);
            case "kit" -> kit(p, a);
            case "msg" -> msg(p, a);
            case "r" -> reply(p, a);
            case "heal" -> {
                p.heal(1000);
                p.setFoodLevel(20);
                Util.send(p, "HP dan lapar dipulihkan.");
            }
            case "feed" -> {
                p.setFoodLevel(20);
                p.setSaturation(20f);
                Util.send(p, "Lapar dipulihkan.");
            }
            case "fly" -> {
                boolean on = !p.getAllowFlight();
                p.setAllowFlight(on);
                if (on) p.setFlying(true);
                Util.send(p, "Fly " + (on ? "&aaktif" : "&cnonaktif") + "&7.");
            }
            case "crate" -> crate(p, a);
            case "amethyst" -> amethyst(p, a);
            default -> {}
        }
    }

    // ---------- home
    private void setHome(Player p, String[] a) {
        String n = (a.length > 0 ? a[0] : "home").toLowerCase();
        if (!validName(n)) { Util.send(p, "&cNama home hanya huruf/angka/_/- (maks 16)."); return; }
        PlayerData.Data d = data(p.getUniqueId());
        int max = plugin.getConfig().getInt("homes.max", 3);
        if (!d.homes.containsKey(n) && !p.hasPermission("donuteco.homes.unlimited") && d.homes.size() >= max) {
            Util.send(p, "&cHome kamu sudah penuh (maks " + max + "). Hapus dengan &f/delhome&c.");
            return;
        }
        d.homes.put(n, p.getLocation());
        Util.send(p, "Home &f" + n + " &7disimpan.");
    }

    private void home(Player p, String[] a) {
        PlayerData.Data d = data(p.getUniqueId());
        String n;
        if (a.length > 0) n = a[0].toLowerCase();
        else if (d.homes.size() == 1) n = d.homes.keySet().iterator().next();
        else n = "home";
        Location l = d.homes.get(n);
        if (l == null) {
            Util.send(p, d.homes.isEmpty() ? "&cKamu belum punya home. Pakai &f/sethome&c."
                    : "&cHome tidak ditemukan. Home kamu: &f" + String.join(", ", d.homes.keySet()));
            return;
        }
        plugin.teleports().teleport(p, l, "home " + n);
    }

    private void delHome(Player p, String[] a) {
        String n = (a.length > 0 ? a[0] : "home").toLowerCase();
        if (data(p.getUniqueId()).homes.remove(n) != null) Util.send(p, "Home &f" + n + " &7dihapus.");
        else Util.send(p, "&cHome tidak ditemukan.");
    }

    private void homes(Player p) {
        PlayerData.Data d = data(p.getUniqueId());
        Util.send(p, d.homes.isEmpty() ? "Kamu belum punya home."
                : "Home kamu (&f" + d.homes.size() + "&7): &f" + String.join(", ", d.homes.keySet()));
    }

    // ---------- spawn / tpa / back / warp
    private void spawn(Player p) {
        Location l = plugin.serverData().spawn();
        if (l == null) l = p.getWorld().getSpawnLocation();
        plugin.teleports().teleport(p, l, "spawn");
    }

    private void tpa(Player p, String[] a, boolean here) {
        if (a.length < 1) { Util.send(p, "Gunakan /" + (here ? "tpahere" : "tpa") + " <player>"); return; }
        Player t = Bukkit.getPlayerExact(a[0]);
        if (t == null) { Util.send(p, "&cPemain tidak online."); return; }
        if (t.equals(p)) { Util.send(p, "&cTidak bisa ke diri sendiri."); return; }
        plugin.teleports().tpa(p, t, here);
    }

    private void back(Player p) {
        Location l = plugin.teleports().back(p.getUniqueId());
        if (l == null) { Util.send(p, "&cTidak ada lokasi sebelumnya."); return; }
        plugin.teleports().teleport(p, l, "lokasi sebelumnya");
    }

    private void warp(Player p, String[] a) {
        if (a.length < 1) { warps(p); return; }
        Location l = plugin.serverData().warps().get(a[0].toLowerCase());
        if (l == null) { Util.send(p, "&cWarp tidak ditemukan."); return; }
        plugin.teleports().teleport(p, l, "warp " + a[0].toLowerCase());
    }

    private void warps(Player p) {
        Set<String> w = plugin.serverData().warps().keySet();
        Util.send(p, w.isEmpty() ? "Belum ada warp." : "Warp: &f" + String.join(", ", w));
    }

    private void setWarp(Player p, String[] a) {
        if (a.length < 1 || !validName(a[0])) { Util.send(p, "Gunakan /setwarp <nama>"); return; }
        plugin.serverData().setWarp(a[0].toLowerCase(), p.getLocation());
        Util.send(p, "Warp &f" + a[0].toLowerCase() + " &7dibuat.");
    }

    private void delWarp(Player p, String[] a) {
        if (a.length < 1) { Util.send(p, "Gunakan /delwarp <nama>"); return; }
        Util.send(p, plugin.serverData().delWarp(a[0].toLowerCase()) ? "Warp dihapus." : "&cWarp tidak ditemukan.");
    }

    // ---------- daily / playtime / stats / top / kit
    private void daily(Player p) {
        PlayerData.Data d = data(p.getUniqueId());
        long now = System.currentTimeMillis();
        long day = 24L * 3_600_000L;
        long since = now - d.lastDaily;
        if (d.lastDaily > 0 && since < day) {
            Util.send(p, "&cDaily bisa diklaim lagi dalam &e" + Util.duration(day - since) + "&c.");
            return;
        }
        d.streak = (d.lastDaily > 0 && since < 2 * day) ? d.streak + 1 : 1;
        d.lastDaily = now;
        var cfg = plugin.getConfig();
        int capped = Math.min(d.streak, cfg.getInt("daily.max-streak", 7));
        double reward = cfg.getDouble("daily.base", 500) + (capped - 1) * cfg.getDouble("daily.streak-bonus", 250);
        plugin.economy().deposit(p.getUniqueId(), reward);
        Util.send(p, "Daily reward: &a" + Money.format(reward) + " &7(streak &e" + d.streak + " &7hari)");
    }

    private void playtime(Player p, String[] a) {
        OfflinePlayer t = a.length > 0 ? find(a[0]) : p;
        if (t == null) { Util.send(p, "&cPemain tidak ditemukan."); return; }
        Util.send(p, "Playtime &f" + (a.length > 0 ? a[0] : "kamu") + "&7: &e" + Util.duration(plugin.playerData().playtime(t.getUniqueId())));
    }

    private void stats(Player p, String[] a) {
        OfflinePlayer t = a.length > 0 ? find(a[0]) : p;
        if (t == null) { Util.send(p, "&cPemain tidak ditemukan."); return; }
        UUID u = t.getUniqueId();
        PlayerData.Data d = data(u);
        double kdr = d.deaths == 0 ? d.kills : d.kills / (double) d.deaths;
        Util.send(p, "&6&lStats &f" + d.name);
        p.sendMessage(Util.c("&8- &7Saldo: &a" + Money.format(plugin.economy().get(u))));
        p.sendMessage(Util.c("&8- &7Kills: &f" + d.kills + " &8| &7Deaths: &f" + d.deaths + " &8| &7KDR: &f" + String.format(Locale.US, "%.2f", kdr)));
        p.sendMessage(Util.c("&8- &7Playtime: &e" + Util.duration(plugin.playerData().playtime(u))));
    }

    private void top(CommandSender s, String[] a) {
        String t = a.length > 0 ? a[0].toLowerCase() : "money";
        switch (t) {
            case "kills" -> {
                Util.send(s, "&6&lTop Kills");
                int i = 1;
                for (Map.Entry<UUID, PlayerData.Data> e : plugin.playerData().topKills(10)) {
                    s.sendMessage(Util.c("&e#" + i++ + " &f" + e.getValue().name + " &8- &c" + e.getValue().kills));
                }
            }
            case "playtime" -> {
                Util.send(s, "&6&lTop Playtime");
                int i = 1;
                for (Map.Entry<UUID, PlayerData.Data> e : plugin.playerData().topPlaytime(10)) {
                    s.sendMessage(Util.c("&e#" + i++ + " &f" + e.getValue().name + " &8- &e" + Util.duration(plugin.playerData().playtime(e.getKey()))));
                }
            }
            default -> {
                Util.send(s, "&6&lTop Saldo");
                int i = 1;
                for (Map.Entry<UUID, Double> e : plugin.economy().top(10)) {
                    s.sendMessage(Util.c("&e#" + i++ + " &f" + plugin.economy().name(e.getKey()) + " &8- &a" + Money.format(e.getValue())));
                }
            }
        }
    }

    private void kit(Player p, String[] a) {
        ConfigurationSection kits = plugin.getConfig().getConfigurationSection("kits");
        if (kits == null || kits.getKeys(false).isEmpty()) { Util.send(p, "Belum ada kit."); return; }
        if (a.length == 0) { Util.send(p, "Kit: &f" + String.join(", ", kits.getKeys(false))); return; }
        String k = a[0].toLowerCase();
        if (!kits.contains(k + ".items")) { Util.send(p, "&cKit tidak ada."); return; }
        String perm = kits.getString(k + ".permission", "");
        if (!perm.isEmpty() && !p.hasPermission(perm)) { Util.send(p, "&cKamu tidak punya izin kit ini."); return; }
        PlayerData.Data d = data(p.getUniqueId());
        long now = System.currentTimeMillis();
        long cd = (long) (kits.getDouble(k + ".cooldown-hours", 24) * 3_600_000L);
        long left = d.kitUsed.getOrDefault(k, 0L) + cd - now;
        if (left > 0 && !p.hasPermission("donuteco.bypass.cooldown")) {
            Util.send(p, "&cKit &f" + k + " &cbisa diambil lagi dalam &e" + Util.duration(left) + "&c.");
            return;
        }
        for (Map<?, ?> m : kits.getMapList(k + ".items")) {
            Material mat = Material.matchMaterial(String.valueOf(m.get("material")));
            int amt = m.get("amount") instanceof Number n ? n.intValue() : 1;
            if (mat != null) Util.give(p, new ItemStack(mat, Math.max(1, amt)));
        }
        d.kitUsed.put(k, now);
        Util.send(p, "Kit &f" + k + " &7diterima!");
    }

    // ---------- chat pribadi
    private void msg(Player p, String[] a) {
        if (a.length < 2) { Util.send(p, "Gunakan /msg <player> <pesan>"); return; }
        Player t = Bukkit.getPlayerExact(a[0]);
        if (t == null) { Util.send(p, "&cPemain tidak online."); return; }
        sendPm(p, t, String.join(" ", Arrays.copyOfRange(a, 1, a.length)));
    }

    private void reply(Player p, String[] a) {
        if (a.length < 1) { Util.send(p, "Gunakan /r <pesan>"); return; }
        UUID last = lastMsg.get(p.getUniqueId());
        Player t = last == null ? null : Bukkit.getPlayer(last);
        if (t == null) { Util.send(p, "&cTidak ada yang bisa dibalas."); return; }
        sendPm(p, t, String.join(" ", a));
    }

    private void sendPm(Player from, Player to, String text) {
        from.sendMessage(Util.c("&8[&7Kamu &8-> &f" + to.getName() + "&8] ").append(Component.text(text, NamedTextColor.GRAY)));
        to.sendMessage(Util.c("&8[&f" + from.getName() + " &8-> &7Kamu&8] ").append(Component.text(text, NamedTextColor.GRAY)));
        lastMsg.put(from.getUniqueId(), to.getUniqueId());
        lastMsg.put(to.getUniqueId(), from.getUniqueId());
    }

    // ---------- crate, keyall, amethyst
    private void keyall(CommandSender s, String[] a) {
        if (a.length < 1) {
            Util.send(s, "Gunakan /keyall <crate> [jumlah]. Crate: &f" + String.join(", ", plugin.crates().types()));
            return;
        }
        String type = a[0].toLowerCase();
        if (!plugin.crates().exists(type)) {
            Util.send(s, "&cCrate tidak ada. Pilihan: &f" + String.join(", ", plugin.crates().types()));
            return;
        }
        int amt = 1;
        if (a.length > 1) {
            try { amt = Math.max(1, Math.min(64, Integer.parseInt(a[1]))); }
            catch (NumberFormatException ex) { Util.send(s, "&cJumlah tidak valid."); return; }
        }
        int n = 0;
        for (Player pl : Bukkit.getOnlinePlayers()) {
            plugin.crates().give(pl, type, amt);
            n++;
        }
        Bukkit.broadcast(Util.c(Util.PREFIX + "&d" + s.getName() + " &7membagikan &f" + amt + "x " + plugin.crates().keyName(type)
                + " &7ke semua pemain online! &8(&7" + n + " pemain&8)"));
    }

    private void crate(Player p, String[] a) {
        if (a.length == 0) {
            Util.send(p, "/crate set <tipe> | remove | give <player> <tipe> [jumlah] | list");
            return;
        }
        switch (a[0].toLowerCase()) {
            case "list" -> Util.send(p, "Crate: &f" + String.join(", ", plugin.crates().types()));
            case "set" -> {
                if (a.length < 2 || !plugin.crates().exists(a[1].toLowerCase())) {
                    Util.send(p, "&cTipe crate tidak ada. Pilihan: &f" + String.join(", ", plugin.crates().types()));
                    return;
                }
                Block b = p.getTargetBlockExact(6);
                if (b == null) { Util.send(p, "&cArahkan crosshair ke sebuah blok (maks 6 blok)."); return; }
                plugin.crates().set(b, a[1].toLowerCase());
                Util.send(p, "Blok itu sekarang crate &f" + a[1].toLowerCase() + "&7.");
            }
            case "remove" -> {
                Block b = p.getTargetBlockExact(6);
                Util.send(p, b != null && plugin.crates().remove(b) ? "Crate dihapus." : "&cItu bukan blok crate.");
            }
            case "give" -> {
                if (a.length < 3) { Util.send(p, "Gunakan /crate give <player> <tipe> [jumlah]"); return; }
                Player t = Bukkit.getPlayerExact(a[1]);
                String type = a[2].toLowerCase();
                if (t == null) { Util.send(p, "&cPemain tidak online."); return; }
                if (!plugin.crates().exists(type)) { Util.send(p, "&cTipe crate tidak ada."); return; }
                int amt = 1;
                if (a.length > 3) {
                    try { amt = Math.max(1, Math.min(64, Integer.parseInt(a[3]))); }
                    catch (NumberFormatException ex) { Util.send(p, "&cJumlah tidak valid."); return; }
                }
                plugin.crates().give(t, type, amt);
                Util.send(p, "Memberi &f" + amt + "x " + plugin.crates().keyName(type) + " &7ke &f" + t.getName() + "&7.");
            }
            default -> Util.send(p, "/crate set <tipe> | remove | give <player> <tipe> [jumlah] | list");
        }
    }

    private void amethyst(Player p, String[] a) {
        if (a.length < 2 || !a[0].equalsIgnoreCase("give")) {
            Util.send(p, "Gunakan /amethyst give <sword|pickaxe|axe|shovel|hoe|all> [player]");
            return;
        }
        Player t = a.length > 2 ? Bukkit.getPlayerExact(a[2]) : p;
        if (t == null) { Util.send(p, "&cPemain tidak online."); return; }
        if (a[1].equalsIgnoreCase("all")) {
            for (AmethystTools.Type ty : AmethystTools.Type.values()) Util.give(t, plugin.amethyst().create(ty));
            Util.send(p, "Satu set tool Amethyst diberikan ke &f" + t.getName() + "&7.");
            return;
        }
        AmethystTools.Type ty = AmethystTools.parse(a[1]);
        if (ty == null) { Util.send(p, "&cTool tidak dikenal."); return; }
        Util.give(t, plugin.amethyst().create(ty));
        Util.send(p, "Amethyst " + ty.label + " diberikan ke &f" + t.getName() + "&7.");
    }

    // ---------- anti cheat admin
    private void ac(CommandSender s, String[] a) {
        if (a.length == 0) { Util.send(s, "/ac alerts | info <player> | reset <player> | reload"); return; }
        switch (a[0].toLowerCase()) {
            case "alerts" -> {
                if (s instanceof Player p) plugin.antiCheat().toggleAlerts(p);
                else Util.send(s, "Hanya untuk pemain.");
            }
            case "info", "reset" -> {
                if (a.length < 2) { Util.send(s, "Gunakan /ac " + a[0] + " <player>"); return; }
                Player t = Bukkit.getPlayerExact(a[1]);
                if (t == null) { Util.send(s, "&cPemain tidak online."); return; }
                AntiCheat.State st = plugin.antiCheat().state(t);
                if (a[0].equalsIgnoreCase("reset")) {
                    st.vl.clear();
                    Util.send(s, "VL &f" + t.getName() + " &7direset.");
                    return;
                }
                Util.send(s, "VL &f" + t.getName() + "&7: " + (st.vl.values().stream().allMatch(v -> v == 0) ? "&abersih" : st.vl.toString()));
            }
            case "reload" -> {
                plugin.reload();
                Util.send(s, "Config di-reload.");
            }
            default -> Util.send(s, "/ac alerts | info <player> | reset <player> | reload");
        }
    }

    // ---------- tab complete
    @Override
    public List<String> complete(String name, CommandSender s, String[] a) {
        List<String> out = new ArrayList<>();
        switch (name) {
            case "home", "delhome" -> {
                if (a.length == 1 && s instanceof Player p) out.addAll(data(p.getUniqueId()).homes.keySet());
            }
            case "warp", "delwarp" -> {
                if (a.length == 1) out.addAll(plugin.serverData().warps().keySet());
            }
            case "tpa", "tpahere", "msg" -> {
                if (a.length == 1) for (Player p : Bukkit.getOnlinePlayers()) out.add(p.getName());
            }
            case "kit" -> {
                ConfigurationSection k = plugin.getConfig().getConfigurationSection("kits");
                if (a.length == 1 && k != null) out.addAll(k.getKeys(false));
            }
            case "top" -> {
                if (a.length == 1) out.addAll(List.of("money", "kills", "playtime"));
            }
            case "keyall" -> {
                if (a.length == 1) out.addAll(plugin.crates().types());
            }
            case "crate" -> {
                if (a.length == 1) out.addAll(List.of("set", "remove", "give", "list"));
                else if (a.length == 2 && a[0].equalsIgnoreCase("set")) out.addAll(plugin.crates().types());
                else if (a.length == 2 && a[0].equalsIgnoreCase("give")) for (Player p : Bukkit.getOnlinePlayers()) out.add(p.getName());
                else if (a.length == 3 && a[0].equalsIgnoreCase("give")) out.addAll(plugin.crates().types());
            }
            case "amethyst" -> {
                if (a.length == 1) out.add("give");
                else if (a.length == 2) {
                    for (AmethystTools.Type t : AmethystTools.Type.values()) out.add(t.name().toLowerCase());
                    out.add("all");
                } else if (a.length == 3) for (Player p : Bukkit.getOnlinePlayers()) out.add(p.getName());
            }
            case "ac" -> {
                if (a.length == 1) out.addAll(List.of("alerts", "info", "reset", "reload"));
                else if (a.length == 2) for (Player p : Bukkit.getOnlinePlayers()) out.add(p.getName());
            }
            default -> {}
        }
        String last = a.length == 0 ? "" : a[a.length - 1].toLowerCase();
        out.removeIf(x -> !x.toLowerCase().startsWith(last));
        return out;
    }
}
