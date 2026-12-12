package dev.bettertracking;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.shader.ShaderGroup;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.opengl.GL11;

import com.cleanroommc.modularui.api.drawable.IDrawable;

/** Optional world post-processing. Never takes over another active vanilla shader group. */
final class MenuEffects {
    private static ShaderGroup ownedShader;
    private static final ResourceLocation BLUR = new ResourceLocation("bettertracking", "shaders/post/menu_blur.json");
    private static final Path SETTINGS = Minecraft.getMinecraft().mcDataDir.toPath()
        .resolve("config/bettertracking/menu.properties");

    static final IDrawable VIGNETTE = (context, x, y, width, height, theme) -> {
        if (width <= 0 || height <= 0) return;
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_CURRENT_BIT
            | GL11.GL_TEXTURE_BIT | GL11.GL_LIGHTING_BIT);
        try {
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glShadeModel(GL11.GL_SMOOTH);
            GL11.glBegin(GL11.GL_TRIANGLE_FAN);
            GL11.glColor4f(0, 0, 0, 0);
            GL11.glVertex2f(x + width / 2f, y + height / 2f);
            GL11.glColor4f(0, 0, 0, 0.52f);
            GL11.glVertex2f(x, y);
            GL11.glVertex2f(x + width / 2f, y);
            GL11.glVertex2f(x + width, y);
            GL11.glVertex2f(x + width, y + height / 2f);
            GL11.glVertex2f(x + width, y + height);
            GL11.glVertex2f(x + width / 2f, y + height);
            GL11.glVertex2f(x, y + height);
            GL11.glVertex2f(x, y + height / 2f);
            GL11.glVertex2f(x, y);
            GL11.glEnd();
        } finally {
            GL11.glPopAttrib();
        }
    };

    static boolean isBlurEnabled() {
        if (!Files.exists(SETTINGS)) return true;
        Properties properties = new Properties();
        try (InputStream in = Files.newInputStream(SETTINGS)) {
            properties.load(in);
            return Boolean.parseBoolean(properties.getProperty("blur", "true"));
        } catch (IOException | IllegalArgumentException e) {
            System.err.println("Better Tracking: could not read blur setting; blur disabled: " + e.getMessage());
            return false;
        }
    }

    static void setBlurEnabled(boolean enabled) throws IOException {
        Files.createDirectories(SETTINGS.getParent());
        Properties properties = new Properties();
        if (Files.exists(SETTINGS)) {
            try (InputStream in = Files.newInputStream(SETTINGS)) { properties.load(in); }
        }
        properties.setProperty("blur", Boolean.toString(enabled));
        try (OutputStream out = Files.newOutputStream(SETTINGS)) { properties.store(out, "Better Tracking menu"); }
    }

    static void open() {
        Minecraft mc = Minecraft.getMinecraft();
        if (!isBlurEnabled() || !OpenGlHelper.shadersSupported || !OpenGlHelper.isFramebufferEnabled()
            || mc.entityRenderer.theShaderGroup != null) return;
        ShaderGroup group = null;
        try {
            group = new ShaderGroup(mc.getTextureManager(), mc.getResourceManager(), mc.getFramebuffer(), BLUR);
            group.createBindFramebuffers(mc.displayWidth, mc.displayHeight);
            mc.entityRenderer.theShaderGroup = group;
            ownedShader = group;
        } catch (Exception e) {
            if (group != null) group.deleteShaderGroup();
            System.err.println("Better Tracking: blur unavailable; using vignette only: " + e.getMessage());
        } finally {
            mc.getFramebuffer().bindFramebuffer(true);
        }
    }

    static void close() {
        Minecraft mc = Minecraft.getMinecraft();
        if (ownedShader != null && mc.entityRenderer.theShaderGroup == ownedShader) {
            mc.entityRenderer.theShaderGroup = null;
            ownedShader.deleteShaderGroup();
        }
        ownedShader = null;
    }

    private MenuEffects() {}
}
