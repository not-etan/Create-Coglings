package net.coglings.entity.job;

import com.simibubi.create.content.logistics.filter.FilterItemStack;
import net.coglings.card.WorkCard;
import net.minecraft.world.item.ItemStack;

final class CardFilter {
    private CardFilter() {}

    /** Plain items, and Create's list, attribute and package filters. A filter item that was never set up lets everything through. */
    static FilterItemStack of(WorkCard card) {
        FilterItemStack f = FilterItemStack.of(card.filter());
        return f.isFilterItem() && f.item().isComponentsPatchEmpty() ? FilterItemStack.of(ItemStack.EMPTY) : f;
    }
}
