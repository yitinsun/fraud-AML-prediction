package com.yitinsun.framl.streaming;

import java.util.List;

public final class WindowMath {
    private WindowMath() {
    }

    public record Tick(long epochMs, double amount, boolean outbound, boolean inbound) {
    }

    public static int outTxCount1h(List<Tick> ticks, long nowMs) {
        int count = 0;
        for (Tick tick : ticks) {
            if (tick.outbound() && tick.epochMs() >= nowMs - 3_600_000L && tick.epochMs() <= nowMs) {
                count++;
            }
        }
        return count;
    }

    public static double outAmountSum24h(List<Tick> ticks, long nowMs) {
        double sum = 0;
        for (Tick tick : ticks) {
            if (tick.outbound() && tick.epochMs() >= nowMs - 86_400_000L && tick.epochMs() <= nowMs) {
                sum += tick.amount();
            }
        }
        return sum;
    }

    public static double inToOutRatio1h(double outAmount, double inAmount) {
        return outAmount / Math.max(inAmount, 1);
    }

    public static double amountZScore90d(double amount, double mean, double std) {
        return (amount - mean) / Math.max(std, 1);
    }

    public static long timeSinceLastInSec(List<Tick> ticks, long nowMs, double amount) {
        long latest = -1;
        for (Tick tick : ticks) {
            if (tick.inbound() && tick.amount() >= amount / 2 && tick.epochMs() <= nowMs && tick.epochMs() > latest) {
                latest = tick.epochMs();
            }
        }
        if (latest < 0) {
            return -1;
        }
        return (nowMs - latest) / 1000;
    }
}
