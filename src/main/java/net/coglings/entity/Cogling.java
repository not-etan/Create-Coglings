package net.coglings.entity;

import com.mojang.authlib.GameProfile;
import com.simibubi.create.AllBlockEntityTypes;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import com.simibubi.create.AllSoundEvents;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.content.kinetics.crank.HandCrankBlockEntity;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmBlockEntity;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPoint;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import net.coglings.Coglings;
import net.coglings.CoglingsConfig;
import net.coglings.Hat;
import net.coglings.Build;
import net.coglings.Look;
import net.coglings.Parts;
import net.coglings.ModRegistry;
import net.coglings.Specialty;
import net.coglings.Talent;
import net.coglings.Training;
import net.coglings.Upgrade;
import net.coglings.card.HandFed;
import net.coglings.card.Job;
import net.coglings.card.PointMode;
import net.coglings.card.PunchCardItem;
import net.coglings.card.Trade;
import net.coglings.card.WorkCard;
import net.coglings.card.WorkPoint;
import net.coglings.entity.job.WorkJob;
import net.coglings.machine.HighSeas;
import net.coglings.ships.Ships;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.items.IItemHandler;
import javax.annotation.Nullable;

/** A wind-up worker. It does what its punch card says until its spring runs down, and looks for a Winding Dock before that happens. */
public class Cogling extends PathfinderMob implements OwnableEntity {
    /** The one in front of it in a winding line, whose key it turns; 0 for nobody. */
    private static final EntityDataAccessor<Integer> AHEAD = SynchedEntityData.defineId(Cogling.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> STATUS = SynchedEntityData.defineId(Cogling.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> JOB = SynchedEntityData.defineId(Cogling.class, EntityDataSerializers.INT);
    /** Per mille, so that a slowly unwinding spring is not a packet every tick. */
    private static final EntityDataAccessor<Integer> WOUND = SynchedEntityData.defineId(Cogling.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> PAINT = SynchedEntityData.defineId(Cogling.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> LOOK = SynchedEntityData.defineId(Cogling.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> BUILD = SynchedEntityData.defineId(Cogling.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> HAT = SynchedEntityData.defineId(Cogling.class, EntityDataSerializers.INT);
    /** The number plate on its chest: 0 for none, then 1 to 9, 0 and six signs. */
    private static final EntityDataAccessor<Integer> BADGE = SynchedEntityData.defineId(Cogling.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> SENDING = SynchedEntityData.defineId(Cogling.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> LIGHTS = SynchedEntityData.defineId(Cogling.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> THROTTLED = SynchedEntityData.defineId(Cogling.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> FIRE = SynchedEntityData.defineId(Cogling.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<ItemStack> SCRAP_LIST = SynchedEntityData.defineId(Cogling.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<Component> IN_TOOLBOX = SynchedEntityData.defineId(Cogling.class, EntityDataSerializers.COMPONENT);
    private static final EntityDataAccessor<Integer> BUILT = SynchedEntityData.defineId(Cogling.class, EntityDataSerializers.INT);
    public static final int BADGES = 16;
    private static final EntityDataAccessor<Long> UPGRADES = SynchedEntityData.defineId(Cogling.class, EntityDataSerializers.LONG);
    /** How far it has come in its specialty, in one number: see {@link Training}. */
    private static final EntityDataAccessor<Long> TRAINING = SynchedEntityData.defineId(Cogling.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Boolean> DRAGS = SynchedEntityData.defineId(Cogling.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<ItemStack> SHOWN = SynchedEntityData.defineId(Cogling.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<Optional<BlockPos>> CRANK = SynchedEntityData.defineId(Cogling.class, EntityDataSerializers.OPTIONAL_BLOCK_POS);
    /** For goggles: what it works on and what it watches, in words, and the name of its ship. */
    private static final EntityDataAccessor<Component> AT = SynchedEntityData.defineId(Cogling.class, EntityDataSerializers.COMPONENT);
    private static final EntityDataAccessor<Component> SEES = SynchedEntityData.defineId(Cogling.class, EntityDataSerializers.COMPONENT);
    private static final EntityDataAccessor<Component> SHIP = SynchedEntityData.defineId(Cogling.class, EntityDataSerializers.COMPONENT);
    /** Clients have to know that a click may open a menu. */
    private static final EntityDataAccessor<Boolean> STEWARD = SynchedEntityData.defineId(Cogling.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> TRADE = SynchedEntityData.defineId(Cogling.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> CRAFT = SynchedEntityData.defineId(Cogling.class, EntityDataSerializers.INT);
    /** What is in its Tank Pack (one drop of it, as saved), and how full tank and battery are, both per mille in one number. */
    private static final EntityDataAccessor<CompoundTag> FLUID = SynchedEntityData.defineId(Cogling.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<Integer> FILL = SynchedEntityData.defineId(Cogling.class, EntityDataSerializers.INT);
    /** The job on its other card, for the moment without a turn; -1 for none. */
    private static final EntityDataAccessor<Integer> OTHER_JOB = SynchedEntityData.defineId(Cogling.class, EntityDataSerializers.INT);
    /** Its service record: what it has done, for each job. */
    private static final EntityDataAccessor<CompoundTag> DEEDS = SynchedEntityData.defineId(Cogling.class, EntityDataSerializers.COMPOUND_TAG);
    /** The job on the card for the other half of the day, with 64 added while it is its turn for the night; -1 for none. */
    private static final EntityDataAccessor<Integer> NIGHT_JOB = SynchedEntityData.defineId(Cogling.class, EntityDataSerializers.INT);
    /** What is in its Pocket Jukebox, and whether that plays and it works in time with some music. */
    private static final EntityDataAccessor<ItemStack> RECORD = SynchedEntityData.defineId(Cogling.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<Integer> MUSIC = SynchedEntityData.defineId(Cogling.class, EntityDataSerializers.INT);
    /** Something it was handed to wear on its head, instead of a hat: a flower, a pumpkin, a flower pot. */
    private static final EntityDataAccessor<ItemStack> ON_HEAD = SynchedEntityData.defineId(Cogling.class, EntityDataSerializers.ITEM_STACK);

    public static final int COPPER = 0xD9724C;
    private static final EntityDataAccessor<Optional<BlockPos>> BOBBER = SynchedEntityData.defineId(Cogling.class, EntityDataSerializers.OPTIONAL_BLOCK_POS);
    private static final byte EVENT_KEY = 70, EVENT_ACT = 71, EVENT_SALUTE = 72, EVENT_FLING = 73, EVENT_BITE = 74, EVENT_LEAP = 75;
    private final OffShift offShift = new OffShift(this);
    private final Friends friends = new Friends(this);
    public Friends friends() { return friends; }
    /** What it does while it hauls. */
    @Nullable public net.coglings.entity.job.HaulJob hauling() { return job instanceof net.coglings.entity.job.HaulJob h ? h : null; }
    private final Pool pool = new Pool(this);
    Pool pool() { return pool; }
    /** On its first day; available on both sides. */
    private static final EntityDataAccessor<Boolean> FRESH = SynchedEntityData.defineId(Cogling.class, EntityDataSerializers.BOOLEAN);
    public boolean isFresh() { return entityData.get(FRESH); }
    public void showFresh(boolean on) { entityData.set(FRESH, on); }
    /** The name of its work pal, empty without one; available on both sides. */
    private static final EntityDataAccessor<Component> PAL = SynchedEntityData.defineId(Cogling.class, EntityDataSerializers.COMPONENT);
    public Component palName() { return entityData.get(PAL); }
    void showPal(Component name) { entityData.set(PAL, name); }
    private static final int GREET_AGAIN = 2400;
    private static final int HANDS = 4;
    /** How many kinds of things go into a Sorting Rack. */
    public static final int RACK_PLACES = 8;

    private final Travel travel = new Travel(this);
    private final DockVisit dockVisit = new DockVisit(this);
    private final Aboard aboard = new Aboard(this);
    private final Post post = new Post(this);
    private final Ride ride = new Ride(this);
    private final Handcar handcar = new Handcar(this);
    private final Packs packs = new Packs(this);
    private final Service service = new Service(this);
    private final Mastery mastery = new Mastery(this);
    private final CrewTalents crewTalents = new CrewTalents(this);
    private final Stocktaker stocktaker = new Stocktaker(this);
    private final Pace pace = new Pace(this);
    private final Stride stride = new Stride(this);
    private final Leap leap = new Leap(this);
    private final Antenna antenna = new Antenna(this);
    private final Throttle throttle = new Throttle(this);
    private final Weather weather = new Weather(this);
    private final Toolbox toolbox = new Toolbox(this);
    private final Firebox firebox = new Firebox(this);
    private final Parasol parasol = new Parasol(this);
    private final Bellows bellows = new Bellows(this);
    private final TinCat cat = new TinCat(this);
    private final LampBelt belt = new LampBelt(this);
    private final Tether tether = new Tether(this);
    private final SafetyLine safetyLine = new SafetyLine(this);
    private final Storm storm = new Storm(this);
    private final Railway railway = new Railway(this);
    private final PocketJukebox jukebox = new PocketJukebox(this);
    private final Whistle whistle = new Whistle(this);
    Whistle whistle() { return whistle; }
    private final Chatter chatter = new Chatter(this);
    private final Swim swim = new Swim(this);
    private final Party party = new Party(this);
    private final SimpleContainer load = new SimpleContainer(RACK_PLACES);
    private final Map<BlockPos, ArmInteractionPoint> armPoints = new HashMap<>();
    private final Map<BlockPos, Long> refusals = new HashMap<>();
    private ArmBlockEntity armProxy;
    private ItemStack card = ItemStack.EMPTY;
    private WorkJob job;
    @Nullable public WorkJob workJob() { return job; }
    /** Takes orders at tables. Server only. */
    @Nullable public net.coglings.entity.job.Serving steward() { return party.isIn() ? null : job instanceof net.coglings.entity.job.HaulJob h && h.isSteward() && !paused ? h.serving() : null; }
    private int tension;
    private boolean paused, packed, calledOff;
    /** The Job Board whose card it took by itself, and how long it keeps away from boards after its owner took that card off it. */
    @Nullable private BlockPos board;
    private int boardShy, spotted;
    private static final int SHY = 1200, SPOTTED = 300;
    private int greeted;
    /** The player who placed it. Clients know too, for mods that spare what belongs to someone. */
    private static final EntityDataAccessor<Optional<UUID>> OWNER = SynchedEntityData.defineId(Cogling.class, EntityDataSerializers.OPTIONAL_UUID);

    // client-side animation state
    /** Client only: where the hands hold on, kept while they let go. */
    @Nullable public Vec3 grip;
    /** The crank it belongs to: on a ship, that tells where the grip really is. */
    @Nullable public BlockPos gripIn;
    public final Idle idle = new Idle();
    public final Murmur murmur = new Murmur();
    public final Headroom headroom = new Headroom();
    public final Siding siding = new Siding();
    public final Rungs rungs = new Rungs();
    public final Lean lean = new Lean();
    public float key, keyO, slump, slumpO, crankPose, crankPoseO, carryPose, carryPoseO, act, actO, salute, saluteO;
    /** How far it is into each pose of a crew member, 0 to 1. */
    public static final int SIT = 0, STEER = 1, PULL = 2, WATCH = 3, BRACE = 4, READY = 5, PUMP = 6, SWIM = 7, FISH = 8;
    public final float[] pose = new float[9], poseO = new float[9];
    private float keySpeed;

    public Cogling(EntityType<? extends Cogling> type, Level level) {
        super(type, level);
        moveControl = new Swim.Control(this);
        setPersistenceRequired();
        setPathfindingMalus(PathType.UNPASSABLE_RAIL, 0); // belts, seats and train tracks all count as rails
        setPathfindingMalus(PathType.WATER, 16);
        setPathfindingMalus(PathType.DAMAGE_OTHER, 0);    // berry bushes don't hurt metal
        setPathfindingMalus(PathType.DANGER_OTHER, 0);
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, 0.25).add(Attributes.ARMOR, 8)
            .add(Attributes.FOLLOW_RANGE, 64).add(Attributes.STEP_HEIGHT, 1.0).add(Attributes.WATER_MOVEMENT_EFFICIENCY, 0.6).add(Attributes.KNOCKBACK_RESISTANCE, 0.5).add(Attributes.ATTACK_DAMAGE, 6);
    }

    /** What the config says about its body, also for those that were there before it changed. */
    private void fitBody() {
        float lost = getMaxHealth() - getHealth(), before = getMaxHealth();
        boolean plated = has(Upgrade.PLATING);
        fit(Attributes.MAX_HEALTH, Math.min(1024, CoglingsConfig.HEALTH.get() + (plated ? CoglingsConfig.PLATING_HEALTH.get() : 0))); // whatever it is doing: a dent is not to come and go with its card
        fit(Attributes.ARMOR, Math.min(30, CoglingsConfig.ARMOR.get() + (plated ? CoglingsConfig.PLATING_ARMOR.get() : 0)));
        fitPace(); // a mob's real speed goes with the square of this
        fit(Attributes.FOLLOW_RANGE, Math.max(64, workRange() * 4 / 3)); // how far it looks for a way
        fit(Attributes.KNOCKBACK_RESISTANCE, has(Upgrade.SOLES) ? 1 : 0.5);
        fit(Attributes.ATTACK_DAMAGE, CoglingsConfig.BLOW.get());
        packs.fit();
        boolean swims = has(Upgrade.SEALS);
        setPathfindingMalus(PathType.WATER, swims ? 0 : 16);
        setPathfindingMalus(PathType.WATER_BORDER, swims ? 0 : PathType.WATER_BORDER.getMalus());
        if (getMaxHealth() != before && getHealth() > 0) setHealth(Math.max(1, getMaxHealth() - lost)); // a dent stays a dent
    }

    /** Something about its work has changed how fast it is. */
    public void refit() {
        fitBody();
        entityData.set(DRAGS, drags());
    }
    boolean drags() { return job instanceof net.coglings.entity.job.HarvestJob h && h.drags(); }
    /** It pulls a whole tree behind it. Available on both sides. */
    public boolean isDragging() { return entityData.get(DRAGS); }

    void fitPace() { fit(Attributes.MOVEMENT_SPEED, CoglingsConfig.SPEED.get() * Math.sqrt(stride.haste())); }
    public Stride stride() { return stride; }
    public Antenna antenna() { return antenna; }
    public Throttle throttle() { return throttle; }
    Weather weather() { return weather; }
    public Toolbox toolbox() { return toolbox; }
    public Firebox firebox() { return firebox; }
    Parasol parasol() { return parasol; }
    @Override public int getMaxFallDistance() { return parasol == null ? super.getMaxFallDistance() : parasol.most(super.getMaxFallDistance()); }
    /** The signal its Throttle Valve hears, or -1 without one. Available on both sides. */
    public int throttled() { return entityData.get(THROTTLED); }
    public void showThrottle(int n) { entityData.set(THROTTLED, n); }
    /** What is in its Crew Toolbox, for goggles. */
    public Component inToolbox() { return entityData.get(IN_TOOLBOX); }
    public LampBelt belt() { return belt; }
    Tether tether() { return tether; }
    /** How many torches are on its Lamp Belt. Available on both sides. */
    /** Pieces of coal in its firebox; its boiler is hot; the fire in its belly is. Available on both sides. */
    public int coal() { return entityData.get(FIRE) & 127; }
    public boolean isSteaming() { return (entityData.get(FIRE) & 128) != 0; }
    public boolean isSmelting() { return (entityData.get(FIRE) & 256) != 0; }
    public void showFire(int coal, boolean steam, boolean smelts) { entityData.set(FIRE, coal | (steam ? 128 : 0) | (smelts ? 256 : 0)); }
    /** For its Scrap Hatch: one of Create's filters that says what it may throw away. */
    public ItemStack scrapList() { return entityData.get(SCRAP_LIST); }
    @Nullable public com.simibubi.create.content.logistics.filter.FilterItemStack scrapTest;
    public int lights() { return entityData.get(LIGHTS); }
    public void showLights(int n) { entityData.set(LIGHTS, n); }
    /** The tip of its Link Antenna glows. */
    public boolean isSending() { return entityData.get(SENDING); }
    public void showSending(boolean b) { entityData.set(SENDING, b); }
    void crouch() { level().broadcastEntityEvent(this, EVENT_LEAP); }
    public Pace pace() { return pace; }
    CrewTalents crewTalents() { return crewTalents; }

    private void fit(net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> what, double value) {
        var a = getAttribute(what);
        if (a != null && a.getBaseValue() != value) a.setBaseValue(value);
    }

    @Override
    public void onAddedToLevel() {
        super.onAddedToLevel();
        if (!level().isClientSide) refit();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(STATUS, CoglingStatus.UNWOUND.ordinal()).define(JOB, -1).define(WOUND, 0).define(PAINT, COPPER).define(LOOK, 0).define(BUILD, Build.FIRST.bits()).define(HAT, Hat.USUAL.ordinal()).define(UPGRADES, 0L)
            .define(SHOWN, ItemStack.EMPTY).define(CRANK, Optional.empty()).define(BOBBER, Optional.empty()).define(AT, Component.empty()).define(SEES, Component.empty()).define(SHIP, Component.empty()).define(TRADE, -1).define(CRAFT, -1).define(STEWARD, false).define(OWNER, Optional.empty())
            .define(FLUID, new CompoundTag()).define(FILL, 0).define(DEEDS, new CompoundTag()).define(OTHER_JOB, -1).define(NIGHT_JOB, -1).define(RECORD, ItemStack.EMPTY).define(MUSIC, 0).define(ON_HEAD, ItemStack.EMPTY);
        b.define(BADGE, 0).define(BUILT, 0).define(AHEAD, 0).define(TRAINING, 0L).define(SENDING, false).define(LIGHTS, 0).define(FIRE, 0).define(SCRAP_LIST, ItemStack.EMPTY).define(DRAGS, false).define(THROTTLED, Throttle.NONE).define(FRESH, false).define(PAL, Component.empty()).define(IN_TOOLBOX, Component.empty());
    }

    private GateGoal gates;

    /** Whoever picks it up in a gateway shouldn't let the animals out. */
    @Override
    public void remove(RemovalReason why) {
        if (why.shouldDestroy() && !level().isClientSide && gates != null) gates.stop();
        if (!level().isClientSide) net.coglings.route.Cars.letGo(this);
        if (!level().isClientSide && why.shouldDestroy()) {
            if (board != null) net.coglings.board.JobBoardBlockEntity.release(level(), board, getUUID());
            if (lentBy != null) net.coglings.board.JobBoardBlockEntity.letGo(level(), lentBy, getUUID());
            Roster.forget(this);
        }
        join(null);
        super.remove(why);
    }

    /** As it goes to sleep with its chunk: the game doesn't call {@link #remove} for that. */
    @Override
    public void onRemovedFromLevel() {
        super.onRemovedFromLevel();
        antenna.leave();
        throttle.leave();
        if (level().isClientSide || !isAlive()) return;
        Roster.note(this);
        party.asleep();
    }

    /** Whoever gets off lets go of the pedals first, or a car with someone else in it drives on by itself. */
    @Override
    public void removeVehicle() {
        if (!level().isClientSide && getVehicle() != null) {
            net.coglings.route.Cars.letGo(this);
            if (getRemovalReason() == null || getRemovalReason() == RemovalReason.KILLED) handcar.leave(getVehicle()); // not when it is only put away with the train
        }
        super.removeVehicle();
    }

    @Override
    protected void registerGoals() {
        // Only doors it finds shut: taking over an open one would close it behind whoever opened it.
        goalSelector.addGoal(1, new OpenDoorGoal(this, true) { @Override public boolean canUse() { return CoglingsConfig.OPEN_GATES.get() && super.canUse() && !isOpen(); } });
        goalSelector.addGoal(1, gates = new GateGoal(this));
        goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 6F) {
            @Override public boolean canUse() { return isLoitering() && game == 0 && !offShift.isSipping() && super.canUse(); } // not in the middle of a game of catch
            @Override public boolean canContinueToUse() { return isLoitering() && game == 0 && !offShift.isSipping() && super.canContinueToUse(); }
        });
    }

    boolean isLoitering() {
        return switch (status()) { case IDLE, PAUSED, NOTHING, RESTING, STANDBY, AT_EASE, FORBIDDEN, AWAY, BY_THE_FIRE, OFF_SHIFT, AT_THE_POOL -> true; default -> false; };
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        GroundPathNavigation n = new GroundPathNavigation(this, level) {
            @Override protected PathFinder createPathFinder(int nodes) {
                nodeEvaluator = new Paths();
                nodeEvaluator.setCanPassDoors(true);
                return new PathFinder(nodeEvaluator, nodes);
            }
            /** Down on the floor, unless it swims there, or climbs: a ladder is no floor, but the way leads through each of its blocks. */
            @Override protected double getGroundY(Vec3 at) {
                BlockPos p = BlockPos.containing(at);
                if (has(Upgrade.SEALS) && level.getFluidState(p).is(net.minecraft.tags.FluidTags.WATER)) return at.y;
                BlockPos shaft = Climb.blockAt(Cogling.this, at); // on a ship the ladder is not where it shows
                return Climb.is(level, shaft) || Climb.is(level, shaft.below()) ? at.y : super.getGroundY(at);
            }
            /** Half way up a ladder it still knows where it is going. */
            @Override protected boolean canUpdatePath() { return super.canUpdatePath() || Climb.isOn(Cogling.this); }
        };
        n.setCanOpenDoors(true);
        n.setCanPassDoors(true);
        n.setMaxVisitedNodesMultiplier(2F);
        return n;
    }

    // ------------------------------------------------------------------------------------------------ thinking

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (boardShy > 0) boardShy--;
        if (cubbyShy > 0) cubbyShy--;
        if (spotted > 0 && --spotted == 0) setGlowingTag(false);
        travel.chain().tick();
        if (whirling > 0) {
            whirl();
            return;
        }
        think();
        if (travel.chain().isOn() && status() == CoglingStatus.WALKING) setStatus(CoglingStatus.ON_CHAIN);
        if (travel.lift().isBusy() && status() == CoglingStatus.WALKING && (travel.lift().isWaiting() || travel.lift().isAboard())) setStatus(travel.lift().isAboard() ? CoglingStatus.IN_LIFT : CoglingStatus.AT_LIFT);
        play();
        if ((tickCount + getId()) % 10 == 0 && status() == CoglingStatus.WALKING && tipShy <= tickCount && CoglingsConfig.HAT_TIPS.get()) tipHat();
        jukebox.tick();
        whistle.tick();
        stocktaker.tick();
        chatter.tick();
        if (isPassenger() && net.coglings.route.Cars.isCar(getVehicle()) && getVehicle().getFirstPassenger() == this && (job == null || !job.steers()) && getNavigation().isDone()) net.coglings.route.Cars.park(getVehicle()); // or it would go on with what was pressed last. With a Mob Controller the car follows the way of its driver by itself
    }

    /** In the middle of something that has to be brought to an end first, such as a ship under way. */
    public boolean isAtHelm() { return hasJob() && !job.isAtRest(); }

    public boolean isPaused() { return paused; }
    /** Wound, and neither paused nor sent off duty. */
    public boolean isAwake() { return tension > 0 && !paused && !calledOff; }

    private void think() {
        if (tickCount % 100 == 0) {
            refit();
            service.tick();
            askLender();
            askBoard();
            offShift.check();
            Roster.note(this);
            if (buildDay() == 0) setBuildDay(today());
        }
        if (tickCount == 1 && buildDay() == 0) friends.begin();
        friends.tick();
        if (!paused) packs.windItself();
        weather.tick();
        cat.tick();
        if (isAwake()) bellows.tick();
        firebox.tick();
        if (tickCount % 20 == 0) {
            toolbox.show();
            entityData.set(IN_TOOLBOX, has(Upgrade.TOOLBOX) ? toolbox.contents() : Component.empty());
        }
        handcar.tick();
        party.look();
        if (tickCount == 1) tellTrade(); // a hat that came late would be seen popping up
        if (tension <= 0) {
            halt();
            setStatus(CoglingStatus.UNWOUND);
            return;
        }
        if (paused && !isAtHelm()) {
            halt();
            setStatus(CoglingStatus.PAUSED);
            return;
        }
        if (aboard.isWaiting()) {
            halt();
            setStatus(CoglingStatus.ADRIFT);
            return;
        }
        if (aboard.dives(status()) instanceof CoglingStatus back) {
            if (job != null) job.interrupt();
            setStatus(back);
            return;
        }
        if (party.inLine() instanceof CoglingStatus winding) {
            dockVisit.leave();
            setStatus(winding);
            return;
        }
        if (song == null) WorkSong.maybe(this);
        else if (!song.tick(this)) song = null;
        pace.tick();
        stride.tick();
        antenna.tick();
        throttle.tick();
        safetyLine.tick();
        railway.tick();
        if (tickCount % 20 == 0) {
            crewTalents.look();
            storm.look();
            if (onGround() && Ships.under(this) == null) lastGround = blockPosition();
            followMarks();
            lookAround();
            dusk();
            welcome();
            greet();
        }
        if (hasJob() && inJobDimension()) try {
            job.observe();
            if (tickCount % 10 == 0) net.coglings.route.Yards.hurries(this, job instanceof net.coglings.entity.job.HaulJob h && !party.isIn() && h.isAtBerth());
        } catch (RuntimeException | LinkageError e) {
            fumble(e);
        }
        CoglingStatus riding = ride.tick();
        if (riding != null) {
            if (job != null && status() != riding) job.interrupt();
            join(null);
            setStatus(riding);
            return;
        }
        if (offDuty) knockOff();
        boolean free = !hasJob() || job.isAtRest();
        CoglingStatus docking = free ? dockVisit.tick() : null, inLine = docking != null || member == null || !free ? null : member.tick();
        if (docking != null) {
            if (job != null) job.interrupt();
            join(null);
            setStatus(docking);
        } else if (inLine != null) {
            if (job != null) job.interrupt();
            setStatus(inLine);
        } else if (calledOff && free) {
            if (job != null) job.interrupt();
            setStatus(post.rest());
        } else if (!hasJob()) setStatus(party.isIn() ? party.follow() : offHours());
        else {
            if (!CoglingsConfig.allows(workCard().job()) && free) {
                job.interrupt();
                setStatus(CoglingStatus.FORBIDDEN);
            } else if (!inJobDimension()) setStatus(CoglingStatus.UNREACHABLE);
            else if (held > 0 && status() == CoglingStatus.WALKING && !isPassenger()) {
                held--;
                travel.stop();
            } else {
                held = 0;
                CoglingStatus s = crewTalents.tidying();
                if (s == null) {
                    s = unlessUnfit(work());
                    if (hasNothing(s)) crewTalents.rest();
                }
                if (s == CoglingStatus.WALKING && ride.isDriver()) s = CoglingStatus.DRIVING;
                setStatus(s == CoglingStatus.UNWOUND || s == CoglingStatus.PAUSED ? CoglingStatus.NOTHING : s); // awake again, even if still looking for work
            }
            if (otherJob != null) roster();
        }
        if ((status() == CoglingStatus.WALKING || status() == CoglingStatus.FIGHTING) && !getNavigation().isDone()) spend(CoglingsConfig.WALK_COST.get() * stride.cost() * (isDragging() ? 1.5 : 1)); // in a party everyone is as fast as the player, and pays the same
        if (tension <= 0) say(Noise.RUN_DOWN);
    }

    // ------------------------------------------------------------------------------------------------ two cards

    /** With a Duty Roster: the card that is not being worked on, its job, and what the arms held when it was put away. */
    private ItemStack other = ItemStack.EMPTY;
    @Nullable private WorkJob otherJob;
    private final SimpleContainer otherLoad = new SimpleContainer(load.getContainerSize());
    /** It is at its spare-time job, and the other card is its first one. */
    private boolean spareTime;
    /** For how long there has been nothing to do on the first card, or how long it has been at the second. */
    private int shift;
    private static final int BORED = 100, SHIFT = 600, FINISH = 200, DEAF = 200;
    /** Called back to its first job, and there was nothing it could do there: then it doesn't listen for a while. */
    private boolean called;
    private int deaf;

    public boolean isInSpareTime() { return spareTime; }

    /** The first job always comes first: the second one gets its turn when there has been nothing to do for a while, and only until there is something again, or until it is time to have a look. */
    private void roster() {
        CoglingStatus s = status();
        shift++;
        if (offDuty && !spareTime && !lentOver && has(Upgrade.ROSTER)) { // off shift: all of its time is spare time
            if (job.mayLeave() && job.isAtRest() && !isCarrying() && !ride.isPut() && CoglingsConfig.allows(PunchCardItem.read(other).job()) && !sharesTank()) changeShift();
            return;
        }
        if (offDuty && spareTime && !lentOver && has(Upgrade.ROSTER)) return;
        if (!spareTime) {
            if (otherJob instanceof net.coglings.entity.job.MaintainJob && tickCount % 5 == 0) try {
                otherJob.observe(); // what breaks now is mended in its spare time
            } catch (RuntimeException | LinkageError e) {
                fumble(e);
            }
            if (!hasNothing(s) && s != CoglingStatus.WALKING) called = false;
            if (!hasNothing(s) || !has(Upgrade.ROSTER)) shift = 0;
            else if (shift >= BORED && job.mayLeave() && job.isAtRest() && !ride.isPut() && CoglingsConfig.allows(PunchCardItem.read(other).job()) && !sharesTank()) changeShift();
            return;
        }
        boolean calls = false;
        if (deaf > 0) deaf--;
        if (tickCount % 5 == 0) try {
            otherJob.observe();
            calls = otherJob.calls();
        } catch (RuntimeException | LinkageError e) {
            fumble(e);
        }
        if (deaf > 0) calls = false;
        if ((calls || lentOver) && shift < SHIFT) shift = SHIFT;
        called |= calls;
        boolean rushes = calls && otherJob instanceof net.coglings.entity.job.MaintainJob; // what it has in its arms is kept for it
        if (shift < SHIFT && has(Upgrade.ROSTER) || !job.isAtRest() || sharesTank()) return;
        if (!isCarrying() || hasNothing(s) || rushes || shift >= SHIFT + FINISH) changeShift(); // what it has in its arms is brought away first, if that is possible
    }

    /** Whether that is what it works on, or its first job while it only fills its spare time with another: then it still takes orders, and comes when it is called. */
    public boolean keeps(net.coglings.entity.job.WorkJob j) { return j == job || j == otherJob && spareTime && !offDuty && has(Upgrade.ROSTER); }

    /** Its first job, if that is of this kind, or what it works on. */
    @Nullable
    private <T extends WorkJob> T onCall(Class<T> kind) { return kind.isInstance(job) ? kind.cast(job) : kind.isInstance(otherJob) && keeps(otherJob) ? kind.cast(otherJob) : null; }

    static boolean hasNothing(CoglingStatus s) {
        return switch (s) { case NOTHING, RESTING, BLOCKED, UNREACHABLE, WATCHING, STANDBY, STUCK, GONE, UNFIT, AWAY, ADRIFT, FORBIDDEN, DRY, NO_ROD -> true; default -> false; };
    }

    /** There is only one tank, and what is in it belongs to the job that filled it, as long as the other one has to do with fluids, too. */
    private boolean sharesTank() { return !packs.tank().isEmpty() && pours(workCard()) && pours(PunchCardItem.read(other)); }

    private boolean pours(WorkCard w) {
        if (w.job() != Job.HAUL && w.job() != Job.HERD) return false;
        for (WorkPoint p : w.points()) if (p.mode() == PointMode.TAKE || p.mode() == PointMode.DEPOSIT) {
            if (!level().isLoaded(p.pos())) return true;
            IFluidHandler tank = Flow.fluids(level(), p.pos(), p.side());
            if (w.job() == Job.HAUL && p.mode() == PointMode.DEPOSIT ? tank != null && tank.fill(packs.tank().getFluid().copy(), IFluidHandler.FluidAction.SIMULATE) > 0 : tank != null || Flow.source(level(), p.pos(), p.side()) != null) return true;
        }
        return false;
    }

    /** With two cards for jobs with tools of their own, it has a tool for each: this is the one that is put away. */
    private ItemStack otherTool = ItemStack.EMPTY;
    private boolean hasTwoTools() { return !other.isEmpty() && kind(workCard().job()) != kind(PunchCardItem.read(other).job()); }

    /** Shears for the herder, a rod for the angler, an axe for the forester, and all the rest are weapons. */
    private static int kind(Job j) { return j == Job.HERD ? 1 : j == Job.FISH ? 2 : j == Job.HARVEST ? 3 : 0; }
    private static int kind(ItemStack s) { return isShears(s) ? 1 : net.coglings.entity.job.FishJob.isRod(s) ? 2 : 0; }
    /** An axe is a weapon in a guard's hand and a tool in a forester's. */
    private static boolean suits(ItemStack s, Job j) { return !s.isEmpty() && (j == Job.HARVEST ? isAxe(s) : kind(s) == kind(j) && (kind(j) > 0 || j == Job.GUARD)); }
    /** What a Harvest Cogling takes in its hand: an axe for trees, or a pickaxe for stone that grows back. */
    private static boolean isAxe(ItemStack s) { return s.is(net.minecraft.tags.ItemTags.AXES) || s.is(net.minecraft.tags.ItemTags.PICKAXES); }
    /** A Schematic that has its place in the world: a builder's tool. */
    private static boolean isPlan(ItemStack s) { return CoglingsConfig.PLANS.get() && com.simibubi.create.AllItems.SCHEMATIC.isIn(s) && s.getOrDefault(com.simibubi.create.AllDataComponents.SCHEMATIC_DEPLOYED, false); }

    private void swapTools() {
        ItemStack t = tool();
        setTool(otherTool);
        otherTool = t;
    }

    private static boolean isShears(ItemStack s) { return s.is(Tags.Items.TOOLS_SHEAR); }

    /** After a change of cards: shears for the herder, a weapon for the guard, a rod for the angler, and what there is no more use for goes on the ground. */
    private void sortTools() {
        ItemStack mine = tool(), away = otherTool;
        Job now = workCard().job(), later = other.isEmpty() ? null : PunchCardItem.read(other).job();
        if (hasTwoTools()) {
            int as = (suits(mine, now) ? 1 : 0) + (suits(away, later) ? 1 : 0), swapped = (suits(away, now) ? 1 : 0) + (suits(mine, later) ? 1 : 0);
            if (swapped > as) swapTools();
            return;
        }
        if (away.isEmpty()) return;
        if (mine.isEmpty() || (now == Job.HARVEST ? !isAxe(mine) && isAxe(away) : kind(mine) != kind(now) && kind(away) == kind(now))) swapTools();
        if (!otherTool.isEmpty() && !level().isClientSide) spawnAtLocation(otherTool);
        otherTool = ItemStack.EMPTY;
    }

    private void changeShift() {
        if (!spareTime) {
            deaf = called && !(job instanceof net.coglings.entity.job.GuardJob) ? DEAF : 0;
            called = false;
        } else if (called) award("step/on_call");
        halt();
        swapCards();
        tellCard(false); // where there was no way a moment ago there is none now
        chatter.shift();
    }

    /** The two cards change places, with all that belongs to them. */
    private void swapCards() {
        ItemStack c = card;
        card = other;
        other = c;
        WorkJob j = job;
        job = otherJob;
        otherJob = j;
        for (int i = 0; i < load.getContainerSize(); i++) {
            ItemStack s = load.getItem(i);
            load.setItem(i, otherLoad.getItem(i));
            otherLoad.setItem(i, s);
        }
        loadChanged();
        if (hasTwoTools()) swapTools();
        spareTime = !spareTime;
        shift = 0;
    }

    /** Off with a party: with two cards, a guard has that one and its weapon at hand, whichever it was working on. Back home it starts with the first one. */
    void changeForTheRoad(boolean sets) {
        boolean guard = job instanceof net.coglings.entity.job.GuardJob, later = otherJob instanceof net.coglings.entity.job.GuardJob;
        if (sets ? guard || !later : !spareTime) return;
        swapCards();
        tellCard();
    }

    // ------------------------------------------------------------------------------------------------ a third card, for the night

    /** With a Precision Duty Roster: the first card for the other half of the day, with what belongs to it. At dusk and at dawn the two change places. */
    private ItemStack third = ItemStack.EMPTY, thirdTool = ItemStack.EMPTY;
    private CompoundTag thirdProgress = new CompoundTag();
    private final SimpleContainer thirdLoad = new SimpleContainer(load.getContainerSize());
    private boolean byNight;
    private int late;
    private static final int LATE = 30;

    /** Available on both sides. */
    public boolean isNightShift() { return entityData.get(NIGHT_JOB) >= 64; }
    /** The job for the other half of the day. Available on both sides. */
    @Nullable
    public Job nightJob() {
        int i = entityData.get(NIGHT_JOB);
        return i < 0 ? null : Job.BY_ID.apply(i % 64);
    }

    /** Every second: is it time for the other card? It finishes what it is at, and brings away what it has in its arms if it can. */
    private void dusk() {
        if (third.isEmpty() || card.isEmpty() || !has(Upgrade.PRECISION_ROSTER) || byNight == net.coglings.board.JobBoardBlockEntity.isNight(level())) {
            late = 0;
            return;
        }
        if (paused || calledOff || tension <= 0 || party.isIn() || isAtDock() || ride.isPut() || isAtHelm() || !job.mayLeave() || !job.isAtRest() || !CoglingsConfig.allows(PunchCardItem.read(third).job())) return;
        if (isCarrying() && late++ < LATE) return;
        turnDay();
        chatter.shift();
        award("step/night_card");
    }

    private void turnDay() {
        halt();
        if (spareTime) swapCards();
        ItemStack was = card, tool = tool();
        CompoundTag progress = progress(job);
        boolean tools = kind(workCard().job()) != kind(PunchCardItem.read(third).job());
        byNight = !byNight;
        ItemStack next = third;
        third = was;
        putCard(next);
        if (job != null) job.load(thirdProgress);
        thirdProgress = progress;
        for (int i = 0; i < load.getContainerSize(); i++) {
            ItemStack s = load.getItem(i);
            load.setItem(i, thirdLoad.getItem(i));
            thirdLoad.setItem(i, s);
        }
        if (tools) {
            setTool(thirdTool);
            thirdTool = tool;
        }
        shift = late = 0;
        loadChanged();
        tellTrade();
    }

    /** A card for the night. Returns the reason when it can't take it. */
    @Nullable
    private String takeNight(ItemStack held) {
        if (!has(Upgrade.PRECISION_ROSTER)) return "needs_night_roster";
        if (card.isEmpty()) return "first_card";
        if (byNight) turnDay();
        WorkCard w = PunchCardItem.read(held);
        if (firstCard().job() == Job.ROUTE) return "route_alone";
        if (areFarApart(firstCard(), w) || spareCard() != null && areFarApart(spareCard(), w)) return "too_far";
        for (ItemStack s : thirdLoad.removeAllItems()) spawnAtLocation(s);
        thirdProgress = new CompoundTag();
        third = held.copyWithCount(1);
        if (!thirdTool.isEmpty() && (kind(w.job()) == kind(firstCard().job()) || !suits(thirdTool, w.job()))) { // that was for another job
            spawnAtLocation(thirdTool);
            thirdTool = ItemStack.EMPTY;
        }
        tellCard();
        return null;
    }

    private void dropNight(Player player) {
        if (third.isEmpty()) return;
        if (byNight) turnDay();
        third = ItemStack.EMPTY;
        thirdProgress = new CompoundTag();
        for (ItemStack s : thirdLoad.removeAllItems()) player.getInventory().placeItemBackInInventory(s);
        if (!thirdTool.isEmpty()) player.getInventory().placeItemBackInInventory(thirdTool);
        thirdTool = ItemStack.EMPTY;
        tellCard();
    }

    /** What others can see of its cards. */
    private void tellCard() { tellCard(true); }

    private void tellCard(boolean fresh) {
        armPoints.clear();
        setAt(Component.empty());
        if (fresh) travel.forget();
        entityData.set(JOB, card.isEmpty() ? -1 : workCard().job().ordinal());
        entityData.set(OTHER_JOB, other.isEmpty() ? -1 : PunchCardItem.read(other).job().ordinal());
        entityData.set(NIGHT_JOB, third.isEmpty() ? -1 : PunchCardItem.read(third).job().ordinal() + (byNight ? 64 : 0));
        if (tickCount > 0 && !level().isClientSide) tellTrade();
        else showTrade(null);
        entityData.set(SEES, Component.empty());
    }

    /** Its spare-time card, or nothing at all for none. */
    private void setSpare(ItemStack stack) {
        if (lentBy != null) net.coglings.board.JobBoardBlockEntity.letGo(level(), lentBy, getUUID());
        lentBy = null;
        lentOver = false;
        if (spareTime) {
            halt();
            swapCards();
        }
        other = stack;
        otherJob = stack.isEmpty() ? null : WorkJob.create(this, PunchCardItem.read(stack));
        shift = 0;
        tellCard();
        sortTools();
    }

    /** The card it was given first, whatever it is doing right now. */
    public WorkCard firstCard() { return spareTime ? PunchCardItem.read(other) : workCard(); }
    @Nullable public WorkCard spareCard() { return other.isEmpty() ? null : spareTime ? workCard() : PunchCardItem.read(other); }

    /** The job on the card that has no turn right now; available on both sides. */
    @Nullable
    public Job otherJob() {
        int i = entityData.get(OTHER_JOB);
        return i < 0 ? null : Job.BY_ID.apply(i);
    }

    /** On top of the cushion: Create's seat holds everyone a little lower than its own moving contraptions do. */
    @Override public net.minecraft.world.phys.Vec3 getVehicleAttachmentPoint(net.minecraft.world.entity.Entity seat) { return seat instanceof com.simibubi.create.content.contraptions.actors.seat.SeatEntity ? new net.minecraft.world.phys.Vec3(0, -0.0875, 0) : super.getVehicleAttachmentPoint(seat); }

    /** Client only: for screens and Ponder scenes. */
    public void showOtherJob(@Nullable Job j) { entityData.set(OTHER_JOB, j == null ? -1 : j.ordinal()); }

    /** A card for its spare time. Returns the reason when it can't take it. */
    @Nullable
    private String takeSpare(ItemStack held) {
        if (!has(Upgrade.ROSTER)) return "needs_roster";
        if (card.isEmpty()) return "first_card";
        if (firstCard().job() == Job.ROUTE || PunchCardItem.read(held).job() == Job.ROUTE) return "route_alone";
        if (areFarApart(firstCard(), PunchCardItem.read(held))) return "too_far";
        List<ItemStack> kept = (spareTime ? load : otherLoad).removeAllItems(); // fetched for the old one
        setSpare(held.copyWithCount(1));
        for (ItemStack s : kept) if (!s.isEmpty()) spawnAtLocation(s);
        return null;
    }

    /** The Job Board whose card it does in its spare time. */
    @Nullable private BlockPos lentBy;
    /** That board has somebody else for it now, or took the card down. */
    private boolean lentOver;
    @Nullable public BlockPos lentBy() { return lentBy; }

    /** At a job that takes all of it only now and then, with a Duty Roster and no second card: a Job Board may lend it one. */
    public boolean hasSpareTime() {
        return isAlive() && has(Upgrade.ROSTER) && !card.isEmpty() && other.isEmpty() && !paused && !calledOff && tension > 0 && boardShy <= 0 && !party.isIn() && !isAtDock() && firstCard().job() != Job.ROUTE;
    }

    public boolean mayLend(WorkCard w) { return w.job() != Job.ROUTE && !w.equals(firstCard()) && !areFarApart(firstCard(), w) && fits(w); }

    public void lend(BlockPos from, ItemStack pinned) {
        setSpare(pinned.copyWithCount(1));
        lentBy = from.immutable();
        say(Noise.NEW_JOB);
    }

    /** Is the card still to be done by this one? If not, what it has fetched for it is brought away first. */
    private void askLender() {
        if (lentBy == null) return;
        if (!lentOver) lentOver = level().isLoaded(lentBy) && !(level().getBlockEntity(lentBy) instanceof net.coglings.board.JobBoardBlockEntity b && b.helps(getUUID()));
        if (lentOver && !spareTime) giveBack();
    }

    private void giveBack() {
        List<ItemStack> kept = (spareTime ? load : otherLoad).removeAllItems();
        setSpare(ItemStack.EMPTY);
        for (ItemStack s : kept) if (!s.isEmpty()) spawnAtLocation(s);
    }

    /** From one job it has to see the other, or it would never find back. */
    private boolean areFarApart(WorkCard a, WorkCard b) {
        double r = Math.max(1, workRange() - 2);
        for (WorkPoint p : a.points()) for (WorkPoint q : b.points()) if (p.ship().equals(q.ship()) && p.pos().distSqr(q.pos()) > r * r) return true;
        return false;
    }

    private static final java.util.Set<String> FUMBLES = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private int dazed;

    private CoglingStatus work() {
        if (dazed > 0) {
            dazed--;
            return CoglingStatus.STUCK;
        }
        if (still > 0) {
            still--;
            return CoglingStatus.WORKING;
        }
        try {
            CoglingStatus s = post.tick();
            if (s == null) s = job.tick();
            net.coglings.entity.job.Magnet.tick(this, job);
            belt.refill(workCard());
            toolbox.tick(workCard());
            firebox.work(job, workCard());
            return s;
        } catch (RuntimeException | LinkageError e) {
            fumble(e);
            return CoglingStatus.STUCK;
        }
    }

    /** It works with blocks of any mod, and some of them fail in ways nobody can foresee. That must not end the world, and again each time it is loaded. */
    private void fumble(Throwable e) {
        StackTraceElement[] at = e.getStackTrace();
        if (FUMBLES.add(e.getClass() + (at.length > 0 ? at[0].toString() : ""))) Coglings.LOG.error("{} failed at its work ({}) and takes a break", this, workCard().job(), e);
        dazed = 200;
        try {
            halt();
        } catch (RuntimeException | LinkageError again) {
            travel.stop();
        }
    }

    /** Keeps the card up to date when its marks have moved with a ship. */
    private void followMarks() {
        if (follow(card) instanceof ItemStack next) {
            CompoundTag progress = progress(job);
            putCard(next);
            if (job != null) job.load(progress);
        }
        if (follow(other) instanceof ItemStack next) {
            CompoundTag progress = progress(otherJob);
            other = next;
            otherJob = WorkJob.create(this, PunchCardItem.read(next));
            otherJob.load(progress);
        }
        if (follow(third) instanceof ItemStack next) third = next;
    }

    /** A new card when marks on this one have moved, otherwise null. */
    @Nullable
    private ItemStack follow(ItemStack card) {
        if (card.isEmpty()) return null;
        WorkCard old = PunchCardItem.read(card), now = old.follow(level());
        if (now == old) return null;
        if (now.points().equals(old.points())) {
            PunchCardItem.write(card, now);
            readFrom = null;
            return null;
        }
        ItemStack next = card.copy();
        PunchCardItem.write(next, now);
        Logbook.move((ServerLevel) level(), old, now);
        return next;
    }

    private static CompoundTag progress(@Nullable WorkJob job) {
        CompoundTag t = new CompoundTag();
        if (job != null) job.save(t);
        return t;
    }

    /** Whether there is a dock at hand that it could go to now. Not a question for every tick. */
    public boolean knowsDock() { return dockVisit.isNear(); }
    boolean wantsFull() { return hasJob() && job.wantsFull(); }

    /** Boats, carts and some chairs take in everyone who touches them. Someone at work walks on, unless a player leads them there. */
    @Override
    protected boolean canRide(Entity vehicle) { return super.canRide(vehicle) && (party.mayRide(vehicle) || getLeashHolder() instanceof Player) && (!isWorking() || Ride.isSeat(vehicle) || getLeashHolder() instanceof Player); }

    /** Pushed into a portal at work, it stays. One that has nothing to do can be led through. */
    @Override public boolean canUsePortal(boolean passenger) { return (passenger || isPassenger() || !isWorking()) && super.canUsePortal(passenger); }

    private boolean isWorking() { return hasJob() && !paused && !calledOff && tension > 0; }

    @Override
    public boolean startRiding(Entity vehicle, boolean force) {
        boolean led = !level().isClientSide && getLeashHolder() instanceof Player, wasAboard = getVehicle() instanceof AbstractContraptionEntity;
        if (!super.startRiding(vehicle, force)) return false;
        if (led || wasAboard) ride.put();
        return true;
    }

    public Ride ride() { return ride; }
    Handcar handcar() { return handcar; }

    // ------------------------------------------------------------------------------------------------ being part of a crew

    public boolean isCalledOff() { return calledOff; }

    /** Its part in a roll call that is going on. */
    @Nullable private RollCall.Member member;
    @Nullable RollCall.Member member() { return member; }
    void join(@Nullable RollCall.Member m) {
        RollCall.Member was = member;
        member = m;
        if (was != null && m == null) was.left(); // nobody has to wait for it any more
    }
    /** Set on the one who leads the others in a tune. */
    @Nullable private WorkSong song;
    int quietUntil;
    boolean isSinging() { return song != null; }
    void sing(@Nullable WorkSong s) { song = s; }
    /** The mark that keeps it from its work, if one does. */
    @Nullable WorkPoint trouble() { return !hasJob() || !inJobDimension() ? null : job.trouble(); }

    /** The bell: drop everything and hold on, or back to work. */
    public void callOff(boolean off) {
        join(null);
        if (off == calledOff) return;
        calledOff = off;
        if (off) {
            if (isAtHelm()) return; // the ship has to come to a halt first; it lets go by itself after that
            if (job != null) job.interrupt();
            travel.stop();
        }
        travel.forget();
    }

    /** What goggles show about a crew member. Only changes are sent. */
    private void lookAround() {
        UUID ship = Ships.under(this);
        String name = ship == null ? null : Ships.name(level(), ship);
        entityData.set(SHIP, name == null || name.isBlank() ? Component.empty() : Component.literal(name));
        entityData.set(STEWARD, steward() != null);
        tellTrade();
        entityData.set(SEES, !hasJob() || !inJobDimension() ? Component.empty() : job.sees());
        if (ship != null && tickCount % 100 == 0 && isBusy()
            && level().getEntities(ModRegistry.COGLING.get(), getBoundingBox().inflate(64), c -> c.isBusy() && Objects.equals(c.getOwnerUUID(), getOwnerUUID()) && ship.equals(Ships.under(c))).size() >= 3) award("crew");
    }

    boolean isBusy() {
        return switch (status()) { case WALKING, DRIVING, WORKING, CRANKING, STEERING, WATCHING, ON_CHAIN, AT_LIFT, IN_LIFT -> true; default -> false; };
    }

    /** Whoever comes aboard is greeted; on the ground only the owner is. */
    private void greet() {
        if (!isLoitering() || paused || greeted > tickCount) return;
        boolean aboard = Ships.under(this) != null;
        for (Player p : level().players()) if (!p.isSpectator() && p.distanceToSqr(this) < 36 && (aboard ? Objects.equals(Ships.under(p), Ships.under(this)) : p.getUUID().equals(getOwnerUUID())) && hasLineOfSight(p)) {
            greeted = tickCount + GREET_AGAIN;
            if (!isPassenger()) lookAt(p, 90, 30);
            salute();
            return;
        }
    }

    /** For whoever it meets on its first day: seen, not heard. */
    void saluteQuietly() { level().broadcastEntityEvent(this, EVENT_SALUTE); }

    public void salute() {
        level().broadcastEntityEvent(this, EVENT_SALUTE);
        say(Noise.SALUTE);
    }

    /** Sits where its card told it to, and nothing keeps it there. */
    public boolean mayStandUp() { return getVehicle() instanceof com.simibubi.create.content.contraptions.actors.seat.SeatEntity && !ride.isPut() && !aboard.isHeld(); }
    boolean isUp() { return hasJob() && job.isUp(); }
    public void award(String name) { if (level() instanceof ServerLevel s) Awards.give(s, getOwnerUUID(), name); }
    public void taught() { award("taught"); }

    public Component at() { return entityData.get(AT); }
    public void setAt(Component c) { entityData.set(AT, c); }
    public Component seen() { return entityData.get(SEES); }
    public Component shipName() { return entityData.get(SHIP); }
    /** What it is called for its work. Null without any. */
    @Nullable public Trade trade() { return Trade.byNumber(entityData.get(TRADE)); }
    public void showTrade(@Nullable Trade t) { entityData.set(TRADE, t == null ? -1 : t.ordinal()); }
    /** The vehicle whose crew it belongs to. Null ashore. */
    @Nullable public net.coglings.ships.Craft craft() { return net.coglings.ships.Craft.byNumber(entityData.get(CRAFT)); }
    public void showCraft(@Nullable net.coglings.ships.Craft c) { entityData.set(CRAFT, c == null ? -1 : c.ordinal()); }

    /** A few specialists do their own work for the player they travel with, also with a crate on their back. */
    boolean hasWorkOnTheRoad() { return party.isIn() && job != null && (has(Upgrade.DOCTORS_BAG) && tradeNow() == Trade.MEDIC || has(Upgrade.DIVING_BELL) && tradeNow() == Trade.TIDE_WATCHER); }

    private void tellTrade() {
        Trade seat = seated();
        if (seat != null && seat != trade()) award("job/" + (seat == Trade.CONDUCTOR ? "conductor" : "stock_keeper")); // for quests
        showTrade(seat != null ? seat : party.isIn() && (hasFrame() || specialty() instanceof Specialty s && s.serves(Trade.PORTER)) && !isMechanic() && !(job instanceof net.coglings.entity.job.GuardJob) && !hasWorkOnTheRoad() ? Trade.PORTER : job == null ? null : tradeNow());
        showCraft(job == null ? null : craftNow());
    }

    /** Who steps ashore for a moment still belongs to the ship that its card is about. */
    @Nullable
    private net.coglings.ships.Craft craftNow() {
        UUID ship = Ships.under(this);
        for (WorkPoint p : workCard().points()) if (ship == null) ship = p.ship().orElse(null);
        if (ship != null) return level() instanceof ServerLevel s ? net.coglings.ships.Craft.of(s, ship) : null;
        return trade() == Trade.DRIVER ? net.coglings.ships.Craft.CAR : trade() == Trade.ROWER ? net.coglings.ships.Craft.SHIP : null;
    }

    /** What a seat makes of it, with Create's own rules: at the controls of a train that has a schedule, or beside a Stock Ticker. */
    @Nullable
    private Trade seated() {
        if (getVehicle() instanceof com.simibubi.create.content.trains.entity.CarriageContraptionEntity t)
            return t.hasSchedule() && t.getContraption() instanceof com.simibubi.create.content.trains.entity.CarriageContraption c && c.getSeatOf(getUUID()) instanceof BlockPos seat && c.conductorSeats.containsKey(seat) ? Trade.CONDUCTOR : null;
        if (getVehicle() instanceof com.simibubi.create.content.contraptions.actors.seat.SeatEntity)
            for (Direction d : Direction.Plane.HORIZONTAL) for (int up = 0; up < 2; up++)
                if (level().getBlockState(blockPosition().relative(d).above(up)).getBlock() instanceof com.simibubi.create.content.logistics.stockTicker.StockTickerBlock) return Trade.STOCK_KEEPER;
        return null;
    }

    /** Without a card, but not without work. */
    boolean onDuty() { return status() == CoglingStatus.IDLE && trade() instanceof Trade t && !t.hasHat(); }

    public net.minecraft.network.chat.MutableComponent doing() {
        return onDuty() ? Component.translatable("create_coglings.status.seated") : status().text();
    }

    private Trade tradeNow() {
        WorkCard w = workCard();
        if (job instanceof net.coglings.entity.job.HaulJob h && h.isSteward() && w.trade() != Trade.COOK) return Trade.STEWARD;
        if (job instanceof net.coglings.entity.job.HaulJob h && h.isCook()) return Trade.withKit(w);
        Trade t = Trade.of(w, tool(), Ships.under(this) != null);
        if (t == Trade.DRIVER && (getVehicle() instanceof net.minecraft.world.entity.vehicle.Boat || getVehicle() == null && startsOnWater(w))) return Trade.ROWER;
        if (t == Trade.FARMER && w.trade() == null && has(Upgrade.JACKHAMMER)) return Trade.MINER; // it does without the pickaxe that would tell
        return t == Trade.MECHANIC && CoglingsConfig.get(CoglingsConfig.SPONGES) && onHead().is(net.minecraft.world.item.Items.SPONGE) ? Trade.MOPPER : t;
    }

    private boolean startsOnWater(WorkCard w) {
        if (w.route().path().isEmpty()) return false;
        BlockPos p = w.route().path().get(0);
        return level().isLoaded(p) && (level().getFluidState(p).is(net.minecraft.tags.FluidTags.WATER) || level().getFluidState(p.below()).is(net.minecraft.tags.FluidTags.WATER));
    }

    // ------------------------------------------------------------------------------------------------ helpers for its work

    private boolean inJobDimension() {
        Optional<ResourceKey<Level>> d = workCard().dimension();
        return d.isEmpty() || d.get() == level().dimension();
    }

    void halt() {
        join(null);
        if (job != null) job.interrupt();
        dockVisit.leave();
        post.leave();
        travel.stop();
        getNavigation().stop();
    }

    /** In a party its cards stay in it, and sleep. */
    boolean hasJob() { return job != null && !party.isIn(); }
    boolean hasCard() { return job != null; }
    boolean wantsPack() { return party.isIn() ? isMechanic() && !party.isTending() && packs.charge() < 0.9 * packs.chargeLimit() : job != null && job.wantsPack(); }
    /** The animal that it leads on a rope. */
    @Nullable net.minecraft.world.entity.animal.Animal led() { return job instanceof net.coglings.entity.job.HerdJob h ? h.led() : null; }
    /** Looks after others, if only in its spare time. */
    boolean isMechanic() { return job != null && helps(workCard()) || spareCard() instanceof WorkCard w && helps(w); }
    private static boolean helps(WorkCard w) { return w.job() == Job.MAINTAIN && !(w.trade() != null && w.trade().isSpecialist()); }
    boolean lacksRoom() { return hasJob() && job.lacksRoom(); }
    @Nullable Swim swim() { return swim; }
    public boolean swims() { return has(Upgrade.SEALS); }
    public boolean isAfloat() { return swim.isAfloat(); }
    public float swimWay(float pt) { return swim.way(pt); }
    /** 0 upright, 1 on its back in its ring. */
    public float lounge(float pt) { return swim.lounge(pt); }
    /** How far the water is above its feet, in blocks. */
    public float waterline() { return swim.waterline(); }
    public float swimRise(float pt) { return swim.rise(pt); }
    /** Standing or swimming: it can work from here, or set out from here. */
    public boolean isSteady() { return onGround() || isAfloat(); }
    /** Whether it could be in this block, on a floor or afloat. */
    public boolean canBeIn(BlockPos p) { return Travel.canStand(level(), p) || swims() && level().isLoaded(p) && level().getFluidState(p).is(net.minecraft.tags.FluidTags.WATER) && level().getBlockState(p).getCollisionShape(level(), p).isEmpty(); }

    /** A guard fit for a fight, by the card it works on. */
    boolean fights() { return onCall(net.coglings.entity.job.GuardJob.class) != null && has(Upgrade.PLATING) && (isWorking() || party.isIn() && !paused && tension > 0); }
    /** Another one's whistle: this is the foe. */
    void help(LivingEntity foe) { if (onCall(net.coglings.entity.job.GuardJob.class) instanceof net.coglings.entity.job.GuardJob g) g.help(foe); }
    /** Its work, if that is looking after the others. */
    @Nullable net.coglings.entity.job.MaintainJob isBusyMending() { return isWorking() && onCall(net.coglings.entity.job.MaintainJob.class) instanceof net.coglings.entity.job.MaintainJob m && m.isMechanic() ? m : null; }
    /** Its work, if it can help with this. */
    @Nullable net.coglings.entity.job.MaintainJob helps(net.coglings.entity.job.MaintainJob.Help h) { return isWorking() && !party.isIn() && onCall(net.coglings.entity.job.MaintainJob.class) instanceof net.coglings.entity.job.MaintainJob m && m.helps(h) ? m : null; }
    /** Whether it could set out at once: it isn't winding up or waiting for that, and nobody put it where it is. */
    boolean canComeOver() { return !isAtDock() && status() != CoglingStatus.WAITING && !isPassenger() && !ride.isPut() && job.isAtRest(); }
    public Travel travel() { return travel; }
    public Aboard aboard() { return aboard; }
    public Post post() { return post; }
    /** Client only: since when it needs its owner, or -1, and when it last did for something other than winding. */
    public int stuckSince = -1, stuckLast = -1;
    /** Client only: the highest it has been of late, in blocks, for the sign to stay clear of. */
    public float stuckTop;
    public CoglingStatus status() { return CoglingStatus.byId(entityData.get(STATUS)); }
    public void setStatus(CoglingStatus s) { entityData.set(STATUS, s.ordinal()); }

    public boolean inWorkRange(BlockPos pos) {
        double r = workRange();
        return pos.distToCenterSqr(travel.seenFrom(pos)) <= r * r;
    }

    /** False for a mark on a ship that is not here, or that has made room for another one. */
    public boolean isWhereMarked(BlockPos pos) {
        WorkPoint p = workCard().pointAt(pos);
        return p == null || p.isHere(level());
    }

    /** False for a place so far off that a marked block now in range would be out of range from there. */
    boolean keepsWorkInRange(BlockPos place, boolean ofBothCards) {
        if (party.isIn()) return true;
        double r = Math.max(1, workRange() - 2);
        return keepsInRange(workCard(), place, r) && (!ofBothCards || other.isEmpty() || keepsInRange(PunchCardItem.read(other), place, r)) && (!ofBothCards || third.isEmpty() || keepsInRange(PunchCardItem.read(third), place, r));
    }

    private boolean keepsInRange(WorkCard card, BlockPos place, double r) {
        for (WorkPoint p : card.points()) if (inWorkRange(p.pos()) && Ships.centre(level(), p.pos()).distanceToSqr(Ships.centre(level(), place)) > r * r) return false;
        return true;
    }

    /** Turns towards a block at once. */
    public void face(BlockPos pos) {
        Vec3 there = Ships.centre(level(), pos);
        double dx = there.x - getX(), dz = there.z - getZ();
        if (dx * dx + dz * dz > 1e-4) faceYaw((float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90F);
    }

    public void faceTo(Vec3 there) {
        double dx = there.x - getX(), dz = there.z - getZ();
        if (dx * dx + dz * dz > 1e-4) faceYaw((float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90F);
    }

    private boolean shuffling;

    /** A small sideways step on the same floor, never up onto a block. False when something is in the way. */
    public boolean shuffle(Vec3 step) {
        double x = getX(), z = getZ();
        shuffling = true;
        move(MoverType.SELF, step.add(0, -0.04, 0));
        shuffling = false;
        return Math.abs(getX() - x) + Math.abs(getZ() - z) > 0.005;
    }

    /** On a ship the deck is never exactly level, and a step of one block would fail by a hair. */
    @Override public float maxUpStep() { return shuffling ? 0 : Ships.under(this) != null ? super.maxUpStep() + 0.1F : super.maxUpStep(); }

    public void faceYaw(float yaw) {
        setYRot(yaw);
        setYHeadRot(yaw);
        yBodyRot = yaw;
    }

    /** On the server: whoever is near hears it, if their settings let them. */
    public void say(Noise n) { level().broadcastEntityEvent(this, n.event()); }

    /** A name, from wherever it comes, is something to be happy about. */
    @Override
    public void setCustomName(@Nullable Component name) {
        if (chatter != null && !level().isClientSide && isAddedToLevel()) chatter.renamed(getCustomName());
        super.setCustomName(name);
    }

    /** One small piece of work: turns to it, plays the arm movement and uses a little tension. */
    public void act(BlockPos pos) {
        if (has(Upgrade.EXTENDO) && !travel.inReach(pos)) Toss.stretch(this, pos);
        doWork(pos);
    }

    private void doWork(BlockPos pos) {
        face(pos);
        net.coglings.machine.Hatch.swing(level(), pos);
        stride.brake();
        spend(CoglingsConfig.ACTION_COST.get());
        level().broadcastEntityEvent(this, EVENT_ACT);
        say(Noise.WORK);
    }

    // ------------------------------------------------------------------------------------------------ the tool in its hand

    /** What it was given to work with: a guard's weapon, a herder's shears. Everything a weapon does by itself, it does here too. */
    public ItemStack tool() { return getMainHandItem(); }

    /** At work, so that a tool is of use to it. */
    public boolean canGetTool() { return hasJob() && !paused && !calledOff && tension > 0 && !isPassenger(); }

    public void setTool(ItemStack s) {
        setItemSlot(EquipmentSlot.MAINHAND, s);
        setDropChance(EquipmentSlot.MAINHAND, 0F); // it falls back into the item together with the Cogling
    }

    /** The rod goes back over its shoulder and forward again. */
    public void fling() { level().broadcastEntityEvent(this, EVENT_FLING); }
    public void bite() { level().broadcastEntityEvent(this, EVENT_BITE); }
    /** The block of water with its float in it. Available on both sides. */
    @Nullable public BlockPos bobber() { return entityData.get(BOBBER).orElse(null); }
    public void showBobber(@Nullable BlockPos p) { entityData.set(BOBBER, Optional.ofNullable(p)); }
    /** Client only. */
    public final FishingLine line = new FishingLine(this);

    public boolean isFishing(float pt) { return Mth.lerp(pt, poseO[FISH], pose[FISH]) > 0.4F; }

    /** The float is part of the picture. */
    @Override public net.minecraft.world.phys.AABB getBoundingBoxForCulling() {
        net.minecraft.world.phys.AABB b = super.getBoundingBoxForCulling();
        return line.end() == null ? b : b.minmax(new net.minecraft.world.phys.AABB(line.end(), line.end()).inflate(0.5));
    }

    /** One blow, with whatever it holds. */
    public void strike(Entity e) { strike(e, 1); }

    /** One that is so many times as hard. */
    public void strike(Entity e, double times) {
        level().broadcastEntityEvent(this, EVENT_ACT);
        hit(e, times, true);
        say(Noise.BLOW);
    }

    private static final net.minecraft.resources.ResourceLocation FORCE = Coglings.id("force");

    /** Only what it does to the other one, and to its weapon. */
    public void hit(Entity e, double times, boolean wears) {
        mastery.learn(Job.GUARD);
        var a = getAttribute(Attributes.ATTACK_DAMAGE);
        if (times != 1 && a != null) a.addOrUpdateTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(FORCE, times - 1, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        ItemStack t = tool();
        if (doHurtTarget(e) && wears && !t.isEmpty()) t.hurtAndBreak(1, this, EquipmentSlot.MAINHAND);
        if (a != null) a.removeModifier(FORCE);
    }

    // the shield of a Shieldbearer, and the spin of a Whirler

    private static final int BLOCK_COST = 30;

    /** What comes from the front stops at the shield. It has to be awake for that. */
    @Override
    public boolean isDamageSourceBlocked(DamageSource source) {
        if (has(Upgrade.SHIELD) && tension > 0 && source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.AbstractArrow a && a.getPierceLevel() == 0) {
            Vec3 from = a.getDeltaMovement().multiply(-1, 0, -1);
            if (from.lengthSqr() < 1e-4 || from.normalize().dot(Vec3.directionFromRotation(0, yBodyRot)) > 0) return true;
        }
        if (!is(Specialty.BULWARK) || tension <= 0 || paused || calledOff || source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_SHIELD) || source.getSourcePosition() == null) return super.isDamageSourceBlocked(source);
        Vec3 from = source.getSourcePosition().subtract(position()).multiply(1, 0, 1);
        return from.lengthSqr() > 1e-4 && from.normalize().dot(Vec3.directionFromRotation(0, yBodyRot)) > (knows(Talent.WIDE_RIM) ? -0.35 : 0.5);
    }

    /** The game pushes the one behind the shield. That is no good for somebody who has to hold a place. */
    @Override
    protected void blockUsingShield(LivingEntity attacker) {
        if (knows(Talent.SPIKED_RIM)) attacker.hurt(damageSources().thorns(this), 3);
        if (job instanceof net.coglings.entity.job.GuardJob g) g.moves().blocked();
    }

    @Override
    protected void hurtCurrentlyUsedShield(float amount) {
        spend(is(Specialty.BULWARK) ? BLOCK_COST : CoglingsConfig.SHIELD_COST.get());
        if (is(Specialty.BULWARK)) mastery.learn(Job.GUARD);
        if (level() instanceof ServerLevel s) {
            Vec3 front = position().add(Vec3.directionFromRotation(0, yBodyRot).scale(0.5));
            s.sendParticles(ParticleTypes.CRIT, front.x, getY() + 0.5, front.z, 6, 0.15, 0.2, 0.15, 0.2);
        }
    }

    @Override
    public net.minecraft.world.entity.projectile.ProjectileDeflection deflection(net.minecraft.world.entity.projectile.Projectile p) {
        return !level().isClientSide && job instanceof net.coglings.entity.job.GuardJob g && g.isSpinning() && knows(Talent.ARROW_BOUNCER) ? net.minecraft.world.entity.projectile.ProjectileDeflection.REVERSE : super.deflection(p);
    }

    /** Something flies out of its hands to a block, or from there into them. It pays for the throw. */
    public void toss(BlockPos to, ItemStack item, boolean back) {
        doWork(to);
        Toss.show(this, to, item, back);
    }

    /** Ticks until its hands are free again after a long throw. */
    private int still;

    /** Into its Ender Pouch, and away. Packing it takes a while. */
    public void pocket() {
        travel.stop();
        act(blockPosition());
        spend(Math.max(0, CoglingsConfig.POUCH_COST.get() - CoglingsConfig.ACTION_COST.get()));
        if (level() instanceof ServerLevel l) l.sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY(0.5), getZ(), 12, 0.25, 0.15, 0.25, 0.04);
        playSound(SoundEvents.ENDER_EYE_DEATH, 0.25F, 1.4F);
        still = 80;
    }

    /** From far away, with a Throwing Arm. It winds up again before it does anything else. */
    public void fling(BlockPos to, ItemStack item, int ticks) {
        travel.stop();
        toss(to, item, false);
        spend(Math.max(0, CoglingsConfig.ARM_COST.get() - CoglingsConfig.ACTION_COST.get()));
        playSound(SoundEvents.CROSSBOW_SHOOT, 0.25F, 1.5F);
        still = ticks;
    }

    public void rebuilt() {
        award("builder");
        service.add(Job.MAINTAIN, 1);
    }
    public void fought() {
        award("guard");
        service.add(Job.GUARD, 1);
    }
    public void herded() { award("herder"); }

    /** With a Pocket Jukebox: it is playing at the moment. Available on both sides. */
    public boolean isPlaying() { return (entityData.get(MUSIC) & PocketJukebox.PLAYING) != 0; }
    /** Music of its owner's crew is near. Available on both sides. */
    public boolean isInTime() { return (entityData.get(MUSIC) & PocketJukebox.IN_TIME) != 0; }
    /** What that music does to it. Null when there is none. Available on both sides. */
    @Nullable public net.coglings.record.Mood mood() { return PocketJukebox.mood(entityData.get(MUSIC)); }
    /** The record in its Pocket Jukebox. Available on both sides. */
    public ItemStack record() { return entityData.get(RECORD); }
    void showRecord(ItemStack s) { entityData.set(RECORD, s); }
    void showMusic(int bits) { entityData.set(MUSIC, bits); }
    PocketJukebox jukebox() { return jukebox; }
    /** Set by the client: called every tick for each one that plays. */
    public static java.util.function.Consumer<Cogling> heard = c -> {};

    public Service service() { return service; }

    private CompoundTag deedsTag;
    private long[] deeds = {};

    /** How much it has done in this job; available on both sides, on clients a few seconds late. */
    public long deeds(Job j) {
        CompoundTag t = entityData.get(DEEDS);
        if (t != deedsTag) {
            deedsTag = t;
            deeds = t.getLongArray("N");
        }
        return j.ordinal() < deeds.length ? deeds[j.ordinal()] : 0;
    }

    /** The pin it wears for this job: 0 none, 1 copper, 2 brass, 3 diamond. */
    public int pin(Job j) { return Service.grade(j, deeds(j)); }

    void showDeeds(long[] n) {
        CompoundTag t = new CompoundTag();
        t.putLongArray("N", n);
        entityData.set(DEEDS, t);
    }

    /** A new pin: a small salute for whoever is near, and a word to its owner. */
    void earned(Job j, int grade) {
        if (!(level() instanceof ServerLevel s) || !isAddedToLevel()) return;
        level().broadcastEntityEvent(this, EVENT_SALUTE);
        AllSoundEvents.CONFIRM.playOnServer(s, blockPosition(), 0.5F, 1F);
        s.sendParticles(ParticleTypes.WAX_ON, getX(), getY() + 0.7, getZ(), 8, 0.3, 0.3, 0.3, 0.5);
        if (getOwnerUUID() != null && s.getServer().getPlayerList().getPlayer(getOwnerUUID()) instanceof Player p)
            p.sendSystemMessage(Component.translatable("create_coglings.service.earned", getDisplayName(), Service.pin(j, grade)));
        award("pin");
    }

    /** A herder makes its way through a crowded pen, or a few cows could keep it in a corner for good. */
    @Override public void push(double x, double y, double z) { if (shownJob() != Job.HERD || status() != CoglingStatus.WALKING) super.push(x, y, z); }

    /** On its owner's side in everything, like a tame wolf. */
    @Override @Nullable public net.minecraft.world.scores.PlayerTeam getTeam() { return getOwner() instanceof LivingEntity o ? o.getTeam() : super.getTeam(); }

    @Override
    public boolean isAlliedTo(Entity e) {
        if (e == this || getOwnerUUID() != null && (getOwnerUUID().equals(e.getUUID()) || e instanceof OwnableEntity o && getOwnerUUID().equals(o.getOwnerUUID()))) return true;
        return getOwner() instanceof LivingEntity o ? o.isAlliedTo(e) : super.isAlliedTo(e);
    }

    /** Only the arm movement, for work that takes several blows. */
    public void swing(BlockPos pos) {
        level().broadcastEntityEvent(this, EVENT_ACT);
        say(Noise.SWING);
    }

    /** Stands in for the player who placed the Cogling, so land claims and similar mods apply their usual rules. */
    public FakePlayer hands() {
        UUID owner = getOwnerUUID();
        FakePlayer p = FakePlayerFactory.get((ServerLevel) level(), new GameProfile(owner != null ? owner : FALLBACK_OWNER, "[Cogling]"));
        p.setPos(getX(), getY(), getZ());
        p.setYRot(getYRot());
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        return p;
    }

    private static final UUID FALLBACK_OWNER = UUID.fromString("6d0c9d5e-3b1f-4c8e-9a62-0c0911463b57");

    /** Those in loaded places. */
    static int countOf(net.minecraft.server.MinecraftServer server, UUID owner) {
        int n = 0;
        for (ServerLevel l : server.getAllLevels()) n += l.getEntities(ModRegistry.COGLING.get(), c -> c.isAlive() && owner.equals(c.getOwnerUUID())).size();
        return n;
    }

    public void setOwner(@Nullable UUID id) { entityData.set(OWNER, Optional.ofNullable(id)); }
    @Override @Nullable public UUID getOwnerUUID() { return entityData.get(OWNER).orElse(null); }

    /** A dog doesn't know the difference between a slip of its owner's hand and an order. */
    public static void spareOwn(LivingChangeTargetEvent e) {
        if (e.getNewAboutToBeSetTarget() instanceof Cogling c && c.getOwnerUUID() != null && e.getEntity() instanceof OwnableEntity pet && c.getOwnerUUID().equals(pet.getOwnerUUID())) e.setCanceled(true);
    }

    /** A Cogling in the seat beside a Stock Ticker keeps the shop, and Create opens the shop at any click on it. Its own tools come first. */
    public static void beforeShop(PlayerInteractEvent.EntityInteractSpecific e) {
        Player p = e.getEntity();
        ItemStack held = e.getItemStack();
        if (p.isSpectator() || !(e.getTarget() instanceof Cogling c) || !c.isPassenger() || !(held.getItem() instanceof PunchCardItem || held.is(Tags.Items.TOOLS_WRENCH) || held.is(Tags.Items.TOOLS_BRUSH) || Upgrade.of(held) != null || isShears(held) && c.upgrades() != 0)) return;
        InteractionResult said = net.neoforged.neoforge.common.CommonHooks.onInteractEntity(p, c, e.getHand()); // claims have their say, as with any other click
        e.setCancellationResult(said != null ? said : c.interact(p, e.getHand()));
        e.setCanceled(true);
    }

    // ------------------------------------------------------------------------------------------------ spring

    public int maxTension() { return CoglingsConfig.spring(upgrades()); }
    /** Tension per tick that it takes at a dock. */
    int windingRate() { return CoglingsConfig.windingRate(upgrades()); }
    public int tension() { return tension; }

    public void setTension(int t) {
        tension = Mth.clamp(t, 0, maxTension());
        entityData.set(WOUND, tension == 0 ? 0 : Math.max(1, (int) (1000L * tension / maxTension())));
    }

    /** Tension that goes to somebody else, all of it. */
    public void pass(int amount) { setTension(tension - amount); }

    private double owed;

    /** Pays for its work. Tension comes in whole numbers, some costs don't: the rest is owed until it adds up. */
    public void spend(double amount) {
        owed += jukebox.save(amount);
        setTension(tension - (int) owed);
        owed -= (int) owed;
    }

    /** Stands still with a job to do. Someone who was paused stands still on purpose. */
    public boolean hasRunDown() { return tension <= 0 && !paused && hasJob(); }

    /** Run down, or keeping its last bit of spring for a dock it can't get to. */
    public boolean needsKey() { return hasRunDown() || status() == CoglingStatus.WAITING; }
    /** Its key turns, and nothing is heard of it. */
    public void showTurn() { level().broadcastEntityEvent(this, EVENT_KEY); }
    void cheer() { level().broadcastEntityEvent(this, EVENT_SALUTE); }
    void setAhead(@Nullable Cogling c) { entityData.set(AHEAD, c == null ? 0 : c.getId()); }
    /** Whose key it turns, in a winding line; available on both sides. */
    @Nullable public Cogling getAhead() { return entityData.get(AHEAD) != 0 && level().getEntity(entityData.get(AHEAD)) instanceof Cogling c ? c : null; }
    /** Worth a visit from a mechanic with a Winding Pack: still at work, but a good part of its spring is gone, and it isn't on its way to a dock. */
    public boolean wantsTopUp() { return wantsTopUp(0); }
    /** @param least of a full spring, for those who come sooner */
    public boolean wantsTopUp(double least) { return tension > 0 && !paused && !calledOff && hasJob() && !isAtDock() && tension <= maxTension() * Math.max(least, Math.clamp(CoglingsConfig.LOW_TENSION.get() + 0.2, 0.5, 0.9)); }
    public boolean isAtDock() { return dockVisit.isBusy(); }
    private int held;
    /** Someone is right behind it with a hand on its key: it stops walking for a moment. */
    public void holdStill() { holdStill(5); }
    void holdStill(int ticks) { held = ticks; }
    /** A crewmate winds it: the turning key, and what comes of it. */
    public void turnKey() {
        if (tickCount % 10 != 0) return;
        level().broadcastEntityEvent(this, EVENT_KEY);
        say(Noise.WIND);
    }
    public void rewind(int amount) { setTension(tension + amount); }
    private int soaked;
    /** Wet all over: nothing burns it for so long. */
    public void soak(int ticks) {
        clearFire();
        soaked = tickCount + ticks;
    }
    /** An extra plate on top: it takes the next few blows instead of the Cogling itself. */
    public void overplate(float amount) {
        fit(Attributes.MAX_ABSORPTION, amount);
        setAbsorptionAmount(amount);
    }
    public void patch(float amount) {
        heal(amount);
        playSound(SoundEvents.IRON_GOLEM_REPAIR, 0.6F, 1.5F);
    }
    /** 0 to 1; available on both sides. */
    public float wound() { return entityData.get(WOUND) / 1000F; }
    /** Client-side only: for Ponder scenes. */
    public void showWound(float share) { entityData.set(WOUND, (int) (share * 1000)); }

    public void showJob(Job j) { entityData.set(JOB, j.ordinal()); }
    private boolean shownSeated;
    public void showSeated(boolean b) { shownSeated = b; }

    // ------------------------------------------------------------------------------------------------ load

    public SimpleContainer load() { return load; }
    public boolean isCarrying() { return !load.isEmpty(); }
    public int loadLimit() {
        int n = has(Upgrade.PRECISION_FRAME) ? Math.max(CoglingsConfig.LOAD_BIG.get(), CoglingsConfig.LOAD_FRAME.get()) : has(Upgrade.FRAME) || is(Specialty.TORCH_QUIVER) ? CoglingsConfig.LOAD_FRAME.get() : has(Upgrade.RACK) ? CoglingsConfig.LOAD_RACK.get() : CoglingsConfig.LOAD.get();
        if (knows(Talent.DEEP_POCKETS)) n += n / 2;
        return job == null ? n : Math.max(n, job.loadLimit());
    }

    /** How many more kinds of things, or stacks of them, it has a place for. After its rack was taken off it may still hold more than it has places. */
    public int freePlaces() {
        int free = has(Upgrade.RACK) || has(Upgrade.PRECISION_FRAME) && party.isIn() ? RACK_PLACES : HANDS;
        for (ItemStack s : load.getItems()) if (!s.isEmpty()) free--;
        return Math.max(0, free);
    }

    public int carried() {
        int n = 0;
        for (ItemStack s : load.getItems()) n += s.getCount();
        return n;
    }

    /** With more in its Precision Cargo Frame than a plain one holds: it walks more slowly. In a party it has the pace of its player. */
    public boolean isHeavy() { return has(Upgrade.PRECISION_FRAME) && !party.isIn() && carried() > CoglingsConfig.LOAD_FRAME.get(); }
    /** And so much takes a while to load. */
    public void strapUp() {
        if (!isHeavy()) return;
        still = CoglingsConfig.BIG_TIME.get();
        playSound(SoundEvents.ARMOR_EQUIP_LEATHER.value(), 0.5F, 0.8F);
    }

    public boolean isFull() {
        return carried() >= loadLimit() || freePlaces() == 0;
    }

    public int roomFor(ItemStack stack) {
        int space = freePlaces() * stack.getMaxStackSize();
        for (ItemStack s : load.getItems()) if (!s.isEmpty() && ItemStack.isSameItemSameComponents(s, stack)) space += s.getMaxStackSize() - s.getCount();
        return Math.max(0, Math.min(space, loadLimit() - carried()));
    }

    /** Returns what did not fit. */
    public ItemStack pickUp(ItemStack stack) {
        int n = Math.min(stack.getCount(), roomFor(stack));
        ItemStack rest = stack.copyWithCount(stack.getCount() - n);
        for (int left = n; left > 0; ) { // bulk storages may hand over more than one stack at once, and the container would cut that down
            int k = Math.min(left, stack.getMaxStackSize());
            ItemStack over = load.addItem(stack.copyWithCount(k));
            if (!over.isEmpty()) { if (rest.isEmpty()) rest = over; else rest.grow(over.getCount()); }
            left -= k;
        }
        loadChanged();
        return rest;
    }

    public void loadChanged() {
        firebox.loadChanged();
        ItemStack first = ItemStack.EMPTY;
        for (ItemStack s : load.getItems()) if (!s.isEmpty()) { first = s.copyWithCount(1); break; }
        if (!ItemStack.matches(first, shownItem())) entityData.set(SHOWN, first);
    }

    public Packs packs() { return packs; }

    private FluidStack told = FluidStack.EMPTY;

    void packsChanged() {
        if (level() == null || level().isClientSide) return;
        FluidStack f = packs.tank().getFluid();
        if (f.isEmpty() ? !told.isEmpty() : !FluidStack.isSameFluidSameComponents(f, told)) {
            told = f.isEmpty() ? FluidStack.EMPTY : f.copyWithAmount(1);
            entityData.set(FLUID, told.isEmpty() ? new CompoundTag() : (CompoundTag) told.save(registryAccess()));
        }
        entityData.set(FILL, step(packs.fill()) | step(packs.charged()) << 10);
    }

    /** In 25 steps, so that pouring is not a packet every tick. */
    private static int step(float share) { return share <= 0 ? 0 : Math.clamp(Math.round(share * 25) * 40, 20, 1000); }

    private FluidStack shownFluid;
    private CompoundTag shownFluidTag;

    /** One drop of what is in the tank; available on both sides, like the two shares below. */
    public FluidStack shownFluid() {
        CompoundTag t = entityData.get(FLUID);
        if (t != shownFluidTag) {
            shownFluidTag = t;
            shownFluid = t.isEmpty() ? FluidStack.EMPTY : FluidStack.parseOptional(registryAccess(), t);
        }
        return shownFluid;
    }

    public float tankShare() { return (entityData.get(FILL) & 1023) / 1000F; }
    public float batteryShare() { return (entityData.get(FILL) >> 10 & 1023) / 1000F; }
    /** Client only: for screens and Ponder scenes. */
    public void showPacks(FluidStack fluid, float tank, float battery) {
        entityData.set(FLUID, fluid.isEmpty() ? new CompoundTag() : (CompoundTag) fluid.copyWithAmount(1).save(registryAccess()));
        entityData.set(FILL, Math.round(1000 * tank) | Math.round(1000 * battery) << 10);
    }

    public ItemStack shownItem() { return entityData.get(SHOWN); }
    public void showItem(ItemStack s) { entityData.set(SHOWN, s); }

    /** The way into a marked block, or null if it has no room for items any more. Server side only. */
    @Nullable
    public ItemPort port(WorkPoint p) {
        BlockPos pos = p.pos();
        BlockState state = level().getBlockState(pos);
        if (state.is(ItemPort.NOT_STORAGE)) return null;
        ArmInteractionPoint arm = armPoints.get(pos);
        if (arm != null && !arm.isValid()) {
            armPoints.remove(pos);
            arm = null;
        }
        if (arm == null) {
            arm = ArmInteractionPoint.create(level(), pos, state);
            if (arm != null) {
                arm.updateCachedState();
                armPoints.put(pos.immutable(), arm);
            }
        }
        if (arm != null) return new ItemPort.Arm(arm, armProxy());
        IItemHandler h = ItemPort.handler(level(), pos, p.side());
        if (h != null) return new ItemPort.Storage(h);
        if (HighSeas.fuelSlot(level(), pos) instanceof Container slot) return new ItemPort.Fuel(slot);
        HandFed fed = HandFed.of(state);
        return fed == null ? null : new ItemPort.Hand(this, p, fed, refusals);
    }

    /** Create's interaction points ask the arm using them whether it still exists. This one only answers that question and is never placed. */
    private ArmBlockEntity armProxy() {
        if (armProxy == null || armProxy.getLevel() != level()) {
            armProxy = new ArmBlockEntity(AllBlockEntityTypes.MECHANICAL_ARM.get(), blockPosition(), AllBlocks.MECHANICAL_ARM.getDefaultState());
            armProxy.setLevel(level());
        }
        return armProxy;
    }

    // ------------------------------------------------------------------------------------------------ card and parts

    /** What is written on the card it works on. Asked many times a tick, so the card is only read again when it is another one, or has been written on. */
    public WorkCard workCard() {
        if (card != readFrom) {
            readFrom = card;
            read = card.isEmpty() ? WorkCard.BLANK : PunchCardItem.read(card);
        }
        return read;
    }

    @Nullable private ItemStack readFrom;
    private WorkCard read = WorkCard.BLANK;

    // ------------------------------------------------------------------------------------------------ job boards and the ledger

    @Nullable public BlockPos board() { return board; }

    /** Standing around with nothing to do and nothing in its arms: a Job Board may hand it a card. */
    public boolean isFree() {
        return isAlive() && card.isEmpty() && other.isEmpty() && !paused && !calledOff && !packed && tension > 0 && boardShy <= 0 && !isPassenger() && !isCarrying() && !isAtDock() && !party.isIn();
    }

    public OffShift offShift() { return offShift; }

    /** Off shift at this board, where it is counted on, it can start from its seat as well. For a card that is not its own it finishes its tea first. */
    public boolean mayStart(BlockPos at, boolean own) {
        if (!at.equals(offShift.board()) || !own && offShift.isAtTea()) return false;
        return isFree() || isPassenger() && getVehicle() instanceof com.simibubi.create.content.contraptions.actors.seat.SeatEntity && !ride.isPut() && isAlive() && card.isEmpty() && other.isEmpty() && !paused && !calledOff && tension > 0 && boardShy <= 0 && !isCarrying() && !party.isIn();
    }

    /** Its card on the board is not for this time of the day. Not saved: the board says so again every two seconds. */
    private boolean offDuty;
    public void setOffDuty(boolean off) { offDuty = off; }

    /** The end of its shift. It brings away what it has in its arms and lets go of what it holds first. With a card for its spare time, it turns to that one instead. */
    private void knockOff() {
        if (board == null || !hasJob()) {
            offDuty = false;
            return;
        }
        if (!other.isEmpty() || !third.isEmpty() || calledOff || !job.isAtRest() || isCarrying() || isAtDock() || !(level().getBlockEntity(board) instanceof net.coglings.board.JobBoardBlockEntity b) || !b.knocksOff(getUUID())) return;
        offDuty = false;
        BlockPos from = board;
        board = null;
        if (isPassenger() && !ride.isPut()) stopRiding();
        setCard(ItemStack.EMPTY);
        offShift.begin(from);
    }

    /** The part without which it can do nothing that this card asks for, or null if it has all it takes. */
    @Nullable
    public Upgrade lacks(WorkCard w) {
        Upgrade u = Trade.part(w);
        return u == null || has(u) ? null : u;
    }

    /** "Nothing to do" is for those who could if there were something. */
    private CoglingStatus unlessUnfit(CoglingStatus s) {
        Upgrade u = s != CoglingStatus.NOTHING || job instanceof net.coglings.entity.job.HaulJob h && h.isSteward() ? null : lacks(workCard()); // a Cook can serve without a kit
        if (u == null) return s;
        setAt(u.needed());
        return CoglingStatus.UNFIT;
    }

    /** Whether it has what the job takes, and the job is allowed at all. */
    public boolean fits(WorkCard w) {
        if (!CoglingsConfig.allows(w.job()) || lacks(w) != null) return false;
        boolean fluid = false, items = false;
        for (net.coglings.card.WorkPoint p : w.points()) {
            if (p.mode() == net.coglings.card.PointMode.WATCH) continue;
            if (w.job() != Job.ROUTE && !inWorkRange(p.pos())) return false; // it would stand there with a card it can do nothing with
            if (w.job() != Job.HAUL || p.mode() != net.coglings.card.PointMode.TAKE || !level().isLoaded(p.pos())) continue;
            if (port(p) != null) items = true;
            else fluid |= Flow.fluids(level(), p.pos(), p.side()) != null;
        }
        return items || !fluid || has(Upgrade.TANK); // nothing but tanks to take from
    }

    /** Takes a copy of a card from a Job Board. The card stays pinned there. */
    public void hire(BlockPos from, ItemStack pinned) {
        if (offShift.isOn()) offShift.end();
        setCard(pinned.copyWithCount(1));
        offDuty = false;
        board = from.immutable();
        say(Noise.NEW_JOB);
        award("job_board");
    }

    /** Its owner has other plans for it. Cleared by hand, it keeps away from boards for a minute, or the board would have it back at once. */
    private void leaveBoard(boolean shy) {
        if (board != null) net.coglings.board.JobBoardBlockEntity.release(level(), board, getUUID());
        board = null;
        if (shy) boardShy = SHY;
    }

    /** Asked along by its owner: the card belongs to the board. */
    void quitBoard() {
        if (board == null) return;
        leaveBoard(false);
        if (lentBy != null) giveBack();
        if (other.isEmpty() && third.isEmpty()) setCard(ItemStack.EMPTY);
    }

    /** Every few seconds: is the card still pinned, and is the place still mine? If not, it is free again. */
    private void askBoard() {
        if (board == null || !level().isLoaded(board)) return;
        if (level().getBlockEntity(board) instanceof net.coglings.board.JobBoardBlockEntity b && b.employs(getUUID())) return;
        if (isAtHelm()) return; // not in the middle of steering: it asks again once it has let go
        board = null;
        if (lentBy != null) giveBack();
        if (!other.isEmpty() || !third.isEmpty() || card.isEmpty()) return; // its owner has given it more to do since: that stays
        setCard(ItemStack.EMPTY);
        for (ItemStack s : load.removeAllItems()) spawnAtLocation(s); // what it had in its arms for that job
        loadChanged();
    }

    /** Glows through walls for a little while, for whoever looks for it in the handbook. */
    public void pointOut() {
        spotted = SPOTTED;
        setGlowingTag(true);
    }

    /** Its first card, whichever it is working on. */
    private void setCard(ItemStack stack) {
        if (spareTime) {
            halt();
            swapCards();
        }
        shift = 0;
        putCard(stack);
        sortTools();
        chatter.fresh();
    }

    private void putCard(ItemStack stack) {
        if (job instanceof net.coglings.entity.job.HaulJob h) h.abandon();
        halt();
        card = stack;
        if (!card.isEmpty()) {
            party.leave(); // work comes first
            offShift.end();
        }
        job = card.isEmpty() ? null : WorkJob.create(this, workCard());
        tellCard();
        if (tickCount > 0 && job != null && !workCard().points(PointMode.WATCH).isEmpty()) award("lookout");
    }

    @Nullable
    public Job shownJob() {
        int i = entityData.get(JOB);
        return i < 0 ? null : Job.BY_ID.apply(i);
    }

    /** All of them in one number, see {@link Upgrade}. */
    public long upgrades() { return entityData.get(UPGRADES); }
    public boolean has(Upgrade u) { return u.isIn(upgrades()); }
    public boolean wearsPack() { return has(Upgrade.TANK) || has(Upgrade.BATTERY); }

    public void setUpgrades(long packed) {
        entityData.set(UPGRADES, packed);
        if (level().isClientSide) return;
        fitBody();
        setTension(tension); // a smaller spring holds less
    }

    // ------------------------------------------------------------------------------------------------ its specialty

    /** What its equipment makes of it in the right trade. Available on both sides. */
    @Nullable public Specialty specialty() { return Specialty.in(upgrades()); }
    /** The same, while it is at the work that this is for. */
    @Nullable public Specialty specialist() { return specialty() instanceof Specialty s && s.serves(trade()) ? s : null; }
    public boolean is(Specialty s) { return specialist() == s; }
    public Training training() { return Training.of(entityData.get(TRAINING)); }
    public void setTraining(Training t) { entityData.set(TRAINING, t.bits()); }
    /** It has this talent, and is at the work where that counts. */
    public boolean knows(Talent t) { return specialist() instanceof Specialty s && s.has(training(), t); }
    /** What it is called for its work: "Guard", or "Shieldbearer". */
    @Nullable public MutableComponent calling() { return trade() == null ? null : specialist() instanceof Specialty s ? s.calling(trade()) : trade().title(); }
    /** The same with its rank, if it has one. */
    @Nullable public MutableComponent callingAndRank() { return specialist() == null ? calling() : calling().append(" ").append(Training.numeral(training().rank())); }
    public Mastery mastery() { return mastery; }
    /** The rank for which it still has to be told a talent, or 0. */
    public int waitsForTalent() { return specialty() == null ? 0 : training().waiting(); }

    /** From the screen: one of the two talents of a rank. */
    void pickTalent(int rank, int side) {
        Training t = training();
        if (specialty() == null || rank < 2 || rank >= Training.RANKS || rank > t.rank() || t.pick(rank) != 0 || side < 1 || side > 2) return;
        setTraining(t.with(rank, side));
        award("step/talent"); // for a quest
        fitBody();
        level().broadcastEntityEvent(this, EVENT_SALUTE);
        AllSoundEvents.WRENCH_ROTATE.playOnServer(level(), blockPosition(), 0.8F, 1.5F);
    }

    /** All talents may be picked again, for a Precision Mechanism. */
    void relearn(Player player) {
        if (specialty() == null || training().picks() == 0) return;
        if (!player.isCreative()) {
            int at = player.getInventory().findSlotMatchingItem(AllItems.PRECISION_MECHANISM.asStack());
            if (at < 0) return;
            player.getInventory().getItem(at).shrink(1);
        }
        setTraining(training().untaught());
        fitBody();
        AllSoundEvents.WRENCH_REMOVE.playOnServer(level(), blockPosition(), 0.8F, 1.2F);
    }

    public void setUpgrade(Upgrade u, boolean on) { setUpgrades(on ? u.addTo(upgrades()) : u.removeFrom(upgrades())); }
    public boolean hasMainspring() { return has(Upgrade.MAINSPRING); }
    /** The crate of the Cargo Frame is on its back, unless a tank or battery is there already. */
    public boolean wearsCrate() { return hasFrame() && !wearsPack(); }
    /** With a tank or battery on its back it carries the crate in front of it: while something is in it, and on the way when hauling is its job. */
    public boolean holdsCrate() {
        if (!hasFrame() || !wearsPack() || isPassenger()) return false;
        CoglingStatus s = status();
        return !shownItem().isEmpty() || shownJob() == Job.HAUL && (s == CoglingStatus.WALKING || s == CoglingStatus.WORKING || s == CoglingStatus.BLOCKED);
    }
    /** A crate on its back, or a rack, which is as big. */
    public boolean hasFrame() { return has(Upgrade.FRAME) || has(Upgrade.RACK); }
    public void setMainspring(boolean b) { setUpgrade(Upgrade.MAINSPRING, b); }
    public void setFrame(boolean b) { setUpgrade(Upgrade.FRAME, b); }

    public int workRange() { return CoglingsConfig.workRange(has(Upgrade.LENS)); }
    public int dockRange() { return CoglingsConfig.dockRange(has(Upgrade.LENS)); }
    /** RPM at a Hand Crank: what the card says, as far as it can. */
    public int crankSpeed(WorkCard card) { return Math.min(card.speed(), CoglingsConfig.fastestCrank(has(Upgrade.SPEEDOMETER))); }

    /** For anything: the one for equipment comes on top. */
    public int slots() { return Upgrade.slots(upgrades()); }

    /** Returns false when it doesn't fit, after telling the player why. A specialty takes the place of the one before, or of the plain equipment that it is made from. */
    private boolean build(Player player, ItemStack held, Upgrade u) {
        boolean machine = player instanceof FakePlayer || player.isFakePlayer();
        List<Upgrade> out = u.replaces(upgrades());
        Upgrade rival = u.rival();
        if (rival != null && rival.isIn(u.insteadOf(out, upgrades()))) return refuse(player, Component.translatable("create_coglings.cogling.one_pack", getDisplayName(), rival.item().getDescription()));
        if (has(u)) return refuse(player, Component.translatable("create_coglings.cogling.has_upgrade", getDisplayName(), u.item().getDescription()));
        if (!u.fitsBeside(upgrades(), slots()) || !out.isEmpty() && machine) return refuse(player, Component.translatable(slots() == 0 ? "create_coglings.cogling.no_upgrades" : "create_coglings.cogling.slots_full", Upgrade.used(upgrades()), slots()));
        if (u.isTuned() && !held.has(ModRegistry.CHANNEL.get())) return refuse(player, Component.translatable("create_coglings.antenna.untuned"));
        for (Upgrade o : out) if (unranks(player, o) || holdsTogether(player, o, u) || isFull(player, o, u, player.isShiftKeyDown())) return false;
        Training learnt = Specialty.of(u) == null ? training() : held.getOrDefault(ModRegistry.TRAINING.get(), Training.NONE), old = training();
        if (u.isTuned()) radio(u).tune(held.get(ModRegistry.CHANNEL.get()));
        held.consume(1, player);
        if (out.contains(Upgrade.PRECISION_ROSTER)) dropNight(player);
        if (out.contains(Upgrade.PRECISION_JUKEBOX)) jukebox.clearShelf(player);
        int before = Upgrade.used(upgrades());
        setTraining(learnt);
        setUpgrades(u.insteadOf(out, upgrades()));
        int used = Upgrade.used(upgrades());
        if (status() == CoglingStatus.UNFIT) setAt(Component.empty()); // where it said what is missing
        AllSoundEvents.WRENCH_ROTATE.playOnServer(level(), blockPosition(), 0.8F, 1.3F);
        Component said = Component.translatable(used == before ? "create_coglings.cogling.equipped" : "create_coglings.cogling.upgraded", u.item().getDescription(), used, slots()).withStyle(ChatFormatting.GREEN);
        if (u.others().stream().anyMatch(out::contains)) said = Component.translatable("create_coglings.cogling.swapped", u.item().getDescription(), out.get(0).item().getDescription()).withStyle(ChatFormatting.GREEN);
        if (u == Upgrade.CASING) said = Component.translatable("create_coglings.cogling.cased", getDisplayName(), slots()).withStyle(ChatFormatting.GREEN);
        if (u == Upgrade.TOOLBOX) said = Component.translatable("create_coglings.toolbox.fill", getDisplayName()).withStyle(ChatFormatting.GREEN);
        if (u == Upgrade.BOILER || u == Upgrade.FURNACE) said = Component.translatable("create_coglings.firebox.fill", getDisplayName()).withStyle(ChatFormatting.GREEN);
        if (u == Upgrade.SCRAP) said = Component.translatable("create_coglings.scrap.fill", getDisplayName()).withStyle(ChatFormatting.GREEN);
        if (u == Upgrade.LAMPS) said = Component.translatable("create_coglings.belt.fill", getDisplayName()).withStyle(ChatFormatting.GREEN);
        if (u == Upgrade.TETHER) {
            if (tether.home() == null) tether.settle();
            said = tether.home() == null ? Component.translatable("create_coglings.tether.none", getDisplayName()).withStyle(ChatFormatting.GOLD) : Component.translatable("create_coglings.tether.tied", getDisplayName(), tether.home().pos().getX(), tether.home().pos().getY(), tether.home().pos().getZ()).withStyle(ChatFormatting.GREEN);
        }
        if (specialist() instanceof Specialty s && s.item == u) said = Component.translatable("create_coglings.cogling.specialized", getDisplayName(), callingAndRank()).withStyle(ChatFormatting.GREEN);
        player.displayClientMessage(said, true);
        if (!Firebox.burns(this)) firebox.take(player);
        for (Upgrade o : out) ItemHandlerHelper.giveItemToPlayer(player, asItem(o, old), player.getInventory().selected);
        if (Upgrade.list(upgrades()).size() >= slots()) award("specialist");
        if (Specialty.of(u) != null) award("step/specialty");
        return true;
    }

    private Radio radio(Upgrade u) { return u == Upgrade.ANTENNA ? antenna : throttle; }
    /** Under what its channel is saved. */
    static String channelOf(Upgrade u) { return u == Upgrade.ANTENNA ? "Channel" : "Valve"; }

    private ItemStack asItem(Upgrade u, Training old) {
        ItemStack s = Mastery.asItem(u, old.loosened());
        if (u.isTuned() && radio(u).channel() != null) s.set(ModRegistry.CHANNEL.get(), radio(u).channel());
        return s;
    }

    /** A list for its Scrap Hatch. One that nobody has written on would mean everything. */
    private void scrapWhat(Player player, ItemStack held) {
        if (held.isComponentsPatchEmpty()) {
            refuse(player, Component.translatable("create_coglings.scrap.blank").withStyle(ChatFormatting.GOLD));
            return;
        }
        ItemStack old = scrapList();
        entityData.set(SCRAP_LIST, held.copyWithCount(1));
        held.consume(1, player);
        if (!old.isEmpty()) player.getInventory().placeItemBackInInventory(old);
        playSound(SoundEvents.BOOK_PAGE_TURN, 0.8F, 1.1F);
        player.displayClientMessage(Component.translatable("create_coglings.scrap.listed", getDisplayName()).withStyle(ChatFormatting.GREEN), true);
    }

    private boolean refuse(Player player, Component why) {
        AllSoundEvents.DENY.playOnServer(level(), blockPosition(), 0.6F, 1F);
        player.displayClientMessage(why, true);
        return false;
    }

    /** Warns before a rank would be lost, unless the player sneaks. */
    private boolean unranks(Player player, Upgrade u) {
        if (Specialty.of(u) == null || player.isShiftKeyDown() || !training().matters()) return false;
        refuse(player, Component.translatable("create_coglings.cogling.would_lose", u.item().getDescription(), training().loss()).withStyle(ChatFormatting.GOLD));
        return true;
    }

    /** Warns before what is in a pack would be lost with it, unless another of its kind takes its place. */
    private boolean isFull(Player player, Upgrade off, @Nullable Upgrade on, boolean sure) {
        if (sure || on != null && on.plain() == off.plain()) return false;
        boolean tank = off.plain() == Upgrade.TANK && !packs.tank().isEmpty();
        if (!tank && (off.plain() != Upgrade.BATTERY || packs.charge() <= 0)) return false;
        refuse(player, Component.translatable("create_coglings.cogling." + (tank ? "tank_full" : "battery_charged"), getDisplayName()));
        return true;
    }

    /** Plating off and on again would mend it. */
    private boolean holdsTogether(Player player, Upgrade off, @Nullable Upgrade on) {
        if (off != Upgrade.PLATING && off.base() != Upgrade.PLATING || on != null && on.base() == Upgrade.PLATING) return false;
        if (getHealth() > CoglingsConfig.PLATING_HEALTH.get() || getHealth() >= getMaxHealth()) return false;
        refuse(player, Component.translatable("create_coglings.cogling.plating_holds", getDisplayName()));
        return true;
    }

    /** Shears take off what was built in last. */
    private void strip(Player player, ItemStack shears) {
        List<Upgrade> l = Upgrade.list(upgrades());
        Upgrade last = l.get(l.size() - 1);
        if (unranks(player, last) || !takeOff(player, last, player.isShiftKeyDown())) return;
        shears.hurtAndBreak(1, player, net.minecraft.world.entity.EquipmentSlot.MAINHAND);
    }

    /** Whether it is off. What is still full only comes off when the player is sure: away with it then, such as a rest too small for any bucket. */
    boolean takeOff(Player player, Upgrade u, boolean sure) {
        if (!u.isItselfIn(upgrades())) return false;
        if (isFull(player, u, null, sure) || holdsTogether(player, u, null)) return false;
        if (u == Upgrade.CASING && Upgrade.holdsMore(upgrades())) return refuse(player, Component.translatable("create_coglings.cogling.casing_holds", getDisplayName()));
        boolean roster = u == Upgrade.ROSTER || u == Upgrade.PRECISION_ROSTER, second = roster && !(other.isEmpty() && third.isEmpty());
        if (roster) {
            dropNight(player);
            dropSpare(player);
        }
        if (u == Upgrade.JUKEBOX || u == Upgrade.PRECISION_JUKEBOX) {
            jukebox.clearShelf(player);
            jukebox.take(player);
        }
        if (u == Upgrade.LAMPS && !belt.lights().isEmpty()) {
            player.getInventory().placeItemBackInInventory(belt.lights());
            belt.set(ItemStack.EMPTY);
        }
        if (u == Upgrade.TOOLBOX) toolbox.empty(player);
        Training old = training();
        if (Specialty.of(u) != null) setTraining(Training.NONE);
        setUpgrade(u, false);
        ItemHandlerHelper.giveItemToPlayer(player, asItem(u, old));
        if (u.isTuned()) radio(u).tune(null);
        if (!Firebox.burns(this)) firebox.take(player);
        if (u == Upgrade.SCRAP && !scrapList().isEmpty()) {
            player.getInventory().placeItemBackInInventory(scrapList());
            entityData.set(SCRAP_LIST, ItemStack.EMPTY);
        }
        level().playSound(null, blockPosition(), SoundEvents.SHEEP_SHEAR, SoundSource.PLAYERS, 0.8F, 1.1F);
        player.displayClientMessage(Component.translatable(second ? "create_coglings.cogling.stripped_job" : "create_coglings.cogling.stripped", u.item().getDescription(), Upgrade.used(upgrades()), slots()), true);
        return true;
    }

    public int paint() { return entityData.get(PAINT); }
    public void setPaint(int rgb) { entityData.set(PAINT, rgb); }
    public Look look() { return Look.byId(entityData.get(LOOK)); }
    public void setLook(Look l) { entityData.set(LOOK, l.ordinal()); }
    /** The parts it is put together from while its look is MIXED, and would be again. */
    public Build build() { return new Build(entityData.get(BUILD)); }
    public void setBuild(Build b) { entityData.set(BUILD, b.checked().bits()); }
    /** How much further back its key is than that of the first look, in blocks. */
    public double tail() { return look() == Look.MIXED ? 0.053 * (build().part(Parts.Slot.TORSO).joint("key").at()[2] - 3) : look().tail(); }
    public Hat hat() { return Hat.byId(entityData.get(HAT)); }
    public void setHat(Hat h) { entityData.set(HAT, h.ordinal()); }
    public int badge() { return entityData.get(BADGE); }
    public void setBadge(int n) { entityData.set(BADGE, Math.clamp(n, 0, BADGES)); }
    /** The one that is on its head: AUTO for that of its trade. */
    public Hat shownHat() { return hat() == Hat.AUTO && !(trade() instanceof Trade t && t.hasHat()) ? Hat.NONE : hat(); }
    /** Things that sit well on a head. */
    public static final TagKey<net.minecraft.world.item.Item> HEADWEAR = TagKey.create(Registries.ITEM, Coglings.id("worn_on_head"));
    public ItemStack onHead() { return entityData.get(ON_HEAD); }
    public void setOnHead(ItemStack s) { entityData.set(ON_HEAD, s); }
    /** Only on the client, and only a picture: how far it has pulled a cardboard box over itself because a creeper is near, from 0 to 1. */
    public float boxed, boxedO;
    private boolean ducks;
    /** The first look is stored as nothing at all, so that a Cogling fresh from the crafting table is the same item. */
    public static void setLook(ItemStack stack, Look l) {
        if (l == Look.ORIGINAL) stack.remove(ModRegistry.LOOK.get());
        else stack.set(ModRegistry.LOOK.get(), l);
        if (l != Look.MIXED) stack.remove(ModRegistry.BUILD.get());
    }

    /** With the parts as well, if it is made of parts. */
    private void setLookOf(ItemStack stack) {
        setLook(stack, look());
        if (look() == Look.MIXED) stack.set(ModRegistry.BUILD.get(), build());
    }
    @Nullable public BlockPos crank() { return entityData.get(CRANK).orElse(null); }
    public void setCrank(@Nullable BlockPos pos) { entityData.set(CRANK, Optional.ofNullable(pos)); }

    // ------------------------------------------------------------------------------------------------ players

    /** What the new job has no use for would keep its arms full for good. */
    void handOver(Player player) {
        for (ItemStack s : load.removeAllItems()) player.getInventory().placeItemBackInInventory(s);
        loadChanged();
    }

    /** Away with the spare-time card; what was fetched for it goes to the player. */
    private void dropSpare(Player player) {
        setSpare(ItemStack.EMPTY);
        for (ItemStack s : otherLoad.removeAllItems()) player.getInventory().placeItemBackInInventory(s);
    }

    // ------------------------------------------------------------------------------------------------ the cubby

    /** The cubby it sleeps in, and the one it is walking to. */
    @Nullable private BlockPos cubby, home;
    /** Knocked out of its cubby: it stays out for a while, so that it can be handed something. */
    // ------------------------------------------------------------------------------------------------ for the fun of it

    /** What the client shows of all this. */
    public final Charm charm = new Charm();
    private static final int OVERWIND = 10, WHIRL = 60, DIZZY = 60, TIP_AGAIN = 600, AWAY_LONG = 24000, PLAY_AGAIN = 2400, THROW = 30, THROWS = 6, FIRE_RANGE = 6;
    private int pats, patted = -100, whirling, tipShy, playShy, game, fireShy;
    private boolean round;
    @Nullable private Vec3 whirlAt;
    @Nullable private Cogling pal;
    private long ownerSeen;
    @Nullable private BlockPos fire, fireSeat;

    /** The day of the year it was made, as month * 100 + day, or 0 as long as it doesn't know. */
    public int buildDay() { return entityData.get(BUILT); }
    public void setBuildDay(int day) { entityData.set(BUILT, day); }
    private static int today() {
        java.time.LocalDate d = java.time.LocalDate.now();
        return d.getMonthValue() * 100 + d.getDayOfMonth();
    }

    /** For one from before build days were kept: always the same day for the same Cogling, but never this one, or a whole crew would celebrate the update. */
    private int someDay() {
        java.time.LocalDate d = java.time.LocalDate.ofYearDay(2025, 1 + Math.floorMod(getUUID().hashCode(), 365));
        int day = d.getMonthValue() * 100 + d.getDayOfMonth();
        if (day != today()) return day;
        d = d.plusDays(1);
        return d.getMonthValue() * 100 + d.getDayOfMonth();
    }

    private static void charmed(Cogling c, byte event) {
        c.level().broadcastEntityEvent(c, event);
        Coglings.LOG.debug("Charm {} for {} at {}", event, c.getName().getString(), c.blockPosition());
    }

    /** An empty hand on a full spring is a pat on the head. Ten in a row are too much of a good thing. */
    private void pat() {
        if (whirling > 0 || isTuckedIn()) return;
        pats = tickCount - patted <= 15 ? pats + 1 : 1;
        patted = tickCount;
        if (pats >= OVERWIND && CoglingsConfig.OVERWIND.get() && !isPassenger() && !isAtHelm() && onGround()) {
            pats = 0;
            halt();
            whirling = WHIRL + DIZZY;
            whirlAt = null;
            level().broadcastEntityEvent(this, EVENT_KEY);
            say(Noise.WOUND);
        } else if (CoglingsConfig.PATS.get()) charmed(this, Charm.PAT);
    }

    /** Round and round, then down on the floor until the world stops turning. */
    private void whirl() {
        whirling--;
        if (tension <= 0 || isPassenger() || paused) {
            whirling = 0;
            return;
        }
        if (whirlAt == null) { // round the place where it stands, if there is floor all around. On a deck it spins on the spot
            whirlAt = position();
            round = Ships.under(this) == null && onGround();
            for (int i = 0; i < 8 && round; i++) round = Travel.canStand(level(), BlockPos.containing(whirlAt.add(1.3 * Math.cos(i * Math.PI / 4), 0.2, 1.3 * Math.sin(i * Math.PI / 4))));
        }
        if (whirling >= DIZZY) {
            setStatus(CoglingStatus.OVERWOUND);
            double turn = (WHIRL + DIZZY - whirling) * 0.33;
            if (round) getMoveControl().setWantedPosition(whirlAt.x + 1.1 * Math.cos(turn), whirlAt.y, whirlAt.z + 1.1 * Math.sin(turn), 1.5);
            else {
                setYRot(getYRot() + 40);
                setYBodyRot(getYRot());
                setYHeadRot(getYRot());
            }
            if (whirling % 8 == 0) level().broadcastEntityEvent(this, EVENT_KEY);
        } else {
            if (whirling == DIZZY - 1) getNavigation().stop();
            setStatus(CoglingStatus.DIZZY);
        }
    }

    /** Two on their way that come past each other tip their hats. */
    private void tipHat() {
        Vec3 ahead = Vec3.directionFromRotation(0, yBodyRot);
        for (Cogling o : level().getEntities(ModRegistry.COGLING.get(), getBoundingBox().inflate(3.5, 1, 3.5), o -> o != this && o.status() == CoglingStatus.WALKING && o.tipShy <= o.tickCount)) {
            Vec3 to = o.position().subtract(position()).normalize();
            if (ahead.dot(to) < 0.3 || Vec3.directionFromRotation(0, o.yBodyRot).dot(to) > -0.3 || !hasLineOfSight(o)) continue; // only face to face
            tipShy = tickCount + TIP_AGAIN;
            o.tipShy = o.tickCount + TIP_AGAIN;
            charmed(this, Charm.TIP);
            charmed(o, Charm.TIP);
            return;
        }
    }

    /** Its owner is back after a long time away: whoever has nothing to do waves, instead of the usual salute. */
    private void welcome() {
        if (getOwnerUUID() == null || !(level().getPlayerByUUID(getOwnerUUID()) instanceof Player p) || p.isSpectator() || p.distanceToSqr(this) > 24 * 24) return;
        long now = level().getGameTime();
        if (ownerSeen != 0 && now - ownerSeen > AWAY_LONG && CoglingsConfig.WELCOME.get() && isLoitering() && !paused) {
            if (p.distanceToSqr(this) > 12 * 12 || !hasLineOfSight(p)) return; // not yet: it waits until it sees them
            if (!isPassenger()) lookAt(p, 90, 30);
            charmed(this, Charm.WAVE);
            greeted = tickCount + GREET_AGAIN;
        }
        ownerSeen = now;
    }

    private boolean idles() {
        return switch (status()) { case IDLE, NOTHING, RESTING, STANDBY, AT_EASE, OFF_SHIFT -> !paused && !offShift.isAtTea() && onGround() && !isPassenger() && shownItem().isEmpty(); default -> false; };
    }

    /** Head and body both, or the body stays as it was and the head follows whoever walks by. */
    void wave() { charmed(this, Charm.WAVE); }
    void cannonball() { charmed(this, Charm.BALL); }
    void highFive() { charmed(this, Charm.FIVE); }
    /** Nothing to do, or a break: time for its owner. */
    boolean hasTimeToPlay() { return isLoitering() && !paused && status() != CoglingStatus.FORBIDDEN && !offShift.isSipping() && game == 0; }
    void raiseCan() { charmed(this, Charm.TEA); }

    void faceMate(Cogling o) {
        lookAt(o, 360, 30);
        setYBodyRot(getYRot());
        setYHeadRot(getYRot());
    }

    /** Two with nothing to do throw a cog back and forth. The one that asked keeps count for both. */
    private void play() {
        if (game > 0) {
            game--;
            if (pal == null) return;
            if (!pal.isAlive() || !idles() || !pal.idles() || pal.distanceToSqr(this) > 49) {
                game = pal.game = 0;
                pal = null;
                return;
            }
            if (game % 10 == 0) {
                faceMate(pal);
                pal.faceMate(this);
            }
            if (game % THROW == THROW / 2) charmed(game / THROW % 2 == 0 ? this : pal, Charm.TOSS);
            if (game == 0) pal = null;
        } else if (playShy > 0) playShy--;
        else if ((tickCount + getId()) % 40 == 0 && CoglingsConfig.CATCH.get() && idles() && random.nextInt(12) == 0)
            for (Cogling o : level().getEntities(ModRegistry.COGLING.get(), getBoundingBox().inflate(5, 1, 5), o -> o != this && o.game == 0 && o.playShy == 0 && o.idles() && o.distanceToSqr(this) > 4 && hasLineOfSight(o))) {
                pal = o;
                game = o.game = THROWS * THROW;
                playShy = o.playShy = PLAY_AGAIN + random.nextInt(PLAY_AGAIN);
                break;
            }
    }

    private boolean isLit(BlockPos p) {
        BlockState s = level().getBlockState(p);
        return s.getBlock() instanceof net.minecraft.world.level.block.CampfireBlock && s.getValue(net.minecraft.world.level.block.CampfireBlock.LIT);
    }

    /** A free place two blocks from the fire, on its level or a step up or down. Everyone starts looking at another side. */
    @Nullable private BlockPos seatAt(BlockPos fire) {
        List<BlockPos> ring = new java.util.ArrayList<>();
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) if (Math.max(Math.abs(x), Math.abs(z)) == 2 && Math.abs(x) + Math.abs(z) < 4) ring.add(fire.offset(x, 0, z));
        List<Cogling> others = level().getEntities(ModRegistry.COGLING.get(), new AABB(fire).inflate(4), o -> o != this && o.fireSeat != null);
        for (int i = 0; i < ring.size(); i++) for (int dy : new int[] {0, -1, 1}) {
            BlockPos seat = ring.get(Math.floorMod(i * 5 + getId(), ring.size())).above(dy);
            if (Travel.canStand(level(), seat) && level().getBlockState(seat).getFluidState().isEmpty() && others.stream().noneMatch(o -> seat.equals(o.fireSeat))) return seat;
        }
        return null;
    }

    /** Off duty at night: a seat at a campfire, if one burns nearby. */
    @Nullable private CoglingStatus fireside() {
        if (!CoglingsConfig.FIRESIDE.get() || !level().isNight() || !isFree() || Ships.under(this) != null) {
            fire = fireSeat = null;
            return null;
        }
        if (fire == null) {
            if ((tickCount + getId()) % 200 != 0 || fireShy > tickCount) return null;
            fire = BlockPos.findClosestMatch(blockPosition(), FIRE_RANGE, 2, this::isLit).map(BlockPos::immutable).orElse(null);
            fireSeat = fire == null ? null : seatAt(fire);
            if (fireSeat == null) {
                fire = null;
                return null;
            }
        }
        if (tickCount % 40 == 0 && !isLit(fire)) {
            fire = fireSeat = null;
            return null;
        }
        switch (travel.onto(fireSeat)) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> {
                fire = fireSeat = null;
                fireShy = tickCount + 600;
                return null;
            }
            case ARRIVED -> { }
        }
        if (status() != CoglingStatus.BY_THE_FIRE || tickCount % 40 == 0) { // its face to the fire
            setYRot((float) (Mth.atan2(fire.getZ() + 0.5 - getZ(), fire.getX() + 0.5 - getX()) * Mth.RAD_TO_DEG) - 90);
            setYBodyRot(getYRot());
            setYHeadRot(getYRot());
        }
        return CoglingStatus.BY_THE_FIRE;
    }

    private int cubbyShy;
    private static final int CUBBY_SHY = 1200;

    @Nullable public BlockPos cubby() { return cubby; }
    public boolean isTuckedIn() { return level().isClientSide ? status() == CoglingStatus.TUCKED_IN : cubby != null; }

    /** Between shifts near its board, if there is a seat; then at the fire or in bed, and otherwise standing by the board. */
    private CoglingStatus offHours() {
        CoglingStatus s = offShift.tick();
        if (s == null) s = homing();
        return s == CoglingStatus.IDLE && offShift.isOn() ? offShift.stand() : s;
    }

    /** With nothing to do, it looks for a free cubby now and then, walks up to its door and goes in. */
    private CoglingStatus homing() {
        CoglingStatus atFire = fireside();
        if (atFire != null) {
            home = null;
            return atFire;
        }
        CoglingStatus inPool = pool.tick();
        if (inPool != null) {
            home = null;
            return inPool;
        }
        if (cubbyShy > 0 || !isFree() || Ships.under(this) != null) {
            home = null;
            return CoglingStatus.IDLE;
        }
        if (home == null) {
            if (tickCount % 100 != 50) return CoglingStatus.IDLE;
            home = net.coglings.cubby.CubbyBlockEntity.nearest(this);
            if (home == null) return CoglingStatus.IDLE;
        }
        if (!(level().getBlockEntity(home) instanceof net.coglings.cubby.CubbyBlockEntity be) || !be.takes(this)) {
            home = null;
            return CoglingStatus.IDLE;
        }
        BlockState s = level().getBlockState(home);
        Direction door = s.hasProperty(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING) ? s.getValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING) : Direction.NORTH;
        switch (travel.beside(home, door)) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> { home = null; cubbyShy = 200; return CoglingStatus.IDLE; } // no way to its door: look again later
            case ARRIVED -> { }
        }
        BlockPos in = home;
        home = null;
        halt();
        be.claim(this);
        cubby = in;
        setPos(in.getX() + 0.5, in.getY() + 0.05, in.getZ() + 0.5);
        setDeltaMovement(Vec3.ZERO);
        setYRot(door.toYRot());
        return CoglingStatus.TUCKED_IN;
    }

    /** Asleep in its cubby nothing about it runs. Once a second it asks whether it is wanted, or its home is gone. */
    private void nap() {
        Roster.note(this);
        boolean homeless = !(level().getBlockEntity(cubby) instanceof net.coglings.cubby.CubbyBlockEntity be) || !be.holds(this);
        if (!homeless && status() != CoglingStatus.TUCKED_IN) setStatus(CoglingStatus.TUCKED_IN); // the status is not saved: after a reload it would count as run down
        if (homeless || !card.isEmpty() || !other.isEmpty() || member != null || party.isIn() || isPassenger() || !CoglingsConfig.CUBBIES.get()) leaveCubby(false);
    }

    /** Out of the door. Knocked out by hand, it keeps away from cubbies for a minute. */
    public void leaveCubby(boolean knocked) {
        BlockPos from = cubby;
        if (from == null) return;
        cubby = null;
        if (knocked) cubbyShy = CUBBY_SHY;
        BlockState s = level().getBlockState(from);
        if (level().getBlockEntity(from) instanceof net.coglings.cubby.CubbyBlockEntity be) be.release(this);
        Direction door = s.hasProperty(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING) ? s.getValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING) : Direction.NORTH;
        BlockPos out = !(s.getBlock() instanceof net.coglings.cubby.CubbyBlock) ? from : from.relative(door); // its home is gone: it stands where it stood
        if (out != from && !level().getBlockState(out).getCollisionShape(level(), out).isEmpty()) out = from.above(); // walled in: onto the roof
        setPos(out.getX() + 0.5, out.getY(), out.getZ() + 0.5);
        setStatus(CoglingStatus.IDLE);
    }
    /** Coming along with a player, in a party. */
    public Party party() { return party; }
    /** The one of a party that carries for it. */
    public boolean isPorter() { return party.isIn() && has(Upgrade.FRAME); }

    /** What one that comes along is handed goes into its arms: a few things, or up to four full stacks with a Cargo Frame. */
    boolean carryFor(ItemStack held) {
        int before = held.getCount(), room = has(Upgrade.FRAME) ? Integer.MAX_VALUE : loadLimit() - carried(), places = freePlaces();
        for (int i = 0; i < load.getContainerSize() && !held.isEmpty() && room > 0; i++) {
            ItemStack s = load.getItem(i);
            int n = Math.min(room, Math.min(held.getCount(), s.isEmpty() ? held.getMaxStackSize() : ItemStack.isSameItemSameComponents(s, held) ? s.getMaxStackSize() - s.getCount() : 0));
            if (n <= 0 || s.isEmpty() && places-- <= 0) continue;
            if (s.isEmpty()) load.setItem(i, held.split(n));
            else {
                s.grow(n);
                held.shrink(n);
            }
            room -= n;
        }
        if (held.getCount() == before) return false;
        loadChanged();
        playSound(SoundEvents.ITEM_PICKUP, 0.5F, 1.3F);
        return true;
    }

    /** Whether this player may use it. Everyone may, unless the config keeps Coglings for their owners. */
    public boolean obeys(Player p) { return !CoglingsConfig.get(CoglingsConfig.OWNER_ONLY) || isFriend(level(), getOwnerUUID(), p); }

    /** Its owner, whoever is on the owner's team, and operators. */
    public static boolean isFriend(Level level, @Nullable UUID owner, Player p) {
        if (owner == null || owner.equals(p.getUUID()) || p.hasPermissions(2)) return true;
        if (net.coglings.compat.Parties.together(level.getServer(), owner, p.getUUID())) return true; // a party of Open Parties and Claims
        net.minecraft.world.scores.PlayerTeam team = p.getTeam();
        if (team == null) return false;
        Player there = level.getPlayerByUUID(owner);
        if (there != null) return there.getTeam() == team;
        if (level.getServer() == null) return true; // a player's own game doesn't know who is far away: the server decides
        net.minecraft.server.level.ServerPlayer on = level.getServer().getPlayerList().getPlayer(owner);
        if (on != null) return on.getTeam() == team;
        var names = level.getServer().getProfileCache();
        return names != null && names.get(owner).map(g -> level.getScoreboard().getPlayersTeam(g.getName()) == team).orElse(false);
    }

    /** Before anything else, also before leads and name tags. */
    public static void askOwner(PlayerInteractEvent.EntityInteract e) {
        if (!(e.getTarget() instanceof Cogling c) || e.getEntity().isSpectator()) return;
        if (c.obeys(e.getEntity())) {
            if (c.party.isAskedAlong(e.getEntity(), e.getHand())) { // before the game ties the rope on
                if (!e.getLevel().isClientSide && (!c.lost || LostCogling.adopt(c, e.getEntity())) && c.party.ask(e.getEntity())) { // a lost one is found first
                    c.calledOff = false;
                    c.award("porter");
                }
                e.setCancellationResult(InteractionResult.sidedSuccess(e.getLevel().isClientSide));
                e.setCanceled(true);
            }
            return;
        }
        if (e.getHand() == InteractionHand.MAIN_HAND && c.asksGuest(e.getEntity())) { // guests are welcome, whoever owns the place
            e.setCancellationResult(InteractionResult.SUCCESS);
            e.setCanceled(true);
            return;
        }
        if (!e.getLevel().isClientSide && e.getHand() == InteractionHand.MAIN_HAND) c.tell(e.getEntity(), "not_yours");
        e.setCancellationResult(InteractionResult.FAIL);
        e.setCanceled(true);
    }

    /** Shows the menu to a guest at one of its tables. On the client it can only be guessed that they are one. */
    private boolean asksGuest(Player p) {
        if (p.isShiftKeyDown() || p.isFakePlayer() || !entityData.get(STEWARD)) return false;
        if (level().isClientSide) return true;
        if (!(p instanceof net.minecraft.server.level.ServerPlayer s) || steward() == null || tension <= 0 || !steward().isGuest(p)) return false; // one that has run down is wound first
        steward().showMenu(s);
        return true;
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || player.isSpectator()) return InteractionResult.PASS;
        ItemStack held = player.getItemInHand(hand);
        boolean client = level().isClientSide;
        if (held.getItem() instanceof HandbookItem) {
            if (client) HandbookItem.ask.accept(this);
            return InteractionResult.sidedSuccess(client);
        }
        if (lost && !client && !LostCogling.adopt(this, player)) return InteractionResult.CONSUME;
        if (held.is(Tags.Items.TOOLS_WRENCH)) {
            if (!client) {
                if (player.isShiftKeyDown()) packUp(player);
                else {
                    paused = !paused;
                    ride.free();
                    if (!paused) calledOff = false; // the player's word counts more than a bell that may be out of reach by now
                    travel.forget();
                    IWrenchable.playRotateSound(level(), blockPosition());
                    tell(player, !paused ? "resumed" : isAtHelm() ? "halting" : "paused");
                }
            }
            return InteractionResult.sidedSuccess(client);
        }
        if (held.getItem() instanceof PunchCardItem) {
            if (!client) {
                if (player.isShiftKeyDown() && !card.isEmpty()) { // copy its job onto the card
                    WorkCard spare = spareCard();
                    boolean second = spare != null && PunchCardItem.read(held).equals(firstCard()); // once more for the other one
                    boolean last = !third.isEmpty() && PunchCardItem.read(held).equals(spare == null ? firstCard() : spare);
                    PunchCardItem.writeOne(player, hand, held, last ? PunchCardItem.read(third) : second ? spare : firstCard());
                    AllSoundEvents.CLIPBOARD_CHECKMARK.playOnServer(level(), blockPosition());
                    tell(player, second ? "copied_spare" : "copied");
                } else if ((player instanceof FakePlayer || player.isFakePlayer()) && !card.isEmpty() && PunchCardItem.read(held).equals(firstCard())) {
                    // a Deployer with a card briefs whoever comes past, once: someone who has that job already is left to get on with it
                } else if (!PunchCardItem.read(held).hasWork()) {
                    AllSoundEvents.DENY.playOnServer(level(), blockPosition(), 0.6F, 1F);
                    tell(player, PunchCardItem.read(held).job() == Job.ROUTE ? "no_route" : "blank_card");
                } else if (PunchCardItem.read(held).job() == Job.ROUTE && !PunchCardItem.read(held).points(PointMode.WORK).isEmpty() && !net.coglings.route.Order.isEnough(PunchCardItem.read(held))) {
                    AllSoundEvents.DENY.playOnServer(level(), blockPosition(), 0.6F, 1F);
                    player.displayClientMessage(net.coglings.route.Order.next(PunchCardItem.read(held)).ask().withStyle(ChatFormatting.RED), true);
                } else if (PunchCardItem.read(held).job() == Job.ROUTE && PunchCardItem.read(held).points(PointMode.WORK).isEmpty() && Ships.under(this) != null && !isNearCar()) { // it doesn't know yet how to sail
                    AllSoundEvents.DENY.playOnServer(level(), blockPosition(), 0.6F, 1F);
                    player.displayClientMessage(net.coglings.route.Order.AHEAD.ask().withStyle(ChatFormatting.RED), true);
                } else if (isAtHelm()) {
                    AllSoundEvents.DENY.playOnServer(level(), blockPosition(), 0.6F, 1F);
                    tell(player, "under_way");
                } else if (!CoglingsConfig.allows(PunchCardItem.read(held).job())) {
                    AllSoundEvents.DENY.playOnServer(level(), blockPosition(), 0.6F, 1F);
                    player.displayClientMessage(CoglingStatus.FORBIDDEN.text(), true);
                } else if (PunchCardItem.read(held).lacks() != null) {
                    AllSoundEvents.DENY.playOnServer(level(), blockPosition(), 0.6F, 1F);
                    tell(player, "lacks_" + PunchCardItem.read(held).lacks().getSerializedName());
                } else if (PunchCardItem.read(held).isNight()) {
                    String no = takeNight(held);
                    if (no == null) say(Noise.NEW_JOB);
                    else AllSoundEvents.DENY.playOnServer(level(), blockPosition(), 0.6F, 1F);
                    player.displayClientMessage(no != null ? Component.translatable("create_coglings.cogling." + no, getDisplayName(), Upgrade.PRECISION_ROSTER.item().getDescription()).withStyle(ChatFormatting.RED)
                        : Advice.behind(Component.empty().append(Component.translatable("create_coglings.cogling.new_night_job", getDisplayName(), PunchCardItem.read(held).calling().title()).withStyle(ChatFormatting.GREEN)), lacks(PunchCardItem.read(held)) instanceof Upgrade u ? Advice.fit(u) : null), true);
                } else if (PunchCardItem.read(held).isSpare()) {
                    String no = takeSpare(held);
                    if (no == null) say(Noise.NEW_JOB);
                    else AllSoundEvents.DENY.playOnServer(level(), blockPosition(), 0.6F, 1F);
                    if (no != null) player.displayClientMessage(Component.translatable("create_coglings.cogling." + no, getDisplayName(), Upgrade.ROSTER.item().getDescription()).withStyle(ChatFormatting.RED), true);
                    else player.displayClientMessage(Advice.behind(Component.empty().append(Component.translatable("create_coglings.cogling.new_spare_job", getDisplayName(), PunchCardItem.read(held).calling().title()).withStyle(ChatFormatting.GREEN)), lacks(PunchCardItem.read(held)) instanceof Upgrade u ? Advice.fit(u) : null), true);
                } else if (!(other.isEmpty() && third.isEmpty()) && PunchCardItem.read(held).job() == Job.ROUTE) {
                    AllSoundEvents.DENY.playOnServer(level(), blockPosition(), 0.6F, 1F);
                    tell(player, "route_alone");
                } else if (spareCard() != null && areFarApart(PunchCardItem.read(held), spareCard()) || !third.isEmpty() && !byNight && areFarApart(PunchCardItem.read(held), PunchCardItem.read(third))) {
                    AllSoundEvents.DENY.playOnServer(level(), blockPosition(), 0.6F, 1F);
                    tell(player, "too_far");
                } else {
                    calledOff = false;
                    ride.free();
                    leaveBoard(false);
                    if (byNight) turnDay(); // it is the job for the day
                    setCard(held.copyWithCount(1)); // the card itself stays with the player
                    if (isCarrying() && !job.canDeliver()) handOver(player);
                    say(Noise.NEW_JOB);
                    if (workCard().job() == Job.CRANK && workCard().speed() > crankSpeed(workCard())) player.displayClientMessage(Component.translatable("create_coglings.cogling.needs_speedometer", getDisplayName(), crankSpeed(workCard()), Upgrade.SPEEDOMETER.item().getDescription()).withStyle(ChatFormatting.GOLD), true);
                    else player.displayClientMessage(Advice.behind(Component.empty().append(Component.translatable("create_coglings.cogling.new_job", getDisplayName(), workCard().calling().title()).withStyle(ChatFormatting.GREEN)), Advice.onNewJob(this)), true);
                }
            }
            return InteractionResult.sidedSuccess(client);
        }
        if (held.is(Tags.Items.TOOLS_BRUSH)) {
            if (!client) LookMenu.open(player, this);
            return InteractionResult.sidedSuccess(client);
        }
        if (held.is(net.minecraft.world.item.Items.COMPASS) && is(Specialty.TRAIL_COMPASS) && (client || party.isLedBy(player))) { // "show me the way"
            if (!client) party.trail().ask(player);
            return InteractionResult.sidedSuccess(client);
        }
        Upgrade part = Upgrade.of(held);
        if (part != null) {
            if (!client) build(player, held, part);
            return InteractionResult.sidedSuccess(client);
        }
        if (has(Upgrade.LAMPS) && LampBelt.isLight(held) && (client ? lights() < LampBelt.ROOM : belt.put(player, held))) return InteractionResult.sidedSuccess(client);
        if (Firebox.burns(this) && Firebox.isFuel(held) && (client ? coal() < Firebox.ROOM : firebox.put(player, held))) return InteractionResult.sidedSuccess(client);
        if (has(Upgrade.SCRAP) && held.getItem() instanceof com.simibubi.create.content.logistics.filter.FilterItem) {
            if (!client) scrapWhat(player, held);
            return InteractionResult.sidedSuccess(client);
        }
        if (!held.is(Tags.Items.TOOLS_SHEAR) && !held.is(net.minecraft.world.item.Items.EMERALD) && asksGuest(player)) return InteractionResult.sidedSuccess(client);
        if (trade() == Trade.QUARTERMASTER && held.isDamaged()) { // to be mended, whatever it is
            if (!client && job instanceof net.coglings.entity.job.MaintainJob m) m.accept(player, held);
            return InteractionResult.sidedSuccess(client);
        }
        if (net.coglings.record.Records.isRecord(held)) {
            if (!client) jukebox.put(player, held);
            return InteractionResult.sidedSuccess(client);
        }
        boolean herdsNow = shownJob() == Job.HERD, herds = herdsNow || otherJob() == Job.HERD; // the first ones are for the sheep
        boolean wantsShears = herds && !player.isShiftKeyDown() && (herdsNow ? !tool().is(Tags.Items.TOOLS_SHEAR) : client || !otherTool.is(Tags.Items.TOOLS_SHEAR));
        if (held.is(Tags.Items.TOOLS_SHEAR) && upgrades() != 0 && !wantsShears) {
            if (!client) strip(player, held);
            return InteractionResult.sidedSuccess(client);
        }
        if (has(Upgrade.TANK) && Packs.holdsFluid(level(), held)) return client || packs.byHand(player, hand) ? InteractionResult.sidedSuccess(client) : InteractionResult.PASS;
        boolean fishes = shownJob() == Job.FISH || otherJob() == Job.FISH || nightJob() == Job.FISH, harvests = shownJob() == Job.HARVEST || otherJob() == Job.HARVEST || nightJob() == Job.HARVEST;
        boolean sells = (shownJob() == Job.HAUL || otherJob() == Job.HAUL) && CoglingsConfig.get(CoglingsConfig.TRADE) && held.is(net.minecraft.world.item.Items.EMERALD) && !tool().is(net.minecraft.world.item.Items.EMERALD); // a merchant's purse
        if (held.is(WEAPONS) && has(Upgrade.PLATING) || held.is(Tags.Items.TOOLS_SHEAR) && herds || net.coglings.entity.job.FishJob.isRod(held) && fishes || isAxe(held) && harvests || sells || isPlan(held) && (shownJob() == Job.MAINTAIN || otherJob() == Job.MAINTAIN)) {
            if (!client) {
                boolean later = hasTwoTools() && !suits(held, workCard().job()) && suits(held, PunchCardItem.read(other).job()); // for the job that has no turn right now
                boolean night = !later && !third.isEmpty() && kind(PunchCardItem.read(third).job()) != kind(workCard().job()) && !suits(held, workCard().job()) && suits(held, PunchCardItem.read(third).job());
                ItemStack old = later ? otherTool : night ? thirdTool : tool(), given = held.split(1);
                if (later) otherTool = given;
                else if (night) thirdTool = given;
                else setTool(given);
                if (!old.isEmpty()) player.getInventory().placeItemBackInInventory(old);
                playSound(SoundEvents.ARMOR_EQUIP_IRON.value(), 0.8F, 1.2F);
                player.displayClientMessage(Component.translatable("create_coglings.cogling.armed", getDisplayName(), given.getHoverName()).withStyle(ChatFormatting.GREEN), true);
            }
            return InteractionResult.sidedSuccess(client);
        }
        if (com.simibubi.create.AllBlocks.CLIPBOARD.isIn(held) && (shownJob() == Job.MAINTAIN || otherJob() == Job.MAINTAIN) && isPlan(tool())) {
            // what a Schematicannon writes on a Clipboard put into it: the builder's list of what is still missing
            if (!client) {
                ItemStack list = job != null ? job.checklist() : null;
                if (list == null && otherJob != null) list = otherJob.checklist();
                if (list != null) {
                    held.shrink(1);
                    if (held.isEmpty()) player.setItemInHand(hand, list);
                    else player.getInventory().placeItemBackInInventory(list);
                    playSound(SoundEvents.BOOK_PAGE_TURN, 0.8F, 1.1F);
                    player.displayClientMessage(Component.translatable("create_coglings.cogling.list_written", getDisplayName()).withStyle(ChatFormatting.GREEN), true);
                }
            }
            return InteractionResult.sidedSuccess(client);
        }
        if (held.is(HEADWEAR)) {
            if (!client) {
                ItemStack old = onHead();
                setOnHead(held.split(1));
                if (!old.isEmpty()) player.getInventory().placeItemBackInInventory(old);
                playSound(SoundEvents.ARMOR_EQUIP_GENERIC.value(), 0.6F, 1.3F);
            }
            return InteractionResult.sidedSuccess(client);
        }
        if (held.getItem() instanceof DyeItem dye) {
            int rgb = dyeColor(dye.getDyeColor());
            if (rgb == paint()) return InteractionResult.PASS;
            if (!client) {
                setPaint(rgb);
                held.consume(1, player);
                playSound(SoundEvents.DYE_USE, 1F, 1F);
            }
            return InteractionResult.sidedSuccess(client);
        }
        if (held.is(AllItems.ANDESITE_ALLOY.get()) && getHealth() < getMaxHealth()) {
            if (!client) {
                heal(CoglingsConfig.REPAIR.get().floatValue());
                held.consume(1, player);
                playSound(SoundEvents.IRON_GOLEM_REPAIR, 0.6F, 1.5F);
            }
            return InteractionResult.sidedSuccess(client);
        }
        if (held.is(WEAPONS) && !client && !has(Upgrade.PLATING)) player.displayClientMessage(Component.translatable("create_coglings.cogling.needs_plating", getDisplayName(), Upgrade.PLATING.item().getDescription()).withStyle(ChatFormatting.RED), true);
        if (has(Upgrade.TOOLBOX) && Toolbox.isFor(this, held)) {
            if (client || toolbox.put(player, held)) return InteractionResult.sidedSuccess(client);
            if (!party.isLedBy(player)) {
                refuse(player, Component.translatable("create_coglings.toolbox.full", getDisplayName(), toolbox.contents()));
                return InteractionResult.CONSUME;
            }
        }
        if (!held.isEmpty()) {
            if (client || !party.isLedBy(player)) return InteractionResult.PASS;
            if (!carryFor(held)) tell(player, "arms_full");
            else if (isPorter()) award("job/carry"); // for a quest
            return InteractionResult.SUCCESS;
        }
        if (player.isShiftKeyDown()) {
            if (!client) {
                if ((card.isEmpty() || party.isIn()) && isCarrying()) handOver(player); // first of all what it carries for them, also once it was sent off duty
                else if (jukebox.take(player)) tell(player, "record_taken");
                else if (!onHead().isEmpty()) {
                    player.getInventory().placeItemBackInInventory(onHead());
                    setOnHead(ItemStack.EMPTY);
                } else if (!tool().isEmpty()) {
                    player.getInventory().placeItemBackInInventory(tool());
                    setTool(ItemStack.EMPTY);
                } else if (card.isEmpty()) tellStatus(player);
                else if (isAtHelm()) tell(player, "under_way");
                else if (!other.isEmpty()) {
                    dropSpare(player);
                    tell(player, "spare_cleared");
                } else if (!third.isEmpty()) {
                    dropNight(player);
                    tell(player, "night_cleared");
                } else {
                    leaveBoard(true);
                    setCard(ItemStack.EMPTY);
                    tell(player, "job_cleared");
                }
            }
            return InteractionResult.sidedSuccess(client);
        }
        // Deployers would be a way around paying for a dock's stress, so the key only turns for real hands
        if (player instanceof FakePlayer || player.isFakePlayer()) return InteractionResult.PASS;
        if (!client && !(CoglingsConfig.HAND_WIND.get() > 0 && party.windAll(player))) {
            if (tension >= maxTension()) pat();
            if (tension >= maxTension() || CoglingsConfig.HAND_WIND.get() == 0) tellStatus(player);
            else {
                setTension(tension + CoglingsConfig.HAND_WIND.get());
                player.causeFoodExhaustion(CoglingsConfig.HAND_EXHAUSTION.get().floatValue());
                level().broadcastEntityEvent(this, EVENT_KEY);
                say(tension >= maxTension() ? Noise.WOUND : Noise.WIND);
                award("wound");
                MutableComponent trouble = switch (status()) { case UNWOUND, IDLE, WAITING -> null; default -> Advice.on(this); }; // those are what the winding is for
                player.displayClientMessage(Advice.behind(Component.translatable("create_coglings.cogling.wound", Math.round(wound() * 100)), trouble), true);
            }
        }
        return InteractionResult.sidedSuccess(client);
    }

    private boolean isNearCar() { return isPassenger() && net.coglings.route.Cars.isCar(getVehicle()) || !level().getEntities(this, getBoundingBox().inflate(24, 8, 24), net.coglings.route.Cars::isCar).isEmpty(); }

    public static int dyeColor(DyeColor c) { return c.getTextureDiffuseColor() & 0xFFFFFF; }

    void tell(Player p, String key) {
        p.displayClientMessage(Component.translatable("create_coglings.cogling." + key, getDisplayName()), true);
    }

    private void tellStatus(Player p) {
        MutableComponent said = Component.empty().append(doing()), advice = Advice.on(this);
        if (!at().getString().isEmpty() && Advice.missing(this) == null && (status() == CoglingStatus.UNFIT || status() == CoglingStatus.NOTHING || status() == CoglingStatus.STUCK)) said.append(Component.literal(" (").append(at()).append(")").withStyle(ChatFormatting.GRAY)); // that is where it says what is missing
        p.displayClientMessage(advice != null ? Advice.behind(said, advice) : said.append(Component.translatable("create_coglings.cogling.status_wound", Math.round(wound() * 100)).withStyle(ChatFormatting.GRAY)), true);
    }

    /** Left behind by somebody, long ago: it sits where it ran down until a player finds it, and nothing harms it meanwhile. */
    private boolean lost;
    public void setLost(boolean b) { lost = b; }

    // ------------------------------------------------------------------------------------------------ as an item

    private void packUp(Player player) {
        if (packed) return;
        packed = true;
        if (job != null) {
            job.abandon();
            job.spill();
        }
        halt();
        IWrenchable.playRemoveSound(level(), blockPosition());
        player.getInventory().placeItemBackInInventory(toItem());
        for (ItemStack s : load.removeAllItems()) player.getInventory().placeItemBackInInventory(s);
        for (ItemStack s : otherLoad.removeAllItems()) player.getInventory().placeItemBackInInventory(s);
        for (ItemStack s : thirdLoad.removeAllItems()) player.getInventory().placeItemBackInInventory(s);
        dropLeash(true, true);
        stopRiding();
        discard();
    }

    public ItemStack toItem() {
        ItemStack stack = new ItemStack(ModRegistry.COGLING_ITEM.get());
        CompoundTag t = new CompoundTag();
        writeSelf(t);
        ItemStack night = thirdTool;
        ItemStack day = tool(), spare = otherTool;
        if (spareTime && hasTwoTools()) { // the item starts with its first job again
            day = otherTool;
            spare = tool();
        }
        if (byNight) { // and with that for the day
            net.minecraft.nbt.Tag first = t.get("Card");
            t.put("Card", t.get("Night"));
            t.put("Night", first);
            if (kind(firstCard().job()) != kind(PunchCardItem.read(third).job())) {
                night = day;
                day = thirdTool;
            }
        }
        if (!night.isEmpty()) t.put("NightTool", night.save(registryAccess()));
        if (board != null && other.isEmpty() && third.isEmpty()) t.remove("Card"); // the board's card stays with the board
        if (lentBy != null) t.remove("Spare"); // and so does one it was only lent
        if (!day.isEmpty()) t.put("Tool", day.save(registryAccess()));
        if (!spare.isEmpty()) t.put("OtherTool", spare.save(registryAccess()));
        if (isAlive() && getHealth() < getMaxHealth()) t.putFloat("Health", getHealth()); // picking it up doesn't mend it
        stack.set(ModRegistry.COGLING_DATA.get(), CustomData.of(t));
        setLookOf(stack);
        if (hasCustomName()) stack.set(DataComponents.CUSTOM_NAME, getCustomName());
        return stack;
    }

    public void fromItem(ItemStack stack) {
        CustomData d = stack.get(ModRegistry.COGLING_DATA.get());
        if (d != null) {
            CompoundTag t = d.copyTag();
            readSelf(t);
            setTool(ItemStack.parseOptional(registryAccess(), t.getCompound("Tool")));
            otherTool = ItemStack.parseOptional(registryAccess(), t.getCompound("OtherTool"));
            thirdTool = ItemStack.parseOptional(registryAccess(), t.getCompound("NightTool"));
            if (t.contains("Health")) setHealth(Math.clamp(t.getFloat("Health"), 1, getMaxHealth()));
        }
        setLook(stack.getOrDefault(ModRegistry.LOOK.get(), Look.ORIGINAL));
        if (stack.has(ModRegistry.BUILD.get())) setBuild(stack.get(ModRegistry.BUILD.get()));
        if (stack.has(DataComponents.CUSTOM_NAME)) setCustomName(stack.get(DataComponents.CUSTOM_NAME));
    }

    /** The scaffolding it has put up and still has to take down, in the order it went up. */
    private final List<BlockPos> scaffolds = new java.util.ArrayList<>();
    public List<BlockPos> scaffolds() { return scaffolds; }

    private void writeSelf(CompoundTag t) {
        t.putInt("Tension", tension);
        if (!scaffolds.isEmpty()) t.putLongArray("Scaffolds", scaffolds.stream().mapToLong(BlockPos::asLong).toArray());
        t.putInt("Paint", paint());
        if (hat() != Hat.USUAL) t.putString("Hat", hat().id);
        if (badge() != 0) t.putInt("Badge", badge());
        if (buildDay() != 0) t.putInt("BuildDay", buildDay());
        if (ownerSeen != 0) t.putLong("OwnerSeen", ownerSeen);
        if (whirling > 0) t.putInt("Whirling", whirling);
        if (upgrades() != 0) t.put("Upgrades", Upgrade.save(upgrades()));
        if (antenna.channel() != null) net.coglings.Channel.CODEC.encodeStart(registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), antenna.channel()).ifSuccess(x -> t.put(channelOf(Upgrade.ANTENNA), x));
        if (throttle.channel() != null) net.coglings.Channel.CODEC.encodeStart(registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), throttle.channel()).ifSuccess(x -> t.put(channelOf(Upgrade.THROTTLE), x));
        toolbox.save(t);
        firebox.save(t);
        if (!scrapList().isEmpty()) t.put("Scrap", scrapList().save(registryAccess()));
        if (!belt.lights().isEmpty()) t.put("Lights", belt.lights().save(registryAccess()));
        if (tether.home() != null) t.put("Home", tether.home().save());
        training().save(t);
        packs.save(t);
        party.save(t);
        stocktaker.save(t);
        service.save(t);
        friends.save(t);
        jukebox.save(t);
        if (!onHead().isEmpty()) t.put("OnHead", onHead().save(registryAccess()));
        ItemStack first = spareTime ? other : card, second = spareTime ? card : other;
        if (!first.isEmpty()) t.put("Card", first.save(registryAccess()));
        if (!second.isEmpty()) t.put("Spare", second.save(registryAccess()));
        if (!third.isEmpty()) t.put("Night", third.save(registryAccess()));
    }

    private void readSelf(CompoundTag t) {
        scaffolds.clear();
        for (long l : t.getLongArray("Scaffolds")) scaffolds.add(BlockPos.of(l));
        setTraining(Training.load(t));
        antenna.tune(t.contains(channelOf(Upgrade.ANTENNA)) ? net.coglings.Channel.CODEC.parse(registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), t.get(channelOf(Upgrade.ANTENNA))).result().orElse(null) : null);
        throttle.tune(t.contains(channelOf(Upgrade.THROTTLE)) ? net.coglings.Channel.CODEC.parse(registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), t.get(channelOf(Upgrade.THROTTLE))).result().orElse(null) : null);
        toolbox.load(t);
        firebox.load(t);
        entityData.set(SCRAP_LIST, ItemStack.parseOptional(registryAccess(), t.getCompound("Scrap")));
        setUpgrades(Upgrade.load(t));
        belt.set(ItemStack.parseOptional(registryAccess(), t.getCompound("Lights")));
        tether.setHome(t.contains("Home") ? Tether.Home.load(t.getCompound("Home")) : null);
        setHat(Hat.byName(t.getString("Hat")));
        setBadge(t.getInt("Badge"));
        setBuildDay(t.getInt("BuildDay"));
        ownerSeen = t.getLong("OwnerSeen");
        whirling = Math.clamp(t.getInt("Whirling"), 0, WHIRL + DIZZY);
        whirlAt = null;
        setPaint(t.contains("Paint") ? t.getInt("Paint") : COPPER);
        setTension(t.getInt("Tension"));
        packs.load(t);
        service.load(t);
        friends.load(t);
        jukebox.load(t);
        setOnHead(ItemStack.parseOptional(registryAccess(), t.getCompound("OnHead")));
        setCard(ItemStack.parseOptional(registryAccess(), t.getCompound("Card")));
        byNight = false;
        third = card.isEmpty() ? ItemStack.EMPTY : ItemStack.parseOptional(registryAccess(), t.getCompound("Night"));
        setSpare(card.isEmpty() ? ItemStack.EMPTY : ItemStack.parseOptional(registryAccess(), t.getCompound("Spare")));
        party.load(t);
    }

    /** For a tick after loading, someone in a ship's seat can be anywhere. */
    @Override
    protected void onBelowWorld() {
        if (getVehicle() == null || getVehicle().getY() < level().getMinBuildHeight() - 64) super.onBelowWorld();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag t) {
        super.addAdditionalSaveData(t);
        // the game saves a passenger at its vehicle's x and z but its own height; a seat on a ship is somewhere else entirely, and the mix ended up below the world
        if (getVehicle() != null && getVehicle().distanceToSqr(this) > 64 * 64) t.put("Pos", newDoubleList(getVehicle().getX(), getVehicle().getY(), getVehicle().getZ()));
        gates.save(t);
        pool.save(t); // not for its item: wherever that is put down is its place then
        writeSelf(t);
        t.putBoolean("Paused", paused);
        if (lost) t.putBoolean("Lost", true);
        if (lastGround != null) t.putLong("Ground", lastGround.asLong());
        if (ride.isPut()) t.putBoolean("Placed", true);
        if (calledOff) t.putBoolean("CalledOff", true);
        t.putString("Look", look().getSerializedName());
        if (look() == Look.MIXED || !build().equals(Build.FIRST)) Build.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, build()).ifSuccess(b -> t.put("Build", b));
        aboard.save(t);
        if (getOwnerUUID() != null) t.putUUID("Owner", getOwnerUUID());
        t.put("Load", load.createTag(registryAccess()));
        CompoundTag progress = progress(job), rest = progress(otherJob);
        if (!progress.isEmpty()) t.put("Progress", progress);
        if (!rest.isEmpty()) t.put("OtherProgress", rest);
        if (!otherLoad.isEmpty()) t.put("OtherLoad", otherLoad.createTag(registryAccess()));
        if (!otherTool.isEmpty()) t.put("OtherTool", otherTool.save(registryAccess()));
        if (!thirdLoad.isEmpty()) t.put("NightLoad", thirdLoad.createTag(registryAccess()));
        if (!thirdTool.isEmpty()) t.put("NightTool", thirdTool.save(registryAccess()));
        if (!thirdProgress.isEmpty()) t.put("NightProgress", thirdProgress);
        if (byNight) t.putBoolean("ByNight", true);
        if (spareTime) t.putBoolean("SpareTime", true);
        if (board != null) t.putLong("Board", board.asLong());
        offShift.save(t);
        if (lentBy != null) t.putLong("LentBy", lentBy.asLong());
        if (cubby != null) t.putLong("Cubby", cubby.asLong());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag t) {
        super.readAdditionalSaveData(t);
        gates.load(t);
        ItemStack hand = tool(); // saved as it was held, whichever card had its turn
        readSelf(t);
        pool.load(t);
        if (buildDay() == 0) setBuildDay(someDay());
        aboard.load(t);
        stocktaker.load(t);
        paused = t.getBoolean("Paused");
        lost = t.getBoolean("Lost");
        lastGround = t.contains("Ground") ? BlockPos.of(t.getLong("Ground")) : null;
        if (t.getBoolean("Placed")) ride.put();
        calledOff = t.getBoolean("CalledOff");
        setLook(Look.byName(t.getString("Look")));
        setBuild(t.contains("Build") ? Build.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, t.get("Build")).result().orElse(Build.FIRST) : Build.FIRST);
        setOwner(t.hasUUID("Owner") ? t.getUUID("Owner") : null);
        if (t.getBoolean("SpareTime") && otherJob != null) {
            swapCards();
            tellCard();
        }
        setTool(hand);
        otherTool = ItemStack.parseOptional(registryAccess(), t.getCompound("OtherTool"));
        if (hasTwoTools()) sortTools();
        load.fromTag(t.getList("Load", 10), registryAccess());
        otherLoad.fromTag(t.getList("OtherLoad", 10), registryAccess());
        thirdLoad.fromTag(t.getList("NightLoad", 10), registryAccess());
        thirdTool = ItemStack.parseOptional(registryAccess(), t.getCompound("NightTool"));
        thirdProgress = t.getCompound("NightProgress");
        byNight = t.getBoolean("ByNight") && !third.isEmpty();
        tellCard();
        loadChanged();
        if (otherJob != null && t.contains("OtherProgress")) otherJob.load(t.getCompound("OtherProgress"));
        if (job != null && t.contains("Progress")) job.load(t.getCompound("Progress"));
        board = t.contains("Board") && !card.isEmpty() ? BlockPos.of(t.getLong("Board")) : null;
        offShift.load(t);
        lentBy = t.contains("LentBy") && !other.isEmpty() ? BlockPos.of(t.getLong("LentBy")) : null;
        cubby = t.contains("Cubby") ? BlockPos.of(t.getLong("Cubby")) : null;
        if (spotted == 0) setGlowingTag(false); // the world was closed while it was being pointed out
    }

    @Override
    public ItemStack getPickResult() {
        ItemStack stack = new ItemStack(ModRegistry.COGLING_ITEM.get());
        setLookOf(stack);
        return stack;
    }

    /** A broken Cogling falls back into its item, with everything it knew. */
    @Override
    protected void dropAllDeathLoot(ServerLevel level, DamageSource source) {
        super.dropAllDeathLoot(level, source);
        if (packed) return;
        packed = true;
        if (job != null) job.spill();
        List<ItemStack> all = new java.util.ArrayList<>(List.of(toItem()));
        all.addAll(load.removeAllItems());
        all.addAll(otherLoad.removeAllItems());
        all.addAll(thirdLoad.removeAllItems());
        if (tether.takes(level, source, all)) return;
        if (getY() < level.getMinBuildHeight()) { // nothing that lies there is ever found again
            if (getOwnerUUID() != null && level.getServer().getPlayerList().getPlayer(getOwnerUUID()) instanceof Player p && p.isAlive()) {
                p.sendSystemMessage(Component.translatable("create_coglings.cogling.fell", getDisplayName()));
                for (ItemStack s : all) p.getInventory().placeItemBackInInventory(s);
                return;
            }
            if (lastGround != null) setPos(lastGround.getX() + 0.5, lastGround.getY() + 0.1, lastGround.getZ() + 0.5);
        }
        for (ItemStack s : all) if (!s.isEmpty() && spawnAtLocation(s) instanceof net.minecraft.world.entity.item.ItemEntity fallen && s == all.get(0)) fallen.setUnlimitedLifetime(); // too much is in it to be lost while its owner is on the way
    }

    /** Where it last stood on solid ground, not on a ship. */
    @Nullable private BlockPos lastGround;

    @Override
    protected void tickDeath() {
        if (level() instanceof ServerLevel s) {
            s.sendParticles(ParticleTypes.POOF, getX(), getY(0.5), getZ(), 12, 0.2, 0.3, 0.2, 0.02);
            remove(RemovalReason.KILLED);
        }
    }

    // ------------------------------------------------------------------------------------------------ being made of metal

    private static final TagKey<net.minecraft.world.item.Item> WEAPONS = TagKey.create(Registries.ITEM, Coglings.id("guard_weapons"));
    private static final TagKey<DamageType> HARMLESS = TagKey.create(Registries.DAMAGE_TYPE, Coglings.id("harmless"));

    @Override
    public boolean isInvulnerableTo(DamageSource s) {
        return super.isInvulnerableTo(s) || tickCount < soaked && s.is(net.minecraft.tags.DamageTypeTags.IS_FIRE) || (isTuckedIn() || lost) && !s.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY) || s.is(HARMLESS) || !s.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY) && job instanceof net.coglings.entity.job.GuardJob g && g.moves().isCharging() && knows(Talent.HARD_HEAD) || s.getEntity() instanceof Player p && !obeys(p);
    }

    /** On a chain it swings right through the edge of each wheel on the way, which must not choke it. */
    @Override public boolean isInWall() { return (travel == null || !travel.chain().isOn()) && super.isInWall(); }

    /** Scaffolding lets through whoever means to go down. A player sneaks for that; a Cogling's way says so. */
    @Override public boolean isDescending() { return !level().isClientSide && Climb.goesDown(this); }
    /** Sable asks this, not isDescending, before it lets anyone down through a ship's scaffolding. */
    @Override public boolean isShiftKeyDown() { return super.isShiftKeyDown() || !level().isClientSide && travel != null && Climb.sinksAboard(this); }
    @Override public boolean removeWhenFarAway(double d) { return false; }
    @Override public boolean requiresCustomPersistence() { return true; }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean isPushable() { return !status().isStationed() && !isTuckedIn() && super.isPushable(); }
    @Override public boolean isPickable() { return !isTuckedIn() && super.isPickable(); }
    /** A crew that hurries past shouldn't shove the player along. Players move themselves, so this is up to the client. */
    @Override protected void doPush(Entity e) { if ((!level().isClientSide || !(e instanceof Player)) && !slipsPast(e) && !(e instanceof Cogling o && party.isHurryingWith(o))) super.doPush(e); }
    @Override public void push(Entity e) { if (!slipsPast(e)) super.push(e); }
    /** Or it would shove the animal beside the gate out through it, and a row of patients would hold up a medic. */
    private boolean slipsPast(Entity e) { return e instanceof net.minecraft.world.entity.AgeableMob && (shownJob() == Job.HERD && e instanceof net.minecraft.world.entity.animal.Animal || trade() == Trade.MEDIC); }
    @Override public boolean canBeAffected(net.minecraft.world.effect.MobEffectInstance e) { return false; }
    /** A flask thrown for somebody else doesn't mend it: that is what its mechanic is for. */
    @Override public boolean isAffectedByPotions() { return false; }
    @Override public boolean shouldDropExperience() { return false; }
    @Override public void makeStuckInBlock(BlockState s, Vec3 v) {} // berry bushes and webs don't hold a clockwork
    // it says so itself, as loud as each player has set it
    @Nullable @Override protected SoundEvent getHurtSound(DamageSource s) { return null; }
    @Nullable @Override protected SoundEvent getDeathSound() { return null; }
    @Override protected void playHurtSound(DamageSource s) { say(Noise.HURT); }
    @Override
    public void die(DamageSource s) {
        boolean already = dead;
        super.die(s);
        if (dead && !already && !level().isClientSide) say(Noise.DEATH);
    }
    /** Its feet are heard by each client for itself, and only the nearest: whoever walks all day shouldn't be heard all day. */
    @Override protected void playStepSound(BlockPos pos, BlockState s) {}

    // ------------------------------------------------------------------------------------------------ animation

    @Override
    protected BodyRotationControl createBodyControl() {
        return new BodyRotationControl(this) {
            @Override public void clientTick() {
                if (status().isStationed()) yBodyRot = Mth.approachDegrees(yBodyRot, getYRot(), 25F);
                else super.clientTick();
            }
        };
    }

    @Override
    public void tick() {
        if (isTuckedIn()) { // asleep: nothing moves, nothing is looked for
            if (!level().isClientSide) { if ((level().getGameTime() + getId()) % 20 == 0) nap(); }
            else if (lerpSteps > 0) { // on the other side it only has to arrive where it sleeps
                setPos(lerpX, lerpY, lerpZ);
                lerpSteps = 0;
            }
            return;
        }
        if (!level().isClientSide) aboard.tick();
        super.tick();
    }

    /**
     * Sable checks whoever stands on a ship against the blocks around, once for every 64th of a block that they move in a tick. The weight the game gives
     * anything at rest is five of those, and a crew at its cranks spent most of its time there. A hair's weight keeps it on deck just as well.
     */
    private static final double REST_WEIGHT = -0.01;

    private void restOnDeck(Vec3 input) {
        Vec3 v = getDeltaMovement();
        if (onGround() && v.y < REST_WEIGHT && v.y > -0.1 && v.x * v.x + v.z * v.z < 1.0E-8 && input.lengthSqr() < 1.0E-8 && Ships.under(this) != null) setDeltaMovement(v.x, REST_WEIGHT, v.z);
    }

    @Override
    public void travel(Vec3 input) {
        swim.look();
        if (!swim.isAfloat()) {
            boolean leaps = !level().isClientSide && leap.move();
            if (!level().isClientSide && !leaps) {
                restOnDeck(input);
                parasol.move();
            }
            super.travel(leaps ? Vec3.ZERO : input);
            if (!level().isClientSide) Climb.move(this);
            return;
        }
        if (isControlledByLocalInstance()) swim.move();
        calculateEntityAnimation(true);
    }

    @Override public boolean isPushedByFluid() { return !(has(Upgrade.SEALS) && tension > 0) && super.isPushedByFluid(); }

    /** Mods that skip the drawing of what is out of sight skip tick() along with it, but not this. */
    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide) animate();
    }

