package net.coglings.entity;

import net.coglings.CoglingsConfig;
import net.coglings.Look;
import net.coglings.Upgrade;
import net.coglings.ships.Ships;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.phys.Vec3;

/**
 * With Sealed Joints: swimming, in every direction, with the winding key for a propeller. Without a way to go it hovers where it is, and one that has run down floats up.
 * Both sides know whether it swims; the server moves it. Aboard a ship nobody swims, whatever the water outside says.
 */
public final class Swim {
    /** How deep it has to be to begin, and to go on: puddles are waded through. */
    private static final double DEEP = 0.6, SHALLOW = 0.3;
    /** Ground speed is this much more than what is pushed each tick, from the friction of the ground. */
    private static final double FRICTION = 0.454;
    private final Cogling c;
    private boolean afloat;
    /** Server: where it is pushing to this tick, blocks per tick, and how high it wants to be. */
    private Vec3 heading = Vec3.ZERO;
    private double wantedY = Double.NEGATIVE_INFINITY;
    /** Client: how fast it goes, and how steeply up, both smoothed. */
    private float way, wayO, rise, riseO;
    /** Client: how far it has lain down on its back, how long it has been still at the top, and until when it spouts. */
    private float lounge, loungeO, waterline = 0.74F;
    private int still, spout;
    private static final int LIES_DOWN = 30, SPOUT = 26, NEXT_SPOUT = 50;
    /** When somebody may spout again: one at a time. */
    private static long nextSpout;

    Swim(Cogling c) { this.c = c; }

    public boolean isAfloat() { return afloat; }

    /** Before it moves. */
    void look() {
        afloat = c.has(Upgrade.SEALS) && c.isInWater() && !c.isPassenger() && c.getFluidHeight(FluidTags.WATER) > (afloat ? SHALLOW : DEEP) && (c.level().isClientSide || c.aboard().ship() == null) && (Ships.under(c) == null || c.aboard().dive().isOut());
        if (!afloat) heading = Vec3.ZERO;
    }

    /** Blocks per tick: as fast as it walks. */
    private double speed() {
        double v = c.getAttributeValue(Attributes.MOVEMENT_SPEED);
        return v * v / FRICTION * CoglingsConfig.SWIM_SPEED.get();
    }

    /** Heads and shoulders out of the water where it meets the air; a paddle boat a little more. */
    private double lift(double x, double y, double z) {
        BlockPos p = BlockPos.containing(x, y + 0.05, z);
        return isWater(p) && c.level().getBlockState(p.above()).isAir() ? c.look() == Look.PADDLER ? 0.25 : 0.15 : 0;
    }

    private boolean isWater(BlockPos p) { return c.level().getFluidState(p).is(FluidTags.WATER); }

    void move() {
        Vec3 v = c.getDeltaMovement();
        if (c.tension() <= 0) { // like a cork, until its head is out
            double up = lift(c.getX(), c.getY(), c.getZ()) > 0 ? Mth.clamp((Mth.floor(c.getY() + 0.05) + 0.15 - c.getY()) * 0.2, -0.03, 0.03) : 0.04;
            v = new Vec3(v.x * 0.9, Mth.lerp(0.1, v.y, up), v.z * 0.9);
        } else if (heading == Vec3.ZERO) v = v.scale(0.7);
        else {
            v = v.lerp(heading, 0.25);
            if (c.tickCount % 40 == 0) c.award("swim");
        }
        c.setDeltaMovement(v);
        c.move(MoverType.SELF, v);
        boolean ashore = c.horizontalCollision && wantedY > c.getY() + 0.1 && !isWater(BlockPos.containing(c.getX(), c.getY() + 1.05, c.getZ()));
        c.setDeltaMovement(ashore ? new Vec3(heading.x, 0.42, heading.z) : c.getDeltaMovement()); // up the bank
        c.fallDistance = 0;
    }

    // ------------------------------------------------------------------------------------------------ client side

