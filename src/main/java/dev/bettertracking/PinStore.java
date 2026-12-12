package dev.bettertracking;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Client-local ordered pins, separated by player and world/server identity. */
final class PinStore {

    static final int MAX_PINS = 3;
    private final Path directory;
    private final Set<UUID> pins = new LinkedHashSet<>();
    private String identity;
    private boolean writable;

    PinStore(Path directory) {
        this.directory = directory;
    }

    void select(String nextIdentity) throws IOException {
        if (nextIdentity.equals(identity) && writable) return;
        pins.clear();
        identity = null;
        writable = false;
        Path path = pathFor(nextIdentity);
        if (Files.exists(path)) {
            List<UUID> parsed = new ArrayList<>();
            for (String line : Files.readAllLines(path, StandardCharsets.UTF_8)) {
                if (line.trim()
                    .isEmpty()) continue;
                try {
                    parsed.add(UUID.fromString(line.trim()));
                } catch (IllegalArgumentException e) {
                    throw new IOException("Invalid pin file: " + path, e);
                }
            }
            pins.addAll(parsed);
        }
        identity = nextIdentity;
        writable = true;
    }

    void clearSession() {
        pins.clear();
        identity = null;
        writable = false;
    }

    boolean contains(UUID id) {
        return pins.contains(id);
    }

    List<UUID> list() {
        return new ArrayList<>(pins);
    }

    boolean full() {
        return pins.size() >= MAX_PINS;
    }

    boolean ready() {
        return identity != null && writable;
    }

    String identity() {
        return identity;
    }

    void toggle(UUID id) throws IOException {
        if (!ready()) throw new IOException("Pin storage is not ready");
        Set<UUID> next = new LinkedHashSet<>(pins);
        if (!next.remove(id)) {
            if (next.size() >= MAX_PINS) return;
            next.add(id);
        }
        Files.createDirectories(directory);
        Path target = pathFor(identity);
        Path temp = Files.createTempFile(directory, "pins-", ".tmp");
        try {
            List<String> lines = new ArrayList<>();
            for (UUID pin : next) lines.add(pin.toString());
            Files.write(temp, lines, StandardCharsets.UTF_8);
            try {
                Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
            }
            pins.clear();
            pins.addAll(next);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private Path pathFor(String key) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                .digest(key.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : hash) hex.append(String.format("%02x", b & 255));
            return directory.resolve(hex.toString() + ".txt");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
