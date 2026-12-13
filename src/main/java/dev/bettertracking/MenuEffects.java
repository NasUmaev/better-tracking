package dev.bettertracking;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.shader.ShaderGroup;
import net.minecraft.client.shader.Shader;
import net.minecraft.client.shader.ShaderUniform;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;

import cpw.mods.fml.relauncher.ReflectionHelper;

/** Optional world post-processing. Never takes over another active vanilla shader group. */
final class MenuEffects {
    private static ShaderGroup ownedShader;
    private static int framebufferWidth;
    private static int framebufferHeight;
    private static List<Shader> blurPasses;
    private static final ResourceLocation BLUR = new ResourceLocation("bettertracking", "shaders/post/menu_blur.json");
    private static final Path SETTINGS = Minecraft.getMinecraft().mcDataDir.toPath()
        .resolve("config/bettertracking/menu.properties");

    static void drawVignette(int x, int y, int width, int height, float progress) {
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
            GL11.glColor4f(0, 0, 0, 0.52f * progress);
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
    }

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
            blurPasses = ReflectionHelper.getPrivateValue(ShaderGroup.class, group, "listShaders", "field_148031_d");
            ownedShader = group;
            framebufferWidth = mc.displayWidth;
            framebufferHeight = mc.displayHeight;
        } catch (Exception e) {
            if (group != null) group.deleteShaderGroup();
            System.err.println("Better Tracking: blur unavailable; using vignette only: " + e.getMessage());
        } finally {
            mc.getFramebuffer().bindFramebuffer(true);
        }
    }

    /** Called after the game HUD is drawn and before our menu is drawn. */
    static void drawBackground(float progress) {
        Minecraft mc = Minecraft.getMinecraft();
        if (ownedShader == null || mc.entityRenderer.theShaderGroup != null || progress <= 0f) return;
        int previousMode = GL11.glGetInteger(GL11.GL_MATRIX_MODE);
        int previousProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL11.glMatrixMode(GL11.GL_PROJECTION);
        GL11.glPushMatrix();
        GL11.glMatrixMode(GL11.GL_MODELVIEW);
        GL11.glPushMatrix();
        GL11.glMatrixMode(GL11.GL_TEXTURE);
        GL11.glPushMatrix();
        GL11.glLoadIdentity();
        try {
            if (framebufferWidth != mc.displayWidth || framebufferHeight != mc.displayHeight) {
                ownedShader.createBindFramebuffers(mc.displayWidth, mc.displayHeight);
                framebufferWidth = mc.displayWidth;
                framebufferHeight = mc.displayHeight;
            }
            for (Shader pass : blurPasses) {
                ShaderUniform radius = pass.getShaderManager().func_147991_a("Radius");
                if (radius != null) radius.func_148090_a(Math.max(1f, 32f * progress));
            }
            ownedShader.loadShaderGroup(0f);
        } catch (Exception e) {
            System.err.println("Better Tracking: blur failed; using vignette only: " + e.getMessage());
            close();
        } finally {
            mc.getFramebuffer().bindFramebuffer(true);
            OpenGlHelper.func_153161_d(previousProgram);
            GL11.glMatrixMode(GL11.GL_TEXTURE);
            GL11.glPopMatrix();
            GL11.glMatrixMode(GL11.GL_MODELVIEW);
            GL11.glPopMatrix();
            GL11.glMatrixMode(GL11.GL_PROJECTION);
            GL11.glPopMatrix();
            GL11.glMatrixMode(previousMode);
            GL11.glPopAttrib();
        }
    }

    static void close() {
        if (ownedShader != null) {
            ownedShader.deleteShaderGroup();
        }
        ownedShader = null;
        blurPasses = null;
    }

    private MenuEffects() {}
}
