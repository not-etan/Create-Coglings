package net.coglings.entity;

import java.util.UUID;
import javax.annotation.Nullable;
import net.coglings.Coglings;
import net.coglings.ModRegistry;
import net.coglings.ships.Ships;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ScaffoldingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

/**
 * Up and down where there are no stairs: ladders, scaffolding and the Brass Pole. The way finder treats each of them as a shaft with a node in every block,
 * and the body does what a player's does there: it rises while it "jumps" and sinks slowly otherwise. A pole is climbed slowly and slid down fast.
 */
public final class Climb {
    private Climb() {}

    /** What they go up and down on. Vines and the like are left out: they hang where nobody meant a way to be. */
    public static final TagKey<Block> CLIMBED = TagKey.create(Registries.BLOCK, Coglings.id("climbed"));
    private static final double UP = 0.1176, DOWN = -0.15, OFF = 0.12, POLE_UP = 0.09, POLE_SLIDE = -0.4;

    public static boolean is(BlockState s) { return s.is(CLIMBED); }
    public static boolean is(BlockGetter level, BlockPos p) { return level.getBlockState(p).is(CLIMBED); }

    /** Scaffolding is a floor for whoever stands on top of it, unlike a ladder. */
    public static boolean isFloor(BlockState s) { return s.getBlock() instanceof ScaffoldingBlock; }

    /**
     * Where it is, in the measure of the blocks it climbs. A ship keeps its blocks far from where they show, and the way along a deck is counted in those,
     * so on a ship's ladder everything has to be asked there: at the place where the Cogling itself is, there is only air. Null on land.
     */
    @Nullable
    private static Vec3 aboard(Cogling c) {
        UUID ship = c.travel().side();
        return ship == null ? null : Ships.aboard(c.level(), ship, c.position());
    }

    /** On a ship's scaffolding, with the way leading down through it. */
    static boolean sinksAboard(Cogling c) { return c.travel().side() != null && goesDown(c); }

    /** A deck is never exactly level, and a foot a hair under it would count for the block below. */
    private static BlockPos block(Vec3 onDeck) { return BlockPos.containing(onDeck.x, onDeck.y + 0.05, onDeck.z); }

    /** The block it is in: its ship's, when it is aboard. */
    static BlockPos blockOf(Cogling c) {
        Vec3 deck = aboard(c);
        return deck == null ? c.blockPosition() : block(deck);
    }

    /** The block at a place in the world that lies on its way: again its ship's, when it is aboard. */
    static BlockPos blockAt(Cogling c, Vec3 world) {
        UUID ship = c.travel().side();
        Vec3 deck = ship == null ? null : Ships.aboard(c.level(), ship, world);
        return deck == null ? BlockPos.containing(world) : block(deck);
    }

    /** In a shaft, or on the scaffolding that is one. */
    public static boolean isOn(Cogling c) {
        BlockPos p = blockOf(c);
        return is(c.level(), p) || !c.onGround() && is(c.level(), p.below());
    }

    /** Whether its way goes straight down from here, through what it stands on or hangs in. Scaffolding lets through only those who mean to go down. */
    static boolean goesDown(Cogling c) {
        Path path = c.getNavigation().getPath();
        if (path == null || path.isDone()) return false;
        Node next = path.getNextNode();
        Vec3 deck = aboard(c);
        BlockPos here = deck == null ? c.blockPosition() : block(deck);
        return next.x == here.getX() && next.z == here.getZ() && next.y < (deck == null ? c.getY() : deck.y) - 0.05 && (is(c.level(), here) || is(c.level(), here.below()));
    }

    /**
     * After the game has moved it. A Cogling takes a whole block in its stride and so never jumps, which is what lifts a player up a ladder:
     * here its way does that. While the next place on it is higher, it rises; down a ladder the game lets it sink by itself, and down a pole it goes faster than that.
     */
    static void move(Cogling c) {
        Vec3 deck = aboard(c), at = deck == null ? c.position() : deck;
        BlockPos here = deck == null ? c.blockPosition() : block(deck);
        BlockState in = c.level().getBlockState(here);
        boolean inside = is(in);
        if (!inside && (c.onGround() || !is(c.level(), here.below()))) return; // just over the top of a ladder it is still climbing
        Path path = c.getNavigation().getPath();
        if (path == null || path.isDone()) return;
        Node next = path.getNextNode();
        boolean pole = in.is(ModRegistry.BRASS_POLE.get());
        Vec3 v = deck == null ? c.getDeltaMovement() : Ships.turnedBack(c.level(), here, c.getDeltaMovement()); // as the deck sees it, like the way
        if (next.x == here.getX() && next.z == here.getZ()) {
            // straight up or down: in the air nothing steers, and the pace it came with would carry it out of the other side of a pole
            v = new Vec3(Mth.clamp((here.getX() + 0.5 - at.x) * 0.4, -OFF, OFF), v.y, Mth.clamp((here.getZ() + 0.5 - at.z) * 0.4, -OFF, OFF));
        } else if (!c.onGround()) {
            // off to the side: legs in the air push next to nothing, so it would bob at the rim of the floor it wants to step on
            double dx = next.x + 0.5 - at.x, dz = next.z + 0.5 - at.z, far = Math.sqrt(dx * dx + dz * dz);
            if (far > 0.05) v = new Vec3(dx / far * OFF, v.y, dz / far * OFF);
        }
        double dx = next.x + 0.5 - at.x, dz = next.z + 0.5 - at.z;
        if (inside && next.y > at.y + 0.01 && dx * dx + dz * dz < 2.5) v = new Vec3(v.x, pole ? POLE_UP : UP, v.z);
        else if (!inside) v = new Vec3(v.x, Math.max(v.y, at.y < next.y + 0.03 ? 0.04 : 0), v.z); // holds its height until there is floor under it
        else if (next.y < here.getY() && !c.onGround()) {
            // the game lifts any mob that stands in a ladder, whatever it wants: the way down has to say so
            v = new Vec3(v.x, Math.min(v.y, DOWN), v.z);
            if (pole && goesDown(c)) c.move(MoverType.SELF, deck == null ? new Vec3(0, POLE_SLIDE, 0) : Ships.turned(c.level(), here, new Vec3(0, POLE_SLIDE, 0))); // on top of what the game allows on anything climbable
        }
        c.setDeltaMovement(deck == null ? v : Ships.turned(c.level(), here, v));
    }
}
