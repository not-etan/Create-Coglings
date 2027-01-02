package net.coglings.client.ponder;

import com.simibubi.create.AllItems;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import net.coglings.Upgrade;
import net.coglings.ModRegistry;
import net.coglings.dock.WindingDockBlock;
import net.coglings.dock.WindingDockBlockEntity;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import com.simibubi.create.content.redstone.analogLever.AnalogLeverBlockEntity;
import net.coglings.Look;
import net.coglings.card.Job;
import net.minecraft.world.level.block.entity.BellBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.api.element.EntityElement;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import com.simibubi.create.content.fluids.spout.SpoutBlockEntity;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.fluid.SmartFluidTankBehaviour;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

final class CoglingScenes {
    private CoglingScenes() {}

    static void winding(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("winding", "Winding up Coglings");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(15);
        ElementLink<EntityElement> bot = spawn(scene, 1.5, 2.5, 180, CoglingStatus.UNWOUND, 0);
        scene.idle(20);
        scene.overlay().showText(70).attachKeyFrame().text("Coglings run on a mainspring. A new one has to be wound up first").pointAt(new Vec3(1.5, 2, 2.5)).placeNearTarget();
        scene.idle(80);
        scene.overlay().showControls(new Vec3(1.5, 2.1, 2.5), Pointing.DOWN, 50).rightClick();
        for (int i = 1; i <= 10; i++) {
            float share = i / 10F;
            change(scene, bot, c -> { c.showWound(share); c.handleEntityEvent((byte) 70); });
            scene.idle(5);
        }
        change(scene, bot, c -> c.setStatus(CoglingStatus.IDLE));
        scene.overlay().showText(60).text("Turning its key by hand works, but makes you hungry").pointAt(new Vec3(1.5, 1.6, 2.5)).placeNearTarget();
        scene.idle(70);

        BlockPos dock = util.grid().at(3, 1, 2);
        scene.world().showSection(util.select().fromTo(3, 1, 2, 4, 1, 2), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(70).attachKeyFrame().text("A Winding Dock does it for them. When their spring runs low, Coglings walk to the nearest free dock").pointAt(util.vector().topOf(dock)).placeNearTarget();
        scene.idle(80);
        scene.world().setKineticSpeed(util.select().fromTo(3, 1, 2, 4, 1, 2), 64);
        walk(scene, bot, 1.5, 2.5, 2.58, 2.5);
        change(scene, bot, c -> { c.faceYaw(90); c.setStatus(CoglingStatus.DOCKED); c.showWound(.2F); });
        scene.world().modifyBlockEntity(dock, WindingDockBlockEntity.class, be -> be.showWinding(true));
        fill(scene, bot, .2F, 12);
        scene.overlay().showText(70).text("Rotation from behind fills the dock's own spring, which then rewinds a Cogling").colored(PonderPalette.GREEN).pointAt(util.vector().blockSurface(dock, Direction.UP)).placeNearTarget();
        scene.idle(80);

        scene.world().setKineticSpeed(util.select().fromTo(3, 1, 2, 4, 1, 2), 0);
        scene.world().hideSection(util.select().position(4, 1, 2), Direction.EAST);
        scene.idle(15);
        scene.overlay().showControls(util.vector().topOf(dock), Pointing.DOWN, 40).rightClick().withItem(new ItemStack(Items.COAL));
        scene.idle(10);
        scene.world().modifyBlock(dock, s -> s.setValue(WindingDockBlock.LIT, true), false);
        scene.overlay().showText(80).attachKeyFrame().text("Without rotation it burns furnace fuel instead, which hoppers, funnels and other Coglings can deliver").pointAt(util.vector().blockSurface(dock, Direction.UP)).placeNearTarget();
        fill(scene, bot, .3F, 16);
        scene.idle(20);
        scene.markAsFinished();
    }

    static void upgrading(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("upgrading", "Upgrading Coglings");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(15);
        ElementLink<EntityElement> cranker = spawn(scene, 1.5, 2.5, 200, CoglingStatus.IDLE, 1), carrier = spawn(scene, 3.5, 2.5, 160, CoglingStatus.IDLE, 1);
        change(scene, carrier, c -> { c.setLook(net.coglings.Look.FOREMAN); c.setPaint(0x4C7F99); });
        scene.idle(20);
        Vec3 left = new Vec3(1.5, 2, 2.5), right = new Vec3(3.5, 2, 2.5);
        scene.overlay().showText(70).attachKeyFrame().text("Right-click a Cogling with an upgrade to build it in").pointAt(left).placeNearTarget();
        scene.idle(20);
        build(scene, cranker, left, Upgrade.SPEEDOMETER);
        scene.idle(30);
        scene.overlay().showText(70).attachKeyFrame().text("It has only a few upgrade slots, so choose what suits its job").colored(PonderPalette.RED).pointAt(left).placeNearTarget();
        scene.idle(20);
        build(scene, cranker, left, Upgrade.MAINSPRING);
        scene.idle(30);
        scene.overlay().showText(70).text("A Crank Speedometer and a Precision Mainspring make a good cranker...").colored(PonderPalette.GREEN).pointAt(left).placeNearTarget();
        scene.idle(80);
        build(scene, carrier, right, Upgrade.FRAME);
        build(scene, carrier, right, Upgrade.GEARS);
        scene.overlay().showText(70).text("...a Cargo Frame and Quickstep Gears a good carrier").colored(PonderPalette.GREEN).pointAt(right).placeNearTarget();
        scene.idle(80);
        scene.overlay().showControls(right, Pointing.DOWN, 40).rightClick().withItem(new ItemStack(Items.SHEARS));
        scene.idle(10);
        change(scene, carrier, c -> c.setUpgrade(Upgrade.GEARS, false));
        scene.overlay().showText(70).attachKeyFrame().text("Shears take off the upgrade that was built in last. You get it back").pointAt(right).placeNearTarget();
        scene.idle(80);
        scene.markAsFinished();
    }

    private static void build(CreateSceneBuilder scene, ElementLink<EntityElement> bot, Vec3 at, Upgrade what) {
        scene.overlay().showControls(at, Pointing.DOWN, 25).rightClick().withItem(new ItemStack(what.item()));
        scene.idle(10);
        change(scene, bot, c -> c.setUpgrade(what, true));
        scene.idle(20);
    }

    static void hauling(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("hauling", "Giving Coglings a job");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(10);
        BlockPos from = util.grid().at(0, 1, 2), to = util.grid().at(4, 1, 2);
        scene.world().showSection(util.select().layer(1), Direction.DOWN);
        scene.idle(15);
        ItemStack card = new ItemStack(ModRegistry.PUNCH_CARD.get());
        scene.overlay().showText(60).attachKeyFrame().text("A Punch Card tells a Cogling what to do").pointAt(new Vec3(2.5, 1.5, 2.5)).placeNearTarget();
        scene.idle(70);
        scene.overlay().showControls(util.vector().topOf(from), Pointing.DOWN, 40).rightClick().withItem(card);
        scene.idle(5);
        scene.overlay().showOutline(PonderPalette.INPUT, "from", util.select().position(from), 160);
        scene.overlay().showText(60).text("Right-click a block to mark it. Items will be taken from here...").colored(PonderPalette.INPUT).pointAt(util.vector().centerOf(from)).placeNearTarget();
        scene.idle(70);
        scene.overlay().showControls(util.vector().topOf(to), Pointing.DOWN, 40).rightClick().withItem(card);
        scene.idle(5);
        scene.overlay().showOutline(PonderPalette.OUTPUT, "to", util.select().position(to), 90);
        scene.overlay().showText(60).text("...and click a second time to deliver there. Anything a Mechanical Arm can use will work too").colored(PonderPalette.OUTPUT).pointAt(util.vector().centerOf(to)).placeNearTarget();
        scene.idle(75);
        ElementLink<EntityElement> bot = spawn(scene, 2.5, 3.5, 180, CoglingStatus.IDLE, 1);
        scene.idle(10);
        scene.overlay().showControls(new Vec3(2.5, 2.1, 3.5), Pointing.DOWN, 40).rightClick().withItem(card);
        scene.overlay().showText(60).attachKeyFrame().text("Right-click a Cogling with the card to put it to work").pointAt(new Vec3(2.5, 1.6, 3.5)).placeNearTarget();
        scene.idle(70);
        walk(scene, bot, 2.5, 3.5, 1.5, 2.5);
        change(scene, bot, c -> { c.faceYaw(90); c.handleEntityEvent((byte) 71); c.showItem(new ItemStack(Items.COPPER_INGOT)); });
        scene.idle(12);
        walk(scene, bot, 1.5, 2.5, 3.4, 2.5);
        change(scene, bot, c -> { c.handleEntityEvent((byte) 71); c.showItem(ItemStack.EMPTY); });
        scene.idle(12);
        scene.overlay().showText(80).attachKeyFrame().text("Right-click the air with the card to choose another job. There are ten, from cranking and farming to fishing and standing guard").pointAt(new Vec3(3.4, 1.6, 2.5)).placeNearTarget();
        scene.idle(90);
        scene.markAsFinished();
    }

    static void cranking(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("cranking", "Generating power with Coglings");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(10);
        scene.world().showSection(util.select().layer(1), Direction.DOWN);
        scene.idle(15);
        BlockPos crank = util.grid().at(2, 1, 2);
        scene.overlay().showOutline(PonderPalette.GREEN, "crank", util.select().position(crank), 60);
        scene.overlay().showText(60).attachKeyFrame().text("With the Crank job, a Cogling turns any Hand Crank marked on its card").pointAt(util.vector().centerOf(crank)).placeNearTarget();
        scene.idle(70);
        ElementLink<EntityElement> bot = spawn(scene, 0.5, 3.5, 270, CoglingStatus.IDLE, .9F);
        scene.idle(10);
        walk(scene, bot, 0.5, 3.5, 1.84, 2.5);
        change(scene, bot, c -> { c.faceYaw(270); c.setCrank(crank); c.setStatus(CoglingStatus.CRANKING); });
        scene.world().setKineticSpeed(util.select().layer(1), 32);
        scene.effects().rotationDirectionIndicator(crank);
        scene.idle(10);
        scene.overlay().showText(70).text("It is stronger at that than you are. The slider on the card sets the speed: faster gives more SU, but empties the spring much sooner").colored(PonderPalette.GREEN).pointAt(util.vector().centerOf(crank)).placeNearTarget();
        scene.idle(80);
        scene.overlay().showText(80).attachKeyFrame().text("Cranking drains the spring quickly, so keep a Winding Dock nearby. It takes only a small part of the power").colored(PonderPalette.RED).pointAt(new Vec3(1.84, 1.7, 2.5)).placeNearTarget();
        for (int i = 0; i < 16; i++) {
            float share = .9F - i * .05F;
            change(scene, bot, c -> c.showWound(share));
            scene.idle(5);
        }
        scene.idle(10);
        scene.overlay().showText(70).text("A redstone signal next to the crank tells the Cogling to rest").pointAt(util.vector().centerOf(crank)).placeNearTarget();
        scene.idle(80);
        scene.markAsFinished();
    }

    static void operating(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("operating", "Teaching Coglings to run machines");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(10);
        BlockPos lever = util.grid().at(3, 1, 3), lamp = util.grid().at(3, 1, 4), button = util.grid().at(1, 1, 3);
        scene.world().showSection(util.select().fromTo(3, 1, 3, 3, 1, 4), Direction.DOWN);
        scene.idle(15);
        Vec3 at = util.vector().of(3.5, 1.5, 3.5);
        ItemStack card = new ItemStack(ModRegistry.PUNCH_CARD.get());
        scene.overlay().showText(70).attachKeyFrame().text("With the Operate job, a Cogling sets machines the way you show it").pointAt(at).placeNearTarget();
        scene.idle(80);
        scene.overlay().showControls(at, Pointing.DOWN, 30).rightClick();
        slide(scene, util, lever, lamp, 0, 12);
        scene.idle(15);
        scene.overlay().showControls(at, Pointing.DOWN, 40).rightClick().withItem(card);
        scene.overlay().showOutline(PonderPalette.GREEN, "lever", util.select().position(lever), 200);
        scene.overlay().showText(80).attachKeyFrame().text("Set the machine by hand, then right-click it with the Punch Card. The card remembers the setting").colored(PonderPalette.GREEN).pointAt(at).placeNearTarget();
        scene.idle(90);
        scene.overlay().showControls(at, Pointing.DOWN, 20).rightClick().whileSneaking();
        slide(scene, util, lever, lamp, 12, 0);
        scene.idle(10);
        scene.overlay().showControls(at, Pointing.DOWN, 40).rightClick().withItem(card);
        scene.overlay().showText(70).text("Change the machine and click again to add a second setting").colored(PonderPalette.GREEN).pointAt(at).placeNearTarget();
        scene.idle(80);
        ElementLink<EntityElement> bot = spawn(scene, 1.5, 1.5, 180, CoglingStatus.IDLE, 1);
        scene.idle(10);
        scene.overlay().showControls(new Vec3(1.5, 2.1, 1.5), Pointing.DOWN, 30).rightClick().withItem(card);
        scene.idle(35);
        walk(scene, bot, 1.5, 1.5, 3.5, 2.5);
        scene.overlay().showText(100).attachKeyFrame().text("The Cogling now goes back and forth between the two").pointAt(new Vec3(3.5, 1.7, 2.5)).placeNearTarget();
        for (int i = 0; i < 2; i++) {
            work(scene, bot, lever, true);
            slide(scene, util, lever, lamp, i == 0 ? 0 : 12, i == 0 ? 12 : 0);
            work(scene, bot, lever, false);
            scene.idle(25);
        }
        scene.idle(10);
        scene.world().showSection(util.select().position(button), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(80).attachKeyFrame().text("Buttons, bells and other blocks without a setting are simply pressed").pointAt(util.vector().of(1.5, 1.1, 3.5)).placeNearTarget();
        scene.idle(20);
        walk(scene, bot, 3.5, 2.5, 1.5, 2.5);
        change(scene, bot, c -> { c.faceYaw(0); c.handleEntityEvent((byte) 71); });
        scene.world().modifyBlock(button, s -> s.setValue(BlockStateProperties.POWERED, true), false);
        scene.idle(20);
        scene.world().modifyBlock(button, s -> s.setValue(BlockStateProperties.POWERED, false), false);
        scene.idle(40);
        scene.markAsFinished();
    }

    static void lookout(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("lookout", "Coglings that keep watch");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(10);
        BlockPos signal = util.grid().at(4, 1, 1), lever = util.grid().at(2, 1, 3), lamp = util.grid().at(2, 1, 4), link = util.grid().at(4, 1, 3);
        scene.world().showSection(util.select().position(signal).add(util.select().fromTo(2, 1, 3, 2, 1, 4)), Direction.DOWN);
        ElementLink<EntityElement> bot = spawn(scene, 2.5, 2.5, 0, CoglingStatus.IDLE, 1);
        scene.idle(20);
        ItemStack card = new ItemStack(ModRegistry.PUNCH_CARD.get());
        Vec3 at = util.vector().of(4.5, 1.4, 1.5), machine = util.vector().of(2.5, 1.5, 3.5);
        scene.overlay().showControls(at, Pointing.DOWN, 50).rightClick().withItem(card).whileSneaking();
        scene.overlay().showOutline(PonderPalette.RED, "signal", util.select().position(signal), 90);
        scene.overlay().showText(80).attachKeyFrame().text("Sneak and right-click anything that gives a redstone signal to make it the card's lookout").colored(PonderPalette.RED).pointAt(at).placeNearTarget();
        scene.idle(90);
        change(scene, bot, c -> { c.setStatus(CoglingStatus.WATCHING); c.faceYaw(-117); });
        scene.idle(30);
        for (int i = 0; i < 2; i++) {
            boolean on = i == 0;
            scene.world().modifyBlock(signal, s -> s.setValue(BlockStateProperties.POWERED, on), false);
            scene.effects().indicateRedstone(signal);
            scene.idle(12);
            work(scene, bot, lever, true);
            slide(scene, util, lever, lamp, on ? 0 : 15, on ? 15 : 0);
            work(scene, bot, lever, false);
            if (on) scene.overlay().showText(50).attachKeyFrame().text("Signal on: the first setting...").colored(PonderPalette.GREEN).pointAt(machine).placeNearTarget();
            else scene.overlay().showText(50).text("...signal off: the second one").colored(PonderPalette.BLUE).pointAt(machine).placeNearTarget();
            change(scene, bot, c -> { c.setStatus(CoglingStatus.WATCHING); c.faceYaw(-117); });
            scene.idle(60);
        }
        scene.overlay().showControls(new Vec3(2.5, 2.2, 2.5), Pointing.DOWN, 50).rightClick().withItem(card);
        scene.overlay().showText(80).attachKeyFrame().text("On the card, choose how strong the signal must be, or let the Cogling follow its strength").pointAt(new Vec3(2.5, 1.8, 2.5)).placeNearTarget();
        scene.idle(90);
        scene.world().showSection(util.select().position(link), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(80).text("A Redstone Link works too, so you can give orders from afar").pointAt(util.vector().of(4.5, 1.3, 3.5)).placeNearTarget();
        scene.idle(90);
        scene.markAsFinished();
    }

    static void crew(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("crew", "Working as a crew");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(10);
        scene.world().showSection(util.select().fromTo(0, 1, 3, 4, 1, 4), Direction.DOWN);
        scene.idle(15);
        ElementLink<EntityElement> a = spawn(scene, 1.5, 1.5, 180, CoglingStatus.IDLE, 1), b = spawn(scene, 3.5, 1.5, 180, CoglingStatus.IDLE, 1);
        change(scene, b, c -> c.setLook(Look.FOREMAN));
        scene.idle(20);
        scene.overlay().showText(80).attachKeyFrame().text("Coglings with copies of the same card share its machines between them").pointAt(new Vec3(2.5, 1.8, 1.5)).placeNearTarget();
        scene.idle(30);
        walk(scene, a, 1.5, 1.5, 0.5, 2.5);
        flip(scene, util, a, 0, true);
        walk(scene, b, 3.5, 1.5, 4.5, 2.5);
        flip(scene, util, b, 4, true);
        walk(scene, a, 0.5, 2.5, 2.5, 2.5);
        flip(scene, util, a, 2, true);
        scene.idle(30);
        scene.overlay().showText(70).attachKeyFrame().text("While one is being wound, another takes over").pointAt(new Vec3(4.5, 1.8, 2.5)).placeNearTarget();
        change(scene, a, c -> { c.showWound(.05F); c.setStatus(CoglingStatus.STANDBY); });
        scene.idle(20);
        change(scene, b, c -> { c.faceYaw(90); c.handleEntityEvent((byte) 72); });
        scene.idle(25);
        walk(scene, b, 4.5, 2.5, 3.5, 2.5);
        walk(scene, a, 2.5, 2.5, 2.5, 1.5);
        walk(scene, b, 3.5, 2.5, 2.5, 2.5);
        flip(scene, util, b, 2, false);
        walk(scene, b, 2.5, 2.5, 0.5, 2.5);
        change(scene, b, c -> c.faceYaw(180));
        scene.idle(10);
        BlockPos seat = util.grid().at(1, 1, 1);
        scene.world().showSection(util.select().position(seat), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showControls(util.vector().of(1.5, 1.6, 1.5), Pointing.DOWN, 40).rightClick().withItem(new ItemStack(ModRegistry.PUNCH_CARD.get()));
        scene.overlay().showText(80).attachKeyFrame().text("A marked Seat gives a Cogling a fixed post. It works whatever it can reach from there").pointAt(util.vector().of(1.5, 1.5, 1.5)).placeNearTarget();
        scene.idle(20);
        change(scene, a, c -> { c.showWound(1); c.setStatus(CoglingStatus.IDLE); });
        change(scene, a, c -> { c.setPos(1.5, 1.41, 1.5); c.setOldPosAndRot(); c.showSeated(true); c.faceYaw(0); });
        scene.idle(80);
        scene.overlay().showText(80).text("On ships and other moving builds, a Seat also keeps it from sliding off").colored(PonderPalette.BLUE).pointAt(util.vector().of(1.5, 1.8, 1.5)).placeNearTarget();
        scene.idle(90);
        BlockPos bell = util.grid().at(4, 1, 0);
        scene.world().showSection(util.select().position(bell), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showControls(util.vector().of(4.5, 1.9, .5), Pointing.DOWN, 40).rightClick();
        scene.world().modifyBlockEntity(bell, BellBlockEntity.class, be -> be.onHit(Direction.NORTH));
        scene.overlay().showText(90).attachKeyFrame().text("Ring a Bell and your Coglings nearby drop their work. On a ship the whole crew does, and holds on tight. Ring it again to send them back").pointAt(util.vector().of(4.5, 1.6, .5)).placeNearTarget();
        scene.idle(10);
        change(scene, b, c -> { c.setCrank(null); c.setStatus(CoglingStatus.BRACED); });
        scene.idle(100);
        change(scene, b, c -> c.setStatus(CoglingStatus.IDLE));
        scene.markAsFinished();
    }

    static void steps(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("steps", "One machine after another");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(10);
        scene.world().showSection(util.select().fromTo(0, 1, 3, 4, 1, 4), Direction.DOWN);
        scene.idle(15);
        ElementLink<EntityElement> bot = spawn(scene, 2.5, 1.5, 180, CoglingStatus.IDLE, 1);
        scene.idle(20);
        scene.overlay().showText(80).attachKeyFrame().text("Some machines have to be started in the right order. \"One machine at a time\" on the card does that").pointAt(new Vec3(2.5, 1.8, 1.5)).placeNearTarget();
        scene.idle(90);
        scene.overlay().showText(60).text("The Cogling sets the machines in the order they were marked...").pointAt(util.vector().of(.5, 1.5, 3.5)).placeNearTarget();
        walk(scene, bot, 2.5, 1.5, .5, 2.5);
        flip(scene, util, bot, 0, true);
        walk(scene, bot, .5, 2.5, 2.5, 2.5);
        flip(scene, util, bot, 2, true);
        scene.idle(20);
        BlockPos gauge = util.grid().at(4, 1, 1);
        scene.world().showSection(util.select().position(gauge), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showControls(util.vector().of(4.5, 1.6, 1.5), Pointing.DOWN, 40).rightClick().whileSneaking().withItem(new ItemStack(ModRegistry.PUNCH_CARD.get()));
        scene.overlay().showText(80).attachKeyFrame().text("A signal marked between two machines is a step too: the Cogling waits for it before it goes on").pointAt(util.vector().of(4.5, 1.4, 1.5)).placeNearTarget();
        change(scene, bot, c -> c.setStatus(CoglingStatus.WATCHING));
        scene.idle(90);
        scene.world().modifyBlock(gauge, s -> s.setValue(BlockStateProperties.POWERED, true), false);
        scene.effects().indicateRedstone(gauge);
        scene.idle(10);
        walk(scene, bot, 2.5, 2.5, 4.5, 2.5);
        flip(scene, util, bot, 4, true);
        scene.idle(20);
        scene.overlay().showText(80).attachKeyFrame().text("When the orders end, it shuts everything down again, last machine first").pointAt(util.vector().of(4.5, 1.5, 3.5)).placeNearTarget();
        scene.idle(20);
        flip(scene, util, bot, 4, false);
        walk(scene, bot, 4.5, 2.5, 2.5, 2.5);
        flip(scene, util, bot, 2, false);
        walk(scene, bot, 2.5, 2.5, .5, 2.5);
        flip(scene, util, bot, 0, false);
        scene.idle(30);
        scene.markAsFinished();
    }

    static void maintain(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("maintain", "Coglings that look after others");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(10);
        ElementLink<EntityElement> tired = spawn(scene, 1.5, 3.5, 180, CoglingStatus.UNWOUND, 0), bot = spawn(scene, 3.5, 1.5, 180, CoglingStatus.IDLE, 1);
        change(scene, bot, c -> c.setLook(Look.FOREMAN));
        scene.idle(20);
        scene.overlay().showText(80).attachKeyFrame().text("With the Maintenance job, a Cogling looks after all others around the marked block").pointAt(new Vec3(3.5, 1.8, 1.5)).placeNearTarget();
        scene.idle(90);
        walk(scene, bot, 3.5, 1.5, 1.5, 2.6);
        change(scene, bot, c -> c.faceYaw(0));
        scene.overlay().showText(80).text("It winds up those that ran down, enough for the walk to a dock. That comes out of its own spring").pointAt(new Vec3(1.5, 1.8, 3.5)).placeNearTarget();
        for (int i = 0; i < 10; i++) {
            if (i % 2 == 0) change(scene, bot, c -> c.handleEntityEvent((byte) 71));
            change(scene, tired, c -> c.handleEntityEvent((byte) 70));
            scene.idle(5);
        }
        change(scene, tired, c -> { c.showWound(.12F); c.setStatus(CoglingStatus.IDLE); });
        scene.idle(40);
        build(scene, bot, new Vec3(1.5, 1.9, 2.6), Upgrade.BATTERY);
        change(scene, bot, c -> c.showPacks(FluidStack.EMPTY, 0, 1));
        scene.overlay().showText(100).attachKeyFrame().text("With a Winding Pack it fills up at a Winding Dock and winds the others where they work, before they run down").colored(PonderPalette.GREEN).pointAt(new Vec3(1.5, 1.8, 2.6)).placeNearTarget();
        scene.idle(30);
        for (int i = 1; i <= 10; i++) {
            float share = i / 10F;
            if (i % 2 == 0) change(scene, bot, c -> c.handleEntityEvent((byte) 71));
            change(scene, tired, c -> { c.handleEntityEvent((byte) 70); c.showWound(Math.max(.12F, share)); });
            change(scene, bot, c -> c.showPacks(FluidStack.EMPTY, 0, 1 - share / 5));
            scene.idle(5);
        }
        scene.idle(40);
        BlockPos barrel = util.grid().at(4, 1, 2);
        scene.world().showSection(util.select().position(barrel), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showControls(util.vector().topOf(barrel), Pointing.DOWN, 40).rightClick().withItem(new ItemStack(ModRegistry.PUNCH_CARD.get()));
        scene.overlay().showText(80).attachKeyFrame().text("Damaged ones are repaired with andesite alloy from a marked container").pointAt(util.vector().blockSurface(barrel, Direction.UP)).placeNearTarget();
        scene.idle(90);
        scene.overlay().showText(90).attachKeyFrame().text("It also rebuilds what explosions, monsters and fire destroy around it, block by block, with material from that container").pointAt(new Vec3(1.5, 1.8, 2.6)).placeNearTarget();
        scene.idle(100);
        scene.overlay().showText(80).text("On a submarine it also mends the hull").colored(PonderPalette.BLUE).pointAt(new Vec3(1.5, 1.8, 2.6)).placeNearTarget();
        scene.idle(90);
        scene.markAsFinished();
    }

    static void trades(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("trades", "Guards and herders");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(10);
        Vec3 guard = new Vec3(1.5, 1.9, 2.5);
        ElementLink<EntityElement> bot = spawn(scene, 1.5, 2.5, 180, CoglingStatus.IDLE, 1);
        scene.idle(15);
        scene.overlay().showText(70).attachKeyFrame().text("A Cogling with Brass Plating can do the Guard job").pointAt(guard).placeNearTarget();
        scene.idle(20);
        build(scene, bot, guard, Upgrade.PLATING);
        scene.idle(35);
        scene.overlay().showControls(guard.add(0, .2, 0), Pointing.DOWN, 40).rightClick().withItem(new ItemStack(Items.IRON_SWORD));
        scene.idle(10);
        change(scene, bot, c -> c.setTool(new ItemStack(Items.IRON_SWORD)));
        scene.overlay().showText(70).text("Right-click it with a sword or an axe to arm it. Without one it uses its fists").pointAt(guard).placeNearTarget();
        scene.idle(80);
        ElementLink<EntityElement> foe = animal(scene, EntityType.ZOMBIE, 3.3, .8, 45, false); // side by side, as seen from the front corner
        scene.overlay().showText(80).text("It fights monsters around the marked block, and leaves everyone else alone").colored(PonderPalette.RED).pointAt(new Vec3(2.1, 1.7, 2)).placeNearTarget();
        scene.idle(15);
        walk(scene, bot, 1.5, 2.5, 2.5, 1.6);
        for (int i = 0; i < 3; i++) {
            change(scene, bot, c -> { c.faceYaw(-135); c.handleEntityEvent((byte) 71); });
            scene.idle(6);
            int blow = i;
            scene.world().modifyEntity(foe, e -> { if (e instanceof LivingEntity l) { l.hurtTime = l.hurtDuration = 10; l.setPos(3.4 + .1 * blow, l.getY(), .7 - .1 * blow); } });
            scene.idle(9);
        }
        scene.world().modifyEntity(foe, Entity::discard);
        scene.effects().emitParticles(new Vec3(3.6, 1.8, .5), scene.effects().simpleParticleEmitter(ParticleTypes.POOF, Vec3.ZERO), 8, 2);
        scene.idle(30);
        scene.world().modifyEntity(bot, Entity::discard);
        scene.idle(10);

        scene.world().showSection(util.select().layer(1), Direction.DOWN);
        ElementLink<EntityElement> hand = spawn(scene, .7, 1.9, -90, CoglingStatus.IDLE, 1);
        ElementLink<EntityElement> one = animal(scene, EntityType.COW, 3.6, 1.2, 38, false), two = animal(scene, EntityType.COW, 1.8, 3.5, -142, false);
        scene.idle(15);
        BlockPos food = util.grid().at(0, 1, 3), goods = util.grid().at(4, 1, 3);
        scene.overlay().showOutline(PonderPalette.INPUT, "food", util.select().position(food), 90);
        scene.overlay().showText(90).attachKeyFrame().text("With the Herd job it takes food from a marked container and breeds animals, until there are as many as the card says").pointAt(util.vector().topOf(food)).placeNearTarget();
        scene.idle(20);
        walk(scene, hand, .7, 1.9, 1.7, 1.6);
        change(scene, hand, c -> { c.faceYaw(-60); c.handleEntityEvent((byte) 71); });
        for (ElementLink<EntityElement> cow : java.util.List.of(one, two)) scene.world().modifyEntity(cow, e -> e.handleEntityEvent((byte) 18));
        scene.idle(35);
        animal(scene, EntityType.COW, 3, 2.8, 120, true);
        scene.idle(45);
        scene.overlay().showOutline(PonderPalette.OUTPUT, "goods", util.select().position(goods), 90);
        scene.overlay().showText(90).attachKeyFrame().text("With shears it shears, with a Tank Pack it milks. What it collects goes into the second container").pointAt(util.vector().topOf(goods)).placeNearTarget();
        scene.idle(100);
        scene.markAsFinished();
    }

    private static ElementLink<EntityElement> animal(CreateSceneBuilder scene, EntityType<? extends LivingEntity> type, double x, double z, float yaw, boolean baby) {
        return scene.world().createEntity(level -> {
            LivingEntity e = type.create(level);
            if (baby && e instanceof net.minecraft.world.entity.AgeableMob a) a.setBaby(true);
            e.setPos(x, 1, z);
            e.setYRot(yaw);
            e.yBodyRot = e.yBodyRotO = e.yHeadRot = e.yHeadRotO = e.yRotO = yaw;
            e.setOldPosAndRot();
            return e;
        });
    }

    static void fluids(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("fluids", "Carrying fluids");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(10);
        BlockPos spout = util.grid().at(1, 3, 2), tank = util.grid().at(4, 1, 2);
        scene.world().showSection(util.select().layersFrom(1), Direction.DOWN);
        FluidStack lava = new FluidStack(Fluids.LAVA, 1000);
        scene.world().modifyBlockEntity(spout, SpoutBlockEntity.class, be -> be.getBehaviour(SmartFluidTankBehaviour.TYPE).getPrimaryHandler().setFluid(lava.copy()));
        ElementLink<EntityElement> bot = spawn(scene, 2.5, 1.5, 180, CoglingStatus.IDLE, 1);
        Vec3 head = new Vec3(2.5, 1.9, 1.5);
        scene.idle(20);
        scene.overlay().showText(70).attachKeyFrame().text("With a Tank Pack, a Cogling can haul fluids. Any fluid will do").pointAt(head).placeNearTarget();
        scene.idle(20);
        build(scene, bot, head, Upgrade.TANK);
        scene.idle(40);
        ItemStack card = new ItemStack(ModRegistry.PUNCH_CARD.get());
        scene.overlay().showControls(util.vector().topOf(spout), Pointing.DOWN, 40).rightClick().withItem(card);
        scene.overlay().showOutline(PonderPalette.INPUT, "from", util.select().position(spout), 90);
        scene.overlay().showText(80).attachKeyFrame().text("Mark a Spout to have it filled there. Tanks, basins and cauldrons work without one").colored(PonderPalette.INPUT).pointAt(util.vector().centerOf(spout)).placeNearTarget();
        scene.idle(90);
        walk(scene, bot, 2.5, 1.5, 1.5, 2.5);
        change(scene, bot, c -> c.faceYaw(180));
        for (int i = 1; i <= 4; i++) {
            float share = i / 4F;
            scene.world().modifyBlockEntity(spout, SpoutBlockEntity.class, be -> be.processingTicks = SpoutBlockEntity.FILLING_TIME);
            scene.idle(16);
            change(scene, bot, c -> c.showPacks(lava, share, 0));
            scene.idle(4);
        }
        scene.world().modifyBlockEntity(spout, SpoutBlockEntity.class, be -> be.getBehaviour(SmartFluidTankBehaviour.TYPE).getPrimaryHandler().setFluid(FluidStack.EMPTY));
        scene.overlay().showOutline(PonderPalette.OUTPUT, "to", util.select().position(tank), 80);
        walk(scene, bot, 1.5, 2.5, 3.35, 2.5);
        change(scene, bot, c -> c.faceYaw(-90));
        scene.overlay().showText(70).text("Then it pours everything out at the second mark").colored(PonderPalette.OUTPUT).pointAt(util.vector().centerOf(tank)).placeNearTarget();
        for (int i = 1; i <= 8; i++) {
            float share = 1 - i / 8F;
            int part = i * 1000;
            change(scene, bot, c -> c.showPacks(lava, share, 0));
            scene.world().modifyBlockEntity(tank, FluidTankBlockEntity.class, be -> be.getTankInventory().setFluid(lava.copyWithAmount(part)));
            scene.idle(5);
        }
        change(scene, bot, c -> c.showPacks(FluidStack.EMPTY, 0, 0));
        scene.idle(60);
        scene.markAsFinished();
    }

    static void fields(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("fields", "Working in an area");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(10);
        BlockPos middle = util.grid().at(2, 1, 2), barrel = util.grid().at(4, 1, 2);
        scene.world().showSection(util.select().fromTo(1, 1, 1, 3, 1, 3), Direction.DOWN);
        scene.idle(15);
        ItemStack card = new ItemStack(ModRegistry.PUNCH_CARD.get());
        scene.overlay().showControls(util.vector().topOf(middle), Pointing.DOWN, 40).rightClick().withItem(card);
        scene.overlay().showOutline(PonderPalette.GREEN, "middle", util.select().position(middle), 80);
        scene.overlay().showText(80).attachKeyFrame().text("Some jobs are done all around a block. For the Harvest job, mark one in the middle of your field").colored(PonderPalette.GREEN).pointAt(util.vector().centerOf(middle)).placeNearTarget();
        scene.idle(90);
        scene.overlay().showOutline(PonderPalette.GREEN, "area", util.select().fromTo(1, 1, 1, 3, 1, 3), 80);
        scene.overlay().showText(70).text("How large the area is, you choose on the card").colored(PonderPalette.GREEN).pointAt(util.vector().centerOf(util.grid().at(1, 1, 1))).placeNearTarget();
        scene.idle(80);
        scene.world().showSection(util.select().position(barrel), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showControls(util.vector().topOf(barrel), Pointing.DOWN, 40).rightClick().withItem(card);
        scene.overlay().showOutline(PonderPalette.OUTPUT, "goods", util.select().position(barrel), 70);
        scene.overlay().showText(70).attachKeyFrame().text("Then mark a container for what it brings in").colored(PonderPalette.OUTPUT).pointAt(util.vector().centerOf(barrel)).placeNearTarget();
        scene.idle(80);
        ElementLink<EntityElement> bot = spawn(scene, .5, .5, 180, CoglingStatus.IDLE, 1);
        scene.idle(15);
        double x = .5, z = .5;
        for (BlockPos crop : java.util.List.of(util.grid().at(1, 1, 1), util.grid().at(2, 1, 1), util.grid().at(3, 1, 1))) {
            walk(scene, bot, x, z, x = crop.getX() + .5, z = .5);
            change(scene, bot, c -> { c.faceYaw(0); c.handleEntityEvent((byte) 71); c.showItem(new ItemStack(Items.WHEAT)); });
            scene.world().modifyBlock(crop, s -> s.setValue(BlockStateProperties.AGE_7, 0), true);
            scene.idle(12);
        }
        scene.overlay().showText(70).attachKeyFrame().text("It cuts what is ripe and plants it again").pointAt(util.vector().centerOf(util.grid().at(3, 1, 1))).placeNearTarget();
        walk(scene, bot, x, z, 4.5, .5);
        walk(scene, bot, 4.5, .5, 4.5, 1.5);
        change(scene, bot, c -> { c.faceYaw(0); c.handleEntityEvent((byte) 71); c.showItem(ItemStack.EMPTY); });
        scene.idle(60);
        scene.overlay().showText(90).attachKeyFrame().text("Cards for Gather, Fish, Herd, Guard and Maintenance are written the same way: what they look after, and a container").pointAt(new Vec3(4.5, 1.8, 1.5)).placeNearTarget();
        scene.idle(100);
        scene.markAsFinished();
    }

    static void stoking(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("stoking", "Keeping the fires burning");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(10);
        BlockPos fuel = util.grid().at(0, 1, 2), burner = util.grid().at(4, 1, 2);
        scene.world().showSection(util.select().layersFrom(1), Direction.DOWN);
        ElementLink<EntityElement> bot = spawn(scene, 2.5, 2.5, 180, CoglingStatus.IDLE, 1);
        scene.idle(20);
        scene.overlay().showText(70).attachKeyFrame().text("With a Haul card, a Cogling can keep Blaze Burners fed").pointAt(util.vector().centerOf(burner)).placeNearTarget();
        scene.idle(80);
        ItemStack card = new ItemStack(ModRegistry.PUNCH_CARD.get());
        scene.overlay().showControls(util.vector().topOf(fuel), Pointing.DOWN, 40).rightClick().withItem(card);
        scene.overlay().showOutline(PonderPalette.INPUT, "from", util.select().position(fuel), 150);
        scene.overlay().showText(60).attachKeyFrame().text("Mark the container with the fuel once...").colored(PonderPalette.INPUT).pointAt(util.vector().centerOf(fuel)).placeNearTarget();
        scene.idle(70);
        scene.overlay().showControls(util.vector().of(4.5, 1.5, 3), Pointing.RIGHT, 40).rightClick().withItem(card);
        scene.overlay().showOutline(PonderPalette.OUTPUT, "to", util.select().position(burner), 80);
        scene.overlay().showText(70).text("...and the Blaze Burner twice, so that it is delivered there").colored(PonderPalette.OUTPUT).pointAt(util.vector().centerOf(burner)).placeNearTarget();
        scene.idle(80);
        walk(scene, bot, 2.5, 2.5, 1.5, 2.5);
        change(scene, bot, c -> { c.faceYaw(90); c.handleEntityEvent((byte) 71); c.showItem(new ItemStack(Items.COAL)); });
        scene.idle(12);
        walk(scene, bot, 1.5, 2.5, 3.4, 2.5);
        change(scene, bot, c -> { c.handleEntityEvent((byte) 71); c.showItem(ItemStack.EMPTY); });
        scene.world().modifyBlock(burner, s -> s.setValue(BlazeBurnerBlock.HEAT_LEVEL, BlazeBurnerBlock.HeatLevel.KINDLED), false);
        scene.idle(12);
        scene.overlay().showText(70).attachKeyFrame().text("It brings more whenever the burner has room for it").colored(PonderPalette.GREEN).pointAt(util.vector().centerOf(burner)).placeNearTarget();
        scene.idle(80);
        scene.overlay().showText(70).text("Winding Docks can be given fuel the same way").pointAt(new Vec3(3.4, 1.8, 2.5)).placeNearTarget();
        scene.idle(80);
        scene.markAsFinished();
    }

    static void seats(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("seats", "Shopkeepers and conductors");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(10);
        BlockPos ticker = util.grid().at(1, 1, 1), seat = util.grid().at(1, 1, 2);
        scene.world().showSection(util.select().position(seat), Direction.DOWN);
        ElementLink<EntityElement> keeper = spawn(scene, 2.5, 1.5, 90, CoglingStatus.IDLE, 1);
        scene.idle(20);
        scene.overlay().showControls(util.vector().of(1.5, 1.6, 2.5), Pointing.DOWN, 50).withItem(new ItemStack(Items.LEAD));
        scene.overlay().showText(80).attachKeyFrame().text("Some work needs no card. Sneak to tie a Lead to a Cogling, lead it onto a Seat, and it stays there").pointAt(util.vector().of(1.5, 1.5, 2.5)).placeNearTarget();
        scene.idle(30);
        walk(scene, keeper, 2.5, 1.5, 2.1, 2.5);
        sit(scene, keeper, 1.5, 1.41, 2.5);
        scene.idle(40);
        scene.world().showSection(util.select().position(ticker), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showControls(new Vec3(1.5, 2.5, 2.5), Pointing.DOWN, 50).rightClick();
        scene.overlay().showText(90).attachKeyFrame().text("Beside a Stock Ticker it is the Stock Keeper. Right-click it to see and order what is in stock").colored(PonderPalette.GREEN).pointAt(new Vec3(1.5, 2, 2.5)).placeNearTarget();
        scene.idle(100);
        scene.overlay().showControls(new Vec3(1.5, 2.5, 2.5), Pointing.DOWN, 60).rightClick().whileSneaking().withItem(AllItems.WRENCH.asStack());
        scene.overlay().showText(70).text("To have it back for other work, sneak and right-click it with a Wrench").pointAt(new Vec3(1.5, 2, 2.5)).placeNearTarget();
        scene.idle(80);

        scene.world().showSection(util.select().fromTo(3, 1, 0, 3, 4, 4), Direction.DOWN);
        scene.idle(20);
        ElementLink<EntityElement> conductor = spawn(scene, 2.5, 3.5, -90, CoglingStatus.IDLE, 1);
        change(scene, conductor, c -> c.setLook(Look.FOREMAN));
        scene.idle(10);
        sit(scene, conductor, 3.5, 3.41, 3.5);
        scene.overlay().showText(80).attachKeyFrame().text("On the Seat at a train's controls, it can be the conductor").pointAt(new Vec3(3.5, 4, 3.5)).placeNearTarget();
        scene.idle(90);
        scene.overlay().showControls(new Vec3(3.5, 4.6, 3.5), Pointing.DOWN, 50).rightClick().withItem(AllItems.SCHEDULE.asStack());
        scene.idle(10);
        change(scene, conductor, c -> c.getPersistentData().putBoolean("TrainHat", true)); // as in Create's own scenes
        scene.overlay().showText(80).text("Once the train is assembled, hand it a Schedule. It goes by that, whatever its card says").colored(PonderPalette.GREEN).pointAt(new Vec3(3.5, 4, 3.5)).placeNearTarget();
        scene.idle(90);
        scene.overlay().showText(70).attachKeyFrame().text("Neither of them uses up any winding for that").colored(PonderPalette.BLUE).pointAt(new Vec3(1.5, 2, 2.5)).placeNearTarget();
        scene.idle(80);
        scene.markAsFinished();
    }

    static void board(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("board", "Handing out work with a Job Board");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(10);
        BlockPos board = util.grid().at(2, 1, 4), rack = util.grid().at(3, 2, 1);
        Vec3 front = new Vec3(2.5, 1.6, 4), pockets = new Vec3(3.8, 2.5, 1.5);
        scene.world().showSection(util.select().position(board), Direction.DOWN);
        scene.idle(15);
        ItemStack card = new ItemStack(ModRegistry.PUNCH_CARD.get());
        scene.overlay().showText(60).attachKeyFrame().text("A Job Board holds Punch Cards for whoever is free").pointAt(front).placeNearTarget();
        scene.idle(70);
        scene.overlay().showControls(front, Pointing.RIGHT, 40).rightClick().withItem(card);
        scene.idle(8);
        scene.world().modifyBlock(board, s -> s.setValue(net.coglings.board.JobBoardBlock.CARDS, 1), false);
        scene.overlay().showText(60).text("Right-click it with a card to pin the card to it").pointAt(front).placeNearTarget();
        scene.idle(70);
        ElementLink<EntityElement> bot = spawn(scene, 1.5, 1.5, 180, CoglingStatus.IDLE, 1);
        scene.idle(15);
        scene.overlay().showText(70).attachKeyFrame().text("Any Cogling of yours nearby that has no job takes a card by itself and goes to work").pointAt(new Vec3(1.5, 1.6, 1.5)).placeNearTarget();
        scene.idle(20);
        walk(scene, bot, 1.5, 1.5, 2.5, 3.4);
        change(scene, bot, c -> { c.faceYaw(0); c.handleEntityEvent((byte) 71); });
        scene.idle(25);
        walk(scene, bot, 2.5, 3.4, 0.7, 2.5);
        change(scene, bot, c -> { c.faceYaw(180); c.setStatus(CoglingStatus.WORKING); });
        scene.idle(20);
        scene.overlay().showText(80).text("The card stays on the board. Pick that Cogling up or hand it another card, and the next free one takes over").pointAt(front).placeNearTarget();
        scene.idle(90);
        scene.world().showSection(util.select().fromTo(3, 1, 1, 4, 2, 1), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showControls(pockets, Pointing.RIGHT, 40).rightClick().withItem(card);
        scene.idle(8);
        scene.world().modifyBlock(rack, s -> s.setValue(net.coglings.rack.CardRackBlock.CARD[0], true).setValue(net.coglings.rack.CardRackBlock.CARD[1], true), false);
        scene.overlay().showText(90).attachKeyFrame().text("A Card Rack on the wall keeps the cards that are not in use, one to a pocket, and a look at it shows what each is called").pointAt(pockets).placeNearTarget();
        scene.idle(100);
        scene.markAsFinished();
    }

    static void cubby(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("cubby", "A Cubby for Coglings with nothing to do");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(10);
        BlockPos home = util.grid().at(2, 1, 4);
        Vec3 door = new Vec3(2.5, 1.5, 4);
        scene.world().showSection(util.select().layer(1), Direction.DOWN);
        scene.idle(15);
        ElementLink<EntityElement> bot = spawn(scene, 1.5, 1.5, 180, CoglingStatus.IDLE, 0.8F);
        scene.idle(15);
        scene.overlay().showText(70).attachKeyFrame().text("A Cogling of yours that has no job walks up to a free Cubby nearby and tucks in").pointAt(door).placeNearTarget();
        scene.idle(30);
        walk(scene, bot, 1.5, 1.5, 2.5, 3.5);
        scene.world().modifyEntity(bot, Entity::discard);
        scene.world().modifyBlock(home, s -> s.setValue(net.coglings.cubby.CubbyBlock.OCCUPIED, true), false);
        scene.idle(40);
        scene.overlay().showText(60).text("Asleep it is out of the way and keeps its winding").pointAt(door).placeNearTarget();
        scene.idle(70);
        scene.overlay().showControls(door, Pointing.RIGHT, 40).rightClick();
        scene.overlay().showText(80).attachKeyFrame().text("A card on a Job Board or a roll call brings it out again, and so does a knock on the Cubby").pointAt(door).placeNearTarget();
        scene.idle(25);
        scene.world().modifyBlock(home, s -> s.setValue(net.coglings.cubby.CubbyBlock.OCCUPIED, false), false);
        ElementLink<EntityElement> out = spawn(scene, 2.5, 3.5, 180, CoglingStatus.IDLE, 0.8F);
        scene.idle(10);
        walk(scene, out, 2.5, 3.5, 2.5, 2);
        scene.idle(60);
        scene.markAsFinished();
    }

    static void builder(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("builder", "Building from a Schematic");
        scene.configureBasePlate(0, 0, 5);
        scene.scaleSceneView(.85f); // four rows of wall and a Cogling on top: the whole of it stays in a small window
        scene.showBasePlate();
        scene.idle(10);
        scene.world().showSection(util.select().layer(1), Direction.DOWN);
        scene.idle(15);
        ElementLink<EntityElement> bot = spawn(scene, 2.5, 1.5, 180, CoglingStatus.IDLE, 1);
        scene.idle(10);
        ItemStack plan = AllItems.SCHEMATIC.asStack();
        scene.overlay().showOutline(PonderPalette.BLUE, "plan", util.select().fromTo(1, 1, 4, 3, 4, 4), 110);
        scene.overlay().showControls(new Vec3(2.5, 2.1, 1.5), Pointing.DOWN, 50).rightClick().withItem(plan);
        scene.overlay().showText(90).attachKeyFrame().text("A Maintenance Cogling builds what a Schematic shows. Put the Schematic in its place first, then hand it over").pointAt(new Vec3(2.5, 1.6, 1.5)).placeNearTarget();
        scene.idle(100);
        scene.overlay().showOutline(PonderPalette.INPUT, "chest", util.select().position(4, 1, 1), 70);
        scene.overlay().showText(70).text("Material comes from the chests marked on its card, and it builds block by block from the bottom up").colored(PonderPalette.INPUT).pointAt(util.vector().centerOf(4, 1, 1));
        scene.idle(20);
        walk(scene, bot, 2.5, 1.5, 3.4, 1.5);
        change(scene, bot, c -> { c.faceYaw(-90); c.handleEntityEvent((byte) 71); });
        scene.idle(12);
        walk(scene, bot, 3.4, 1.5, 2.5, 2.5);
        net.minecraft.world.level.block.state.BlockState bricks = net.minecraft.world.level.block.Blocks.BRICKS.defaultBlockState(), glass = net.minecraft.world.level.block.Blocks.GLASS.defaultBlockState();
        change(scene, bot, c -> c.faceYaw(0));
        for (int y = 1; y <= 2; y++) for (int x = 1; x <= 3; x++) {
            change(scene, bot, c -> c.handleEntityEvent((byte) 71));
            scene.world().setBlock(util.grid().at(x, y, 4), y == 2 && x == 2 ? glass : bricks, false);
            if (y > 1) scene.world().showSection(util.select().position(x, y, 4), Direction.DOWN);
            scene.idle(9);
        }
        scene.idle(10);
        scene.overlay().showText(80).attachKeyFrame().text("Where the work is too high to reach, it puts up Scaffolding from the same chests and climbs it").pointAt(new Vec3(2.5, 2.5, 3.5)).placeNearTarget();
        scene.idle(20);
        net.minecraft.world.level.block.state.BlockState scaffold = net.minecraft.world.level.block.Blocks.SCAFFOLDING.defaultBlockState();
        for (int y = 1; y <= 2; y++) {
            scene.world().setBlock(util.grid().at(2, y, 3), scaffold, false);
            if (y > 1) scene.world().showSection(util.select().position(2, y, 3), Direction.DOWN);
            scene.idle(8);
        }
        change(scene, bot, c -> { c.setPos(2.5, 3, 3.5); c.setOldPosAndRot(); });
        scene.idle(10);
        for (int y = 3; y <= 4; y++) for (int x = 1; x <= 3; x++) {
            change(scene, bot, c -> c.handleEntityEvent((byte) 71));
            scene.world().setBlock(util.grid().at(x, y, 4), bricks, false);
            scene.world().showSection(util.select().position(x, y, 4), Direction.DOWN);
            scene.idle(9);
        }
        scene.idle(30);
        change(scene, bot, c -> { c.setPos(2.5, 1, 2.5); c.setOldPosAndRot(); });
        scene.world().setBlock(util.grid().at(2, 2, 3), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), false);
        scene.world().setBlock(util.grid().at(2, 1, 3), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), false);
        scene.overlay().showText(70).attachKeyFrame().text("When everything is done it takes the Scaffolding down again and carries it back").pointAt(new Vec3(2.5, 1.6, 2.5)).placeNearTarget();
        scene.idle(25);
        walk(scene, bot, 2.5, 2.5, 3.4, 1.5);
        change(scene, bot, c -> { c.faceYaw(-90); c.handleEntityEvent((byte) 71); });
        scene.idle(60);
        scene.markAsFinished();
    }

    static void rides(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("rides", "Riding the chain");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(10);
        BlockPos a = util.grid().at(0, 3, 2), b = util.grid().at(4, 3, 2);
        scene.world().modifyBlockEntity(a, com.simibubi.create.content.kinetics.chainConveyor.ChainConveyorBlockEntity.class, be -> be.connections.add(b.subtract(a)));
        scene.world().modifyBlockEntity(b, com.simibubi.create.content.kinetics.chainConveyor.ChainConveyorBlockEntity.class, be -> be.connections.add(a.subtract(b)));
        scene.world().showSection(util.select().layersFrom(1), Direction.DOWN);
        scene.world().setKineticSpeed(util.select().position(a), -64);
        scene.world().setKineticSpeed(util.select().position(b), -64);
        scene.idle(20);
        // the strand of the chain that is nearer to whoever watches
        double strand = 2.5 - 0.72, chain = 3.375;
        ElementLink<EntityElement> bot = spawn(scene, 1.5, 0.6, 180, CoglingStatus.IDLE, 1);
        change(scene, bot, c -> c.showItem(new ItemStack(Items.COPPER_INGOT)));
        scene.idle(10);
        scene.overlay().showText(70).attachKeyFrame().text("On a long way, a Cogling takes a Chain Conveyor that goes most of it").pointAt(new Vec3(2.5, chain, strand));
        scene.idle(30);
        walk(scene, bot, 1.5, 0.6, 0.5, strand);
        change(scene, bot, c -> { c.faceYaw(-90); c.setStatus(CoglingStatus.ON_CHAIN); c.charm.hang = c.charm.hangO = 1; c.setPos(0.5, chain - 0.05 - c.getBbHeight(), strand); c.setOldPosAndRot(); });
        scene.idle(15);
        scene.overlay().showText(70).text("It takes hold under the nearest wheel and hangs on at the speed of the chain. That costs its spring nothing").pointAt(new Vec3(2.5, chain, strand));
        for (int i = 1; i <= 40; i++) {
            double x = 0.5 + 4.0 * i / 40;
            change(scene, bot, c -> { c.setOldPosAndRot(); c.setPos(x, chain - 0.05 - c.getBbHeight(), strand); });
            scene.idle(2);
        }
        scene.idle(5);
        change(scene, bot, c -> { c.charm.hang = c.charm.hangO = 0; c.setStatus(CoglingStatus.IDLE); c.setPos(4.5, 1, strand); c.setOldPosAndRot(); });
        scene.overlay().showText(70).attachKeyFrame().text("Over the wheel closest to where it is going it lets go, and the drop doesn't hurt").pointAt(new Vec3(4.5, 1.6, strand)).placeNearTarget();
        scene.idle(30);
        walk(scene, bot, 4.5, strand, 4.5, 3.4);
        change(scene, bot, c -> { c.faceYaw(0); c.handleEntityEvent((byte) 71); c.showItem(ItemStack.EMPTY); });
        scene.idle(40);
        scene.overlay().showText(110).attachKeyFrame().text("The chain has to turn at 32 RPM or more, with a floor two to five blocks below the wheels. Create's elevators are taken the same way where there are no stairs").pointAt(new Vec3(2.5, chain, 2.5)).placeNearTarget();
        scene.idle(120);
        scene.markAsFinished();
    }

    private static void sit(CreateSceneBuilder scene, ElementLink<EntityElement> bot, double x, double y, double z) {
        change(scene, bot, c -> { c.setPos(x, y, z); c.setOldPosAndRot(); c.showSeated(true); c.faceYaw(180); });
    }

    /** Arms on the machine, or off it. */
    private static void work(CreateSceneBuilder scene, ElementLink<EntityElement> bot, BlockPos machine, boolean on) {
        change(scene, bot, c -> {
            c.faceYaw((float) Math.toDegrees(Math.atan2(machine.getZ() + .5 - c.getZ(), machine.getX() + .5 - c.getX())) - 90);
            c.setCrank(on ? machine : null);
            c.showJob(Job.OPERATE);
            c.setStatus(on ? CoglingStatus.WORKING : CoglingStatus.RESTING);
        });
        scene.idle(on ? 8 : 5);
    }

    /** Moves an Analog Lever notch by notch; the lamp behind it follows. */
    private static void slide(CreateSceneBuilder scene, SceneBuildingUtil util, BlockPos lever, BlockPos lamp, int from, int to) {
        for (int n = from; n != to; ) {
            n += Integer.signum(to - from);
            int state = n;
            scene.world().modifyBlockEntityNBT(util.select().position(lever), AnalogLeverBlockEntity.class, t -> t.putInt("State", state));
            if (n == 0 || from == 0 && n == 1) scene.world().modifyBlock(lamp, s -> s.setValue(BlockStateProperties.LIT, state > 0), false);
            scene.idle(2);
        }
        scene.effects().indicateRedstone(lever);
    }

    private static void flip(CreateSceneBuilder scene, SceneBuildingUtil util, ElementLink<EntityElement> bot, int x, boolean on) {
        BlockPos lever = util.grid().at(x, 1, 3);
        work(scene, bot, lever, true);
        scene.world().modifyBlock(lever, s -> s.setValue(BlockStateProperties.POWERED, on), false);
        scene.world().modifyBlock(util.grid().at(x, 1, 4), s -> s.setValue(BlockStateProperties.LIT, on), false);
        scene.effects().indicateRedstone(lever);
        work(scene, bot, lever, false);
    }

    private static ElementLink<EntityElement> spawn(CreateSceneBuilder scene, double x, double z, float yaw, CoglingStatus status, float wound) {
        return scene.world().createEntity(level -> {
            Cogling c = new Cogling(ModRegistry.COGLING.get(), level);
            c.setPos(x, 1, z);
            c.faceYaw(yaw);
            c.yBodyRotO = c.yHeadRotO = yaw;
            c.setOldPosAndRot();
            c.setStatus(status);
            c.showWound(wound);
            if (status == CoglingStatus.UNWOUND) c.slump = c.slumpO = 1;
            return c;
        });
    }

    private static void change(CreateSceneBuilder scene, ElementLink<EntityElement> bot, java.util.function.Consumer<Cogling> what) {
        scene.world().modifyEntity(bot, e -> { if (e instanceof Cogling c) what.accept(c); });
    }

    private static void fill(CreateSceneBuilder scene, ElementLink<EntityElement> bot, float from, int steps) {
        for (int i = 1; i <= steps; i++) {
            float share = from + (1 - from) * i / steps;
            change(scene, bot, c -> c.showWound(share));
            scene.idle(5);
        }
    }

    /** Mobs don't think inside a scene, so every step is made here. */
    private static void walk(CreateSceneBuilder scene, ElementLink<EntityElement> bot, double x0, double z0, double x1, double z1) {
        double dx = x1 - x0, dz = z1 - z0;
        int steps = Math.max(1, (int) Math.ceil(Math.sqrt(dx * dx + dz * dz) / 0.07));
        float yaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90;
        change(scene, bot, c -> { c.faceYaw(yaw); c.setStatus(CoglingStatus.WALKING); });
        for (int i = 1; i <= steps; i++) {
            double x = x0 + dx * i / steps, z = z0 + dz * i / steps;
            change(scene, bot, c -> { c.setOldPosAndRot(); c.setPos(x, 1, z); });
            scene.idle(1);
        }
        scene.world().modifyEntity(bot, Entity::setOldPosAndRot);
        change(scene, bot, c -> c.setStatus(CoglingStatus.IDLE));
    }
}
