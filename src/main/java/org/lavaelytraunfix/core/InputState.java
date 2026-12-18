package org.lavaelytraunfix.core;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;

import java.util.Arrays;

public final class InputState {
    private static final boolean[] MOUSE_DOWN = new boolean[16];

    private InputState() {}

    public static void onMouseButton(int button, boolean pressed) {
        if (button >= 0 && button < MOUSE_DOWN.length) {
            MOUSE_DOWN[button] = pressed;
        }
    }

    public static void resetMouseState() {
        Arrays.fill(MOUSE_DOWN, false);
    }

    public static boolean isMouseDown(int button) {
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.mouseHandler != null) {
            if (button == InputConstants.MOUSE_BUTTON_LEFT) return mc.mouseHandler.isLeftPressed();
            if (button == InputConstants.MOUSE_BUTTON_RIGHT) return mc.mouseHandler.isRightPressed();
            if (button == InputConstants.MOUSE_BUTTON_MIDDLE) return mc.mouseHandler.isMiddlePressed();
        }
        return (button >= 0 && button < MOUSE_DOWN.length) && MOUSE_DOWN[button];
    }

    public static boolean isKeyDown(int keyCode) {
        if (keyCode <= 0 || keyCode == InputConstants.UNKNOWN.getValue()) {
            return false;
        }
        try {
            return InputConstants.isKeyDown(keyCode);
        } catch (Throwable ignored) {
            return false;
        }
    }
}