    @Override public boolean isNoGravity() { return aboard != null && aboard.isWaiting() || super.isNoGravity(); }

    /** Client-side only: moves on a copy that is drawn in a screen and never joins the world. */
    public void tickInScreen(boolean walking) {
        tickCount++;
        setStatus(walking ? CoglingStatus.WALKING : CoglingStatus.IDLE);
        walkAnimation.update(walking ? 0.6F : 0F, 0.4F);
        animate();
    }

    @Override public void setRecordPlayingNearby(BlockPos jukebox, boolean on) { idle.hear(jukebox, on); }

    /** Only on the client: how far it has given up walking for rolling. */
    public float glides, glidesO;
    /** Only on the client: ticks since it crouched for a leap, and where its long arms are reaching, for as long as they do. */
    public float leapt = 99, leaptO = 99, stretched, stretchedO;
    @Nullable public BlockPos stretchedTo;
    public void stretch(BlockPos to) {
        stretchedTo = to;
        stretched = stretchedO = 1;
    }

    private void animate() {
        glidesO = glides;
        glides += ((isAddedToLevel() && Rollers.rolls(this) ? 1F : 0F) - glides) * 0.3F;
        leaptO = leapt;
        if (leapt < 99) leapt++;
        stretchedO = stretched;
        if (stretched > 0) stretched = Math.max(0, stretched - 0.08F);
        CoglingStatus s = status();
        if (isPlaying() && isAddedToLevel()) heard.accept(this);
        if (isAddedToLevel()) idle.tick(this, isLoitering() && s != CoglingStatus.PAUSED && !isPassenger() && onGround() && salute == 0 && crank() == null && walkAnimation.speed() < 0.05F && (shownItem().isEmpty() || wearsCrate())); // not in screens and Ponder scenes
        if (isAddedToLevel()) {
            headroom.tick(this);
            siding.tick(this);
            rungs.tick(this);
            lean.tick(this);
            murmur.tick(this);
            swim.animate();
        }
        keyO = key;
        slumpO = slump;
        crankPoseO = crankPose;
        carryPoseO = carryPose;
        actO = act;
        saluteO = salute;
        salute = Math.max(0, salute - 0.04F);
        charm.tick(this);
        boxedO = boxed;
        if ((tickCount + getId()) % 10 == 0) ducks = CoglingsConfig.CLIENT.isLoaded() && CoglingsConfig.DUCK_AND_COVER.get() && shownJob() != Job.GUARD && s != CoglingStatus.UNWOUND && rungs.on(1) == 0
            && !level().getEntitiesOfClass(net.minecraft.world.entity.monster.Creeper.class, getBoundingBox().inflate(6, 3, 6), net.minecraft.world.entity.LivingEntity::isAlive).isEmpty();
        boxed = ducks ? Math.min(1, boxed + 0.2F) : Math.max(0, boxed - 0.08F);
        boolean station = crank() != null;
        pose(SIT, isPassenger() || shownSeated || s == CoglingStatus.DIZZY || s == CoglingStatus.BY_THE_FIRE);
        pose(STEER, s == CoglingStatus.STEERING && station);
        pose(PULL, s == CoglingStatus.WORKING && station && shownJob() == Job.OPERATE);
        boolean armed = shownJob() == Job.GUARD && !tool().isEmpty(); // no hand left for a spyglass
        pose(WATCH, s == CoglingStatus.WATCHING && !armed);
        pose(READY, armed && (s == CoglingStatus.WATCHING || s == CoglingStatus.FIGHTING || s == CoglingStatus.WALKING));
        pose(BRACE, s == CoglingStatus.BRACED && !isPassenger());
        pose(PUMP, Handcar.isPumping(this));
        pose(SWIM, isAfloat());
        pose(FISH, s == CoglingStatus.FISHING);
        line.tick();
        float want = switch (s) { case UNWOUND, PAUSED -> 0F; case DOCKED -> 0.35F; case WALKING, WORKING -> -0.12F; case CRANKING -> -0.25F; default -> -0.03F; };
        if (isAfloat() && s != CoglingStatus.UNWOUND && s != CoglingStatus.PAUSED) want -= 0.9F * swim.way(1); // its propeller
        keySpeed += (want - keySpeed) * 0.15F;
        key += keySpeed;
        slump += ((s == CoglingStatus.UNWOUND ? 1F : 0F) - slump) * 0.12F;
        crankPose += ((s == CoglingStatus.CRANKING || s == CoglingStatus.WINDING_LINE && entityData.get(AHEAD) != 0 ? 1F : 0F) - crankPose) * 0.25F;
        carryPose += (((!shownItem().isEmpty() && !wearsCrate() || holdsCrate()) && s != CoglingStatus.FISHING ? 1F : 0F) - carryPose) * 0.3F;
        act = Math.max(0, act - 0.12F);
        // Create plays the cranking sound from the client's copy of this counter
        if (s == CoglingStatus.CRANKING && tickCount % 4 == 0)
            entityData.get(CRANK).ifPresent(p -> { if (level().getBlockEntity(p) instanceof HandCrankBlockEntity be && !be.isVirtual()) { // not in Ponder scenes
                be.inUse = 10;
            } });
    }

    private void pose(int which, boolean on) {
        poseO[which] = pose[which];
        pose[which] += ((on ? 1F : 0F) - pose[which]) * 0.25F;
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == EVENT_KEY) keySpeed = 0.9F;
        else if (id == EVENT_ACT) act = 1F;
        else if (id == EVENT_SALUTE) salute = 1F;
        else if (id == EVENT_FLING) line.flung();
        else if (id == EVENT_BITE) line.bit();
        else if (id == EVENT_LEAP) leapt = leaptO = 0;
        else if (charm.handle(this, id)) { }
        else if (Noise.byEvent(id) instanceof Noise n) Noise.ear.hear(this, n);
        else super.handleEntityEvent(id);
    }
}
