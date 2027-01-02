package net.coglings.compat;

import java.util.List;
import java.util.Set;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.service.MixinService;

/**
 * Keeps the mixins for other mods quiet while those mods are not installed. Without this, every start of the game writes a warning
 * "Error loading class" into the log for each class of theirs that is not there, which reads like a fault of ours and is none.
 * It asks for the class the same way the mixin library does, so whatever the library would find is still mixed into.
 */
public final class OptionalMixins implements IMixinConfigPlugin {
    @Override
    public boolean shouldApplyMixin(String target, String mixin) {
        try {
            return MixinService.getService().getBytecodeProvider().getClassNode(target) != null;
        } catch (ClassNotFoundException e) {
            return false;
        } catch (Exception | LinkageError e) {
            return true; // anything else is for the library to report, as it always did
        }
    }

    @Override public void onLoad(String mixinPackage) {}
    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> mine, Set<String> others) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String target, ClassNode targetClass, String mixin, IMixinInfo info) {}
    @Override public void postApply(String target, ClassNode targetClass, String mixin, IMixinInfo info) {}
}
