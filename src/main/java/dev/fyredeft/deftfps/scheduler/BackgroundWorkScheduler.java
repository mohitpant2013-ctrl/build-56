package dev.fyredeft.deftfps.scheduler;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Bounded executor for independent CPU-side preparation work.
 * Tasks submitted here must not touch live world state or call OpenGL.
 *
 * Legacy dual-core/four-thread CPUs get one worker so chunk preparation does
 * not compete as aggressively with Minecraft's render and client threads.
 */
public final class BackgroundWorkScheduler implements AutoCloseable {
    private static final int MAX_QUEUE_SIZE = 24;
    private final ThreadPoolExecutor executor;
    private final AtomicInteger accepted = new AtomicInteger();
    private final AtomicInteger rejected = new AtomicInteger();
    private final AtomicInteger completed = new AtomicInteger();
    private final AtomicInteger failed = new AtomicInteger();
    private final AtomicLong totalTaskNanos = new AtomicLong();

    public BackgroundWorkScheduler() {
        int logicalProcessors = Runtime.getRuntime().availableProcessors();
        int workers = logicalProcessors <= 4 ? 1 : 2;
        ThreadFactory factory = new ThreadFactory() {
            private final AtomicInteger ids = new AtomicInteger();

            @Override
            public Thread newThread(Runnable task) {
                Thread thread = new Thread(task, "DEFTFPS-Worker-" + ids.incrementAndGet());
                thread.setDaemon(true);
                thread.setPriority(Math.max(Thread.MIN_PRIORITY, Thread.NORM_PRIORITY - 2));
                thread.setUncaughtExceptionHandler((worker, error) ->
                        System.err.println("[DEFTFPS] Worker " + worker.getName() + " failed: " + error));
                return thread;
            }
        };

        executor = new ThreadPoolExecutor(
                workers, workers, 30L, TimeUnit.SECONDS,
                new ArrayBlockingQueue<Runnable>(MAX_QUEUE_SIZE), factory,
                new ThreadPoolExecutor.AbortPolicy()
        );
        executor.allowCoreThreadTimeOut(true);
    }

    public boolean submit(final Runnable task) {
        if (task == null || executor.isShutdown()) {
            rejected.incrementAndGet();
            return false;
        }
        try {
            executor.execute(() -> {
                long start = System.nanoTime();
                try {
                    task.run();
                } catch (RuntimeException | Error failure) {
                    failed.incrementAndGet();
                    throw failure;
                } finally {
                    totalTaskNanos.addAndGet(System.nanoTime() - start);
                    completed.incrementAndGet();
                }
            });
            accepted.incrementAndGet();
            return true;
        } catch (RejectedExecutionException ex) {
            rejected.incrementAndGet();
            return false;
        }
    }

    public int workerCount() { return executor.getCorePoolSize(); }
    public int activeCount() { return executor.getActiveCount(); }
    public int queuedTaskCount() { return executor.getQueue().size(); }
    public int acceptedTaskCount() { return accepted.get(); }
    public int rejectedTaskCount() { return rejected.get(); }
    public int completedTaskCount() { return completed.get(); }
    public int failedTaskCount() { return failed.get(); }

    public double averageTaskMillis() {
        int count = completed.get();
        return count == 0 ? 0.0D : totalTaskNanos.get() / (double) count / 1_000_000.0D;
    }

    @Override
    public void close() {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(2L, TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
