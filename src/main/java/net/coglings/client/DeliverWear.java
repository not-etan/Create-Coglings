package net.coglings.client;

import java.util.Map;
import java.util.function.Function;
import net.coglings.Specialty;
import net.coglings.client.model.CoglingModel;
import net.coglings.entity.Cogling;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/** What makes a specialist of those who deliver and serve, as far as it shows. */
final class DeliverWear {
    private DeliverWear() {}

    static void add(Map<Specialty, Function<CoglingModel, Wear>> to) {
        to.put(Specialty.CATCHERS_MITT, DeliverWear::mitt);
        to.put(Specialty.SORTING_SATCHEL, m -> Wear.atHip(Fit.part(
            Wear.box(Wear.LEATHER, 0.1F, -1.2F, -2.1F, 1.3F, 2.1F, 2.1F), Wear.box(Wear.WOOD, 0, -1.35F, -2.25F, 1.5F, -0.2F, 2.25F), Wear.box(Wear.GOLD, 1.35F, -0.5F, -0.35F, 1.65F, 0.25F, 0.35F),
            Wear.box(Wear.RED, 0.4F, -2, -1.8F, 0.9F, -1.3F, -1.1F), Wear.box(Wear.GOLD, 0.4F, -2.2F, -0.8F, 0.9F, -1.3F, -0.1F), Wear.box(Wear.GREEN, 0.4F, -1.9F, 0.2F, 0.9F, -1.3F, 0.9F), Wear.box(Wear.BLUE, 0.4F, -2.1F, 1.2F, 0.9F, -1.3F, 1.9F))));
        to.put(Specialty.HOSE_REEL, m -> Wear.atHip(Fit.part(
            Wear.box(Wear.COPPER, 0.1F, -1.5F, -1.5F, 0.5F, 1.5F, 1.5F), Wear.box(Wear.COAL, 0.5F, -1.1F, -1.1F, 1.3F, 1.1F, 1.1F), Wear.box(Wear.COPPER, 1.3F, -1.5F, -1.5F, 1.7F, 1.5F, 1.5F), Wear.box(Wear.BRASS, 1.6F, -0.4F, -0.4F, 1.95F, 0.4F, 0.4F),
            Wear.box(Wear.COAL, 0.6F, 0.6F, -2.3F, 1.1F, 1.1F, -1), Wear.box(Wear.BRASS, 0.45F, 0.45F, -3.3F, 1.25F, 1.25F, -2.2F))));
        to.put(Specialty.PARCEL_TWINE, m -> Wear.atHip(Fit.part(
            Wear.box(Wear.ROPE, 0.2F, -1.3F, -1.1F, 2, 1.3F, 1.1F), Wear.box(Wear.ROPE, 0.35F, -1.1F, -1.35F, 1.85F, 1.1F, 1.35F), Wear.box(Wear.LEATHER, 0.1F, -0.3F, -1.45F, 2.1F, 0.3F, 1.45F), Wear.box(Wear.ROPE, 1.2F, 1.1F, 0.5F, 1.5F, 2.7F, 0.8F))));
        to.put(Specialty.MAIL_GLIDER, m -> Wear.atHip(tilted(0.35F,
            Wear.box(Wear.PAPER, 0.5F, -2.6F, -2.2F, 0.85F, 2.2F, -0.1F), Wear.box(Wear.PAPER, 0.5F, -2.6F, 0.1F, 0.85F, 2.2F, 2.2F), Wear.box(Wear.WHITE, 0.2F, -3, -0.25F, 1.15F, 2.6F, 0.25F), Wear.box(Wear.RED, 0.42F, 1.5F, -2.25F, 0.93F, 2.25F, 2.25F))));
        to.put(Specialty.TOOL_ROLL, m -> Wear.atHip(tilted(0.15F,
            Wear.box(Wear.LEATHER, 0.1F, -0.9F, -2.3F, 1.7F, 0.9F, 2.3F), Wear.box(Wear.ROPE, 0, -1, -1.5F, 1.8F, 1, -1), Wear.box(Wear.ROPE, 0, -1, 1, 1.8F, 1, 1.5F), Wear.box(Wear.WOOD, 0.45F, -0.5F, -3.4F, 0.85F, -0.1F, -2.2F), Wear.box(Wear.STEEL, 1, 0, -3.2F, 1.4F, 0.4F, -2.2F))));
        to.put(Specialty.TRAIL_COMPASS, DeliverWear::compass);
        to.put(Specialty.CAMP_STOVE, m -> Wear.atHip(Fit.part(
            Wear.box(Wear.COPPER, 0.1F, -0.6F, -1.5F, 2.1F, 1.7F, 1.5F), Wear.box(Wear.STEEL, 0, -0.9F, -1.65F, 2.25F, -0.5F, 1.65F), Wear.box(Wear.COAL, 2, 0, -0.8F, 2.2F, 1.1F, 0.8F), Wear.box(Wear.LAMP, 2.02F, 0.4F, -0.55F, 2.27F, 1, 0.55F), Wear.box(Wear.COAL, 0.4F, -1.3F, -1, 1.9F, -0.85F, 0.9F), Wear.box(Wear.WOOD, 0.95F, -1.25F, 0.8F, 1.35F, -0.95F, 2.4F))));
        to.put(Specialty.GUIDES_FLAG, DeliverWear::flag);
        to.put(Specialty.PICNIC_BASKET, m -> Wear.atHip(Fit.part(
            Wear.box(Wear.WICKER, 0.1F, -0.6F, -1.9F, 2, 1.7F, 1.9F), Wear.box(Wear.WOOD, 0, 1.3F, -2, 2.1F, 1.8F, 2), Wear.box(Wear.RED, 0, -0.95F, -2, 2.1F, -0.3F, 2), Wear.box(Wear.WHITE, -0.03F, -0.98F, -1.2F, 2.13F, -0.27F, -0.4F), Wear.box(Wear.WHITE, -0.03F, -0.98F, 0.4F, 2.13F, -0.27F, 1.2F),
            Wear.box(Wear.WOOD, 0.9F, -2.5F, -1.6F, 1.25F, -0.9F, -1.25F), Wear.box(Wear.WOOD, 0.9F, -2.5F, 1.25F, 1.25F, -0.9F, 1.6F), Wear.box(Wear.WOOD, 0.9F, -2.8F, -1.6F, 1.25F, -2.45F, 1.6F))));
        to.put(Specialty.RECIPE_BOX, m -> Wear.atHip(Fit.part(
            Wear.box(Wear.WOOD, 0, -0.5F, -1.7F, 2, 1.7F, 1.7F), Wear.box(Wear.WHITE, 0.25F, -1.4F, -1.3F, 0.6F, -0.5F, 1), Wear.box(Wear.WHITE, 0.85F, -1.1F, -1.4F, 1.2F, -0.5F, 1.4F), Wear.box(Wear.WHITE, 1.45F, -1.3F, -0.6F, 1.8F, -0.5F, 1.3F),
            Wear.box(Wear.RED, 1.98F, 0.2F, -0.7F, 2.1F, 1, 0.7F))));
        to.put(Specialty.STOCK_SLATE, m -> Wear.atHip(Fit.part(
            Wear.box(Wear.WOOD, 0, -1.8F, -1.9F, 0.6F, 2, 1.9F), Wear.box(Wear.COAL, 0.5F, -1.4F, -1.5F, 0.72F, 1.6F, 1.5F),
            Wear.box(Wear.WHITE, 0.7F, -0.9F, -1, 0.78F, 0.1F, -0.8F), Wear.box(Wear.WHITE, 0.7F, -0.9F, -0.5F, 0.78F, 0.1F, -0.3F), Wear.box(Wear.WHITE, 0.7F, -0.9F, 0, 0.78F, 0.1F, 0.2F), Wear.box(Wear.WHITE, 0.7F, 0.7F, -1, 0.78F, 0.9F, 0.9F))));
        to.put(Specialty.BRASS_SCALES, m -> Wear.atHip(Fit.part(
            Wear.box(Wear.LEATHER, 0, -0.5F, -0.6F, 0.9F, 0.5F, 0.6F), Wear.box(Wear.BRASS, 0.85F, -2.1F, -0.22F, 1.3F, 1.7F, 0.22F), Wear.box(Wear.BRASS, 0.9F, -1.7F, -2.1F, 1.25F, -1.35F, 2.1F), Wear.box(Wear.ROPE, 0.98F, -1.4F, -2, 1.17F, 0.5F, -1.8F), Wear.box(Wear.ROPE, 0.98F, -1.4F, 1.8F, 1.17F, 0.5F, 2),
            Wear.box(Wear.BRASS, 0.4F, 0.5F, -2.6F, 1.8F, 0.85F, -1.2F), Wear.box(Wear.BRASS, 0.4F, 0.5F, 1.2F, 1.8F, 0.85F, 2.6F), Wear.box(Wear.GREEN, 0.75F, -0.05F, -2.2F, 1.45F, 0.5F, -1.6F))));
    }

