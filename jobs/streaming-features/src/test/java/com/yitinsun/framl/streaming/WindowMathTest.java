package com.yitinsun.framl.streaming;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WindowMathTest {
    @Test
    void oneHourCountAndDaySumOnFixture() {
        long now = 1_700_000_000_000L;
        List<WindowMath.Tick> ticks = List.of(
                new WindowMath.Tick(now - 3_600_000L, 10, true, false),
                new WindowMath.Tick(now - 3_600_001L, 99, true, false),
                new WindowMath.Tick(now - 1_000L, 20, true, false),
                new WindowMath.Tick(now - 86_400_000L, 5, true, false),
                new WindowMath.Tick(now - 86_400_001L, 1000, true, false),
                new WindowMath.Tick(now - 2_000L, 40, false, true));
        assertEquals(2, WindowMath.outTxCount1h(ticks, now));
        assertEquals(134, WindowMath.outAmountSum24h(ticks, now));
        assertEquals(0.5, WindowMath.inToOutRatio1h(30, 60));
        assertEquals(2, WindowMath.amountZScore90d(12, 10, 1));
        assertEquals(2, WindowMath.timeSinceLastInSec(ticks, now, 20));
    }
}
