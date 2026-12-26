package com.eagle.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.GuiControls;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.util.concurrent.ThreadLocalRandom;

public class EagleController {
    private final EagleConfig config;
    private final KeyBinding toggleKey;
    private final EagleHudRenderer hud;

    private double activeEdgeOffset;
    private boolean modOwnedSneak;
    private boolean wasOverEdge;
    private int holdTicks;
    private int pendingReleaseDelay;
    private int releaseTicksElapsed;
    private int ownedSneakKeyCode;

    private boolean keyApplied;
    private boolean settingsRequested;
    private World lastWorld;

    public EagleController(EagleConfig config, KeyBinding toggleKey, EagleHudRenderer hud) {
        this.config = config;
        this.toggleKey = toggleKey;
        this.hud = hud;
        rollEdgeOffset();
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        syncToggleKey(mc);

        if (mc.theWorld != lastWorld) {
            reset();
            lastWorld = mc.theWorld;
        }

        // Always drain the queue so a press can never fire late.
        boolean togglePressed = false;
        while (toggleKey.isPressed()) {
            togglePressed = true;
        }

        if (mc.thePlayer == null || mc.theWorld == null) {
            settingsRequested = false;
            reset();
            return;
        }
        if (settingsRequested) {
            // Opened here, after GuiChat has finished closing itself.
            settingsRequested = false;
            reset();
            mc.displayGuiScreen(new EagleConfigScreen(config, this));
            return;
        }
        if (mc.currentScreen != null) {
            reset();
            return;
        }
        if (togglePressed && toggleKey.getKeyCode() != Keyboard.KEY_NONE) {
            setEnabled(!config.enabled);
        }
        if (!config.enabled) {
            reset();
            return;
        }
        updateSneak(mc, mc.thePlayer);
    }

    private void updateSneak(Minecraft mc, EntityPlayerSP player) {
        KeyBinding sneak = mc.gameSettings.keyBindSneak;
        int sneakCode = sneak.getKeyCode();

        // Sneaking while riding would dismount; spectators have no edges.
        if (player.isRiding() || player.isSpectator()) {
            reset();
            return;
        }
        if (modOwnedSneak && sneakCode != ownedSneakKeyCode) {
            reset();
        }
        // Manual input always wins: drop ownership and leave the key alone.
        if (isPhysicallyDown(sneakCode)) {
            if (modOwnedSneak) {
                endCycle();
            }
            return;
        }

        if (!modOwnedSneak) {
            if (canStartCycle(mc, player, sneakCode) && isOverEdge(mc.theWorld, player)) {
                startCycle(sneak, sneakCode);
            }
            return;
        }

        holdTicks++;
        KeyBinding.setKeyBindState(ownedSneakKeyCode, true);

        if (isOverEdge(mc.theWorld, player)) {
            wasOverEdge = true;
            releaseTicksElapsed = 0;
            return;
        }
        if (wasOverEdge) {
            wasOverEdge = false;
            releaseTicksElapsed = 0;
        } else {
            releaseTicksElapsed++;
        }
        if (holdTicks >= config.minHoldTicks && releaseTicksElapsed >= pendingReleaseDelay) {
            reset();
        }
    }

    private boolean canStartCycle(Minecraft mc, EntityPlayerSP player, int sneakCode) {
        if (sneakCode == Keyboard.KEY_NONE || sneakCode == toggleKey.getKeyCode()) {
            return false;
        }
        if (config.onlyOnGround && !player.onGround) {
            return false;
        }
        if (config.onlyHoldingBlock) {
            ItemStack held = player.getHeldItem();
            if (held == null || !(held.getItem() instanceof ItemBlock)) {
                return false;
            }
        }
        if (config.onlyMovingBackward && !mc.gameSettings.keyBindBack.isKeyDown()) {
            return false;
        }
        if (config.requireRightClickHeld && !mc.gameSettings.keyBindUseItem.isKeyDown()) {
            return false;
        }
        return player.rotationPitch >= config.minPitch;
    }

    private boolean isOverEdge(World world, EntityPlayerSP player) {
        // Never judge (or load) a chunk the client does not have.
        if (!world.isBlockLoaded(new BlockPos(player.posX, player.posY, player.posZ))) {
            return false;
        }
        AxisAlignedBB body = player.getEntityBoundingBox();
        double centerX = (body.minX + body.maxX) / 2.0D;
        double centerZ = (body.minZ + body.maxZ) / 2.0D;
        double halfX = Math.max(0.001D, (body.maxX - body.minX) / 2.0D - activeEdgeOffset);
        double halfZ = Math.max(0.001D, (body.maxZ - body.minZ) / 2.0D - activeEdgeOffset);
        AxisAlignedBB feet = new AxisAlignedBB(
                centerX - halfX, player.posY - 0.05D, centerZ - halfZ,
                centerX + halfX, player.posY, centerZ + halfZ);
        return world.getCollidingBoundingBoxes(player, feet).isEmpty();
    }

