package net.coglings.mixin;

import com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity;
import com.simibubi.create.content.kinetics.crank.HandCrankBlockEntity;
import net.coglings.CoglingsConfig;
import net.coglings.WorkedCrank;
import net.coglings.card.WorkCard;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(HandCrankBlockEntity.class)
public abstract class HandCrankBlockEntityMixin extends GeneratingKineticBlockEntity implements WorkedCrank {
    @Shadow public int inUse;
    /** Server only: ticks for which the last push of a Cogling still counts. */
    @Unique private int coglings$worked;
    /** How fast a Cogling is turning it, 0 while none does. Saved and sent along, so that the shaft adds up again after a restart and goggles show what is really made. */
    @Unique private int coglings$rpm;
    @Unique private float coglings$strength = 1;

    /** Server only: ticks for which it still turns by itself, paid for by the Cogling that has just left. */
    @Unique private int coglings$swing;

    private HandCrankBlockEntityMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Inject(method = "getGeneratedSpeed", at = @At("RETURN"), cancellable = true)
    private void coglings$speed(CallbackInfoReturnable<Float> ci) {
        if (coglings$rpm > 0) ci.setReturnValue(ci.getReturnValueF() * coglings$rpm / WorkCard.USUAL_SPEED);
    }

    @Override
    public float calculateAddedStressCapacity() {
        float capacity = super.calculateAddedStressCapacity();
        if (coglings$rpm <= 0) return capacity;
        // remembered (and saved) by Create, so that the network adds up again after a restart
        lastCapacityProvided = capacity * CoglingsConfig.get(CoglingsConfig.CRANK_OUTPUT).floatValue() * coglings$strength;
        return lastCapacityProvided;
    }

    @Override
    public void coglings$setWorked(int rpm) {
        coglings$worked = 10;
        coglings$swing = 0;
        if (coglings$rpm == rpm) return;
        coglings$rpm = rpm;
        if (level != null && !level.isClientSide && inUse > 0) updateGeneratedRotation(); // taking over from a player mid-turn, or another speed
    }

    @Override
    public void coglings$setStrength(float times) {
        float to = Math.round(times * 10) / 10F; // each change is counted by the whole network
        if (coglings$strength == to) return;
        coglings$strength = to;
        if (level != null && !level.isClientSide && inUse > 0) updateGeneratedRotation();
    }

    @Override
    public void coglings$swing(int ticks) {
        if (coglings$rpm <= 0 || inUse <= 0) return;
        coglings$swing = ticks;
        setChanged();
    }

    @Override public int coglings$swinging() { return coglings$swing; }

    /** A player has the handle now. Coglings say so before they push. */
    @Inject(method = "turn", at = @At("HEAD"))
    private void coglings$taken(boolean back, CallbackInfo ci) { coglings$swing = 0; }

    @Inject(method = "tick", at = @At("HEAD"))
    private void coglings$turnOn(CallbackInfo ci) {
        if (coglings$swing <= 0 || level == null || level.isClientSide) return;
        if (coglings$rpm <= 0 || inUse <= 0 || level.hasNeighborSignal(worldPosition)) {
            coglings$swing = 0;
            inUse = Math.min(inUse, 1);
            return;
        }
        coglings$swing--;
        inUse = Math.max(inUse, 3);
        coglings$worked = Math.max(coglings$worked, 3);
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void coglings$keep(CallbackInfo ci) {
        if (coglings$rpm > 0 && level != null && level.isClientSide && inUse < 2) inUse = 2; // clients only hear of the start and the end of the work
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void coglings$forget(CallbackInfo ci) {
        if (coglings$rpm <= 0 || level == null || level.isClientSide) return;
        if (inUse <= 0) {
            coglings$worked = coglings$rpm = 0;
            coglings$strength = 1;
            sendData();
        } else if (--coglings$worked <= 0) { // a player went on without the Cogling
            coglings$rpm = 0;
            coglings$strength = 1;
            updateGeneratedRotation();
        }
    }

    @Inject(method = "write", at = @At("TAIL"))
    private void coglings$write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket, CallbackInfo ci) {
        if (coglings$rpm > 0) tag.putInt("CoglingSpeed", coglings$rpm);
        if (coglings$rpm > 0 && coglings$strength != 1) tag.putFloat("CoglingStrength", coglings$strength);
        if (coglings$swing > 0 && !clientPacket) tag.putInt("CoglingSwing", coglings$swing);
    }

    @Inject(method = "read", at = @At("TAIL"))
    private void coglings$read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket, CallbackInfo ci) {
        coglings$rpm = Math.clamp(tag.getInt("CoglingSpeed"), 0, WorkCard.MAX_SPEED);
        coglings$worked = coglings$rpm > 0 ? 10 : 0;
        coglings$strength = tag.contains("CoglingStrength") ? Math.clamp(tag.getFloat("CoglingStrength"), 1, 4) : 1;
        if (!clientPacket) coglings$swing = Math.clamp(tag.getInt("CoglingSwing"), 0, 20 * 600);
    }
}
