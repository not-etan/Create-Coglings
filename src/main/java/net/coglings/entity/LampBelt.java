package net.coglings.entity;

import net.coglings.Coglings;
import net.coglings.CoglingsConfig;
import net.coglings.Upgrade;
import net.coglings.card.Job;
import net.coglings.card.WorkCard;
import net.coglings.card.WorkPoint;
import net.coglings.machine.Touch;
import net.coglings.ships.Ships;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;

/** A Lamp Belt: on a route and on patrol it puts up a torch wherever its way is dark. The torches are on the belt, not in its arms. Server side. */
public final class LampBelt {
    public static final int ROOM = 32;
    private static final int DARK = 3, FEW = ROOM / 2, REFILL = 40;
    private static final TagKey<Item> LIGHTS = TagKey.create(Registries.ITEM, Coglings.id("lamp_belt"));
    private final Cogling c;
    private ItemStack lights = ItemStack.EMPTY;

    LampBelt(Cogling c) { this.c = c; }

    public static boolean isLight(ItemStack s) { return s.is(LIGHTS) && s.getItem() instanceof BlockItem; }

    public ItemStack lights() { return lights; }

    void set(ItemStack s) {
        lights = s;
        c.showLights(s.getCount());
    }

    private boolean takes(ItemStack s) { return isLight(s) && (lights.isEmpty() || ItemStack.isSameItemSameComponents(lights, s) && lights.getCount() < ROOM); }

    /** As many as fit, out of this stack. */
    private void add(ItemStack from, int most) {
        int n = Math.min(Math.min(most, from.getCount()), ROOM - lights.getCount());
        set(from.copyWithCount(lights.getCount() + n));
        from.shrink(n);
    }

    /** From a player's hand. Another sort of torch takes the place of the one before. False when it has enough. */
    boolean put(Player p, ItemStack held) {
        if (!lights.isEmpty() && !ItemStack.isSameItemSameComponents(lights, held)) {
            ItemStack old = lights;
            set(ItemStack.EMPTY);
            p.getInventory().placeItemBackInInventory(old);
        }
        if (!takes(held)) return false;
        add(p.hasInfiniteMaterials() ? held.copy() : held, ROOM);
        c.playSound(SoundEvents.WOOD_PLACE, 0.6F, 1.3F);
        p.displayClientMessage(Component.translatable("create_coglings.belt.filled", c.getDisplayName(), lights.getCount(), ROOM).withStyle(ChatFormatting.GREEN), true);
        return true;
    }

    /** Whether a card has it go anywhere with its lights. */
    private static boolean travels(WorkCard card) { return card.job() == Job.GUARD || card.job() == Job.ROUTE && card.isWalked(); }

    /** Now and then, in any tick in which it works: from a chest on its card that it comes past. */
    void refill(WorkCard card) {
        if ((c.tickCount + c.getId()) % REFILL != 0 || !c.has(Upgrade.LAMPS) || lights.getCount() > FEW || !travels(card)) return;
        ItemStack theirs = lights.isEmpty() ? Toolbox.find(c, LampBelt::isLight, 1) : Toolbox.find(c, this::takes, 1);
        if (!theirs.isEmpty()) {
            int n = Toolbox.pass(c, theirs, ROOM - lights.getCount());
            set(theirs.copyWithCount(lights.getCount() + n));
            return;
        }
        double r = CoglingsConfig.TOSS.get();
        for (WorkPoint p : card.points()) {
            if (!p.isHere(c.level()) || Ships.centre(c.level(), p.pos()).distanceToSqr(c.position()) > r * r || !(c.port(p) instanceof ItemPort port)) continue;
            for (int i = 0; i < port.slots() && lights.getCount() < ROOM; i++) {
                if (!takes(port.peek(i, 1))) continue;
                ItemStack got = port.take(i, ROOM - lights.getCount());
                if (got.isEmpty()) continue;
                c.toss(p.pos(), got.copyWithCount(1), true);
                add(got, ROOM);
                if (!got.isEmpty()) c.spawnAtLocation(got);
            }
            if (lights.getCount() > FEW) return;
        }
    }

    /** Every tick on its way: once a second it looks whether it is dark here, by day as well, for the night comes. Beside the way if there is room, so that nobody has to walk through them. */
    public void light() {
        if (lights.isEmpty() || (c.tickCount + c.getId()) % 20 != 0 || !c.has(Upgrade.LAMPS) || !c.onGround() || Ships.under(c) != null) return;
        ServerLevel l = (ServerLevel) c.level();
        BlockPos p = c.blockPosition();
        if (l.getBrightness(LightLayer.BLOCK, p) > DARK) return;
        Direction side = Direction.fromYRot(c.getYRot()).getClockWise();
        for (BlockPos at : new BlockPos[] {p.relative(side), p.relative(side.getOpposite()), p}) for (int dy : at == p ? new int[] {0} : new int[] {0, 1, -1}) {
            BlockPos q = at.above(dy);
            if (!place(c, q, lights)) continue;
            lights.shrink(1);
            set(lights);
            return;
        }
    }

    /** As if a player had put it there, so land claims have their say. False when it can't stand there or nobody may. The stack stays as it is. */
    static boolean place(Cogling c, BlockPos p, ItemStack light) {
        ServerLevel l = (ServerLevel) c.level();
        if (!(light.getItem() instanceof BlockItem i) || !l.getBlockState(p).isAir()) return false;
        BlockState torch = i.getBlock().defaultBlockState();
        if (!torch.canSurvive(l, p) || !l.mayInteract(c.hands(), p) || !Touch.allowed(l, p.below(), Direction.UP, c.hands())) return false;
        BlockSnapshot before = BlockSnapshot.create(l.dimension(), l, p);
        l.setBlock(p, torch, Block.UPDATE_ALL);
        if (EventHooks.onBlockPlace(c.hands(), before, Direction.UP)) {
            l.restoringBlockSnapshots = true;
            before.restore(Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
            l.restoringBlockSnapshots = false;
            return false;
        }
        c.act(p);
        l.playSound(null, p, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.7F, 0.9F);
        return true;
    }
}
