package net.coglings.mixin.optional;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.nio.file.Path;
import java.util.stream.Stream;
import net.coglings.compat.QuestBook;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** FTB Quests: our chapter is read along with those in its folder. */
@Pseudo
@Mixin(targets = "dev.ftb.mods.ftbquests.quest.BaseQuestFile", remap = false)
public class QuestFileMixin {
    @Shadow private void writeChapterFiles(Path folder, HolderLookup.Provider registries) {}

    /** The first list is that of the chapters, the second that of the reward tables. */
    @ModifyExpressionValue(method = "readDataFull", at = @At(value = "INVOKE", target = "Ljava/nio/file/Files;list(Ljava/nio/file/Path;)Ljava/util/stream/Stream;", ordinal = 0), require = 0)
    private Stream<Path> coglings$chapter(Stream<Path> there) { return QuestBook.chapters(there); }

    @ModifyVariable(method = "readQuestsFromNBT", at = @At("HEAD"), argsOnly = true, require = 0)
    private ListTag coglings$quests(ListTag quests) { return QuestBook.quests(quests); }

    @Inject(method = "readDataFull", at = @At("TAIL"), require = 0)
    private void coglings$compare(Path folder, HolderLookup.Provider registries, CallbackInfo ci) { QuestBook.compare(() -> writeChapterFiles(folder, registries)); }

    @WrapOperation(method = "writeChapterFiles", at = @At(value = "INVOKE", target = "Ldev/ftb/mods/ftblibrary/snbt/SNBT;write(Ljava/nio/file/Path;Lnet/minecraft/nbt/CompoundTag;)Z"), require = 0)
    private boolean coglings$write(Path file, CompoundTag chapter, Operation<Boolean> write) { return !QuestBook.writes(file, chapter) || write.call(file, chapter); }
}
