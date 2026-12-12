package dev.bettertracking;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Properties;

final class HudSettings {

    static final int DEFAULT_X = 5, DEFAULT_Y = 80;
    static final int DEFAULT_WINDOW_HEIGHT = 100, DEFAULT_WINDOW_WIDTH = 160, DEFAULT_SCROLL_SPEED = 6;
    static final float DEFAULT_SCALE = 0.5F;
    int x = DEFAULT_X, y = DEFAULT_Y;
    float scale = DEFAULT_SCALE;
    int windowHeight = DEFAULT_WINDOW_HEIGHT, windowWidth = DEFAULT_WINDOW_WIDTH, scrollSpeed = DEFAULT_SCROLL_SPEED;
    private final Path path;

    HudSettings(Path path) {
        this.path = path;
    }

    void load() throws IOException {
        if (!Files.exists(path)) return;
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(path)) {
            p.load(in);
        }
        try {
            int newX = Integer.parseInt(p.getProperty("x", Integer.toString(DEFAULT_X)));
            int newY = Integer.parseInt(p.getProperty("y", Integer.toString(DEFAULT_Y)));
            float newScale = Float.parseFloat(p.getProperty("scale", Float.toString(DEFAULT_SCALE)));
            if (!valid(newX, newY, newScale)) throw new NumberFormatException("Out of range");
            int newHeight = Math.max(
                40,
                Math.min(
                    2000,
                    Integer.parseInt(p.getProperty("windowHeight", Integer.toString(DEFAULT_WINDOW_HEIGHT)))));
            int newWidth = Math.max(
                80,
                Math.min(600, Integer.parseInt(p.getProperty("windowWidth", Integer.toString(DEFAULT_WINDOW_WIDTH)))));
            int newSpeed = Math.max(
                1,
                Math.min(50, Integer.parseInt(p.getProperty("scrollSpeed", Integer.toString(DEFAULT_SCROLL_SPEED)))));
            x = newX;
            y = newY;
            scale = newScale;
            windowHeight = newHeight;
            windowWidth = newWidth;
            scrollSpeed = newSpeed;
        } catch (NumberFormatException e) {
            throw new IOException("Invalid HUD settings", e);
        }
    }

    static boolean valid(int x, int y, float scale) {
        return x >= 0 && x <= 10000 && y >= 0 && y <= 10000 && Float.isFinite(scale) && scale >= 0.5F && scale <= 2F;
    }

    void save(int newX, int newY, float newScale) throws IOException {
        if (!valid(newX, newY, newScale)) throw new IllegalArgumentException("Invalid HUD settings");
        Files.createDirectories(path.getParent());
        Path temp = Files.createTempFile(path.getParent(), "hud-", ".tmp");
        try {
            Properties p = new Properties();
            p.setProperty("x", Integer.toString(newX));
            p.setProperty("y", Integer.toString(newY));
            p.setProperty("scale", Float.toString(newScale));
            p.setProperty("windowHeight", Integer.toString(windowHeight));
            p.setProperty("windowWidth", Integer.toString(windowWidth));
            p.setProperty("scrollSpeed", Integer.toString(scrollSpeed));
            try (OutputStream out = Files.newOutputStream(temp)) {
                p.store(out, "Better Tracking HUD");
            }
            try {
                Files.move(temp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
            }
            x = newX;
            y = newY;
            scale = newScale;
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
