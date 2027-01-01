package net.coglings.mixin.optional;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import java.nio.file.Path;
import java.util.stream.Stream;
import net.coglings.compat.QuestBook;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** FTB Quests keeps the texts apart from the chapters. This is for a book without English ones. */
@Pseudo
@Mixin(targets = "dev.ftb.mods.ftbquests.quest.translation.TranslationManager", remap = false)
public class QuestWordsMixin {
    @ModifyExpressionValue(method = "loadFromNBT", at = @At(value = "INVOKE", target = "Ljava/nio/file/Files;list(Ljava/nio/file/Path;)Ljava/util/stream/Stream;"), require = 0)
    private Stream<Path> coglings$language(Stream<Path> there) { return QuestBook.languages(there); }
}
