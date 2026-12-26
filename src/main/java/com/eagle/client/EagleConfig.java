package com.eagle.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import org.lwjgl.input.Keyboard;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

public class EagleConfig {
    public static final double OFFSET_LOW = 0.05D, OFFSET_HIGH = 0.30D;
    public static final int DELAY_LOW = 0, DELAY_HIGH = 6;
    public static final int HOLD_LOW = 1, HOLD_HIGH = 8;
    public static final float PITCH_LOW = 0.0F, PITCH_HIGH = 90.0F;
    public static final int HUD_LOW = 250, HUD_HIGH = 10000;

    // transient: Gson must not serialise the file handle
    private final transient File file;

    public boolean enabled;
    public double edgeOffsetMin;
    public double edgeOffsetMax;
    public int releaseDelayMinTicks;
    public int releaseDelayMaxTicks;
    public int minHoldTicks;
    public float minPitch;
    public boolean onlyOnGround;
    public boolean onlyHoldingBlock;
    public boolean onlyMovingBackward;
    public boolean requireRightClickHeld;
    public int toggleKeyCode;
    public int hudDurationMs;

    public EagleConfig(File file) {
        this.file = file;
        resetDefaults();
    }

    public void resetDefaults() {
        enabled = true;
        edgeOffsetMin = 0.10D;
        edgeOffsetMax = 0.22D;
        releaseDelayMinTicks = 1;
        releaseDelayMaxTicks = 3;
        minHoldTicks = 2;
        minPitch = 60.0F;
        onlyOnGround = true;
        onlyHoldingBlock = true;
        onlyMovingBackward = true;
        requireRightClickHeld = false;
        toggleKeyCode = Keyboard.KEY_R;
        hudDurationMs = 1500;
    }

    public EagleConfig copy() {
        EagleConfig other = new EagleConfig(file);
        other.copyFrom(this);
        return other;
    }

    public void copyFrom(EagleConfig o) {
        enabled = o.enabled;
        edgeOffsetMin = o.edgeOffsetMin;
        edgeOffsetMax = o.edgeOffsetMax;
        releaseDelayMinTicks = o.releaseDelayMinTicks;
        releaseDelayMaxTicks = o.releaseDelayMaxTicks;
        minHoldTicks = o.minHoldTicks;
        minPitch = o.minPitch;
        onlyOnGround = o.onlyOnGround;
        onlyHoldingBlock = o.onlyHoldingBlock;
        onlyMovingBackward = o.onlyMovingBackward;
        requireRightClickHeld = o.requireRightClickHeld;
        toggleKeyCode = o.toggleKeyCode;
        hudDurationMs = o.hudDurationMs;
    }

    public static boolean isValidKeyCode(int code) {
        if (code == Keyboard.KEY_NONE) {
            return true;
        }
        return code > 0 && code < Keyboard.KEYBOARD_SIZE
                && code != Keyboard.KEY_ESCAPE && Keyboard.getKeyName(code) != null;
    }

    public static String keyName(int code) {
        if (code == Keyboard.KEY_NONE || !isValidKeyCode(code)) {
            return "UNBOUND";
        }
        return Keyboard.getKeyName(code);
    }

    public void validate() {
        edgeOffsetMin = clampOffset(edgeOffsetMin, 0.10D);
        edgeOffsetMax = clampOffset(edgeOffsetMax, 0.22D);
        if (edgeOffsetMin > edgeOffsetMax) {
            double swap = edgeOffsetMin;
            edgeOffsetMin = edgeOffsetMax;
            edgeOffsetMax = swap;
        }
        releaseDelayMinTicks = clamp(releaseDelayMinTicks, DELAY_LOW, DELAY_HIGH);
        releaseDelayMaxTicks = clamp(releaseDelayMaxTicks, DELAY_LOW, DELAY_HIGH);
        if (releaseDelayMinTicks > releaseDelayMaxTicks) {
            int swap = releaseDelayMinTicks;
            releaseDelayMinTicks = releaseDelayMaxTicks;
            releaseDelayMaxTicks = swap;
        }
        minHoldTicks = clamp(minHoldTicks, HOLD_LOW, HOLD_HIGH);
        minPitch = Float.isNaN(minPitch) ? 60.0F : Math.max(PITCH_LOW, Math.min(PITCH_HIGH, minPitch));
        if (!isValidKeyCode(toggleKeyCode)) {
            toggleKeyCode = Keyboard.KEY_R;
        }
        hudDurationMs = clamp(hudDurationMs, HUD_LOW, HUD_HIGH);
    }

