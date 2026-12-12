package dev.bettertracking;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

import com.cleanroommc.modularui.api.drawable.IDrawable;

/** Visual placeholders for future menu actions. */
final class MenuIcons {
    private static final ResourceLocation SETTINGS =
        new ResourceLocation("bettertracking", "textures/gui/settings.png");
    private static final ResourceLocation SUPPORT =
        new ResourceLocation("bettertracking", "textures/gui/support.png");

    static IDrawable drawable(boolean settings, boolean hovered) {
        return (context, x, y, width, height, theme) -> {
            if (width <= 0 || height <= 0) return;
            if (hovered) Gui.drawRect(x, y, x + width, y + height,
                Mouse.isButtonDown(0) ? 0x55FFFFFF : 0x28FFFFFF);
            float insetX = settings ? width * 1.334f / 28f : 0;
            float insetY = settings ? 0 : height * 0.57f / 24f;
            float left = x + insetX, right = x + width - insetX;
            float top = y + insetY, bottom = y + height - insetY;
            GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_CURRENT_BIT
                | GL11.GL_TEXTURE_BIT);
            try {
                GL11.glEnable(GL11.GL_TEXTURE_2D);
                GL11.glEnable(GL11.GL_BLEND);
                GL11.glDisable(GL11.GL_ALPHA_TEST);
                GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
                GL11.glColor4f(1, 1, 1, 1);
                Minecraft.getMinecraft().getTextureManager().bindTexture(settings ? SETTINGS : SUPPORT);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
                Tessellator t = Tessellator.instance;
                t.startDrawingQuads();
                t.addVertexWithUV(left, bottom, 0, 0, 1);
                t.addVertexWithUV(right, bottom, 0, 1, 1);
                t.addVertexWithUV(right, top, 0, 1, 0);
                t.addVertexWithUV(left, top, 0, 0, 0);
                t.draw();
            } finally {
                GL11.glPopAttrib();
            }
        };
    }

    private MenuIcons() {}
}
