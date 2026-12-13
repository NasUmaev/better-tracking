package dev.bettertracking;

import java.io.IOException;
import java.util.Locale;
import java.util.UUID;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.util.ChatComponentText;
import net.minecraftforge.client.ClientCommandHandler;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.common.MinecraftForge;

import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;

import betterquesting.api.questing.IQuest;
import betterquesting.api2.client.gui.context.IQuestContextMenuEntry;
import betterquesting.api2.client.gui.context.QuestContextMenuRegistry;
import cpw.mods.fml.client.registry.ClientRegistry;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
@Mod(
    modid = "bettertracking",
    name = "Better Tracking Prototype",
    version = "0.7.0-ui12",
    acceptableRemoteVersions = "*",
    dependencies = "required-after:betterquesting;required-after:modularui2")
public class BetterTracking {

    private final SmoothFont font = new SmoothFont();
    private final PinStore pins = new PinStore(
        Minecraft.getMinecraft().mcDataDir.toPath()
            .resolve("config/bettertracking"));

    private final HudSettings hud = new HudSettings(
        Minecraft.getMinecraft().mcDataDir.toPath()
            .resolve("config/bettertracking/hud.properties"));
    private final TrackingView view = new TrackingView(
        Minecraft.getMinecraft().mcDataDir.toPath()
            .resolve("config/bettertracking"),
        font,
        pins);
    private final KeyBinding menuKey = new KeyBinding("Open tracking menu", Keyboard.KEY_K, "Better Tracking");
    private final KeyBinding modeKey = new KeyBinding("Cycle tracking mode (V2)", Keyboard.KEY_J, "Better Tracking");
    private final KeyBinding upKey = new KeyBinding("Scroll quests up", Keyboard.KEY_UP, "Better Tracking");
    private final KeyBinding downKey = new KeyBinding("Scroll quests down", Keyboard.KEY_DOWN, "Better Tracking");
    private int heldTicks;
    private long nextPinRetry;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        ClientRegistry.registerKeyBinding(menuKey);
        ClientRegistry.registerKeyBinding(modeKey);
        ClientRegistry.registerKeyBinding(upKey);
        ClientRegistry.registerKeyBinding(downKey);
        ClientCommandHandler.instance.registerCommand(new CommandBase() {
            @Override public String getCommandName() { return "btblur"; }
            @Override public String getCommandUsage(ICommandSender sender) { return "/btblur <on|off|status>"; }
            @Override public int getRequiredPermissionLevel() { return 0; }
            @Override public boolean canCommandSenderUseCommand(ICommandSender sender) { return true; }
            @Override public void processCommand(ICommandSender sender, String[] args) {
                if (args.length == 1 && ("on".equalsIgnoreCase(args[0]) || "off".equalsIgnoreCase(args[0]))) {
                    try {
                        MenuEffects.setBlurEnabled("on".equalsIgnoreCase(args[0]));
                    } catch (IOException e) {
                        sender.addChatMessage(new ChatComponentText("Better Tracking: could not save blur setting."));
                        return;
                    }
                } else if (args.length > 1 || (args.length == 1 && !"status".equalsIgnoreCase(args[0]))) {
                    sender.addChatMessage(new ChatComponentText(getCommandUsage(sender)));
                    return;
                }
                sender.addChatMessage(new ChatComponentText("Better Tracking blur: "
                    + (MenuEffects.isBlurEnabled() ? "on" : "off") + ". Reopen the menu to apply."));
            }
        });
        try {
            hud.load();
        } catch (IOException e) {
            System.err.println("Better Tracking: " + e.getMessage());
        }
        ClientCommandHandler.instance.registerCommand(new CommandBase() {

            @Override
            public String getCommandName() {
                return "bthud";
            }

            @Override
            public String getCommandUsage(ICommandSender sender) {
                return "/bthud <x> <y> <scale> | /bthud reset";
            }

            @Override
            public int getRequiredPermissionLevel() {
                return 0;
            }

            @Override
            public boolean canCommandSenderUseCommand(ICommandSender sender) {
                return true;
            }

            @Override
            public void processCommand(ICommandSender sender, String[] args) {
                if (args.length == 0) {
                    sender.addChatMessage(
                        new ChatComponentText(
                            "BT HUD: x=" + hud.x
                                + " y="
                                + hud.y
                                + " scale="
                                + hud.scale
                                + ". Use /bthud x y scale or /bthud reset"));
                    return;
                }
                try {
                    int x, y;
                    float scale;
                    if (args.length == 2 && args[0].equalsIgnoreCase("width")) {
                        int width = Integer.parseInt(args[1]);
                        if (width < 80 || width > 600) throw new IllegalArgumentException();
                        int oldWidth = hud.windowWidth;
                        hud.windowWidth = width;
                        try {
                            hud.save(hud.x, hud.y, hud.scale);
                        } catch (IOException e) {
                            hud.windowWidth = oldWidth;
                            throw e;
                        }
                        sender.addChatMessage(new ChatComponentText("BT HUD: width=" + width));
                        return;
                    } else if (args.length == 3 && args[0].equalsIgnoreCase("window")) {
                        int height = Integer.parseInt(args[1]), speed = Integer.parseInt(args[2]);
                        if (height < 40 || height > 2000 || speed < 1 || speed > 50)
                            throw new IllegalArgumentException();
                        int oldHeight = hud.windowHeight, oldSpeed = hud.scrollSpeed;
                        hud.windowHeight = height;
                        hud.scrollSpeed = speed;
                        try {
                            hud.save(hud.x, hud.y, hud.scale);
                        } catch (IOException e) {
                            hud.windowHeight = oldHeight;
                            hud.scrollSpeed = oldSpeed;
                            throw e;
                        }
                        sender.addChatMessage(
                            new ChatComponentText("BT HUD: window height=" + height + " scroll speed=" + speed));
                        return;
                    } else if (args.length == 1 && args[0].equalsIgnoreCase("reset")) {
                        int oldHeight = hud.windowHeight, oldWidth = hud.windowWidth, oldSpeed = hud.scrollSpeed;
                        hud.windowHeight = HudSettings.DEFAULT_WINDOW_HEIGHT;
                        hud.windowWidth = HudSettings.DEFAULT_WINDOW_WIDTH;
                        hud.scrollSpeed = HudSettings.DEFAULT_SCROLL_SPEED;
                        try {
                            hud.save(HudSettings.DEFAULT_X, HudSettings.DEFAULT_Y, HudSettings.DEFAULT_SCALE);
                        } catch (IOException e) {
                            hud.windowHeight = oldHeight;
                            hud.windowWidth = oldWidth;
                            hud.scrollSpeed = oldSpeed;
                            throw e;
                        }
                        sender.addChatMessage(
                            new ChatComponentText(
                                "BT HUD: defaults restored (x=5 y=80 scale=0.5 width=160 height=100 speed=6)"));
                        return;
                    } else if (args.length == 3) {
                        x = Integer.parseInt(args[0]);
                        y = Integer.parseInt(args[1]);
                        scale = Float.parseFloat(args[2]);
                        ScaledResolution screen = new ScaledResolution(
                            Minecraft.getMinecraft(),
                            Minecraft.getMinecraft().displayWidth,
                            Minecraft.getMinecraft().displayHeight);
                        if (x >= screen.getScaledWidth() || y >= screen.getScaledHeight())
                            throw new IllegalArgumentException();
                    } else throw new IllegalArgumentException();
                    hud.save(x, y, scale);
                    sender.addChatMessage(new ChatComponentText("BT HUD: x=" + x + " y=" + y + " scale=" + scale));
                } catch (IllegalArgumentException e) {
                    sender.addChatMessage(
                        new ChatComponentText(
                            "BT: use /bthud x y scale (scale 0.5-2.0) or /bthud reset; x/y must be on screen."));
                } catch (IOException e) {
                    sender.addChatMessage(new ChatComponentText("BT: could not save HUD settings."));
                    System.err.println("Better Tracking: " + e.getMessage());
                }
            }
        });
        QuestContextMenuRegistry.register(new IQuestContextMenuEntry() {

            @Override
            public String getLabel(UUID id, IQuest quest) {
                if (!pins.ready()) return "BT: Storage unavailable";
                if (pins.contains(id)) return "BT: Untrack quest";
                return pins.full() ? "BT: Limit reached (3)" : "BT: Track quest";
            }

            @Override
            public Runnable getAction(UUID id, IQuest quest) {
                return () -> {
                    try {
                        pins.toggle(id);
                    } catch (IOException e) {
                        e.printStackTrace();
                    }
                };
            }
        });
        MinecraftForge.EVENT_BUS.register(this);
        FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld == null || mc.thePlayer == null) {
            pins.clearSession();
            view.clear();
            nextPinRetry = 0;
            return;
        }
        String location = null;
        if (mc.isIntegratedServerRunning() && mc.getIntegratedServer() != null) {
            location = "world:" + mc.getIntegratedServer()
                .getFolderName();
        } else if (mc.func_147104_D() != null && mc.func_147104_D().serverIP != null) {
            location = "server:" + mc.func_147104_D().serverIP.trim()
                .toLowerCase(Locale.ROOT);
        }
        if (location == null) return;
        if (!pins.ready() && System.currentTimeMillis() < nextPinRetry) return;
        try {
            pins.select(
                mc.thePlayer.getUniqueID()
                    .toString() + ":" + location);
        } catch (IOException e) {
            nextPinRetry = System.currentTimeMillis() + 5000;
            System.err.println("Better Tracking: Could not load pins; retrying in five seconds: " + e.getMessage());
            return;
        }
        if (mc.currentScreen == null) {
            if (menuKey.isPressed()) {
                TrackingMenu.open(menuKey);
                return;
            }
            while (modeKey.isPressed()) view.nextMode();
            int direction = (downKey.getIsKeyPressed() ? 1 : 0) - (upKey.getIsKeyPressed() ? 1 : 0);
            heldTicks = direction == 0 ? 0 : heldTicks + 1;
            view.tick(direction, hud.scrollSpeed * (heldTicks > 30 ? 3 : heldTicks > 12 ? 2 : 1));
        }
    }

    @SubscribeEvent
    public void render(RenderGameOverlayEvent.Post event) {
        if (event.type != RenderGameOverlayEvent.ElementType.ALL || !pins.ready()) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null || mc.currentScreen != null || mc.gameSettings.hideGUI) return;
        int screenX = Math.min(hud.x, Math.max(0, event.resolution.getScaledWidth() - 1));
        int screenY = Math.min(hud.y, Math.max(0, event.resolution.getScaledHeight() - 1));
        int windowHeight = Math
            .min(hud.windowHeight, (int) ((event.resolution.getScaledHeight() - screenY) / hud.scale));
        int guiScale = event.resolution.getScaleFactor();
        int clipX = screenX * guiScale;
        int clipTop = Math.round((screenY + 16 * hud.scale) * guiScale);
        int clipBottom = Math.round((screenY + windowHeight * hud.scale) * guiScale);
        GL11.glPushAttrib(
            GL11.GL_SCISSOR_BIT | GL11.GL_ENABLE_BIT
                | GL11.GL_COLOR_BUFFER_BIT
                | GL11.GL_CURRENT_BIT
                | GL11.GL_TEXTURE_BIT);
        GL11.glPushMatrix();
        try {
            GL11.glTranslatef(screenX, screenY, 0.0F);
            GL11.glScalef(hud.scale, hud.scale, 1.0F);
            int availableWidth = Math.max(0, (int) ((event.resolution.getScaledWidth() - screenX) / hud.scale));
            int windowWidth = Math.min(availableWidth, hud.windowWidth);
            Gui.drawRect(-3, -3, windowWidth, windowHeight, 0x70101418);
            font.draw(view.modeLabel(), 0, 0, 0xA9D8E8);
            GL11.glEnable(GL11.GL_SCISSOR_TEST);
            int clipY = Math.max(0, mc.displayHeight - clipBottom);
            int clipWidth = Math
                .min(Math.max(0, mc.displayWidth - clipX), Math.max(0, Math.round(windowWidth * hud.scale * guiScale)));
            int clipHeight = Math.max(0, clipBottom - clipTop);
            GL11.glScissor(clipX, clipY, clipWidth, clipHeight);
            view.render(windowHeight, windowWidth, clipX, clipY, clipWidth, clipHeight, hud.scale * guiScale);
        } finally {
            GL11.glPopMatrix();
            GL11.glPopAttrib();
        }
    }
}
