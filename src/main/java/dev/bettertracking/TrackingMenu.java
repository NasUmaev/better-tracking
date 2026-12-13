package dev.bettertracking;

import net.minecraft.client.settings.KeyBinding;

import com.cleanroommc.modularui.drawable.Rectangle;
import com.cleanroommc.modularui.factory.ClientGUI;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.ModularScreen;
import com.cleanroommc.modularui.widget.ParentWidget;
import com.cleanroommc.modularui.widget.Widget;
import com.cleanroommc.modularui.widgets.ButtonWidget;

/** First-stage menu shell; quest data and HUD remain independent of this screen. */
final class TrackingMenu extends ModularScreen {

    private final KeyBinding menuKey;

    private TrackingMenu(KeyBinding menuKey) {
        super("bettertracking", createPanel());
        this.menuKey = menuKey;
        pausesGame(false);
        drawDarkBackground(false);
    }

    private static ModularPanel createPanel() {
        ModularPanel panel = new ModularPanel("bettertracking_menu").fullScreenInvisible();
        panel.child(new Widget<>().leftRel(390f / 1747f).top(0).widthRel(1357f / 1747f).fullHeight()
            .background(MenuEffects.VIGNETTE));
        panel.child(new Widget<>().left(0).top(0).widthRel(390f / 1747f).fullHeight()
            .background(new Rectangle().color(0xE6282626).canApplyTheme(false)));
        ParentWidget<?> header = new ParentWidget<>().left(0).top(0)
            .widthRel(390f / 1747f).heightRel(46f / 1097f).background(MenuHeader.DRAWABLE);
        header.child(iconButton(true).leftRel(291f / 390f).topRelAnchor(0.5f, 0.5f)
            .widthRel(28f / 390f).heightRel(24f / 46f));
        header.child(iconButton(false).leftRel(339f / 390f).topRelAnchor(0.5f, 0.5f)
            .widthRel(28f / 390f).heightRel(24f / 46f));
        panel.child(header);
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
    }

    @Override
    public void drawScreen() {
        MenuEffects.drawBackground();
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
        if (keyCode == menuKey.getKeyCode()) {
            close();
            return true;
        }
        return super.onKeyPressed(character, keyCode);
    }
}
