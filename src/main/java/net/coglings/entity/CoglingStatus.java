package net.coglings.entity;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

public enum CoglingStatus {
    IDLE("idle", ChatFormatting.GRAY),
    PAUSED("paused", ChatFormatting.GRAY),
    WALKING("walking", ChatFormatting.GREEN),
    WORKING("working", ChatFormatting.GREEN),
    CRANKING("cranking", ChatFormatting.GREEN),
    DOCKED("docked", ChatFormatting.AQUA),
    RESTING("resting", ChatFormatting.GRAY),
    NOTHING("nothing", ChatFormatting.GRAY),
    BLOCKED("blocked", ChatFormatting.GOLD),
    UNREACHABLE("unreachable", ChatFormatting.RED),
    UNWOUND("unwound", ChatFormatting.RED),
    ADRIFT("adrift", ChatFormatting.GOLD),
    WATCHING("watching", ChatFormatting.GREEN),
    STEERING("steering", ChatFormatting.GREEN),
    STANDBY("standby", ChatFormatting.GRAY),
    YIELDING("yielding", ChatFormatting.GOLD),
    BRACED("braced", ChatFormatting.GOLD),
    AT_EASE("at_ease", ChatFormatting.GRAY),
    FIGHTING("fighting", ChatFormatting.RED),
    /** Its job needs an upgrade that it doesn't have. */
    UNFIT("unfit", ChatFormatting.GOLD),
    /** Something in its work doesn't move, or there is nothing to do it with. */
    STUCK("stuck", ChatFormatting.GOLD),
    /** The config doesn't allow its job. */
    FORBIDDEN("forbidden", ChatFormatting.RED),
    /** A marked block isn't there any more. */
    GONE("gone", ChatFormatting.RED),
    RIDING("riding", ChatFormatting.GRAY),
    CONDUCTING("conducting", ChatFormatting.GREEN),
    DRIVING("driving", ChatFormatting.GREEN),
    /** For a free dock, with the last of its spring. */
    WAITING("waiting", ChatFormatting.GOLD),
    ROLL_CALL("roll_call", ChatFormatting.AQUA),
    /** The ship it tosses things to is too far off, or it sits on that ship and the shore is. */
    AWAY("away", ChatFormatting.GOLD),
    FISHING("fishing", ChatFormatting.GREEN),
    /** No open water in sight. */
    DRY("dry", ChatFormatting.GOLD),
    NO_ROD("no_rod", ChatFormatting.GOLD),
    /** In a party, at the heels of its player. */
    FOLLOWING("following", ChatFormatting.GREEN),
    /** In a party whose player is out of sight. */
    LEFT_BEHIND("left_behind", ChatFormatting.GOLD),
    /** Asleep in its cubby until there is work. */
    TUCKED_IN("tucked_in", ChatFormatting.GRAY),
    /** Wound past the end of its spring: it runs in circles. */
    OVERWOUND("overwound", ChatFormatting.GOLD),
    /** Sitting down until the world stops turning. */
    DIZZY("dizzy", ChatFormatting.GOLD),
    /** Off duty at night, at a campfire. */
    BY_THE_FIRE("by_the_fire", ChatFormatting.GRAY),
    /** Hanging on a Chain Conveyor for part of its way. */
    ON_CHAIN("on_chain", ChatFormatting.GREEN),
    /** Waiting for a Create elevator, and riding in it. */
    AT_LIFT("at_lift", ChatFormatting.GOLD),
    IN_LIFT("in_lift", ChatFormatting.GREEN),
    /** In a party that is being wound: its hands are on the key of the one in front. */
    WINDING_LINE("winding_line", ChatFormatting.AQUA),
    /** Between two shifts of a Job Board, near it. */
    OFF_SHIFT("off_shift", ChatFormatting.GRAY),
    /** Jumping in, or drifting on its back. */
    AT_THE_POOL("at_the_pool", ChatFormatting.AQUA),
    /** At its place in a bucket brigade, until the next load comes. */
    IN_LINE("in_line", ChatFormatting.GREEN);

    private static final CoglingStatus[] VALUES = values();
    private final String name;
    private final ChatFormatting color;

    CoglingStatus(String name, ChatFormatting color) {
        this.name = name;
        this.color = color;
    }

    public static CoglingStatus byId(int id) {
        return id >= 0 && id < VALUES.length ? VALUES[id] : IDLE;
    }

    /** Standing at a fixed spot and facing its work, so the body should turn with the head at once. */
    public boolean isStationed() {
        return this == CRANKING || this == DOCKED || this == WORKING || this == STEERING || this == BRACED || this == ROLL_CALL || this == WINDING_LINE;
    }

    /** A spring drawn as twenty strokes and a percentage. */
    public static MutableComponent bar(float share) {
        int full = Math.max(0, Math.min(20, Math.round(share * 20)));
        ChatFormatting color = share > 0.5F ? ChatFormatting.GREEN : share > 0.2F ? ChatFormatting.GOLD : ChatFormatting.RED;
        return Component.empty().append(Component.literal("|".repeat(full)).withStyle(color)).append(Component.literal("|".repeat(20 - full)).withStyle(ChatFormatting.DARK_GRAY)).append(Component.literal(" " + Math.round(share * 100) + "%").withStyle(color));
    }

    public MutableComponent text() {
        return Component.translatable("create_coglings.status." + name).withStyle(color);
    }
}
