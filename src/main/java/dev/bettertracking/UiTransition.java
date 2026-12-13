package dev.bettertracking;

/** Reversible, monotonic-clock transition reusable by other UI surfaces. */
final class UiTransition {
    private float from;
    private float target;
    private long started;
    private long duration;

    void animateTo(float value, long fullDurationMillis, long now) {
        from = value(now);
        target = value;
        started = now;
        duration = (long) (fullDurationMillis * 1_000_000L * Math.abs(target - from));
    }

    float value(long now) {
        if (duration <= 0) return target;
        float t = Math.max(0f, Math.min(1f, (float) (now - started) / duration));
        float eased = target > from ? 1f - (1f - t) * (1f - t) * (1f - t) : t * t * t;
        return from + (target - from) * eased;
    }

    boolean finished(long now) {
        return duration <= 0 || now - started >= duration;
    }
}
