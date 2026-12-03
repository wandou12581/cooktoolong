package com.cooktoolong;

import net.minecraft.util.RandomSource;

/**
 * Draws the number of ticks a finished food waits before it turns into its drop.
 *
 * <p>The distribution is a discrete ramp: if the food is still there at second {@code k}, the chance it
 * turns that second is {@code k / ramp}. The hazard reaches 100% at second {@code ramp}, so nothing survives
 * past it. The resulting per-second probabilities peak before the ramp is over (36 seconds gives a peak at
 * second 6, mean about 7.2 seconds), which is what the design asks for: the longer food is left, the more
 * likely it burns, but most food burns early.
 *
 * <p>The cumulative table is built once per ramp value and cached; sampling is one random double plus a
 * binary search, and it only happens when a food finishes cooking, never per tick.
 */
public final class CharcoalRandom {
    private static final int TICKS_PER_SECOND = 20;

    private static volatile int cachedRamp = -1;
    private static volatile double[] cachedCdf = new double[0];

    private CharcoalRandom() {
    }

    /** @return ticks to wait, or 0 when the conversion is disabled */
    public static int sample(RandomSource random, int rampSeconds) {
        if (rampSeconds <= 0) {
            return 0;
        }
        double[] cdf = cdf(rampSeconds);
        double roll = random.nextDouble();
        int low = 0;
        int high = cdf.length - 1;
        while (low < high) {
            int mid = (low + high) >>> 1;
            if (cdf[mid] < roll) {
                low = mid + 1;
            } else {
                high = mid;
            }
        }
        return (low + 1) * TICKS_PER_SECOND;
    }

    private static double[] cdf(int rampSeconds) {
        if (rampSeconds == cachedRamp) {
            return cachedCdf;
        }
        synchronized (CharcoalRandom.class) {
            if (rampSeconds != cachedRamp) {
                double[] cdf = new double[rampSeconds];
                double survival = 1.0D;
                double total = 0.0D;
                for (int second = 1; second <= rampSeconds; second++) {
                    double hazard = (double) second / rampSeconds;
                    total += hazard * survival;
                    survival *= 1.0D - hazard;
                    cdf[second - 1] = total;
                }
                // Floating point leaves a sliver of the tail unaccounted for; stretch the table so the
                // last bucket always catches the remainder.
                for (int i = 0; i < cdf.length; i++) {
                    cdf[i] /= total;
                }
                cachedCdf = cdf;
                cachedRamp = rampSeconds;
            }
            return cachedCdf;
        }
    }
}
