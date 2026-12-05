package dev.irwan.donuteco;

import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Collection;
import java.util.List;

public final class DonutEco extends JavaPlugin implements Listener {
    private EconomyManager economy;
    private ShopManager shop;
    private AuctionManager auctions;
    private OrderManager orders;
    private XaeroBoard board;
    private PlayerData playerData;
    private ServerData serverData;
    private Teleports teleports;
    private Combat combat;
    private AntiCheat antiCheat;
    private AmethystTools amethyst;
    private Crates crates;
    private ClientScan clientScan;
    private AntiEsp antiEsp;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        economy = new EconomyManager(this);
        economy.load();
        shop = new ShopManager(this);
        shop.load();
        auctions = new AuctionManager(this);
        auctions.load();
        orders = new OrderManager(this);
        orders.load();
        playerData = new PlayerData(this);
        playerData.load();
        serverData = new ServerData(this);
        serverData.load();
        teleports = new Teleports(this);
        combat = new Combat(this);
        antiCheat = new AntiCheat(this);
        antiCheat.startDecay();
        amethyst = new AmethystTools(this);
        amethyst.registerRecipes();
        crates = new Crates(this);
        crates.load();
        board = new XaeroBoard(this);
        board.start();
        clientScan = new ClientScan(this);
        antiEsp = new AntiEsp(this);
        antiEsp.start();

        Commands eco = new Commands(this);
        ExtraCommands extra = new ExtraCommands(this);
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            var r = event.registrar();
            reg(r, eco, "bal", "Cek saldo", List.of("balance", "money"));
            reg(r, eco, "pay", "Kirim uang", List.of());
            reg(r, eco, "baltop", "Leaderboard uang", List.of());
            reg(r, eco, "eco", "Admin ekonomi", List.of());
            reg(r, eco, "shop", "Buka shop", List.of());
            reg(r, eco, "sell", "Jual item", List.of());
            reg(r, eco, "orders", "Buy orders", List.of("order"));
            reg(r, eco, "sb", "Toggle scoreboard", List.of("scoreboard"));
            reg(r, eco, "ah", "Auction house", List.of("auctionhouse", "auction"));

            reg(r, extra, "sethome", "Set home", List.of());
            reg(r, extra, "home", "Teleport ke home", List.of());
            reg(r, extra, "delhome", "Hapus home", List.of());
            reg(r, extra, "homes", "Daftar home", List.of());
            reg(r, extra, "spawn", "Teleport ke spawn", List.of());
            reg(r, extra, "setspawn", "Set spawn", List.of());
            reg(r, extra, "tpa", "Minta teleport", List.of());
            reg(r, extra, "tpahere", "Minta pemain teleport ke kamu", List.of());
            reg(r, extra, "tpaccept", "Terima teleport", List.of("tpyes"));
            reg(r, extra, "tpdeny", "Tolak teleport", List.of("tpno"));
            reg(r, extra, "back", "Kembali ke lokasi sebelumnya", List.of());
            reg(r, extra, "warp", "Teleport ke warp", List.of());
            reg(r, extra, "warps", "Daftar warp", List.of());
            reg(r, extra, "setwarp", "Buat warp", List.of());
            reg(r, extra, "delwarp", "Hapus warp", List.of());
            reg(r, extra, "rtp", "Teleport acak", List.of("wild"));
            reg(r, extra, "daily", "Hadiah harian", List.of("reward"));
            reg(r, extra, "playtime", "Waktu bermain", List.of("pt"));
            reg(r, extra, "stats", "Statistik pemain", List.of());
            reg(r, extra, "top", "Leaderboard (money/kills/playtime)", List.of("leaderboard"));
            reg(r, extra, "kit", "Ambil kit", List.of());
            reg(r, extra, "msg", "Chat pribadi", List.of("tell", "w"));
            reg(r, extra, "r", "Balas chat pribadi", List.of("reply"));
            reg(r, extra, "heal", "Pulihkan HP", List.of());
            reg(r, extra, "feed", "Pulihkan lapar", List.of());
            reg(r, extra, "fly", "Toggle fly", List.of());
            reg(r, extra, "keyall", "Bagikan kunci crate ke semua pemain", List.of());
            reg(r, extra, "crate", "Admin crate", List.of());
            reg(r, extra, "amethyst", "Beri tool amethyst", List.of());
            reg(r, extra, "ac", "Admin anti cheat", List.of());
        });

        var pm = getServer().getPluginManager();
        pm.registerEvents(new MenuListener(), this);
        pm.registerEvents(this, this);
        pm.registerEvents(new FeatureListener(this), this);
        pm.registerEvents(new AcListener(this), this);
        pm.registerEvents(crates, this);
        pm.registerEvents(clientScan, this);

        getServer().getScheduler().runTaskTimer(this, this::saveAll, 6000L, 6000L);
        getLogger().info("Xaero SMP aktif.");
    }

    private void saveAll() {
        economy.save();
        auctions.save();
        orders.save();
        playerData.save();
    }

    @Override
    public void onDisable() {
        if (economy != null) saveAll();
        if (amethyst != null) amethyst.unregisterRecipes();
        if (clientScan != null) clientScan.shutdown();
        if (antiEsp != null) antiEsp.shutdown();
    }

    private void reg(io.papermc.paper.command.brigadier.Commands registrar, Cmd logic,
                     String name, String desc, List<String> aliases) {
        registrar.register(name, desc, aliases, new BasicCommand() {
            @Override
            public void execute(CommandSourceStack stack, String[] args) {
                logic.run(name, stack.getSender(), args);
            }

            @Override
            public Collection<String> suggest(CommandSourceStack stack, String[] args) {
                return logic.complete(name, stack.getSender(), args);
            }
        });
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        economy.touch(e.getPlayer());
        getServer().getScheduler().runTaskLater(this, () -> board.update(e.getPlayer()), 10L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        board.remove(e.getPlayer());
    }

    public void reload() {
        reloadConfig();
        shop.load();
    }

    public EconomyManager economy() { return economy; }
    public ShopManager shop() { return shop; }
    public AuctionManager auctions() { return auctions; }
    public OrderManager orders() { return orders; }
    public XaeroBoard board() { return board; }
    public PlayerData playerData() { return playerData; }
    public ServerData serverData() { return serverData; }
    public Teleports teleports() { return teleports; }
    public Combat combat() { return combat; }
    public AntiCheat antiCheat() { return antiCheat; }
    public AmethystTools amethyst() { return amethyst; }
    public Crates crates() { return crates; }
}
