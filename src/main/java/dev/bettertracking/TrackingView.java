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
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;

import org.lwjgl.opengl.GL11;

import betterquesting.api.api.QuestingAPI;
import betterquesting.api.enums.EnumQuestVisibility;
import betterquesting.api.properties.NativeProps;
import betterquesting.api.questing.IQuest;
import betterquesting.api.questing.IQuestLine;
import betterquesting.api.questing.IQuestLineEntry;
import betterquesting.api.questing.tasks.ITask;
import betterquesting.api2.storage.DBEntry;
import betterquesting.questing.QuestDatabase;
import betterquesting.questing.QuestLineDatabase;
import bq_standard.tasks.TaskOptionalRetrieval;

/** Cached, client-only presentation of quests. Better Questing remains authoritative. */
final class TrackingView {

    enum Mode {

        SIDE("Side Quests"),
        MAIN("Main Quests"),
        PINNED("Pinned Quests");

        final String label;

        Mode(String s) {
            label = s;
        }
    }

    private static final long TASK_ANIMATION = 800, DISAPPEAR_DELAY = 900, DISAPPEAR_TIME = 850;
    private static final Pattern FRACTION = Pattern.compile(".* - (\\d+)/(\\d+)(?: mB)?$");
    private final Path directory;
    private final SmoothFont font;
    private final PinStore pins;
    private final List<UUID> sideOrder = new ArrayList<>(), mainOrder = new ArrayList<>();
    private final Map<UUID, Card> cards = new LinkedHashMap<>();
    private Map<UUID, Integer> positions = Collections.emptyMap();
    private String identity;
    private Mode mode = Mode.PINNED;
    private long ticks;
    private float scroll, targetScroll;
    private int contentHeight;
    private int viewportWidth, clipX, clipY, clipWidth, clipHeight;
    private float pixelsPerUnit;
    private boolean initialized;
    private boolean queueWritable;

    TrackingView(Path directory, SmoothFont font, PinStore pins) {
        this.directory = directory;
        this.font = font;
        this.pins = pins;
    }

    String modeLabel() {
        return mode.label;
    }

    void nextMode() {
        mode = Mode.values()[(mode.ordinal() + 1) % Mode.values().length];
        cards.clear();
        initialized = false;
        scroll = targetScroll = 0;
        refresh();
    }

    void clear() {
        identity = null;
        cards.clear();
        sideOrder.clear();
        mainOrder.clear();
        positions = Collections.emptyMap();
        initialized = false;
        queueWritable = false;
        scroll = targetScroll = 0;
    }

    void tick(int direction, int speed) {
        if (!pins.ready()) return;
        if (!pins.identity()
            .equals(identity)) {
            identity = pins.identity();
            cards.clear();
            initialized = false;
            scroll = targetScroll = 0;
            load();
            refresh();
        }
        if (++ticks % 20 == 0) refresh();
        if (direction != 0)
            targetScroll = Math.max(0, Math.min(Math.max(0, contentHeight - 1), targetScroll + direction * speed));
        scroll += (targetScroll - scroll) * 0.25F;
    }

