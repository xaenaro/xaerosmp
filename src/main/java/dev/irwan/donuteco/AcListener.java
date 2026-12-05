package dev.irwan.donuteco;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.Waterlogged;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Shulker;
import org.bukkit.entity.Vehicle;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityToggleGlideEvent;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerAnimationType;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerRiptideEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerVelocityEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

import java.util.Locale;

public final class AcListener implements Listener {
    private final DonutEco plugin;
    private final AntiCheat ac;

    public AcListener(DonutEco plugin) {
        this.plugin = plugin;
        this.ac = plugin.antiCheat();
    }

    // ---------- grace (hindari false flag)
    @EventHandler
    public void onJoin(PlayerJoinEvent e) { ac.grace(e.getPlayer(), 3000); }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) { ac.remove(e.getPlayer()); }

    @EventHandler
    public void onTeleport(PlayerTeleportEvent e) {
        AntiCheat.State s = ac.state(e.getPlayer());
        s.reset();
        if (e.getTo() != null) s.lastSafe = e.getTo().clone();
        ac.grace(e.getPlayer(), 2000);
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) { ac.grace(e.getPlayer(), 2000); }

    @EventHandler
    public void onVelocity(PlayerVelocityEvent e) { ac.grace(e.getPlayer(), 1500); }

    @EventHandler
    public void onRiptide(PlayerRiptideEvent e) { ac.grace(e.getPlayer(), 4000); }

    @EventHandler
    public void onGlide(EntityToggleGlideEvent e) {
        if (e.getEntity() instanceof Player p) ac.grace(p, 3000);
    }

    @EventHandler
    public void onDamaged(EntityDamageEvent e) {
        if (e.getEntity() instanceof Player p) ac.grace(p, 1000);
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent e) {
        if (e.getItem() != null && e.getItem().getType() == Material.WIND_CHARGE) ac.grace(e.getPlayer(), 5000);
    }

    // ---------- helper
    private static boolean special(Location l) {
        World w = l.getWorld();
        int x = l.getBlockX();
        int z = l.getBlockZ();
        int[] ys = {Location.locToBlock(l.getY() - 0.3), l.getBlockY(), l.getBlockY() + 1};
        for (int y : ys) {
            Block b = w.getBlockAt(x, y, z);
            Material m = b.getType();
            if (b.isLiquid() || Tag.CLIMBABLE.isTagged(m) || m == Material.COBWEB || m == Material.POWDER_SNOW
                    || m == Material.BUBBLE_COLUMN || m == Material.SWEET_BERRY_BUSH || m == Material.HONEY_BLOCK) {
                return true;
            }
            if (b.getBlockData() instanceof Waterlogged wl && wl.isWaterlogged()) return true;
        }
        return false;
    }

    private boolean nearGround(Player p, Location l) {
        World w = l.getWorld();
        double[] offs = {-0.3, 0, 0.3};
        double[] dys = {-0.05, -0.5};
        for (double ox : offs) {
            for (double oz : offs) {
                for (double dy : dys) {
                    Block b = w.getBlockAt(Location.locToBlock(l.getX() + ox), Location.locToBlock(l.getY() + dy),
                            Location.locToBlock(l.getZ() + oz));
                    if (!b.isPassable()) {
                        Material m = b.getType();
                        if (m == Material.SLIME_BLOCK || Tag.BEDS.isTagged(m)) ac.grace(p, 3000);
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static boolean entityBelow(Player p) {
        for (Entity en : p.getNearbyEntities(0.8, 1.6, 0.8)) {
            if (en instanceof Vehicle || en instanceof Shulker) return true;
        }
        return false;
    }

    private double maxSpeed(Player p, Location to) {
        double max = ac.num("speed", "max-bps", 8.5);
        PotionEffect sp = p.getPotionEffect(PotionEffectType.SPEED);
        if (sp != null) max *= 1 + 0.2 * (sp.getAmplifier() + 1);
        max *= p.getWalkSpeed() / 0.2;
        Material under = to.getWorld().getBlockAt(to.getBlockX(), Location.locToBlock(to.getY() - 0.5), to.getBlockZ()).getType();
        if (Tag.ICE.isTagged(under)) max *= 1.8;
        return max;
    }

    private void setback(PlayerMoveEvent e, AntiCheat.State s, Location from, long now) {
        Location safe = s.lastSafe != null ? s.lastSafe.clone() : from.clone();
        safe.setYaw(e.getTo().getYaw());
        safe.setPitch(e.getTo().getPitch());
        e.setTo(safe);
        s.reset();
        s.graceUntil = now + 800;
    }

    // ---------- movement: timer, speed, fly
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent e) {
        Player p = e.getPlayer();
        Location from = e.getFrom();
        Location to = e.getTo();
        if (to == null || from.getWorld() != to.getWorld()) return;
        if (!ac.active(p)) return;
        AntiCheat.State s = ac.state(p);
        long now = System.currentTimeMillis();

        boolean exempt = now < s.graceUntil || p.isInsideVehicle() || p.isGliding() || p.isFlying()
                || p.getAllowFlight() || p.isRiptiding() || p.isSleeping() || p.isDead();
        if (exempt) {
            s.reset();
            return;
        }

        // timer: jumlah paket gerak per detik
        if (ac.enabled("timer")) {
            if (s.timerStart == 0) s.timerStart = now;
            s.moves++;
            long el = now - s.timerStart;
            if (el >= 5000) {
                double perSec = s.moves * 1000.0 / el;
                if (perSec > ac.num("timer", "max-per-second", 28)) {
                    ac.flag(p, "timer", String.format(Locale.US, "%.1f paket/s", perSec));
                }
                s.timerStart = now;
                s.moves = 0;
            }
        }

        boolean moved = from.getX() != to.getX() || from.getY() != to.getY() || from.getZ() != to.getZ();
        if (!moved) return;

        double dx = to.getX() - from.getX();
        double dz = to.getZ() - from.getZ();
        double dy = to.getY() - from.getY();
        double horiz = Math.sqrt(dx * dx + dz * dz);
        boolean ground = nearGround(p, to);
        boolean special = special(to);

        if (ground && !special) s.lastSafe = to.clone();

        // speed: rata-rata blok/detik
        if (now - s.lastMove > 500) {
            s.speedStart = 0;
            s.speedDist = 0;
        }
        s.lastMove = now;
        if (!special) {
            if (s.speedStart == 0) s.speedStart = now;
            s.speedDist += horiz;
            long el = now - s.speedStart;
            if (el >= 1000) {
                double bps = s.speedDist * 1000.0 / el;
                double max = maxSpeed(p, to);
                s.speedStart = now;
                s.speedDist = 0;
                if (ac.enabled("speed") && bps > max * 1.1) {
                    ac.flag(p, "speed", String.format(Locale.US, "%.1f b/s (maks %.1f)", bps, max));
                    setback(e, s, from, now);
                    return;
                }
            }
        }

        // fly: melayang / naik terus di udara
        if (!ground && !special) {
            PotionEffect lev = p.getPotionEffect(PotionEffectType.LEVITATION);
            boolean slowFall = p.hasPotionEffect(PotionEffectType.SLOW_FALLING);
            if (lev != null || slowFall) {
                s.hover = 0;
                s.rise = 0;
            } else {
                s.hover = dy > -0.03 ? s.hover + 1 : 0;
                s.rise = dy > 0 ? s.rise + 1 : 0;
                PotionEffect jb = p.getPotionEffect(PotionEffectType.JUMP_BOOST);
                int maxRise = 12 + (jb == null ? 0 : (jb.getAmplifier() + 1) * 4);
                int maxHover = (int) ac.num("fly", "max-hover", 12);
                if (ac.enabled("fly") && (s.hover > maxHover || s.rise > maxRise) && !entityBelow(p)) {
                    ac.flag(p, "fly", "hover=" + s.hover + " rise=" + s.rise);
                    setback(e, s, from, now);
                }
            }
        } else {
            s.hover = 0;
            s.rise = 0;
        }
    }

    // ---------- reach + killaura
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof Player p)) return;
        if (e.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK) return;
        if (!ac.active(p)) return;
        Entity target = e.getEntity();
        AntiCheat.State s = ac.state(p);
        long now = System.currentTimeMillis();

        Location eye = p.getEyeLocation();
        BoundingBox bb = target.getBoundingBox();
        double dx = Math.max(Math.max(bb.getMinX() - eye.getX(), 0), eye.getX() - bb.getMaxX());
        double dy = Math.max(Math.max(bb.getMinY() - eye.getY(), 0), eye.getY() - bb.getMaxY());
        double dz = Math.max(Math.max(bb.getMinZ() - eye.getZ(), 0), eye.getZ() - bb.getMaxZ());
        double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);

        double maxReach = ac.num("reach", "max-reach", 3.8) + Math.min(p.getPing(), 250) / 250.0 * 0.4;
        if (ac.enabled("reach") && dist > maxReach) {
            e.setCancelled(true);
            ac.flag(p, "reach", String.format(Locale.US, "%.2f blok", dist));
            return;
        }

        if (ac.enabled("killaura")) {
            Vector toTarget = bb.getCenter().subtract(eye.toVector());
            if (toTarget.lengthSquared() > 4.0) {
                double angle = Math.toDegrees(eye.getDirection().angle(toTarget));
                if (angle > ac.num("killaura", "max-angle", 90)) {
                    e.setCancelled(true);
                    ac.flag(p, "killaura", "sudut " + (int) angle + "°");
                    return;
                }
            }
            s.targets.put(target.getUniqueId(), now);
            s.targets.values().removeIf(t -> now - t > 500);
            if (s.targets.size() >= (int) ac.num("killaura", "max-targets", 3)) {
                e.setCancelled(true);
                ac.flag(p, "killaura", "multi-target " + s.targets.size());
            }
        }
    }

    // ---------- autoclicker
    @EventHandler
    public void onSwing(PlayerAnimationEvent e) {
        if (e.getAnimationType() != PlayerAnimationType.ARM_SWING) return;
        Player p = e.getPlayer();
        if (!ac.active(p) || !ac.enabled("autoclicker")) return;
        AntiCheat.State s = ac.state(p);
        long now = System.currentTimeMillis();
        if (s.clickStart == 0) s.clickStart = now;
        s.clicks++;
        long el = now - s.clickStart;
        if (el >= 1000) {
            double cps = s.clicks * 1000.0 / el;
            if (cps > ac.num("autoclicker", "max-cps", 25)) {
                ac.flag(p, "autoclicker", String.format(Locale.US, "%.1f CPS", cps));
            }
            s.clickStart = now;
            s.clicks = 0;
        }
    }

    // ---------- nuker
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        Player p = e.getPlayer();
        if (!ac.active(p) || !ac.enabled("nuker")) return;
        if (e.getBlock().getBreakSpeed(p) >= 1.0f) return; // block instan-hancur dilewati
        AntiCheat.State s = ac.state(p);
        long now = System.currentTimeMillis();
        if (now - s.breakStart >= 1000) {
            s.breakStart = now;
            s.broken = 0;
        }
        s.broken++;
        if (s.broken > (int) ac.num("nuker", "max-per-second", 8)) {
            e.setCancelled(true);
            ac.flag(p, "nuker", s.broken + " blok/detik");
        }
    }
}
