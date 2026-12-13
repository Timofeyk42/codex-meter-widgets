package dev.bennett.codexmeter;

import java.util.Arrays;
import java.util.Collection;

/** No-usage is separate; six positive levels preserve differences between busy days. */
final class TokenActivityScale {
    private TokenActivityScale() {}

    static long reference(Collection<Long> days) {
        long[] active = days.stream().mapToLong(Long::longValue).filter(n -> n > 0).toArray();
        if (active.length == 0) return 0;
        Arrays.sort(active);
        // Keep a single extreme day from making a full calendar indistinguishable.
        return active[(int) Math.ceil(active.length * 0.95) - 1];
    }

    static int level(long value, long reference) {
        if (value <= 0 || reference <= 0) return 0;
        double share = (double) value / reference;
        if (share >= 0.80) return 6;
        if (share >= 0.58) return 5;
        if (share >= 0.38) return 4;
        if (share >= 0.22) return 3;
        if (share >= 0.10) return 2;
        return 1;
    }
}