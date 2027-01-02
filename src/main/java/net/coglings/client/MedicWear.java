package net.coglings.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.coglings.Specialty;
import net.coglings.client.model.CoglingModel;
import net.minecraft.client.model.geom.ModelPart;

/** What a medic or a tide watcher with a specialty has at the left hip. */
final class MedicWear {
    private MedicWear() {}

    static void add(Map<Specialty, Function<CoglingModel, Wear>> to) {
        // a bag with a red cross
        to.put(Specialty.DOCTORS_BAG, m -> at(Wear.box(Wear.LEATHER, 0.1F, -0.8F, -1.7F, 1.9F, 1.8F, 1.7F), Wear.box(Wear.WOOD, 0.02F, -1, -1.78F, 1.98F, -0.4F, 1.78F), Wear.box(Wear.WOOD, 0.8F, -1.6F, -0.7F, 1.2F, -0.95F, 0.7F),
            Wear.box(Wear.RED, 1.86F, -0.15F, -0.32F, 2.04F, 1.45F, 0.32F), Wear.box(Wear.RED, 1.86F, 0.33F, -0.8F, 2.05F, 0.97F, 0.8F)));
        // a flat rubber bottle with a stopper
        to.put(Specialty.HOT_WATER_BOTTLE, m -> at(Wear.box(Wear.RED, 0.2F, -0.6F, -1.25F, 1.35F, 2.1F, 1.25F), Wear.box(Wear.RED, 0.45F, -1.25F, -0.42F, 1.1F, -0.5F, 0.42F), Wear.box(Wear.BRASS, 0.4F, -1.65F, -0.47F, 1.15F, -1.2F, 0.47F)));
        to.put(Specialty.FLASK_SLING, m -> {
            List<ModelPart.Cube> l = new ArrayList<>(List.of(Wear.box(Wear.LEATHER, 0.05F, -1.1F, -2.2F, 0.6F, -0.45F, 2.2F)));
            for (int i = -1; i <= 1; i++) {
                float z = i * 1.45F;
                l.add(Wear.box(Wear.GLASS, 0.5F, -0.75F, z - 0.25F, 1.05F, -0.05F, z + 0.25F));
                l.add(Wear.box(Wear.RED, 0.3F, -0.1F, z - 0.55F, 1.4F, 1.05F, z + 0.55F));
            }
            return at(l.toArray(ModelPart.Cube[]::new));
        });
        // a small copper one with a window
        to.put(Specialty.DIVING_BELL, m -> at(Wear.box(Wear.COPPER, 0.2F, -0.5F, -1.1F, 2.2F, 1, 1.1F), Wear.box(Wear.COPPER, 0, 0.9F, -1.35F, 2.45F, 1.6F, 1.35F), Wear.box(Wear.COPPER, 0.6F, -1, -0.7F, 1.8F, -0.4F, 0.7F), Wear.box(Wear.BRASS, 0.95F, -1.55F, -0.25F, 1.45F, -0.9F, 0.25F),
            Wear.box(Wear.BRASS, 2.1F, -0.4F, -0.65F, 2.28F, 0.9F, 0.65F), Wear.box(Wear.GLASS, 2.15F, -0.2F, -0.45F, 2.36F, 0.7F, 0.45F)));
        // white, with red corners
        to.put(Specialty.LIFE_RING, m -> {
            List<ModelPart.Cube> l = new ArrayList<>();
            float y = 0.3F, r = 2, in = 1;
            for (int a = -1; a <= 1; a += 2) {
                l.add(Wear.box(Wear.WHITE, 0.2F, Math.min(y + a * r, y + a * in), -in, 0.95F, Math.max(y + a * r, y + a * in), in));
                l.add(Wear.box(Wear.WHITE, 0.2F, y - in, Math.min(a * r, a * in), 0.95F, y + in, Math.max(a * r, a * in)));
                for (int b = -1; b <= 1; b += 2) l.add(Wear.box(Wear.RED, 0.15F, Math.min(y + a * (r - 0.25F), y + a * (in - 0.2F)), Math.min(b * (r - 0.25F), b * (in - 0.2F)), 1, Math.max(y + a * (r - 0.25F), y + a * (in - 0.2F)), Math.max(b * (r - 0.25F), b * (in - 0.2F))));
            }
            return at(l.toArray(ModelPart.Cube[]::new));
        });
    }

    private static Wear at(ModelPart.Cube... of) { return Wear.atHip(Fit.part(of)); }
}
