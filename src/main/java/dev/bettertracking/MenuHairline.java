package dev.bettertracking;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;

import org.lwjgl.opengl.GL11;

/** Draws the translucent 0.3-unit Figma border with sub-pixel coverage. */
final class MenuHairline {
    static void draw(int x, int y, int width, int height, boolean horizontal) {
        if (width <= 0 || height <= 0) return;
        Minecraft mc = Minecraft.getMinecraft();
        int scale = new ScaledResolution(mc, mc.displayWidth, mc.displayHeight).getScaleFactor();
        float desiredPhysical = 0.3f * width * scale / 390f;
        float thickness = Math.max(1f, desiredPhysical) / scale;
        float alpha = (59f / 255f) * Math.min(1f, desiredPhysical);
        float left = horizontal ? x : x + width - thickness;
        float top = horizontal ? y + height - thickness : y;
        float right = x + width;
        float bottom = y + height;
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_CURRENT_BIT);
        try {
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glColor4f(1f, 1f, 1f, alpha);
            GL11.glBegin(GL11.GL_QUADS);
            GL11.glVertex2f(left, top);
            GL11.glVertex2f(right, top);
            GL11.glVertex2f(right, bottom);
            GL11.glVertex2f(left, bottom);
            GL11.glEnd();
        } finally {
            GL11.glPopAttrib();
        }
    }

    private MenuHairline() {}
}
