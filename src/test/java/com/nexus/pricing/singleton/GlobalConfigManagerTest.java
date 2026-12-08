package com.nexus.pricing.singleton;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for the Singleton that holds global pricing settings.
 */
@DisplayName("GlobalConfigManager (Singleton pattern)")
class GlobalConfigManagerTest {

    @Test
    @DisplayName("getInstance always returns the same object")
    void sameInstance() {
        assertSame(GlobalConfigManager.getInstance(), GlobalConfigManager.getInstance());
    }

    @Test
    @DisplayName("Tax rate is 14%")
    void taxRateIsFourteenPercent() {
        assertEquals(0.14, GlobalConfigManager.getInstance().getTaxRate(), 0.0001);
    }

    @Test
    @DisplayName("Only one instance is created when many threads ask at once")
    void threadSafe() throws Exception {
        int threads = 20;
        Set<GlobalConfigManager> seen = ConcurrentHashMap.newKeySet();
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        for (int i = 0; i < threads; i++) {
            pool.submit(() -> {
                start.await();
                seen.add(GlobalConfigManager.getInstance());
                return null;
            });
        }
        start.countDown();
        pool.shutdown();
        pool.awaitTermination(5, TimeUnit.SECONDS);

        assertEquals(1, seen.size());
    }
}