    void animate() {
        wayO = way;
        riseO = rise;
        double x = c.getX() - c.xo, y = c.getY() - c.yo, z = c.getZ() - c.zo, flat = Math.sqrt(x * x + z * z), all = Math.sqrt(flat * flat + y * y);
        way += ((afloat ? (float) Math.min(1, all / 0.12) : 0) - way) * 0.15F;
        rise += ((afloat && all > 0.02 ? (float) Mth.atan2(y, flat) : 0) - rise) * 0.15F;
        rest();
        if (!afloat || c.wound() <= 0 || way < 0.4F || c.tickCount % 3 != 0) return;
        double yaw = c.yBodyRot * Mth.DEG_TO_RAD;
        var p = c.getX() + 0.45 * Math.sin(yaw);
        var q = c.getZ() - 0.45 * Math.cos(yaw);
        if (isWater(BlockPos.containing(p, c.getY() + 0.5, q))) c.level().addParticle(ParticleTypes.BUBBLE, p, c.getY() + 0.4 + 0.2 * c.getRandom().nextDouble(), q, 0.1 * Math.sin(yaw), 0.02, -0.1 * Math.cos(yaw));
    }

    /** With nothing to do it lies down on its back in a rubber ring, and blows a jet of water now and then. */
    private void rest() {
        loungeO = lounge;
        boolean rests = afloat && way < 0.3F && c.charm.ball == 0 && c.isLoitering() && c.status() != CoglingStatus.PAUSED && c.shownItem().isEmpty() && c.crank() == null && lift(c.getX(), c.getY(), c.getZ()) > 0;
        still = rests ? still + 1 : 0;
        lounge = Mth.clamp(lounge + (still > LIES_DOWN ? 0.05F : -0.12F), 0, 1);
        if (afloat) waterline = Mth.lerp(0.2F, waterline, Mth.clamp((float) c.getFluidHeight(FluidTags.WATER), 0.5F, 1));
        long now = c.level().getGameTime();
        if (nextSpout > now + 400) nextSpout = 0; // another world
        if (lounge == 1 && spout == 0 && now >= nextSpout && c.getRandom().nextInt(160) == 0) {
            spout = SPOUT;
            nextSpout = now + SPOUT + NEXT_SPOUT;
        }
        if (spout <= 0 || lounge < 0.8F) spout = 0;
        else {
            spout--;
            double yaw = c.yBodyRot * Mth.DEG_TO_RAD, back = 0.38 * c.getScale();
            for (int i = 0; i < 3; i++) c.level().addParticle(ParticleTypes.SPLASH, c.getX() + back * Math.sin(yaw), c.getY() + waterline + 0.22 + 0.12 * i, c.getZ() - back * Math.cos(yaw), 0, 0, 0);
        }
    }

    public float lounge(float pt) { float t = Mth.lerp(pt, loungeO, lounge); return t * t * (3 - 2 * t); }
    public float waterline() { return waterline; }

    /** 0 hovering, 1 at full speed. */
    public float way(float pt) { return Mth.lerp(pt, wayO, way); }
    /** Radians: how steeply it goes up, or down. */
    public float rise(float pt) { return Mth.lerp(pt, riseO, rise); }

    // ------------------------------------------------------------------------------------------------ steering

    /** On land like any mob, in the water straight to the place, up and down as well. */
    static final class Control extends MoveControl {
        private final Cogling c;

        Control(Cogling c) {
            super(c);
            this.c = c;
        }

        @Override
        public void tick() {
            Swim s = c.swim();
            if (s == null || !s.afloat) {
                super.tick();
                return;
            }
            c.setZza(0);
            c.setSpeed(0);
            boolean on = operation == Operation.MOVE_TO || operation == Operation.JUMPING;
            operation = Operation.WAIT;
            s.heading = Vec3.ZERO;
            s.wantedY = Double.NEGATIVE_INFINITY;
            if (!on || c.tension() <= 0) return;
            s.wantedY = wantedY + s.lift(wantedX, wantedY, wantedZ);
            Vec3 to = new Vec3(wantedX - c.getX(), s.wantedY - c.getY(), wantedZ - c.getZ());
            // a hair below the edge of a block it would nudge up in steps so small that the game leaves them out, and push against that edge for ever
            if (c.horizontalCollision && Math.abs(to.y) < 0.05) to = to.add(0, 0.05, 0);
            double far = to.length();
            if (far < 0.05) return;
            s.heading = to.scale(Math.min(s.speed() * speedModifier, far) / far);
            if (to.x * to.x + to.z * to.z > 0.04) c.setYRot(rotlerp(c.getYRot(), (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90F, 30F));
        }
    }
}
