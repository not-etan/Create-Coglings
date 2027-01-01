package net.coglings.mixin.optional;

import net.coglings.compat.QuestBook;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** FTB Quests: our texts are added to those of the book, and only saved with them if they were changed. */
@Pseudo
@Mixin(targets = "dev.ftb.mods.ftbquests.quest.translation.TranslationTable", remap = false)
public class QuestTableMixin {
    @ModifyVariable(method = "fromNBT", at = @At("HEAD"), argsOnly = true, require = 0)
    private static CompoundTag coglings$fill(CompoundTag book) { return QuestBook.fill(book); }

    @Inject(method = "saveToNBT", at = @At("RETURN"), require = 0)
    private void coglings$strip(CallbackInfoReturnable<CompoundTag> cir) { QuestBook.strip(cir.getReturnValue()); }
}
