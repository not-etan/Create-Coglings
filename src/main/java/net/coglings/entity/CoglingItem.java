package net.coglings.entity;

import com.simibubi.create.AllSoundEvents;
import java.util.List;
import net.coglings.CoglingsConfig;
import net.coglings.ModRegistry;
import net.coglings.Specialty;
import net.coglings.Training;
import net.coglings.Upgrade;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;

public class CoglingItem extends Item {
    public CoglingItem(Properties p) {
        super(p);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        if (!(ctx.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        BlockPos pos = ctx.getClickedPos();
        if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) pos = pos.relative(ctx.getClickedFace());
        Player player = ctx.getPlayer();
        if (player != null && !player.mayUseItemAt(pos, ctx.getClickedFace(), ctx.getItemInHand())) return InteractionResult.FAIL;
        int most = CoglingsConfig.MOST_EACH.get();
        if (most > 0 && player != null && !player.hasPermissions(2) && Cogling.countOf(level.getServer(), player.getUUID()) >= most) {
            player.displayClientMessage(Component.translatable("create_coglings.cogling.too_many", most).withStyle(ChatFormatting.RED), true);
            return InteractionResult.FAIL;
        }
        Cogling c = ModRegistry.COGLING.get().create(level);
        if (c == null) return InteractionResult.FAIL;
        c.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, ctx.getRotation() + 180F, 0F);
        if (!level.noCollision(c)) return InteractionResult.FAIL;
        c.faceYaw(ctx.getRotation() + 180F);
        c.fromItem(ctx.getItemInHand());
        if (player != null) c.setOwner(player.getUUID());
        if (!level.addFreshEntity(c)) return InteractionResult.FAIL;
        if (player != null) c.party().comeBack(player);
        else c.party().leave();
        c.tether().settle();
        ctx.getItemInHand().shrink(1);
        AllSoundEvents.WRENCH_ROTATE.playOnServer(level, pos, 0.8F, 0.8F);
        level.gameEvent(player, GameEvent.ENTITY_PLACE, pos);
        if (c.tension() <= 0 && Advice.isNew(player)) player.displayClientMessage(Advice.line("unwound").withStyle(ChatFormatting.GOLD), true);
        return InteractionResult.CONSUME;
    }

    /** In the air: choose its look. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND) return InteractionResultHolder.pass(held);
        if (!level.isClientSide) LookMenu.openHeld(player);
        return InteractionResultHolder.sidedSuccess(held, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        if (stack.has(ModRegistry.LOOK.get())) tip.add(stack.get(ModRegistry.LOOK.get()).title().withStyle(ChatFormatting.GRAY));
        CustomData d = stack.get(ModRegistry.COGLING_DATA.get());
        if (d == null) return;
        var t = d.copyTag();
        long upgrades = Upgrade.load(t);
        int max = CoglingsConfig.spring(Upgrade.MAINSPRING.isIn(upgrades));
        tip.add(Component.translatable("create_coglings.cogling.wound", Math.round(100F * t.getInt("Tension") / max)).withStyle(ChatFormatting.GRAY));
        if (t.contains("Card") && ctx.registries() != null)
            ItemStack.parse(ctx.registries(), t.getCompound("Card")).ifPresent(card -> tip.add(net.coglings.card.PunchCardItem.read(card).calling().title().withStyle(ChatFormatting.GOLD)));
        if (t.contains("Spare") && ctx.registries() != null)
            ItemStack.parse(ctx.registries(), t.getCompound("Spare")).ifPresent(card -> tip.add(Component.translatable("create_coglings.cogling.spare_job", net.coglings.card.PunchCardItem.read(card).calling().title()).withStyle(ChatFormatting.GRAY)));
        CompoundTag done = t.getCompound("Service");
        for (net.coglings.card.Job j : net.coglings.card.Job.values()) if (Service.grade(j, done.getLong(j.getSerializedName())) > 0) tip.add(Service.pin(j, Service.grade(j, done.getLong(j.getSerializedName()))));
        if (t.contains("Record") && ctx.registries() != null)
            ItemStack.parse(ctx.registries(), t.getCompound("Record")).ifPresent(r -> tip.add(Component.translatable("create_coglings.cogling.record", net.coglings.record.Records.title(ctx.registries(), r)).withStyle(ChatFormatting.GRAY)));
        Training learnt = Training.load(t);
        for (Upgrade u : Upgrade.list(upgrades)) tip.add(Component.literal(" + ").append(Specialty.of(u) == null ? u.item().getDescription() : Component.translatable("create_coglings.rank.with", u.item().getDescription(), Training.numeral(learnt.rank()))).withStyle(ChatFormatting.DARK_AQUA));
    }

    // what it has learnt took hours: nothing that happens to it on the ground may take that away

    @Override public boolean canBeHurtBy(ItemStack stack, net.minecraft.world.damagesource.DamageSource source) { return !stack.has(ModRegistry.COGLING_DATA.get()) && super.canBeHurtBy(stack, source); }
    @Override public int getEntityLifespan(ItemStack stack, Level level) { return stack.has(ModRegistry.COGLING_DATA.get()) ? Integer.MAX_VALUE : super.getEntityLifespan(stack, level); }

    /** Where there is no ground at all, it floats at the edge of the world. */
    @Override
    public boolean onEntityItemUpdate(ItemStack stack, net.minecraft.world.entity.item.ItemEntity e) {
        if (!e.level().isClientSide && e.getY() < e.level().getMinBuildHeight() - 8 && stack.has(ModRegistry.COGLING_DATA.get())) {
            e.setNoGravity(true);
            e.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            e.setPos(e.getX(), e.level().getMinBuildHeight() + 1, e.getZ());
            e.setGlowingTag(true);
        }
        return false;
    }
}
