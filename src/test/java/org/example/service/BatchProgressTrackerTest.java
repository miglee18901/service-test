package org.example.service;

import org.example.dao.BatchProgressResponse;
import org.example.dao.BatchExecutionResponse;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class BatchProgressTrackerTest {

    @Test
    void toProgressResponse_initialState_returnsZeroPercentAndRunning() {
        BatchProgressTracker tracker = new BatchProgressTracker(100);
        assertEquals(100, tracker.getTotal());
        assertEquals(0, tracker.getProcessed().get());
        assertFalse(tracker.isCompleted());

        BatchProgressResponse response = tracker.toProgressResponse();
        assertEquals("RUNNING", response.getStatus());
        assertEquals(0, response.getPercent());
    }

    @Test
    void toProgressResponse_twoOfThreeIncrements_returnsSixtySixPercentAndRunning() {
        BatchProgressTracker<?> tracker = new BatchProgressTracker<>(3);
        tracker.increment();
        tracker.increment();

        assertEquals(2, tracker.getProcessed().get());

        BatchProgressResponse response = tracker.toProgressResponse();
        assertEquals(66, response.getPercent());
        assertEquals("RUNNING", response.getStatus());

        tracker.increment();
        assertEquals(99, tracker.toProgressResponse().getPercent());
    }

    @Test
    void complete_partialProgressWithResult_reportsCompletedWithResult() {
        BatchProgressTracker<BatchExecutionResponse> tracker = new BatchProgressTracker<>(50);
        tracker.increment();
        BatchExecutionResponse mockResult = new BatchExecutionResponse();
        mockResult.setTotalSent(50);
        tracker.complete(mockResult);

        assertTrue(tracker.isCompleted());

        BatchProgressResponse<BatchExecutionResponse> response = tracker.toProgressResponse();
        assertEquals("COMPLETED", response.getStatus());
        assertEquals(100, response.getPercent());
        assertNotNull(response.getResult());
        assertEquals(50, response.getResult().getTotalSent());
    }

    @Test
    void increment_concurrentCalls_countsEveryIncrement() throws Exception {
        int numThreads = 20;
        int incrementsPerThread = 500;
        int totalExpected = numThreads * incrementsPerThread;

        BatchProgressTracker tracker = new BatchProgressTracker(totalExpected);
        ExecutorService pool = Executors.newFixedThreadPool(numThreads);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch finishLatch = new CountDownLatch(numThreads);

        for (int t = 0; t < numThreads; t++) {
            pool.submit(() -> {
                try {
                    startLatch.await();
                    for (int i = 0; i < incrementsPerThread; i++) {
                        tracker.increment();
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    finishLatch.countDown();
                }
            });
        }

        startLatch.countDown();
        assertTrue(finishLatch.await(5, TimeUnit.SECONDS));
        pool.shutdown();

        assertEquals(totalExpected, tracker.getProcessed().get());

        tracker.complete();
        BatchProgressResponse res = tracker.toProgressResponse();
        assertEquals(100, res.getPercent());
        assertEquals("COMPLETED", res.getStatus());
    }
}
