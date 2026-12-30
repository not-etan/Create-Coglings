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

    static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        ItemStack held = mc.player.getMainHandItem();
        if (!(held.getItem() instanceof PunchCardItem)) held = mc.player.getOffhandItem();
        if (!(held.getItem() instanceof PunchCardItem)) return;
        WorkCard card = PunchCardItem.read(held);
        if (card.dimension().isEmpty() || card.dimension().get() != mc.level.dimension()) return;
        if (CoglingsConfig.CARD_HINTS.get() && mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK && (card.job() == Job.OPERATE || card.job() == Job.ROUTE) && card.pointAt(hit.getBlockPos()) instanceof WorkPoint seen && seen.isHere(mc.level))
            mc.player.displayClientMessage(Words.about(mc.level, card, seen).withColor(seen.mode().color), true);
        if (!CoglingsConfig.CARD_OUTLINES.get()) return;
        if (card.job() == Job.ROUTE) route(mc, card.route());
        for (WorkPoint p : card.points()) {
            if (!p.isHere(mc.level)) continue;
            VoxelShape shape = mc.level.getBlockState(p.pos()).getShape(mc.level, p.pos());
            AABB box = (shape.isEmpty() ? new AABB(0, 0, 0, 1, 1, 1) : shape.bounds()).move(p.pos());
            Outliner.getInstance().showAABB(Pair.of("cogling_point", p.pos()), box).colored(p.mode().color).lineWidth(1 / 16F);
            if (p.mode() == PointMode.WORK && card.job().hasArea())
                Outliner.getInstance().chaseAABB(Pair.of("cogling_area", p.pos()), new AABB(p.pos()).inflate(card.radius(), 0, card.radius())).colored(p.mode().color).lineWidth(1 / 32F);
        }
    }
}
