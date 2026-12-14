package org.example.service;

import lombok.Data;
import org.example.dao.BatchProgressResponse;

import java.util.concurrent.atomic.AtomicInteger;

@Data
public class BatchProgressTracker<T> {
    private final int total;
    private final long createdAt = System.currentTimeMillis();
    private final AtomicInteger processed = new AtomicInteger(0);
    private volatile boolean completed = false;
    private volatile T result;

    public BatchProgressTracker(int total) {
        this.total = Math.max(0, total);
    }

    public void increment() {
        processed.incrementAndGet();
    }

    public void complete(T result) {
        this.result = result;
        this.completed = true;
    }

    public void complete() {
        this.completed = true;
    }

    public BatchProgressResponse<T> toProgressResponse() {
        BatchProgressResponse<T> response;
        if (completed) {
            response = new BatchProgressResponse<>(100, "COMPLETED", result);
        } else {
            int current = processed.get();
            int percent = total > 0 ? (int) Math.min(99L, current * 100L / total) : 0;
            response = new BatchProgressResponse<>(percent, "RUNNING", null);
        }
        return response;
    }
}
