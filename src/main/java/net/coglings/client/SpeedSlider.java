package net.coglings.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import com.simibubi.create.AllSoundEvents;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import net.coglings.Coglings;
import net.coglings.CoglingsConfig;
import net.coglings.card.WorkCard;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Sets how fast a Cogling cranks: a rail with a knob, and a small speedometer beside it. Drag, click, turn the mouse wheel or use the arrow keys. */
class SpeedSlider extends AbstractWidget {
    private static final ResourceLocation CARD = Coglings.id("textures/gui/punch_card.png");
    static final int WIDTH = 148, HEIGHT = 9, KNOB = 7;
    private static final int RIGHT = 262, LEFT = 263; // arrow keys, as GLFW numbers them
    private static final int TICK = 0x9C5A4630, TICK_USUAL = 0xFF4A3426;
    private final IntSupplier written;
    private final IntConsumer change;
    private int chosen, waiting; // what was chosen here, until the server has written it on the card
    private float needle = -1;
    private boolean dragged;

    SpeedSlider(int x, int y, IntSupplier written, IntConsumer change) {
        super(x, y, WIDTH, HEIGHT, Component.translatable("create_coglings.screen.speed"));
        this.written = written;
        this.change = change;
    }

    static int steps() { return CoglingsConfig.fastestCrank() / WorkCard.SPEED_STEP; }

    int rpm() { return waiting > 0 ? Math.min(chosen, CoglingsConfig.fastestCrank()) : written.getAsInt(); }
    boolean isDragged() { return dragged; }

    void tick() {
        if (waiting > 0 && !dragged) waiting = written.getAsInt() == chosen ? 0 : waiting - 1;
    }

    private void set(int step) {
        int rpm = Mth.clamp(step, 1, steps()) * WorkCard.SPEED_STEP;
        if (rpm == rpm()) return;
        chosen = rpm;
        waiting = 40;
        change.accept(rpm / WorkCard.SPEED_STEP);
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(AllSoundEvents.SCROLL_VALUE.getMainEvent(), 0.9F + 0.6F * rpm / CoglingsConfig.fastestCrank(), 0.25F));
    }

    private int place(int step) { return steps() < 2 ? WIDTH / 2 : KNOB / 2 + Math.round((step - 1F) / (steps() - 1) * (WIDTH - KNOB)); }
    private void setFrom(double mx) { set(1 + (int) Math.round((mx - getX() - KNOB / 2.0) / (WIDTH - KNOB) * (steps() - 1))); }

    @Override public void onClick(double mx, double my) { dragged = true; setFrom(mx); }
    @Override protected void onDrag(double mx, double my, double dx, double dy) { setFrom(mx); }
    @Override public void onRelease(double mx, double my) { dragged = false; }
    @Override public void playDownSound(SoundManager s) {}

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (!active || !visible || sy == 0) return false;
        set(rpm() / WorkCard.SPEED_STEP + (sy > 0 ? 1 : -1));
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (!active || !visible || key != LEFT && key != RIGHT) return false;
        set(rpm() / WorkCard.SPEED_STEP + (key == RIGHT ? 1 : -1));
        return true;
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
        g.blit(CARD, getX(), getY(), 0, 196, WIDTH, HEIGHT);
        int n = steps(), plain = CoglingsConfig.fastestCrank(false) / WorkCard.SPEED_STEP;
        if (plain < n) g.fill(getX() + place(plain) + 1, getY() + 4, getX() + WIDTH - 1, getY() + 6, 0xFFB57849); // the part that needs a speedometer
        if (n <= 32) for (int i = 1; i <= n; i++) {
            boolean usual = i * WorkCard.SPEED_STEP == WorkCard.USUAL_SPEED;
            int x = getX() + place(i);
            g.fill(x, getY() + (usual ? 6 : 7), x + 1, getY() + HEIGHT, usual ? TICK_USUAL : TICK);
        }
        g.blit(CARD, getX() + place(rpm() / WorkCard.SPEED_STEP) - KNOB / 2, getY() - 1, isHoveredOrFocused() || dragged ? 40 : 32, 176, KNOB, HEIGHT);
    }

    /** The speedometer: from a standstill on the left to the fastest speed allowed on the right. */
    void renderDial(GuiGraphics g, int x, int y) {
        float want = Math.min(1F, rpm() / (float) CoglingsConfig.fastestCrank());
        needle = needle < 0 ? want : Mth.lerp(Math.min(1F, 0.25F * Minecraft.getInstance().getTimer().getRealtimeDeltaTicks()), needle, want);
        RenderSystem.enableBlend();
        g.blit(CARD, x, y, 0, 176, 30, 18);
        g.pose().pushPose();
        g.pose().translate(x + 15F, y + 14.5F, 0F);
        g.pose().mulPose(Axis.ZP.rotationDegrees(180F * needle));
        g.pose().translate(0F, -0.5F, 0F);
        g.fill(-10, 0, 0, 1, 0xFFB3261C);
        g.pose().popPose();
        g.fill(x + 14, y + 13, x + 16, y + 15, 0xFF2B1D14);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput out) {
        out.add(net.minecraft.client.gui.narration.NarratedElementType.TITLE, Component.translatable("create_coglings.screen.crank_power", rpm(), CoglingsConfig.crankPower(rpm())));
    }
}
