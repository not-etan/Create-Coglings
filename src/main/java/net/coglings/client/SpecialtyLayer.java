package net.coglings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Function;
import net.coglings.Specialty;
import net.coglings.client.model.CoglingModel;
import net.coglings.entity.Cogling;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;

/** One small thing that tells a specialist from the others of its trade. What it is stands with its group: {@link GuardWear} and its like. */
class SpecialtyLayer extends RenderLayer<Cogling, CoglingModel> {
    private static final Map<Specialty, Function<CoglingModel, Wear>> ALL = new EnumMap<>(Specialty.class);
    static {
        GuardWear.add(ALL);
        FarmWear.add(ALL);
        // upkeep and machines
        MachineWear.add(ALL);
        // deliver and serve
        DeliverWear.add(ALL);
        MedicWear.add(ALL);
        // transport
        TransportWear.add(ALL);
    }
    private final Map<CoglingModel, Map<Specialty, Wear>> fitted = new java.util.WeakHashMap<>();

    SpecialtyLayer(RenderLayerParent<Cogling, CoglingModel> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack ms, MultiBufferSource buf, int light, Cogling c, float swing, float amount, float pt, float age, float yaw, float pitch) {
        CoglingModel m = getParentModel();
        Specialty s = c.specialty();
        if (s == null || c.isInvisible() || m.covered || ALL.get(s) == null) return;
        Wear w = fitted.computeIfAbsent(m, x -> new EnumMap<>(Specialty.class)).computeIfAbsent(s, x -> ALL.get(x).apply(m));
        w.move(c, pt, age);
        w.draw(ms, buf.getBuffer(RenderType.entityCutoutNoCull(Wear.SHEET)), light, LivingEntityRenderer.getOverlayCoords(c, 0), m);
    }
}
