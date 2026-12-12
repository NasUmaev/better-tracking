package dev.bettertracking;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.InputStream;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.opengl.GL11;

import com.cleanroommc.modularui.api.drawable.IDrawable;

/** Header text is rendered separately from the HUD font and never changes quest data. */
final class MenuHeader {
    private static final String TITLE = "Better Tracking";
    private static ResourceLocation texture;
    private static int imageWidth;
    private static int imageHeight;
    private static boolean unavailable;

    static final IDrawable DRAWABLE = (context, x, y, width, height, theme) -> {
        if (width <= 0 || height <= 0) return;
        Gui.drawRect(x, y, x + width, y + height, 0x08CACFD5);
        Gui.drawRect(x, y + height - 1, x + width, y + height, 0x3BFFFFFF);
        if (texture == null && !unavailable) createTexture();
        if (texture == null) return;

        float scale = Math.min(width * 0.55f / imageWidth, height * 0.72f / imageHeight);
        float left = x + width * 9f / 390f;
        float top = y + (height - imageHeight * scale) / 2f;
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_CURRENT_BIT | GL11.GL_TEXTURE_BIT);
        try {
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glColor4f(1, 1, 1, 1);
            Minecraft.getMinecraft().getTextureManager().bindTexture(texture);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
            Tessellator t = Tessellator.instance;
            t.startDrawingQuads();
            t.addVertexWithUV(left, top + imageHeight * scale, 0, 0, 1);
            t.addVertexWithUV(left + imageWidth * scale, top + imageHeight * scale, 0, 1, 1);
            t.addVertexWithUV(left + imageWidth * scale, top, 0, 1, 0);
            t.addVertexWithUV(left, top, 0, 0, 0);
            t.draw();
        } finally {
            GL11.glPopAttrib();
        }
    };

    private static void createTexture() {
        try (InputStream in = MenuHeader.class.getResourceAsStream("/assets/bettertracking/fonts/PixelifySans.ttf")) {
            if (in == null) throw new IllegalStateException("Pixelify Sans resource missing");
            Font font = Font.createFont(Font.TRUETYPE_FONT, in).deriveFont(27f);
            if (font.canDisplayUpTo(TITLE) != -1) throw new IllegalStateException("Title glyph missing");
            BufferedImage probe = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
            Graphics2D measure = probe.createGraphics();
            measure.setFont(font);
            FontMetrics metrics = measure.getFontMetrics();
            imageWidth = metrics.stringWidth(TITLE) + 2;
            imageHeight = metrics.getHeight();
            int ascent = metrics.getAscent();
            measure.dispose();
            BufferedImage image = new BufferedImage(imageWidth, imageHeight, BufferedImage.TYPE_INT_ARGB);
            Graphics2D graphics = image.createGraphics();
            graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
            graphics.setFont(font);
            graphics.setColor(Color.WHITE);
            graphics.drawString(TITLE, 1, ascent);
            graphics.dispose();
            texture = Minecraft.getMinecraft().getTextureManager()
                .getDynamicTextureLocation("bettertracking_menu_title", new DynamicTexture(image));
        } catch (Exception e) {
            unavailable = true;
            System.err.println("Better Tracking: could not load menu font: " + e.getMessage());
        }
    }

    private MenuHeader() {}
}
