package net.coglings.client;

import net.coglings.CoglingsConfig;
import net.coglings.card.Job;
import net.coglings.card.PointMode;
import net.coglings.card.Words;
import net.coglings.card.PunchCardItem;
import net.coglings.card.WorkCard;
import net.coglings.card.WorkPoint;
import net.createmod.catnip.data.Pair;
import net.createmod.catnip.outliner.Outliner;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Shows what a held punch card points at, in the same style and colours as Create's Mechanical Arm. */
final class CardOutlines {
    private CardOutlines() {}

    /** The way as a line, as far as the eye reaches, with a box at each stop. */
    private static void route(Minecraft mc, net.coglings.card.Route r) {
        net.minecraft.world.phys.Vec3 me = mc.player.position();
        for (int i = 0; i < r.path().size(); i++) {
            net.minecraft.world.phys.Vec3 a = r.at(i).add(0, 0.3, 0);
            if (i > 0) {
                net.minecraft.world.phys.Vec3 b = r.at(i - 1).add(0, 0.3, 0);
                if (new AABB(a, b).distanceToSqr(me) < 96 * 96) Outliner.getInstance().showLine(Pair.of("cogling_way", i), b, a).colored(0xFF6B5B).lineWidth(1 / 12F);
            }
            if ((i == 0 || i == r.last() && !r.round() || r.isStop(i)) && a.distanceToSqr(me) < 96 * 96) Outliner.getInstance().showAABB(Pair.of("cogling_stop", i), AABB.ofSize(a.add(0, 0.5, 0), 1, 1, 1)).colored(0xF4E6C2).lineWidth(1 / 16F);
        }
    }

    /** The card in either hand, or an empty stack. */
    private static ItemStack card(Minecraft mc) {
        ItemStack held = mc.player.getMainHandItem();
        return held.getItem() instanceof PunchCardItem ? held : mc.player.getOffhandItem().getItem() instanceof PunchCardItem ? mc.player.getOffhandItem() : ItemStack.EMPTY;
    }

    /** Sneaking, the mouse wheel sets how many things stay at the mark under the crosshair. */
    static void scroll(net.neoforged.neoforge.client.event.InputEvent.MouseScrollingEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.screen != null || !mc.player.isShiftKeyDown() || e.getScrollDeltaY() == 0 || !(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
        ItemStack held = card(mc);
        if (held.getCount() != 1 || !PunchCardItem.countsAt(mc.level, PunchCardItem.read(held), hit.getBlockPos())) return;
        net.neoforged.neoforge.network.PacketDistributor.sendToServer(new net.coglings.card.AmountPacket(hit.getBlockPos(), e.getScrollDeltaY() > 0));
        e.setCanceled(true);
    }

    static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        ItemStack held = card(mc);
        if (held.isEmpty()) {
            look(mc);
            return;
        }
        WorkCard card = PunchCardItem.read(held);
        if (card.dimension().isEmpty() || card.dimension().get() != mc.level.dimension()) return;
        if (CoglingsConfig.CARD_HINTS.get() && mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK && (card.job() == Job.OPERATE || card.job() == Job.ROUTE) && card.pointAt(hit.getBlockPos()) instanceof WorkPoint seen && seen.isHere(mc.level))
            mc.player.displayClientMessage(Words.about(mc.level, card, seen).withColor(seen.mode().color), true);
        if (CoglingsConfig.CARD_HINTS.get() && mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK && held.getCount() == 1 && PunchCardItem.countsAt(mc.level, card, hit.getBlockPos())) {
            WorkPoint seen = card.pointAt(hit.getBlockPos());
            mc.player.displayClientMessage((seen.amount() > 0 ? Words.about(mc.level, card, seen) : net.minecraft.network.chat.Component.translatable("create_coglings.card.amount_hint." + seen.mode().getSerializedName())).withColor(seen.mode().color), true);
        }
        if (CoglingsConfig.CARD_OUTLINES.get()) draw(mc, card);
    }

    private static void draw(Minecraft mc, WorkCard card) {
        if (card.job() == Job.ROUTE) route(mc, card.route());
        for (WorkPoint p : card.points()) {
            if (!p.isHere(mc.level)) continue;
            VoxelShape shape = mc.level.getBlockState(p.pos()).getShape(mc.level, p.pos());
            AABB box = (shape.isEmpty() ? new AABB(0, 0, 0, 1, 1, 1) : shape.bounds()).move(p.pos());
            Outliner.getInstance().showAABB(Pair.of("cogling_point", p.pos()), box).colored(p.mode().color).lineWidth(1 / 16F);
        }
        if (card.setting() == Job.Setting.RADIUS) for (WorkCard.Area a : card.areas()) if (a.at().isHere(mc.level))
            Outliner.getInstance().chaseAABB(Pair.of("cogling_area", a.at().pos()), a.box(0, 0)).colored(PointMode.WORK.color).lineWidth(1 / 32F);
    }

    // ------------------------------------------------------------------------------------------------ the marks of a Cogling

    private static int asked = -1, askAgain;
    private static WorkCard theirs;

    /** Through goggles, a Cogling's marks light up as if its card were in the hand. Only the server knows them, so it is asked, now and then. */
    private static void look(Minecraft mc) {
        boolean sees = CoglingsConfig.GOGGLE_MARKS.get() && mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult hit && hit.getEntity() instanceof net.coglings.entity.Cogling c && c.shownJob() != null
            && com.simibubi.create.content.equipment.goggles.GogglesItem.isWearingGoggles(mc.player);
        if (!sees) {
            asked = -1;
            theirs = null;
            return;
        }
        int id = ((net.minecraft.world.phys.EntityHitResult) mc.hitResult).getEntity().getId();
        if (id != asked) theirs = null;
        if (id != asked || --askAgain <= 0) {
            asked = id;
            askAgain = 30;
            net.neoforged.neoforge.network.PacketDistributor.sendToServer(new net.coglings.entity.MarksPacket.Ask(id));
        }
        if (theirs != null && theirs.dimension().isPresent() && theirs.dimension().get() == mc.level.dimension()) draw(mc, theirs);
    }

    static void arrived(net.coglings.entity.MarksPacket.Marks m) { if (m.id() == asked) theirs = m.card(); }
}
