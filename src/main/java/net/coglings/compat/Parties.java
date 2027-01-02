package net.coglings.compat;

import java.lang.reflect.Method;
import java.util.UUID;
import net.coglings.Coglings;
import net.minecraft.server.MinecraftServer;
import net.neoforged.fml.ModList;

/**
 * With Open Parties and Claims, the members of the owner's party count as friends where only owners may handle Coglings.
 * The mod is asked by name, so that nothing of it is needed to build or to play.
 */
public final class Parties {
    private static final boolean THERE = ModList.get() != null && ModList.get().isLoaded("openpartiesandclaims");
    private static boolean failed;
    private static Method api, manager, byMember, byOwner, id;

    private Parties() {}

    /** Whether the two are in one party. False without that mod. */
    public static boolean together(MinecraftServer server, UUID a, UUID b) {
        if (!THERE || failed || server == null) return false;
        try {
            if (api == null) {
                Class<?> partyManager = Class.forName("xaero.pac.common.server.parties.party.api.IPartyManagerAPI");
                manager = Class.forName("xaero.pac.common.server.api.OpenPACServerAPI").getMethod("getPartyManager");
                byMember = partyManager.getMethod("getPartyByMember", UUID.class);
                byOwner = partyManager.getMethod("getPartyByOwner", UUID.class);
                id = Class.forName("xaero.pac.common.parties.party.api.IPartyAPI").getMethod("getId");
                api = Class.forName("xaero.pac.common.server.api.OpenPACServerAPI").getMethod("get", MinecraftServer.class);
            }
            Object parties = manager.invoke(api.invoke(null, server)), one = party(parties, a), other = one == null ? null : party(parties, b);
            return other != null && id.invoke(one).equals(id.invoke(other));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            failed = true;
            Coglings.LOG.warn("Can't ask Open Parties and Claims who is in whose party, only scoreboard teams count", e);
            return false;
        }
    }

    private static Object party(Object parties, UUID who) throws ReflectiveOperationException {
        Object party = byMember.invoke(parties, who);
        return party != null ? party : byOwner.invoke(parties, who);
    }
}
