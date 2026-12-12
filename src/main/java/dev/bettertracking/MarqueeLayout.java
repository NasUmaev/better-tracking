package dev.bettertracking;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Pure layout and timing rules for the HUD's single-line scrolling text. */
final class MarqueeLayout {

    private static final Pattern PROGRESS = Pattern.compile("^(.*?)( - \\d+/\\d+(?: mB)?)$");
    private static final long PAUSE_MS = 2000;
    private static final float SPEED = 20F; // HUD units per second

    private MarqueeLayout() {}

    static String[] splitProgress(String text) {
        Matcher m = PROGRESS.matcher(text);
        return m.matches() ? new String[] { m.group(1), m.group(2) } : new String[] { text, "" };
    }

    static float offset(int textWidth, int availableWidth, long elapsed) {
        int distance = Math.max(0, textWidth - Math.max(0, availableWidth));
        if (distance == 0) return 0;
        long travel = Math.max(1, (long) (distance * 1000F / SPEED));
        long back = 500;
        long phase = Math.floorMod(elapsed, PAUSE_MS + travel + PAUSE_MS + back);
        if (phase < PAUSE_MS) return 0;
        phase -= PAUSE_MS;
        if (phase < travel) return distance * (phase / (float) travel);
        phase -= travel;
        if (phase < PAUSE_MS) return distance;
        phase -= PAUSE_MS;
        return distance * (1F - Math.min(1F, phase / (float) back));
    }
}