    private static ModelPart tilted(float by, ModelPart.Cube... of) {
        ModelPart p = Fit.part(of);
        p.xRot = by;
        return p;
    }

    /** The outside of the left forearm at this share of its length: how far out it is, how high, and the middle from front to back. */
    private static float[] forearm(CoglingModel m, float share) {
        float[] a = m.bounds(m.arm(false));
        float y = a[1] + (a[4] - a[1]) * share;
        float[] at = m.made == null ? a : m.slice(m.arm(false), y - 0.8F, y + 0.8F);
        return new float[]{at[3], y, (at[2] + at[5]) / 2, a[4]};
    }

    /** Big and round, and open to the front. */
    private static Wear mitt(CoglingModel m) {
        float[] f = forearm(m, 0.8F);
        float x = f[0] - 0.2F, y = f[1], z = f[2];
        return Wear.onArms(null, Fit.part(Wear.box(Wear.LEATHER, x, y - 1.7F, z - 1.9F, x + 0.9F, y + 1.7F, z + 1.9F), Wear.box(Wear.LEATHER, x + 0.05F, y - 2.2F, z - 1.3F, x + 0.85F, y + 2.2F, z + 1.3F), Wear.box(Wear.LEATHER, x + 0.4F, y - 1.9F, z - 2.1F, x + 1.5F, y - 1.1F, z + 2.1F), Wear.box(Wear.LEATHER, x + 0.4F, y + 1.1F, z - 2.1F, x + 1.5F, y + 1.9F, z + 2.1F),
            Wear.box(Wear.LEATHER, x + 0.4F, y - 1.9F, z - 2.2F, x + 1.5F, y + 1.9F, z - 1.4F), Wear.box(Wear.LEATHER, x + 0.4F, y - 1.9F, z + 1.4F, x + 1.5F, y + 1.9F, z + 2.2F), Wear.box(Wear.ROPE, x + 0.8F, y - 0.9F, z - 1, x + 1.05F, y + 0.9F, z + 1)));
    }