    private void startCycle(KeyBinding sneak, int sneakCode) {
        KeyBinding.setKeyBindState(sneakCode, true);
        // 1.8.9 delivers a key code to one binding only. If another binding took
        // it, undo the press instead of pretending to sneak.
        if (!sneak.isKeyDown()) {
            KeyBinding.setKeyBindState(sneakCode, false);
            return;
        }
        modOwnedSneak = true;
        ownedSneakKeyCode = sneakCode;
        holdTicks = 0;
        releaseTicksElapsed = 0;
        wasOverEdge = true;
        pendingReleaseDelay = ThreadLocalRandom.current()
                .nextInt(config.releaseDelayMinTicks, config.releaseDelayMaxTicks + 1);
    }

    /** Releases owned sneak, unless the user is holding the key. Safe to call at any time. */
    public void reset() {
        if (!modOwnedSneak) {
            return;
        }
        if (!isPhysicallyDown(ownedSneakKeyCode)) {
            KeyBinding.setKeyBindState(ownedSneakKeyCode, false);
        }
        endCycle();
    }

    private void endCycle() {
        modOwnedSneak = false;
        wasOverEdge = false;
        holdTicks = 0;
        releaseTicksElapsed = 0;
        pendingReleaseDelay = 0;
        ownedSneakKeyCode = Keyboard.KEY_NONE;
        rollEdgeOffset();
    }

    private void rollEdgeOffset() {
        // Thousandths, so both configured bounds are reachable and min == max works.
        int low = (int) Math.round(config.edgeOffsetMin * 1000.0D);
        int high = (int) Math.round(config.edgeOffsetMax * 1000.0D);
        activeEdgeOffset = ThreadLocalRandom.current().nextInt(low, high + 1) / 1000.0D;
    }

    private static boolean isPhysicallyDown(int code) {
        if (code < 0) {
            return Mouse.isButtonDown(code + 100);
        }
        return code > 0 && code < Keyboard.KEYBOARD_SIZE && Keyboard.isKeyDown(code);
    }

    public void setEnabled(boolean enabled) {
        config.enabled = enabled;
        config.save();
        if (!enabled) {
            reset();
        }
        hud.show(enabled ? "Eagle Enabled" : "Eagle Disabled");
    }

    /** The one place the toggle key is changed. The caller saves the config. */
    public void setToggleKey(int code) {
        config.toggleKeyCode = code;
        toggleKey.setKeyCode(code);
        KeyBinding.resetKeyBindingArrayAndHash();
    }

    public void onSettingsChanged(boolean wasEnabled) {
        reset();
        rollEdgeOffset();
        if (wasEnabled != config.enabled) {
            hud.show(config.enabled ? "Eagle Enabled" : "Eagle Disabled");
        }
    }

    public void requestSettingsScreen() {
        settingsRequested = true;
    }

    /** Returns the name of another binding using this key, or null. */
    public String findConflict(int code) {
        if (code == Keyboard.KEY_NONE) {
            return null;
        }
        for (KeyBinding other : Minecraft.getMinecraft().gameSettings.keyBindings) {
            if (other != toggleKey && other.getKeyCode() == code) {
                return other.getKeyDescription();
            }
        }
        return null;
    }

    public boolean isSneakKey(int code) {
        return code != Keyboard.KEY_NONE
                && code == Minecraft.getMinecraft().gameSettings.keyBindSneak.getKeyCode();
    }

    private void syncToggleKey(Minecraft mc) {
        if (!keyApplied) {
            // options.txt loads after mod init, so eagle.json is applied on the first tick.
            keyApplied = true;
            setToggleKey(config.toggleKeyCode);
            return;
        }
        int code = toggleKey.getKeyCode();
        if (code == config.toggleKeyCode || mc.currentScreen instanceof GuiControls) {
            return;
        }
        // Changed through the vanilla Controls menu: adopt keyboard keys only.
        if (EagleConfig.isValidKeyCode(code)) {
            config.toggleKeyCode = code;
            config.save();
        } else {
            setToggleKey(config.toggleKeyCode);
        }
    }
}
