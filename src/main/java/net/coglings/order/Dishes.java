package net.coglings.order;

import java.util.List;
import net.coglings.Coglings;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.Level;

/** What belongs on a menu: whatever can be eaten or drunk, without what makes a guest ill. */
public final class Dishes {
    private Dishes() {}

    private static final TagKey<Item> ON = TagKey.create(Registries.ITEM, Coglings.id("on_menu")), OFF = TagKey.create(Registries.ITEM, Coglings.id("not_on_menu"));
    /** As much as one guest may order at a time. */
    public static final int MOST = 16;

    public static boolean is(ItemStack s) {
        if (s.isEmpty() || s.is(OFF)) return false;
        var food = s.get(DataComponents.FOOD);
        if (food != null && food.effects().stream().anyMatch(e -> e.effect().getEffect().value().getCategory() == MobEffectCategory.HARMFUL)) return false;
        PotionContents potion = s.get(DataComponents.POTION_CONTENTS);
        if (potion != null) {
            boolean any = false;
            for (var e : potion.getAllEffects()) {
                any = true;
                if (e.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) return false;
            }
            return any && s.getUseAnimation() == UseAnim.DRINK;
        }
        return food != null || s.getUseAnimation() == UseAnim.DRINK || s.is(ON);
    }

    /** What could be cooked right now, each of them at least once. */
    public static List<ItemStack> fresh(Level level, List<com.simibubi.create.content.logistics.BigItemStack> stock, int benches) {
        Cookbook book = Cookbook.of(level);
        return Plan.ideas(book, stock, benches).stream().filter(Dishes::is).limit(150).filter(s -> new Plan(book, stock, benches, s, 1).isGood()).toList();
    }
}
