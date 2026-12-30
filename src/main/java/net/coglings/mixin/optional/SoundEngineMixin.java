package net.coglings.mixin.optional;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.concurrent.CompletableFuture;
import net.coglings.client.music.TuneSounds;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.client.sounds.SoundEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Our songs have no sound file: whoever plays them, also a Jukebox of another mod, gets the street organ instead. */
@Mixin(SoundEngine.class)
public class SoundEngineMixin {
    @WrapOperation(method = "play", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/resources/sounds/SoundInstance;getStream(Lnet/minecraft/client/sounds/SoundBufferLibrary;Lnet/minecraft/client/resources/sounds/Sound;Z)Ljava/util/concurrent/CompletableFuture;"), require = 0)
    private CompletableFuture<AudioStream> coglings$ownMusic(SoundInstance instance, SoundBufferLibrary library, Sound sound, boolean looping, Operation<CompletableFuture<AudioStream>> usual) {
        CompletableFuture<AudioStream> ours = TuneSounds.stream(instance);
        return ours != null ? ours : usual.call(instance, library, sound, looping);
    }
}
