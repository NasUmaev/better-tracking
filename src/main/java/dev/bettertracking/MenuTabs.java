package dev.bettertracking;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.TextAttribute;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.Collections;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;
import com.cleanroommc.modularui.api.drawable.IDrawable;

/** Navigation presentation only; section contents are intentionally separate. */
final class MenuTabs {
    private static final String[] LABELS = { "Mark Up", "Library", "Custom" };
    private static final String[] ICONS = { "tab_markup.png", "tab_library.png", "tab_custom.png" };
    private static final ResourceLocation[] TEXTURES = new ResourceLocation[3];
    private static final ResourceLocation[] LABEL_TEXTURES = new ResourceLocation[3];
    private static final int[] LABEL_WIDTH = new int[3];
    private static final int[] LABEL_HEIGHT = new int[3];
    private static boolean labelsAttempted;
    private final UiTransition[] selection = { new UiTransition(), new UiTransition(), new UiTransition() };
    private final UiTransition[] hover = { new UiTransition(), new UiTransition(), new UiTransition() };
    private final boolean[] hovering = new boolean[3];
    private int selected = -1;

    void select(int index) {
        if (selected == index) return;
        long now = System.nanoTime();
        if (selected >= 0) selection[selected].animateTo(0f, 160, now);
        selected = index;
        selection[selected].animateTo(1f, 160, now);
    }

    IDrawable drawable(int index, boolean isHovered) {
        return (context, x, y, width, height, theme) -> {
            if (width <= 0 || height <= 0) return;
            long now = System.nanoTime();
            if (hovering[index] != isHovered) {
                hovering[index] = isHovered;
                hover[index].animateTo(isHovered ? 1f : 0f, 120, now);
            }
            float active = selection[index].value(now);
            float hovered = hover[index].value(now);
            Gui.drawRect(x, y, x + width, y + height, 0xCC282626);
            int iconRight = x + Math.round(width * 59f / 390f);
            Gui.drawRect(x, y, iconRight, y + height, 0x6B444040);
            int alpha = Math.round(117f * active);
            if (alpha > 0) Gui.drawRect(iconRight, y, x + width, y + height,
                (alpha << 24) | 0x474343);
            drawBorder(x, y, width, height, 0.06f * Math.max(hovered, active));
            if (TEXTURES[index] == null) TEXTURES[index] = new ResourceLocation("bettertracking", "textures/gui/" + ICONS[index]);
            float iconLeft = x + width * 12f / 390f;
            float iconTop = y + height * 7f / 50f;
            drawTexture(TEXTURES[index], iconLeft, iconTop, width * 36f / 390f, height * 36f / 50f, false);
            if (!labelsAttempted) createLabels();
            if (LABEL_TEXTURES[index] != null) {
                float scale = height * 33f / 50f / LABEL_HEIGHT[index];
                drawTexture(LABEL_TEXTURES[index], x + width * 74f / 390f,
                    y + (height - LABEL_HEIGHT[index] * scale) / 2f,
                    LABEL_WIDTH[index] * scale, LABEL_HEIGHT[index] * scale, true);
            }
        };
    }

    /** Approximate a fractional design stroke with one translucent physical pixel. */
    private static void drawBorder(int x, int y, int width, int height, float alpha) {
        if (alpha <= 0f) return;
        Minecraft mc = Minecraft.getMinecraft();
        float pixel = 1f / new ScaledResolution(mc, mc.displayWidth, mc.displayHeight).getScaleFactor();
        float right = x + width, bottom = y + height;
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_CURRENT_BIT);
        try {
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glColor4f(183f / 255f, 176f / 255f, 176f / 255f, alpha);
            GL11.glBegin(GL11.GL_QUADS);
            quad(x, y, right, y + pixel);
            quad(x, bottom - pixel, right, bottom);
            quad(x, y + pixel, x + pixel, bottom - pixel);
            quad(right - pixel, y + pixel, right, bottom - pixel);
            GL11.glEnd();
        } finally {
            GL11.glPopAttrib();
        }
    }

    private static void quad(float left, float top, float right, float bottom) {
        GL11.glVertex2f(left, top);
        GL11.glVertex2f(right, top);
        GL11.glVertex2f(right, bottom);
        GL11.glVertex2f(left, bottom);
    }

    private static void createLabels() {
        labelsAttempted = true;
        try (InputStream in = MenuTabs.class.getResourceAsStream("/assets/bettertracking/fonts/Inter.ttf")) {
            if (in == null) throw new IllegalStateException("Inter font missing");
            Font font = Font.createFont(Font.TRUETYPE_FONT, in).deriveFont(27f)
                .deriveFont(Collections.singletonMap(TextAttribute.WEIGHT, TextAttribute.WEIGHT_LIGHT));
            for (int i = 0; i < LABELS.length; i++) {
                BufferedImage probe = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
                Graphics2D g = probe.createGraphics();
                g.setFont(font);
                FontMetrics metrics = g.getFontMetrics();
                LABEL_WIDTH[i] = metrics.stringWidth(LABELS[i]) + 2;
                LABEL_HEIGHT[i] = metrics.getHeight();
                int ascent = metrics.getAscent();
                g.dispose();
                BufferedImage image = new BufferedImage(LABEL_WIDTH[i], LABEL_HEIGHT[i], BufferedImage.TYPE_INT_ARGB);
                g = image.createGraphics();
                g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g.setFont(font);
                g.setColor(Color.WHITE);
                g.drawString(LABELS[i], 1, ascent);
                g.dispose();
                LABEL_TEXTURES[i] = Minecraft.getMinecraft().getTextureManager()
                    .getDynamicTextureLocation("bettertracking_tab_" + i, new DynamicTexture(image));
            }
        } catch (Exception e) {
            System.err.println("Better Tracking: could not load tab labels: " + e.getMessage());
        }
    }

    private static void drawTexture(ResourceLocation texture, float x, float y, float width, float height, boolean smooth) {
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_CURRENT_BIT | GL11.GL_TEXTURE_BIT);
        try {
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glColor4f(1f, 1f, 1f, 1f);
            Minecraft.getMinecraft().getTextureManager().bindTexture(texture);
            int filter = smooth ? GL11.GL_LINEAR : GL11.GL_NEAREST;
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, filter);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, filter);
            Tessellator t = Tessellator.instance;
            t.startDrawingQuads();
            t.addVertexWithUV(x, y + height, 0, 0, 1);
            t.addVertexWithUV(x + width, y + height, 0, 1, 1);
            t.addVertexWithUV(x + width, y, 0, 1, 0);
            t.addVertexWithUV(x, y, 0, 0, 0);
            t.draw();
        } finally {
            GL11.glPopAttrib();
        }
    }
}
