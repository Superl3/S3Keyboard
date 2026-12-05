package com.superl3.s3keyboard;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/** FIFO single writer; saturation drops optional events rather than blocking the IME. */
final class NextLearningQueue {
    static final int CAPACITY = 128;
    private final ThreadPoolExecutor executor = new ThreadPoolExecutor(1, 1, 0, TimeUnit.MILLISECONDS,
            new ArrayBlockingQueue<>(CAPACITY), task -> new Thread(task, "S3LanguageLearning"),
            new ThreadPoolExecutor.AbortPolicy());

    boolean offer(Runnable task) {
        try {
            executor.execute(task);
            return true;
        } catch (RejectedExecutionException e) {
            return false;
        }
    }

    void close() { executor.shutdown(); }

    /** Test/lifecycle barrier only. Never call on an editor input or UI thread. */
    boolean awaitIdle(long timeoutMs) throws InterruptedException {
        CountDownLatch marker = new CountDownLatch(1);
        return offer(marker::countDown) && marker.await(timeoutMs, TimeUnit.MILLISECONDS);
    }
}
