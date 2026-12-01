package dev.fyredeft.deftfps.performance;

/**
 * Measures the duration between Fabric's world-render START and END events.
 * This is world-render time, not total frame time or GPU execution time.
 * All methods are expected to be called from the render thread.
 */
public final class WorldRenderMonitor {
    private static final int SAMPLE_COUNT = 120;
    private final double[] samples = new double[SAMPLE_COUNT];
    private int cursor;
    private int size;
    private long startNanos;
    private boolean measuring;
    private double lastMillis;

    public void begin() {
        startNanos = System.nanoTime();
        measuring = true;
    }

    public void end() {
        if (!measuring) return;
        long elapsed = System.nanoTime() - startNanos;
        measuring = false;
        lastMillis = elapsed / 1_000_000.0D;
        samples[cursor] = lastMillis;
        cursor = (cursor + 1) % SAMPLE_COUNT;
        if (size < SAMPLE_COUNT) size++;
    }

    public double getLastMillis() { return lastMillis; }

    public double getAverageMillis() {
        if (size == 0) return 0.0D;
        double total = 0.0D;
        for (int i = 0; i < size; i++) total += samples[i];
        return total / size;
    }

    public double getMinMillis() {
        if (size == 0) return 0.0D;
        double min = Double.MAX_VALUE;
        for (int i = 0; i < size; i++) if (samples[i] < min) min = samples[i];
        return min;
    }

    public double getMaxMillis() {
        if (size == 0) return 0.0D;
        double max = 0.0D;
        for (int i = 0; i < size; i++) if (samples[i] > max) max = samples[i];
        return max;
    }

    public int getSampleCount() { return size; }

    public double getApproximateWorldRenderFps() {
        double average = getAverageMillis();
        return average <= 0.0D ? 0.0D : 1000.0D / average;
    }
}
