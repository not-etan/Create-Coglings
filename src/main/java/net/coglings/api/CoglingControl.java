package net.coglings.api;

import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.capabilities.BlockCapability;

/**
 * Something on a block that a Cogling can put at a value which a player showed it. One number stands for the whole state of the control as it is right now.
 * Offered by a mod for its own blocks in RegisterCapabilitiesEvent; get, set and isHeld are asked on the server only, but the capability itself and describe also on the client, where a card tells what is on it: they should work with any Level. Without Coglings installed the class is never loaded
 * as long as it is only named inside a method that runs when ModList says create_coglings is there.
 */
public interface CoglingControl {
    BlockCapability<CoglingControl, Direction> BLOCK = BlockCapability.createSided(ResourceLocation.fromNamespaceAndPath("create_coglings", "control"), CoglingControl.class);

    /** Where it is set to now. */
    int get();

    /** Puts it there. hands stands in for the Cogling's owner and holds nothing; spawn protection and claims were asked already. True only if something moved. */
    boolean set(int value, ServerPlayer hands);

    /** A player has it in their hands: the Cogling steps aside. */
    default boolean isHeld() { return false; }

    /** What the player reads on the card, also on the client. The card only keeps the number, so the same number should always mean the same. */
    default Component describe(int value) { return Component.literal(Integer.toString(value)); }

    /** 0 when values have no order; otherwise the largest value, and everything from 0 to it may be asked for. Needed to follow a signal. */
    default int slidesTo() { return 0; }
}
