package net.coglings.compat;

import java.util.List;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.ingredients.subtypes.ISubtypeInterpreter;
import mezz.jei.api.ingredients.subtypes.UidContext;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.ISubtypeRegistration;
import net.coglings.Coglings;
import net.coglings.ModRegistry;
import net.coglings.card.FilterPacket;
import net.coglings.client.PunchCardScreen;
import net.coglings.record.Records;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.network.PacketDistributor;

/** Only ever loaded by JEI itself. */
@JeiPlugin
public class JeiCompat implements IModPlugin {
    @Override public ResourceLocation getPluginUid() { return Coglings.id("jei"); }

    /** Each look is an entry of its own, with the recipe and page of all. What a Cogling remembers is not: any of them will do in a recipe. */
    @Override
    public void registerItemSubtypes(ISubtypeRegistration r) {
        r.registerSubtypeInterpreter(Records.RECORD.get(), MUSIC);
        r.registerSubtypeInterpreter(ModRegistry.COGLING_ITEM.get(), new ISubtypeInterpreter<ItemStack>() {
            @Override public Object getSubtypeData(ItemStack s, UidContext ctx) { return ctx == UidContext.Recipe ? null : s.get(ModRegistry.LOOK.get()); }
            @Override public String getLegacyStringSubtypeInfo(ItemStack s, UidContext ctx) { return ctx != UidContext.Recipe && s.has(ModRegistry.LOOK.get()) ? s.get(ModRegistry.LOOK.get()).getSerializedName() : ""; }
        });
    }

    /** Each record is an entry of its own, whatever is on it. In a recipe any will do. */
    private static final ISubtypeInterpreter<ItemStack> MUSIC = new ISubtypeInterpreter<>() {
        @Override public Object getSubtypeData(ItemStack s, UidContext ctx) { return ctx == UidContext.Recipe ? null : getLegacyStringSubtypeInfo(s, ctx); }
        @Override public String getLegacyStringSubtypeInfo(ItemStack s, UidContext ctx) {
            var song = s.get(net.minecraft.core.component.DataComponents.JUKEBOX_PLAYABLE);
            return ctx == UidContext.Recipe ? "" : s.has(Records.MELODY.get()) ? s.get(Records.MELODY.get()).id().toString() : song == null ? "" : song.song().key().location().toString();
        }
    };

    @Override
    public void registerRecipes(IRecipeRegistration r) {
        info(r, ModRegistry.COGLING_ITEM.get(), "cogling");
        info(r, ModRegistry.WINDING_DOCK_ITEM.get(), "winding_dock");
        info(r, ModRegistry.PUNCH_CARD.get(), "punch_card");
        info(r, ModRegistry.JOB_BOARD_ITEM.get(), "job_board");
        info(r, ModRegistry.CARD_RACK_ITEM.get(), "card_rack");
        info(r, ModRegistry.CUBBY_ITEM.get(), "cubby");
        info(r, ModRegistry.CREW_LEDGER.get(), "crew_ledger");
        info(r, ModRegistry.ORDER_PAD.get(), "order_pad");
        info(r, ModRegistry.BRASS_POLE_ITEM.get(), "brass_pole");
        for (net.coglings.Upgrade u : net.coglings.Upgrade.values()) info(r, u.item(), switch (u) { case JUKEBOX, WHISTLE, SEALS, TANK, BATTERY, ROSTER, KIT -> u.id; default -> "upgrade"; });
        info(r, Records.BLANK.get(), "blank_record");
        for (var s : r.getIngredientManager().getAllItemStacks()) if (s.is(Records.RECORD.get())) r.addIngredientInfo(s, mezz.jei.api.constants.VanillaTypes.ITEM_STACK, Component.translatable("create_coglings.jei.record"));
    }

    private static void info(IRecipeRegistration r, ItemLike i, String name) { r.addIngredientInfo(i, Component.translatable("create_coglings.jei." + name)); }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration r) {
        r.addGhostIngredientHandler(PunchCardScreen.class, new IGhostIngredientHandler<>() {
            @Override
            public <I> List<Target<I>> getTargetsTyped(PunchCardScreen screen, ITypedIngredient<I> dragged, boolean start) {
                if (!screen.getMenu().card().job().usesFilter || !(dragged.getIngredient() instanceof ItemStack)) return List.of();
                return List.of(new Target<>() {
                    @Override public Rect2i getArea() { return screen.filterArea(); }
                    @Override public void accept(I item) { PacketDistributor.sendToServer(new FilterPacket(screen.getMenu().containerId, ((ItemStack) item).copyWithCount(1))); }
                });
            }

            @Override public void onComplete() {}
        });
    }
}
