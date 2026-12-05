package dev.irwan.donuteco;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;

/** Tool Amethyst: bisa di-craft pakai Amethyst Block + Stick, atau didapat dari crate / admin. */
public final class AmethystTools {
    public enum Type {
        SWORD(Material.DIAMOND_SWORD, "Sword"),
        PICKAXE(Material.DIAMOND_PICKAXE, "Pickaxe"),
        AXE(Material.DIAMOND_AXE, "Axe"),
        SHOVEL(Material.DIAMOND_SHOVEL, "Shovel"),
        HOE(Material.DIAMOND_HOE, "Hoe");

        public final Material material;
        public final String label;

        Type(Material material, String label) {
            this.material = material;
            this.label = label;
        }
    }

    private final DonutEco plugin;
    private final NamespacedKey toolKey;

    public AmethystTools(DonutEco plugin) {
        this.plugin = plugin;
        this.toolKey = new NamespacedKey(plugin, "amethyst_tool");
    }

    public ItemStack create(Type t) {
        ItemStack it = new ItemStack(t.material);
        ItemMeta m = it.getItemMeta();
        m.displayName(Util.c("&d&lAmethyst " + t.label));
        List<Component> lore = new ArrayList<>();
        lore.add(Util.c("&7Ditempa dari kristal amethyst murni"));
        lore.add(Component.empty());
        lore.add(Util.c("&5Tool Amethyst &8| &dXaero SMP"));
        m.lore(lore);
        switch (t) {
            case SWORD -> {
                m.addEnchant(Enchantment.SHARPNESS, 5, true);
                m.addEnchant(Enchantment.LOOTING, 3, true);
            }
            case PICKAXE -> {
                m.addEnchant(Enchantment.EFFICIENCY, 5, true);
                m.addEnchant(Enchantment.FORTUNE, 3, true);
            }
            default -> m.addEnchant(Enchantment.EFFICIENCY, 5, true);
        }
        m.addEnchant(Enchantment.UNBREAKING, 3, true);
        m.addEnchant(Enchantment.MENDING, 1, true);
        m.setEnchantmentGlintOverride(true);
        m.getPersistentDataContainer().set(toolKey, PersistentDataType.STRING, t.name());
        it.setItemMeta(m);
        return it;
    }

    public static Type parse(String s) {
        try {
            return Type.valueOf(s.toUpperCase());
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private NamespacedKey recipeKey(Type t) {
        return new NamespacedKey(plugin, "amethyst_" + t.name().toLowerCase());
    }

    public void registerRecipes() {
        for (Type t : Type.values()) {
            ShapedRecipe r = new ShapedRecipe(recipeKey(t), create(t));
            switch (t) {
                case SWORD -> r.shape("A", "A", "S");
                case PICKAXE -> r.shape("AAA", " S ", " S ");
                case AXE -> r.shape("AA", "AS", " S");
                case SHOVEL -> r.shape("A", "S", "S");
                case HOE -> r.shape("AA", " S", " S");
            }
            r.setIngredient('A', Material.AMETHYST_BLOCK);
            r.setIngredient('S', Material.STICK);
            Bukkit.addRecipe(r);
        }
    }

    public void unregisterRecipes() {
        for (Type t : Type.values()) Bukkit.removeRecipe(recipeKey(t));
    }
}
