package com.devirlab.support;

import java.time.LocalDateTime;

/** Helps tests that check whether a saved date moved forward. */
public final class TestClock {

    private TestClock() {
    }

    /**
     * Waits until the system clock shows a later time. On Windows it advances in steps of a millisecond
     * or more, so two quick saves can otherwise get the same date.
     */
    public static void waitForNextTick() {
        LocalDateTime start = LocalDateTime.now();
        while (!LocalDateTime.now().isAfter(start)) {
            Thread.onSpinWait();
        }
    }
}
