package net.coglings.entity.job;

import com.simibubi.create.content.logistics.box.PackageItem;
import javax.annotation.Nullable;
import net.coglings.entity.Cogling;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;

/** Where a package wants to go: to the container with its address on a sign, or to the player whose name is the address. */
final class Mail {
    private Mail() {}

    /** What a sign on this container says, or nothing. Written as for a Packager: all lines together, front or back. */
    static String address(Level level, BlockPos pos) {
        String s = signs(level, pos);
        BlockState state = level.getBlockState(pos);
        if (s.isEmpty() && state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) s = signs(level, pos.relative(ChestBlock.getConnectedDirection(state)));
        return s;
    }

    private static String signs(Level level, BlockPos pos) {
        for (Direction d : Direction.values()) {
            if (d == Direction.DOWN || !(level.getBlockEntity(pos.relative(d)) instanceof SignBlockEntity sign)) continue;
            if (sign.getBlockState().getBlock() instanceof WallSignBlock ? sign.getBlockState().getValue(WallSignBlock.FACING) != d : d != Direction.UP) continue; // it belongs to the next one
            for (boolean front : new boolean[]{true, false}) {
                StringBuilder all = new StringBuilder();
                for (Component line : sign.getText(front).getMessages(false)) if (!line.getString().isBlank()) all.append(all.isEmpty() ? "" : " ").append(line.getString().trim());
                if (!all.isEmpty()) return all.toString();
            }
        }
        return "";
    }

    /** 1 if the package belongs there, 0 if the place has no address, -1 if it has another one. */
    static int fits(Level level, BlockPos pos, ItemStack box) {
        String there = address(level, pos);
        return there.isEmpty() ? 0 : !PackageItem.getAddress(box).isBlank() && PackageItem.matchAddress(box, there) ? 1 : -1;
    }

    /** The player a package is for, if they are near enough to the place it comes from. */
    @Nullable
    static ServerPlayer reader(Cogling c, ItemStack box, @Nullable BlockPos from) {
        if (!PackageItem.isPackage(box) || c.level().getServer() == null) return null;
        String name = PackageItem.getAddress(box).trim();
        if (name.isEmpty()) return null;
        ServerPlayer p = c.level().getServer().getPlayerList().getPlayerByName(name);
        if (p == null || p.level() != c.level() || !p.isAlive() || p.isSpectator()) return null;
        return isWithin(c, p, from) || Glider.reaches(c, p) ? p : null;
    }

    /** Within its work range, seen from where the package comes from. */
    static boolean isWithin(Cogling c, ServerPlayer p, @Nullable BlockPos from) {
        double r = Math.max(1, c.workRange() - 2);
        return (from == null ? p.distanceToSqr(c) : p.distanceToSqr(net.coglings.ships.Ships.centre(c.level(), from))) <= r * r;
    }
}