    private static Wear compass(CoglingModel m) {
        float[] f = forearm(m, 0.6F);
        float x = f[0], y = f[1], z = f[2];
        ModelPart needle = Fit.part(Wear.box(Wear.RED, -0.08F, -0.95F, -0.2F, 0.08F, 0, 0.2F), Wear.box(Wear.WHITE, -0.08F, 0, -0.2F, 0.08F, 0.95F, 0.2F));
        needle.setPos(x + 0.85F, y, z);
        Wear still = Wear.onArms(null, Fit.part(Wear.box(Wear.LEATHER, x - 0.25F, y - 0.5F, z - 1.7F, x + 0.2F, y + 0.5F, z + 1.7F), Wear.box(Wear.BRASS, x, y - 1.5F, z - 1.5F, x + 0.7F, y + 1.5F, z + 1.5F), Wear.box(Wear.WHITE, x + 0.3F, y - 1.15F, z - 1.15F, x + 0.8F, y + 1.15F, z + 1.15F)));
        Wear turns = Wear.onArms(null, needle);
        return new Wear() {
            @Override public void draw(com.mojang.blaze3d.vertex.PoseStack ms, com.mojang.blaze3d.vertex.VertexConsumer to, int light, int over, CoglingModel m) { still.draw(ms, to, light, over, m); turns.draw(ms, to, light, over, m); }
            /** North, more or less: a good one never stands quite still. */
            @Override public void move(Cogling c, float pt, float age) { needle.xRot = Mth.rotLerp(pt, c.yBodyRotO, c.yBodyRot) * Mth.DEG_TO_RAD + 0.12F * Mth.sin(age * 0.11F); }
        };
    }

    /** On a stick, leaning outwards, higher than its head. */
    private static Wear flag(CoglingModel m) {
        ModelPart pole = Fit.part(Wear.box(Wear.LEATHER, 0.1F, -0.7F, -0.7F, 1.3F, 1.5F, 0.7F), Wear.box(Wear.WOOD, 0.5F, -15, -0.25F, 1, 1.2F, 0.25F), Wear.box(Wear.GOLD, 0.35F, -15.7F, -0.4F, 1.15F, -14.9F, 0.4F));
        ModelPart end = Fit.part(Wear.box(Wear.RED, -0.1F, 0.4F, 0, 0.1F, 3.4F, 2.4F), Wear.box(Wear.GOLD, -0.13F, 1.5F, 0, 0.13F, 2.3F, 2.42F));
        end.setPos(0, 0, 2.55F);
        ModelPart cloth = new ModelPart(java.util.List.of(Wear.box(Wear.RED, -0.1F, 0, 0, 0.1F, 3.8F, 2.6F), Wear.box(Wear.GOLD, -0.13F, 1.5F, 0, 0.13F, 2.3F, 2.62F)), Map.of("end", end));
        cloth.setPos(0.75F, -14.6F, 0.2F);
        ModelPart whole = new ModelPart(java.util.List.of(), Map.of("pole", pole, "cloth", cloth));
        whole.zRot = 0.32F;
        whole.xRot = -0.12F;
        return new Wear() {
            final Wear hangs = Wear.atHip(whole);
            @Override public void draw(com.mojang.blaze3d.vertex.PoseStack ms, com.mojang.blaze3d.vertex.VertexConsumer to, int light, int over, CoglingModel m) { hangs.draw(ms, to, light, over, m); }
            @Override public void move(Cogling c, float pt, float age) {
                float t = (age + c.getId() * 7) * 0.12F;
                cloth.yRot = 0.18F * Mth.sin(t);
                end.yRot = 0.3F * Mth.sin(t - 1.1F);
            }
        };
    }
}