    private static int clamp(int value, int low, int high) {
        return Math.max(low, Math.min(high, value));
    }

    private static double clampOffset(double value, double fallback) {
        if (Double.isNaN(value)) {
            return fallback;
        }
        double clamped = Math.max(OFFSET_LOW, Math.min(OFFSET_HIGH, value));
        return Math.round(clamped * 1000.0D) / 1000.0D;
    }

    public void load() {
        resetDefaults();
        if (!file.exists()) {
            save();
            return;
        }
        try (Reader reader = new FileReader(file)) {
            JsonObject json = new JsonParser().parse(reader).getAsJsonObject();
            enabled = readBoolean(json, "enabled", enabled);
            edgeOffsetMin = readNumber(json, "edgeOffsetMin", edgeOffsetMin);
            edgeOffsetMax = readNumber(json, "edgeOffsetMax", edgeOffsetMax);
            releaseDelayMinTicks = readInt(json, "releaseDelayMinTicks", releaseDelayMinTicks);
            releaseDelayMaxTicks = readInt(json, "releaseDelayMaxTicks", releaseDelayMaxTicks);
            minHoldTicks = readInt(json, "minHoldTicks", minHoldTicks);
            minPitch = (float) readNumber(json, "minPitch", minPitch);
            onlyOnGround = readBoolean(json, "onlyOnGround", onlyOnGround);
            onlyHoldingBlock = readBoolean(json, "onlyHoldingBlock", onlyHoldingBlock);
            onlyMovingBackward = readBoolean(json, "onlyMovingBackward", onlyMovingBackward);
            requireRightClickHeld = readBoolean(json, "requireRightClickHeld", requireRightClickHeld);
            toggleKeyCode = readInt(json, "toggleKeyCode", toggleKeyCode);
            hudDurationMs = readInt(json, "hudDurationMs", hudDurationMs);
        } catch (IOException e) {
            System.err.println("[Eagle] Could not read config: " + e);
        } catch (RuntimeException e) {
            System.err.println("[Eagle] Malformed config, using defaults: " + e);
            backup();
        }
        validate();
        save();
    }

    private void backup() {
        try {
            Files.copy(file.toPath(), new File(file.getPath() + ".bak").toPath(),
                    StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            System.err.println("[Eagle] Could not back up config: " + e);
        }
    }

    public void save() {
        File directory = file.getParentFile();
        if (directory != null && !directory.isDirectory() && !directory.mkdirs()) {
            System.err.println("[Eagle] Could not create " + directory);
            return;
        }
        Gson gson = new GsonBuilder().setPrettyPrinting().create();
        try (Writer writer = new FileWriter(file)) {
            gson.toJson(this, writer);
        } catch (IOException e) {
            System.err.println("[Eagle] Could not save config: " + e);
        }
    }

    private static JsonPrimitive primitive(JsonObject json, String name) {
        JsonElement element = json.get(name);
        return element != null && element.isJsonPrimitive() ? element.getAsJsonPrimitive() : null;
    }

    private static boolean readBoolean(JsonObject json, String name, boolean fallback) {
        JsonPrimitive value = primitive(json, name);
        return value != null && value.isBoolean() ? value.getAsBoolean() : fallback;
    }

    private static double readNumber(JsonObject json, String name, double fallback) {
        JsonPrimitive value = primitive(json, name);
        if (value == null || !value.isNumber()) {
            return fallback;
        }
        double number = value.getAsDouble();
        return Double.isNaN(number) || Double.isInfinite(number) ? fallback : number;
    }

    private static int readInt(JsonObject json, String name, int fallback) {
        double number = readNumber(json, name, fallback);
        return number == Math.rint(number) ? (int) number : fallback;
    }
}
