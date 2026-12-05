package com.superl3.s3keyboard;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import static org.junit.Assert.*;

public final class NextLearningQueueTest {
    @Test public void saturationDoesNotRunWorkOnCallerAndQueueDrainsInOrder() throws Exception {
        NextLearningQueue queue = new NextLearningQueue();
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(NextLearningQueue.CAPACITY);
        Thread caller = Thread.currentThread();
        int[] order = {0};
        try {
            assertTrue(queue.offer(() -> {
                started.countDown();
                try { release.await(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            }));
            assertTrue(started.await(5, TimeUnit.SECONDS));
            for (int i = 0; i < NextLearningQueue.CAPACITY; i++) {
                final int expected = i;
                assertTrue(queue.offer(() -> {
                    if (Thread.currentThread() != caller && order[0] == expected) order[0]++;
                    done.countDown();
                }));
            }
            assertFalse(queue.offer(() -> fail("Must not run on caller")));
            release.countDown();
            assertTrue(done.await(5, TimeUnit.SECONDS));
            assertEquals(NextLearningQueue.CAPACITY, order[0]);
            assertTrue(queue.awaitIdle(5000));
        } finally {
            release.countDown();
            queue.close();
        }
        assertFalse(queue.offer(() -> fail("closed")));
    }
}
