package dev.bettertracking;

import net.minecraft.client.gui.Gui;

import org.lwjgl.opengl.GL11;

import com.cleanroommc.modularui.api.drawable.IDrawable;

/** Translucent charcoal panel with a soft surface reflection. */
final class MenuGlass {
    static final IDrawable DRAWABLE = (context, x, y, width, height, theme) -> {
        if (width <= 0 || height <= 0) return;
        Gui.drawRect(x, y, x + width, y + height, 0xE6282626);
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_CURRENT_BIT
            | GL11.GL_LIGHTING_BIT | GL11.GL_TEXTURE_BIT);
        try {
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glShadeModel(GL11.GL_SMOOTH);
            GL11.glBegin(GL11.GL_QUADS);
            GL11.glColor4f(1f, 1f, 1f, 0.10f);
            GL11.glVertex2f(x, y);
            GL11.glVertex2f(x + width, y);
            GL11.glColor4f(1f, 1f, 1f, 0f);
            GL11.glVertex2f(x + width, y + height * 0.58f);
            GL11.glVertex2f(x, y + height * 0.58f);
            GL11.glEnd();
        } finally {
            GL11.glPopAttrib();
        }
        Gui.drawRect(x + width - 1, y, x + width, y + height, 0x28FFFFFF);
    };

    private MenuGlass() {}
}
