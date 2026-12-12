package dev.bettertracking;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.opengl.GL11;

/** A small antialiased, lazily populated font atlas for the HUD only. */
final class SmoothFont {

    private static final int CELL = 32, SIZE = 512;
    private static final float FACTOR = 0.34F;
    private final Map<Integer, Page> pages = new HashMap<>();
    private final Font font = new Font(Font.SANS_SERIF, Font.PLAIN, 24);

    int width(String text) {
        float width = 0;
        boolean bold = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\u00a7' && i + 1 < text.length()) {
                char code = Character.toLowerCase(text.charAt(++i));
                if (code == 'l') bold = true;
                else if (code == 'r' || "0123456789abcdef".indexOf(code) >= 0) bold = false;
                continue;
            }
            if (Character.isSurrogate(c) || Character.isISOControl(c)) c = '?';
            width += page(c >>> 8).widths[c & 255] + (bold ? 0.8F : 0);
        }
        return Math.round(width * FACTOR);
    }

    void draw(String text, int x, int y, int color) {
        draw(text, x, y, color, 1F);
    }

    void draw(String text, int x, int y, int color, float alpha) {
        draw(text, (float) x, (float) y, color, alpha);
    }

    void draw(String text, float x, float y, int color, float alpha) {
        if (text == null || text.isEmpty()) return;
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_CURRENT_BIT | GL11.GL_TEXTURE_BIT);
        GL11.glPushMatrix();
        try {
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glTranslatef(x, y, 0);
            GL11.glScalef(FACTOR, FACTOR, 1);
            drawPass(text, -2, 0, color, true, alpha);
            drawPass(text, 2, 0, color, true, alpha);
            drawPass(text, 0, -2, color, true, alpha);
            drawPass(text, 0, 2, color, true, alpha);
            drawPass(text, 0, 0, color, false, alpha);
        } finally {
            GL11.glPopMatrix();
            GL11.glPopAttrib();
            GL11.glColor4f(1, 1, 1, 1);
        }
    }

    private void drawPass(String text, float startX, float y, int original, boolean shadow, float alpha) {
        float x = startX;
        int color = original;
        boolean bold = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\u00a7' && i + 1 < text.length()) {
                char code = Character.toLowerCase(text.charAt(++i));
                int index = "0123456789abcdef".indexOf(code);
                if (index >= 0) {
                    bold = false;
                } else if (code == 'l') bold = true;
                else if (code == 'r') {
                    color = original;
                    bold = false;
                }
                continue;
            }
            if (Character.isSurrogate(c) || Character.isISOControl(c)) c = '?';
            Page page = page(c >>> 8);
            int ch = c & 255;
            if (page.widths[ch] <= 0) continue;
            int tint = shadow ? 0x000000 : color;
            GL11.glColor4f(((tint >> 16) & 255) / 255f, ((tint >> 8) & 255) / 255f, (tint & 255) / 255f, alpha);
            Minecraft.getMinecraft()
                .getTextureManager()
                .bindTexture(page.texture);
            quad(x, y, ch);
            if (bold) quad(x + 0.8f, y, ch);
            x += page.widths[ch] + (bold ? 0.8f : 0);
        }
    }

    private void quad(float x, float y, int ch) {
        // Sample inside the cell so filtering cannot pick up the neighbouring glyph.
        float u = (ch % 16 * CELL + 0.5F) / SIZE, v = (ch / 16 * CELL + 0.5F) / SIZE;
        float s = (CELL - 1F) / SIZE;
        Tessellator t = Tessellator.instance;
        t.startDrawingQuads();
        t.addVertexWithUV(x, y + CELL, 0, u, v + s);
        t.addVertexWithUV(x + CELL, y + CELL, 0, u + s, v + s);
        t.addVertexWithUV(x + CELL, y, 0, u + s, v);
        t.addVertexWithUV(x, y, 0, u, v);
        t.draw();
    }

    private Page page(int number) {
        Page existing = pages.get(number);
        if (existing != null) return existing;
        BufferedImage image = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        int[] widths = new int[256];
        try {
            g.setComposite(AlphaComposite.Src);
            g.setColor(Color.WHITE);
            g.setFont(font);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
            FontMetrics metrics = g.getFontMetrics();
            for (int i = 0; i < 256; i++) {
                char c = (char) ((number << 8) | i);
                if (Character.isISOControl(c) || Character.isSurrogate(c)) continue;
                String value = String.valueOf(c);
                widths[i] = Math.max(1, Math.min(CELL - 2, metrics.stringWidth(value)));
                int cellX = (i % 16) * CELL, cellY = (i / 16) * CELL;
                // A transparent border isolates overhanging glyphs and interpolation.
                g.setClip(cellX + 1, cellY + 1, CELL - 2, CELL - 2);
                g.drawString(value, cellX + 1, cellY + metrics.getAscent());
            }
        } finally {
            g.dispose();
        }
        DynamicTexture texture = new DynamicTexture(image);
        ResourceLocation location = Minecraft.getMinecraft()
            .getTextureManager()
            .getDynamicTextureLocation("bettertracking/font_" + number, texture);
        Minecraft.getMinecraft()
            .getTextureManager()
            .bindTexture(location);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        Page result = new Page(location, widths);
        pages.put(number, result);
        return result;
    }

    private static final class Page {

        final ResourceLocation texture;
        final int[] widths;

        Page(ResourceLocation texture, int[] widths) {
            this.texture = texture;
            this.widths = widths;
        }
    }
}
