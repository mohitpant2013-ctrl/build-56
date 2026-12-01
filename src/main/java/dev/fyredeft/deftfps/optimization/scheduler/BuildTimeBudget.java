package dev.fyredeft.deftfps.optimization.scheduler;

/**
 * Exponential moving-average budget controller for optional background work.
 * It never changes game tick logic; callers use the returned allowance to
 * limit non-critical work per frame.
 */
public final class BuildTimeBudget {
    private final double targetNanos;
    private final double minimumScale;
    private final double maximumScale;
    private double averageNanos;
    private boolean initialized;

    public BuildTimeBudget(double targetMillis, double minimumScale, double maximumScale) {
        if (targetMillis <= 0.0D || minimumScale <= 0.0D || maximumScale < minimumScale) {
            throw new IllegalArgumentException("Invalid budget parameters");
        }
        this.targetNanos = targetMillis * 1_000_000.0D;
        this.minimumScale = minimumScale;
        this.maximumScale = maximumScale;
    }

    public void record(long elapsedNanos) {
        if (elapsedNanos < 0L) return;
        if (!initialized) {
            averageNanos = elapsedNanos;
            initialized = true;
        } else {
            averageNanos += (elapsedNanos - averageNanos) * 0.125D;
        }
    }

    public int allowance(int configuredMaximum) {
        if (configuredMaximum <= 0) return 0;
        if (!initialized || averageNanos <= 0.0D) return configuredMaximum;
        double scale = targetNanos / averageNanos;
        scale = Math.max(minimumScale, Math.min(maximumScale, scale));
        return Math.max(1, (int) Math.floor(configuredMaximum * scale));
    }

    public double averageMillis() {
        return averageNanos / 1_000_000.0D;
    }
}
