package dev.autoschematic.build;

/**
 * Live statistics of the current build: totals, rate and ETA. All values come from the real
 * {@link BuildPlan} state (verified against the world), nothing is simulated.
 */
public final class ProgressTracker {

    public int total;
    public int placed;
    public int failed;
    public int unsupported;
    private long startNanos;
    private int lastSamplePlaced;
    private long lastSampleNanos;
    private double rate; // blocks per second (smoothed)

    public void reset(BuildPlan plan) {
        total = plan.count;
        placed = plan.doneCount;
        failed = plan.failedCount;
        unsupported = plan.unsupported;
        startNanos = System.nanoTime();
        lastSampleNanos = startNanos;
        lastSamplePlaced = placed;
        rate = 0;
    }

    public void clear() {
        total = 0;
        placed = 0;
        failed = 0;
        unsupported = 0;
        rate = 0;
    }

    public void update(BuildPlan plan) {
        placed = plan.doneCount;
        failed = plan.failedCount;
        long now = System.nanoTime();
        double dt = (now - lastSampleNanos) / 1e9;
        if (dt >= 1.0) {
            double inst = Math.max(0, placed - lastSamplePlaced) / dt;
            rate = rate == 0 ? inst : rate * 0.7 + inst * 0.3;
            lastSamplePlaced = placed;
            lastSampleNanos = now;
        }
    }

    public int remaining() {
        return Math.max(0, total - placed - failed);
    }

    public double percent() {
        return total == 0 ? 0 : placed * 100.0 / total;
    }

    public double rate() {
        return rate;
    }

    /** Estimated seconds left, or -1 if unknown. */
    public long etaSeconds() {
        if (rate < 0.05) {
            return -1;
        }
        return (long) Math.ceil(remaining() / rate);
    }

    public long elapsedSeconds() {
        return (System.nanoTime() - startNanos) / 1_000_000_000L;
    }

    public static String formatDuration(long seconds) {
        if (seconds < 0) {
            return "--:--";
        }
        long h = seconds / 3600, m = (seconds % 3600) / 60, s = seconds % 60;
        return h > 0 ? String.format("%d:%02d:%02d", h, m, s) : String.format("%02d:%02d", m, s);
    }
}
