package dev.bettertracking;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.stream.Stream;

/** Executable regression checks for the Minecraft-independent core. */
public final class CoreChecks {
    public static void main(String[] args) throws Exception {
        Path tmp = Files.createTempDirectory("better-tracking-check-");
        try {
            checkPins(tmp.resolve("pins"));
            checkSettings(tmp.resolve("settings.properties"));
            checkMarquee();
            System.out.println("Core checks passed");
        } finally {
            try (Stream<Path> files = Files.walk(tmp)) {
                files.sorted((a, b) -> b.compareTo(a)).forEach(p -> {
                    try { Files.deleteIfExists(p); } catch (IOException e) { throw new RuntimeException(e); }
                });
            }
        }
    }
    private static void require(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
    private static void checkPins(Path directory) throws Exception {
        String a = "player:world:a", b = "player:server:b";
        UUID first = UUID.randomUUID(), second = UUID.randomUUID(), third = UUID.randomUUID(), fourth = UUID.randomUUID();
        PinStore store = new PinStore(directory);
        store.select(a); store.toggle(first); store.toggle(second); store.toggle(third); store.toggle(fourth);
        require(store.list().size() == 3 && !store.contains(fourth), "pin limit");
        store.select(b);
        require(store.list().isEmpty(), "world isolation");
        store.select(a);
        require(store.list().get(0).equals(first) && store.list().get(1).equals(second), "persisted order");
        store.clearSession(); store.select(a);
        require(store.contains(third), "reload after session");
        Path saved;
        try (Stream<Path> files = Files.list(directory)) { saved = files.findFirst().orElseThrow(AssertionError::new); }
        Files.write(saved, "invalid-id\n".getBytes(StandardCharsets.UTF_8));
        store.clearSession();
        try { store.select(a); throw new AssertionError("invalid pin data accepted"); }
        catch (IOException expected) { require(!store.ready(), "failed store must not be writable"); }
        Files.write(saved, (first.toString() + "\n").getBytes(StandardCharsets.UTF_8));
        store.select(a);
        require(store.ready() && store.contains(first), "retry after failed read");
    }
    private static void checkSettings(Path path) throws Exception {
        HudSettings settings = new HudSettings(path);
        settings.windowHeight = 130; settings.windowWidth = 220; settings.scrollSpeed = 9;
        settings.save(12, 60, 1F);
        HudSettings loaded = new HudSettings(path); loaded.load();
        require(loaded.x == 12 && loaded.windowHeight == 130 && loaded.windowWidth == 220 && loaded.scrollSpeed == 9, "settings round trip");
        Files.write(path, "x=40\ny=50\nscale=1\nwindowHeight=invalid\n".getBytes(StandardCharsets.UTF_8));
        HudSettings invalid = new HudSettings(path);
        try { invalid.load(); throw new AssertionError("invalid settings accepted"); }
        catch (IOException expected) { require(invalid.x == HudSettings.DEFAULT_X && invalid.y == HudSettings.DEFAULT_Y, "partial settings applied"); }
    }
    private static void checkMarquee() {
        String[] parts = MarqueeLayout.splitProgress("Craft: Long Item - 12/64");
        require(parts[0].equals("Craft: Long Item") && parts[1].equals(" - 12/64"), "progress split");
        require(MarqueeLayout.splitProgress("Water - 20/100 mB")[1].equals(" - 20/100 mB"), "fluid split");
        require(MarqueeLayout.splitProgress("Checkbox Task [done]")[1].isEmpty(), "plain text");
        require(MarqueeLayout.offset(100, 100, 9000) == 0 && MarqueeLayout.offset(200, 100, 1999) == 0, "initial pause");
        require(Math.abs(MarqueeLayout.offset(200, 100, 4500) - 50F) < 0.01F, "movement");
        require(MarqueeLayout.offset(200, 100, 7500) == 100F && MarqueeLayout.offset(200, 100, 9500) == 0F, "end pause and cycle");
    }
}
