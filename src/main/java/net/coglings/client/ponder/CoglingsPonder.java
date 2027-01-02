package net.coglings.client.ponder;

import com.simibubi.create.infrastructure.ponder.AllCreatePonderTags;
import net.coglings.Coglings;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.createmod.ponder.api.registration.PonderTagRegistrationHelper;
import net.minecraft.resources.ResourceLocation;

public class CoglingsPonder implements PonderPlugin {
    @Override
    public String getModId() {
        return Coglings.ID;
    }

    @Override
    public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> h) {
        h.forComponents(Coglings.id("cogling"), Coglings.id("winding_dock")).addStoryBoard("winding", CoglingScenes::winding);
        h.forComponents(Coglings.id("cogling"), Coglings.id("punch_card")).addStoryBoard("hauling", CoglingScenes::hauling).addStoryBoard("cranking", CoglingScenes::cranking).addStoryBoard("fields", CoglingScenes::fields)
            .addStoryBoard("operating", CoglingScenes::operating).addStoryBoard("lookout", CoglingScenes::lookout).addStoryBoard("crew", CoglingScenes::crew)
            .addStoryBoard("steps", CoglingScenes::steps).addStoryBoard("maintain", CoglingScenes::maintain)
            .addStoryBoard("trades", CoglingScenes::trades).addStoryBoard("fluids", CoglingScenes::fluids).addStoryBoard("stoking", CoglingScenes::stoking);
        h.forComponents(Coglings.id("cogling")).addStoryBoard("seats", CoglingScenes::seats);
        h.forComponents(Coglings.id("job_board"), Coglings.id("card_rack"), Coglings.id("crew_ledger")).addStoryBoard("board", CoglingScenes::board);
        h.forComponents(Coglings.id("cubby")).addStoryBoard("cubby", CoglingScenes::cubby);
        h.forComponents(Coglings.id("cogling"), Coglings.id("punch_card")).addStoryBoard("builder", CoglingScenes::builder).addStoryBoard("rides", CoglingScenes::rides);
        h.forComponents(Coglings.id("tank_pack")).addStoryBoard("fluids", CoglingScenes::fluids);
        h.forComponents(Coglings.id("battery_pack")).addStoryBoard("maintain", CoglingScenes::maintain);
        h.forComponents(Coglings.id("brass_plating")).addStoryBoard("trades", CoglingScenes::trades);
        ResourceLocation[] upgrades = java.util.Arrays.stream(net.coglings.Upgrade.values()).map(u -> Coglings.id(u.id)).toArray(ResourceLocation[]::new);
        h.forComponents(upgrades).addStoryBoard("winding", CoglingScenes::upgrading);
        h.forComponents(Coglings.id("cogling")).addStoryBoard("winding", CoglingScenes::upgrading);
    }

    @Override
    public void registerTags(PonderTagRegistrationHelper<ResourceLocation> h) {
        h.addToTag(AllCreatePonderTags.LOGISTICS).add(Coglings.id("cogling"));
        h.addToTag(AllCreatePonderTags.KINETIC_APPLIANCES).add(Coglings.id("winding_dock"));
    }
}
