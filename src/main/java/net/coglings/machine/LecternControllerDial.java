package net.coglings.machine;

import com.simibubi.create.content.redstone.link.RedstoneLinkNetworkHandler.Frequency;
import com.simibubi.create.content.redstone.link.controller.LecternControllerBlockEntity;
import com.simibubi.create.content.redstone.link.controller.LinkedControllerItem;
import com.simibubi.create.content.redstone.link.controller.LinkedControllerServerHandler;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.createmod.catnip.data.Couple;
import net.createmod.catnip.data.IntAttached;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Create's Linked Controller on a lectern. The setting is the set of its six buttons that are down, one bit each: forward, back, left, right, jump, sneak.
 * Presses go the same way as a player's: Create lets each run out after 30 ticks, so nothing can get stuck.
 */
final class LecternControllerDial implements HeldKeys.KeyDial {
    private static final int BUTTONS = 6;
    private static final String[] NAMES = {"key.forward", "key.back", "key.left", "key.right", "key.jump", "key.sneak"};

    @Nullable private static LecternControllerBlockEntity lectern(Level level, BlockPos pos) { return level.getBlockEntity(pos) instanceof LecternControllerBlockEntity be ? be : null; }

    @Override public boolean handles(Level level, BlockPos pos, BlockState state, @Nullable BlockEntity be) { return be instanceof LecternControllerBlockEntity; }
    @Override public boolean isHeld(Level level, BlockPos pos) { return lectern(level, pos) instanceof LecternControllerBlockEntity be && be.hasUser(); }

    /** What the player at this lectern presses right now. A button without a frequency sends nothing, so it doesn't count. */
    @Override
    @SuppressWarnings({"unchecked", "rawtypes"}) // Create keeps the kind of entry to itself
    public Setting show(Level level, BlockPos pos, Direction side, Player player) {
        LecternControllerBlockEntity be = lectern(level, pos);
        if (be == null) return null;
        if (!be.isUsedBy(player)) return Setting.OFF;
        Collection<IntAttached<Couple<Frequency>>> pressed = (Collection) ((Map) LinkedControllerServerHandler.receivedInputs.get(level)).getOrDefault(player.getUUID(), List.of());
        int mask = 0;
        for (int i = 0; i < BUTTONS; i++) {
            Couple<Frequency> f = LinkedControllerItem.toFrequency(be.getController(), i);
            if (!isEmpty(f)) for (IntAttached<Couple<Frequency>> p : pressed) if (p.getFirst() > 0 && p.getSecond().equals(f)) mask |= 1 << i;
        }
        return Setting.of(mask);
    }

    private static boolean isEmpty(Couple<Frequency> f) { return f.both(x -> x.getStack().isEmpty()); }

    private static List<Couple<Frequency>> frequencies(LecternControllerBlockEntity be, int mask) {
        List<Couple<Frequency>> l = new ArrayList<>();
        ItemStack controller = be.getController();
        for (int i = 0; i < BUTTONS; i++) if ((mask & 1 << i) != 0) {
            Couple<Frequency> f = LinkedControllerItem.toFrequency(controller, i);
            if (!isEmpty(f)) l.add(f);
        }
        return l;
    }

    @Override
    public void down(ServerLevel level, BlockPos pos, int keys, UUID worker) {
        LecternControllerBlockEntity be = lectern(level, pos);
        if (be != null) LinkedControllerServerHandler.receivePressed(level, pos, worker, frequencies(be, keys), true);
    }

    @Override public void renew(ServerLevel level, BlockPos pos, int keys, UUID worker) { down(level, pos, keys, worker); }

    @Override
    public void change(ServerLevel level, BlockPos pos, int from, int to, UUID worker) {
        up(level, pos, from & ~to, worker);
        down(level, pos, to, worker);
    }

    @Override
    public void up(ServerLevel level, BlockPos pos, int keys, UUID worker) {
        LecternControllerBlockEntity be = lectern(level, pos);
        if (be != null) LinkedControllerServerHandler.receivePressed(level, pos, worker, frequencies(be, keys), false);
    }

    @Override
    public Component describe(Setting s) {
        List<Component> l = new ArrayList<>();
        for (int i = 0; i < BUTTONS; i++) if ((s.value() & 1 << i) != 0) l.add(Component.translatable(NAMES[i]));
        return HeldKeys.words(l);
    }
}
