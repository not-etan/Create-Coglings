package net.coglings.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.coglings.Specialty;
import net.coglings.client.model.CoglingModel;
import net.minecraft.client.model.geom.ModelPart;

/** What those who take people and things from one place to another have at the left hip. */
final class TransportWear {
    private TransportWear() {}

    static void add(Map<Specialty, Function<CoglingModel, Wear>> to) {
        // steel jaws on a brass pin, and a strip of tickets
        to.put(Specialty.TICKET_PUNCH, m -> at(Wear.box(Wear.BRASS, 0, -1, -0.5F, 0.7F, -0.3F, 0.5F), Wear.box(Wear.IRON, 0.25F, -0.6F, -1.2F, 0.85F, 0.9F, -0.55F), Wear.box(Wear.IRON, 0.25F, -0.6F, -0.3F, 0.85F, 0.9F, 0.35F), Wear.box(Wear.STEEL, 0.15F, 0.8F, -1.1F, 0.95F, 1.7F, 0.25F), Wear.box(Wear.BRASS, 0.8F, 0.95F, -0.75F, 1.05F, 1.4F, -0.1F),
            Wear.box(Wear.PAPER, 0.3F, -0.8F, 0.75F, 0.6F, 2.3F, 1.75F), Wear.box(Wear.RED, 0.25F, -0.1F, 0.72F, 0.65F, 0.15F, 1.78F), Wear.box(Wear.RED, 0.25F, 1, 0.72F, 0.65F, 1.25F, 1.78F)));
        // a board with a clip and a sheet of paper
        to.put(Specialty.LOADING_LIST, m -> at(Wear.box(Wear.WOOD, 0.15F, -0.9F, -1.4F, 0.6F, 2.4F, 1.4F), Wear.box(Wear.PAPER, 0.5F, -0.4F, -1.1F, 0.72F, 2.15F, 1.1F), Wear.box(Wear.BRASS, 0.4F, -1.2F, -0.6F, 0.95F, -0.2F, 0.6F), Wear.box(Wear.GREEN, 0.65F, 0.3F, -0.85F, 0.8F, 0.65F, -0.45F), Wear.box(Wear.GREEN, 0.65F, 1.05F, -0.85F, 0.8F, 1.4F, -0.45F), Wear.box(Wear.LEATHER, 0.65F, 0.35F, -0.2F, 0.78F, 0.55F, 0.85F), Wear.box(Wear.LEATHER, 0.65F, 1.1F, -0.2F, 0.78F, 1.3F, 0.85F)));
        // a small blade with its point to the outside
        to.put(Specialty.PLOW, m -> {
            ModelPart front = Fit.part(Wear.box(Wear.STEEL, 0, -0.9F, -0.25F, 0.5F, 1.6F, 1.75F), Wear.box(Wear.IRON, 0.05F, 1.45F, -0.3F, 0.65F, 1.85F, 1.8F)), back = Fit.part(Wear.box(Wear.STEEL, 0, -0.9F, -1.75F, 0.5F, 1.6F, 0.25F), Wear.box(Wear.IRON, 0.05F, 1.45F, -1.8F, 0.65F, 1.85F, 0.3F));
            front.setPos(1.15F, 0, 0.05F);
            back.setPos(1.15F, 0, -0.05F);
            front.yRot = -0.5F;
            back.yRot = 0.5F;
            return Wear.atHip(front, back, Fit.part(Wear.box(Wear.WOOD, 0, -0.6F, -0.9F, 0.8F, -0.1F, 0.9F), Wear.box(Wear.BRASS, 0, -1.1F, -0.4F, 0.9F, -0.5F, 0.4F)));
        });
        // a coil of rope with a hook: what holds it when the boots don't
        to.put(Specialty.STORM_BOOTS, m -> {
            List<ModelPart.Cube> l = new ArrayList<>();
            for (int i = 0; i < 2; i++) {
                float x = 0.15F + 0.55F * i, r = 1.6F - 0.2F * i, y = 0.5F;
                l.add(Wear.box(Wear.ROPE, x, y - r, -r + 0.45F, x + 0.5F, y - r + 0.55F, r - 0.45F));
                l.add(Wear.box(Wear.ROPE, x, y + r - 0.55F, -r + 0.45F, x + 0.5F, y + r, r - 0.45F));
                l.add(Wear.box(Wear.ROPE, x, y - r + 0.45F, -r, x + 0.5F, y + r - 0.45F, -r + 0.55F));
                l.add(Wear.box(Wear.ROPE, x, y - r + 0.45F, r - 0.55F, x + 0.5F, y + r - 0.45F, r));
            }
            l.add(Wear.box(Wear.GOLD, 0.05F, -1.35F, -0.35F, 1.35F, -0.75F, 0.35F));
            l.add(Wear.box(Wear.IRON, 0.5F, 2, -0.2F, 0.85F, 2.9F, 0.15F));
            l.add(Wear.box(Wear.IRON, 0.5F, 2.6F, 0.1F, 0.85F, 2.95F, 0.75F));
            return at(l.toArray(ModelPart.Cube[]::new));
        });
        // brass, with a white face to the outside, on a short chain
        to.put(Specialty.RAILWAY_WATCH, m -> at(Wear.box(Wear.GOLD, 0.25F, -1.3F, -0.15F, 0.55F, -0.5F, 0.15F), Wear.box(Wear.GOLD, 0.05F, -0.6F, -0.35F, 0.75F, -0.15F, 0.35F), Wear.box(Wear.BRASS, 0.15F, -0.2F, -0.85F, 0.95F, 2.1F, 0.85F), Wear.box(Wear.BRASS, 0.2F, 0.1F, -1.2F, 0.9F, 1.8F, 1.2F), Wear.box(Wear.WHITE, 0.85F, 0.25F, -0.85F, 1.05F, 1.65F, 0.85F),
            Wear.box(Wear.COAL, 0.95F, 0.4F, -0.1F, 1.15F, 1.05F, 0.1F), Wear.box(Wear.RED, 0.95F, 0.85F, -0.1F, 1.14F, 1.05F, 0.55F)));
        // an iron crank with a wooden grip
        to.put(Specialty.STARTING_HANDLE, m -> at(Wear.box(Wear.BRASS, 0, -1, -1.5F, 0.6F, -0.3F, -0.8F), Wear.box(Wear.IRON, 0.2F, -0.9F, -1.3F, 0.7F, 1.6F, -0.85F), Wear.box(Wear.IRON, 0.2F, 1.15F, -1.3F, 0.7F, 1.6F, 0.9F), Wear.box(Wear.IRON, 0.25F, 1.2F, 0.45F, 1.2F, 1.55F, 0.85F), Wear.box(Wear.WOOD, 1, 0.95F, 0.2F, 2.3F, 1.8F, 1.1F)));
    }

    private static Wear at(ModelPart.Cube... of) { return Wear.atHip(Fit.part(of)); }
}
