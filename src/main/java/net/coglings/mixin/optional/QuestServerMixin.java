package net.coglings.mixin.optional;

import net.coglings.compat.QuestBook;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** FTB Quests reads nothing at all if its folder is missing. */
@Pseudo
@Mixin(targets = "dev.ftb.mods.ftbquests.quest.ServerQuestFile", remap = false)
public class QuestServerMixin {
    @Inject(method = "load(ZZ)V", at = @At("HEAD"), require = 0)
    private void coglings$open(boolean quests, boolean progress, CallbackInfo ci) { if (quests) QuestBook.open(); }
}