    void refresh() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null || !pins.ready() || QuestDatabase.INSTANCE.isEmpty()) return;
        UUID player = QuestingAPI.getQuestingUUID(mc.thePlayer);
        List<UUID> side = new ArrayList<>(), main = new ArrayList<>();
        for (Map.Entry<UUID, IQuest> e : QuestDatabase.INSTANCE.entrySet()) {
            IQuest q = e.getValue();
            if (q == null || q.isComplete(player) || !q.isUnlocked(player)) continue;
            EnumQuestVisibility visibility = q.getProperty(NativeProps.VISIBILITY);
            // Exclude hidden/secret entries, including those the book does not expose.
            if (visibility == EnumQuestVisibility.HIDDEN || visibility == EnumQuestVisibility.SECRET
                || visibility == EnumQuestVisibility.COMPLETED) continue;
            (Boolean.TRUE.equals(q.getProperty(NativeProps.MAIN)) ? main : side).add(e.getKey());
        }
        if (positions.isEmpty() || ticks % 200 == 0) positions = bookOrder();
        Comparator<UUID> order = Comparator.comparingInt((UUID id) -> positions.getOrDefault(id, Integer.MAX_VALUE))
            .thenComparing(UUID::toString);
        Collections.sort(side, order);
        Collections.sort(main, order);
        boolean changed = reconcile(sideOrder, side) | reconcile(mainOrder, main);
        if (changed) save();
        List<UUID> selected = mode == Mode.PINNED ? pins.list() : mode == Mode.MAIN ? mainOrder : sideOrder;
        Set<UUID> selectedSet = new HashSet<>(selected);
        long now = System.currentTimeMillis();
        for (UUID id : selected) {
            IQuest q = QuestDatabase.INSTANCE.get(id);
            if (q == null) continue;
            Card card = cards.get(id);
            if (card == null) {
                card = new Card(id);
                cards.put(id, card);
            }
            card.removed = 0;
            card.name = q.getProperty(NativeProps.NAME);
            card.update(q, player, initialized, now);
        }
        for (Card card : cards.values()) {
            if (selectedSet.contains(card.id) || card.removed != 0) continue;
            IQuest q = QuestDatabase.INSTANCE.get(card.id);
            // Only animate actual completion or an explicit unpin, not a lock/sync change.
            boolean animate = initialized && (mode == Mode.PINNED || (q != null && q.isComplete(player)));
            if (q != null && q.isComplete(player)) card.update(q, player, initialized, now);
            card.removed = animate ? now : -1;
        }
        initialized = true;
    }

    private static boolean reconcile(List<UUID> order, List<UUID> available) {
        Set<UUID> active = new HashSet<>(available);
        boolean changed = order.removeIf(id -> QuestDatabase.INSTANCE.containsKey(id) && !active.contains(id));
        Set<UUID> known = new HashSet<>(order);
        for (UUID id : available) if (known.add(id)) {
            order.add(id);
            changed = true;
        }
        return changed;
    }

    private static Map<UUID, Integer> bookOrder() {
        Map<UUID, Integer> result = new HashMap<>();
        int index = 0;
        for (Map.Entry<UUID, IQuestLine> chapter : QuestLineDatabase.INSTANCE.getOrderedEntries()) {
            if (chapter.getValue() == null) continue;
            List<Map.Entry<UUID, IQuestLineEntry>> entries = new ArrayList<>(
                chapter.getValue()
                    .entrySet());
            entries.removeIf(e -> e.getValue() == null);
            entries.sort(
                Comparator.comparingInt(
                    (Map.Entry<UUID, IQuestLineEntry> e) -> e.getValue()
                        .getPosY())
                    .thenComparingInt(
                        e -> e.getValue()
                            .getPosX())
                    .thenComparing(
                        e -> e.getKey()
                            .toString()));
            for (Map.Entry<UUID, IQuestLineEntry> entry : entries) {
                if (!result.containsKey(entry.getKey())) result.put(entry.getKey(), index++);
            }
        }
        return result;
    }

    private Path queuePath() {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                .digest(identity.getBytes(StandardCharsets.UTF_8));
            StringBuilder name = new StringBuilder("queue-");
            for (byte b : hash) name.append(String.format("%02x", b & 255));
            return directory.resolve(name + ".txt");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private void load() {
        sideOrder.clear();
        mainOrder.clear();
        queueWritable = false;
        try {
            Path path = queuePath();
            if (!Files.exists(path)) {
                queueWritable = true;
                return;
            }
            for (String s : Files.readAllLines(path, StandardCharsets.UTF_8)) {
                String[] parts = s.split(" ", 2);
                if (parts.length != 2 || (!parts[0].equals("M") && !parts[0].equals("S")))
                    throw new IOException("Invalid queue entry");
                try {
                    (parts[0].equals("M") ? mainOrder : sideOrder).add(UUID.fromString(parts[1]));
                } catch (IllegalArgumentException e) {
                    throw new IOException("Invalid quest ID in queue", e);
                }
            }
            queueWritable = true;
        } catch (IOException e) {
            sideOrder.clear();
            mainOrder.clear();
            System.err.println("Better Tracking: queue load failed; preserving file: " + e.getMessage());
        }
    }

    private void save() {
        if (!queueWritable) return;
        try {
            Files.createDirectories(directory);
            List<String> lines = new ArrayList<>();
            for (UUID id : sideOrder) lines.add("S " + id);
            for (UUID id : mainOrder) lines.add("M " + id);
            Path temp = Files.createTempFile(directory, "queue-", ".tmp");
            try {
                Files.write(temp, lines, StandardCharsets.UTF_8);
                try {
                    Files.move(temp, queuePath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                } catch (AtomicMoveNotSupportedException e) {
                    Files.move(temp, queuePath(), StandardCopyOption.REPLACE_EXISTING);
                }
            } finally {
                Files.deleteIfExists(temp);
            }
        } catch (IOException e) {
            System.err.println("Better Tracking: queue save failed: " + e.getMessage());
        }
    }

    void render(int windowHeight, int viewportWidth, int clipX, int clipY, int clipWidth, int clipHeight,
        float pixelsPerUnit) {
        this.viewportWidth = viewportWidth;
        this.clipX = clipX;
        this.clipY = clipY;
        this.clipWidth = clipWidth;
        this.clipHeight = clipHeight;
        this.pixelsPerUnit = pixelsPerUnit;
        int height = Math.max(20, windowHeight - 16);
        long now = System.currentTimeMillis();
        float y = 0;
        List<UUID> expired = new ArrayList<>();
        for (Card card : cards.values()) {
            if (card.removed == -1) {
                expired.add(card.id);
                continue;
            }
            float life = card.removed == 0 ? 0 : (now - card.removed - DISAPPEAR_DELAY) / (float) DISAPPEAR_TIME;
            if (life >= 1) {
                expired.add(card.id);
                continue;
            }
            float collapse = life <= 0 ? 1 : 1 - life;
            int baseHeight = card.height();
            int drawY = Math.round(16 + y - scroll);
            if (drawY + baseHeight >= 16 && drawY <= windowHeight) drawCard(card, drawY, now, Math.max(0, life));
            y += baseHeight * collapse;
        }
        for (UUID id : expired) cards.remove(id);
        contentHeight = Math.round(y);
        targetScroll = Math.min(targetScroll, Math.max(0, contentHeight - height));
        scroll = Math.min(scroll, Math.max(0, contentHeight - height));
    }

    private void drawCard(Card card, int y, long now, float vanish) {
        int glow = vanish <= 0 ? 0 : Math.min(255, (int) (vanish * 700));
        int titleColor = blend(0xFFE08A, 0xFFFFFF, glow / 255F);
        int bodyColor = blend(0xEEEEEE, 0xFFFFFF, glow / 255F);
        // During the final phase the text gives way to small pale dust particles.
        float textAlpha = vanish <= 0.30F ? 1F : Math.max(0F, 1F - (vanish - 0.30F) / 0.50F);
        if (textAlpha > 0) {
            if (card.marqueeStart == 0) card.marqueeStart = now;
            drawMarquee(
                card.name == null ? "Quest" : card.name,
                0,
                y,
                viewportWidth - 6,
                titleColor,
                textAlpha,
                now - card.marqueeStart,
                0);
            int lineY = y + 13;
            for (Line line : card.lines) {
                if (line.marqueeStart == 0) line.marqueeStart = now;
                if (line.header) drawMarquee(
                    line.text,
                    5,
                    lineY,
                    viewportWidth - 6,
                    vanish > 0 ? bodyColor : 0xA9D8E8,
                    textAlpha,
                    now - line.marqueeStart,
                    0);
                else {
                    float done = line.done
                        ? line.completedAt == 0 ? 1 : Math.min(1, (now - line.completedAt) / (float) TASK_ANIMATION)
                        : 0;
                    int color = vanish > 0 ? bodyColor : blend(0xEEEEEE, 0x397C46, done);
                    float stroke = done <= 0 ? 0
                        : line.completedAt == 0 ? 1 : Math.max(0, Math.min(1, (now - line.completedAt - 250) / 550F));
                    String[] parts = MarqueeLayout.splitProgress(line.text);
                    int right = viewportWidth - 6;
                    int progressWidth = font.width(parts[1]);
                    int progressX = Math.max(line.indent, right - progressWidth);
                    int textRight = parts[1].isEmpty() ? right : Math.max(line.indent, progressX - 2);
                    drawMarquee(
                        parts[0],
                        line.indent,
                        lineY,
                        textRight,
                        color,
                        textAlpha,
                        now - line.marqueeStart,
                        stroke);
                    if (!parts[1].isEmpty()) {
                        font.draw(parts[1], progressX, lineY, color, textAlpha);
                        if (stroke > 0) Gui.drawRect(
                            progressX,
                            lineY + 4,
                            progressX + Math.round(progressWidth * stroke),
                            lineY + 5,
                            ((int) (255 * textAlpha) << 24) | 0x397C46);
                    }
                }
                lineY += 12;
            }
        }
        if (vanish > 0.30F) {
            float t = (vanish - 0.30F) / 0.70F;
            int alpha = Math.max(0, (int) (255 * (1 - t)));
            int width = Math.min(240, Math.max(25, font.width(card.name == null ? "Quest" : card.name)));
            for (int i = 0; i < 18; i++) {
                int px = (i * 53 + card.id.hashCode() & 0x7fffffff) % width;
                int py = (i * 31 & 0x7fffffff) % Math.max(1, card.height() - 5);
                px += Math.round(((i % 5) - 2) * t * 10);
                py -= Math.round((i % 4 + 1) * t * 8);
                Gui.drawRect(px, y + py, px + 1, y + py + 1, alpha << 24 | 0xFFFFFF);
            }
        }
    }

    private void drawMarquee(String text, int x, int y, int right, int color, float alpha, long elapsed, float stroke) {
        int width = Math.max(0, right - x);
        if (width == 0) return;
        int textWidth = font.width(text);
        float offset = MarqueeLayout.offset(textWidth, width, elapsed);
        int leftPixel = Math.max(clipX, clipX + Math.round(x * pixelsPerUnit));
        int rightPixel = Math.min(clipX + clipWidth, clipX + Math.round(right * pixelsPerUnit));
        GL11.glScissor(leftPixel, clipY, Math.max(0, rightPixel - leftPixel), clipHeight);
        try {
            font.draw(text, x - offset, (float) y, color, alpha);
            if (stroke > 0) {
                int start = Math.round(x - offset);
                Gui.drawRect(
                    start,
                    y + 4,
                    start + Math.round(textWidth * stroke),
                    y + 5,
                    ((int) (255 * alpha) << 24) | 0x397C46);
            }
        } finally {
            GL11.glScissor(clipX, clipY, clipWidth, clipHeight);
        }
    }

    private static int blend(int a, int b, float t) {
        t = Math.max(0, Math.min(1, t));
        int r = Math.round(((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = Math.round(((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = Math.round((a & 255) * (1 - t) + (b & 255) * t);
        return r << 16 | g << 8 | bl;
    }

    private static final class Line {

        String text;
        int indent;
        boolean header, done;
        long completedAt, marqueeStart;

        Line(String text, int indent, boolean header, boolean done) {
            this.text = text;
            this.indent = indent;
            this.header = header;
            this.done = done;
        }
    }

    private static final class Card {

        final UUID id;
        String name;
        long removed, marqueeStart;
        List<Line> lines = new ArrayList<>();

        Card(UUID id) {
            this.id = id;
        }

        int height() {
            return 18 + 12 * lines.size();
        }

        void update(IQuest quest, UUID player, boolean animate, long now) {
            List<Line> next = new ArrayList<>();
            for (DBEntry<ITask> entry : quest.getTasks()
                .getEntries()) {
                ITask task = entry.getValue();
                if (task == null) continue;
                boolean optional = task instanceof TaskOptionalRetrieval;
                if (optional) next.add(new Line("Optional", 5, true, false));
                for (String text : TaskLines.describe(task, player)) {
                    Matcher m = FRACTION.matcher(text);
                    boolean complete = task.isComplete(player);
                    if (m.matches()) try {
                        complete = Long.parseLong(m.group(1)) >= Long.parseLong(m.group(2));
                    } catch (NumberFormatException ignored) {}
                    next.add(new Line(text, optional ? 12 : 5, false, complete));
                }
            }
            for (int i = 0; i < next.size(); i++) {
                Line line = next.get(i);
                if (i < lines.size() && line.header == lines.get(i).header) {
                    Line old = lines.get(i);
                    if (MarqueeLayout.splitProgress(line.text)[0].equals(MarqueeLayout.splitProgress(old.text)[0]))
                        line.marqueeStart = old.marqueeStart;
                    if (line.done && old.done) line.completedAt = old.completedAt;
                    else if (animate && line.done && !old.done) line.completedAt = now;
                }
            }
            lines = next;
        }
    }
}
