package dev.bettertracking;

import net.minecraft.client.settings.KeyBinding;
import org.lwjgl.input.Keyboard;

import com.cleanroommc.modularui.factory.ClientGUI;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.ModularScreen;
import com.cleanroommc.modularui.widget.ParentWidget;
import com.cleanroommc.modularui.widget.Widget;
import com.cleanroommc.modularui.widgets.ButtonWidget;

/** First-stage menu shell; quest data and HUD remain independent of this screen. */
final class TrackingMenu extends ModularScreen {

    private final KeyBinding menuKey;
    private final UiTransition transition;
    private boolean closing;

    private TrackingMenu(KeyBinding menuKey) {
        this(menuKey, new UiTransition());
    }

    private TrackingMenu(KeyBinding menuKey, UiTransition transition) {
        super("bettertracking", createPanel(transition));
        this.menuKey = menuKey;
        this.transition = transition;
        pausesGame(false);
        drawDarkBackground(false);
    }

    private static ModularPanel createPanel(UiTransition transition) {
        ModularPanel panel = new ModularPanel("bettertracking_menu").fullScreenInvisible();
        panel.child(new Widget<>().leftRel(390f / 1747f).top(0).widthRel(1357f / 1747f).fullHeight()
            .background((context, x, y, w, h, theme) -> MenuEffects.drawVignette(x, y, w, h,
                transition.value(System.nanoTime()))));
        ParentWidget<?> sidebar = new ParentWidget<>().left(0).top(0).widthRel(390f / 1747f).fullHeight();
        sidebar.transform((widget, stack) -> stack.translate(-widget.getArea().w()
            * (1f - transition.value(System.nanoTime())), 0));
        sidebar.child(new Widget<>().left(0).top(0).fullWidth().fullHeight()
            .background(MenuGlass.DRAWABLE));
        ParentWidget<?> header = new ParentWidget<>().left(0).top(0)
            .fullWidth().heightRel(46f / 1097f).background(MenuHeader.DRAWABLE);
        header.child(iconButton(true).leftRelAnchor(305f / 390f, 0f).topRelAnchor(0.5f, 0.5f)
            .widthRel(28f / 390f).heightRel(24f / 46f));
        header.child(iconButton(false).leftRelAnchor(353f / 390f, 0f).topRelAnchor(0.5f, 0.5f)
            .widthRel(28f / 390f).heightRel(24f / 46f));
        sidebar.child(header);
        panel.child(sidebar);
        return panel;
    }

    private static ButtonWidget<?> iconButton(boolean settings) {
        return new ButtonWidget<>().background(MenuIcons.drawable(settings, false))
            .hoverBackground(MenuIcons.drawable(settings, true)).disableThemeBackground(true)
            .disableHoverThemeBackground(true).playClickSound(false);
    }

    static void open(KeyBinding menuKey) {
        ClientGUI.open(new TrackingMenu(menuKey));
    }

    @Override
    public void onOpen() {
        super.onOpen();
        MenuEffects.open();
        transition.animateTo(1f, 240, System.nanoTime());
    }

    @Override
    public void drawScreen() {
        long now = System.nanoTime();
        if (closing && transition.finished(now)) {
            super.close();
            return;
        }
        MenuEffects.drawBackground(transition.value(now));
        super.drawScreen();
    }

    @Override
    public void onClose() {
        try {
            MenuEffects.close();
        } finally {
            super.onClose();
        }
    }

    @Override
    public boolean onKeyPressed(char character, int keyCode) {
        if (keyCode == menuKey.getKeyCode() || keyCode == Keyboard.KEY_ESCAPE) {
            closing = keyCode == Keyboard.KEY_ESCAPE || !closing;
            transition.animateTo(closing ? 0f : 1f, closing ? 180 : 240, System.nanoTime());
            return true;
        }
        return super.onKeyPressed(character, keyCode);
    }
}
