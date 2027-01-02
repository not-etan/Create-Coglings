package net.coglings.client.handbook;

import java.util.List;
import net.coglings.Coglings;
import net.coglings.client.handbook.Handbook.Entry;
import net.createmod.catnip.gui.ScreenOpener;
import net.createmod.ponder.foundation.PonderIndex;
import net.createmod.ponder.foundation.PonderScene;
import net.createmod.ponder.foundation.ui.PonderUI;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/** Opens Ponder at the one scene that shows what a page is about, and leads back to the page afterwards. */
final class Watch extends PonderUI {
    private final Screen from;

    private Watch(Screen from, List<PonderScene> scenes) {
        super(scenes);
        this.from = from;
    }

    static void open(Screen from, Entry e) {
        List<PonderScene> scenes = PonderIndex.getSceneAccess().compile(Coglings.id(switch (e.ponder) { case "board" -> "job_board"; case "cubby" -> "cubby"; default -> "cogling"; })).stream().filter(s -> s.getId().getPath().equals(e.ponder)).toList();
        if (!scenes.isEmpty()) ScreenOpener.transitionTo(new Watch(from, List.of(scenes.getFirst())));
    }

    @Override public void onClose() { Minecraft.getInstance().setScreen(from); }
}
