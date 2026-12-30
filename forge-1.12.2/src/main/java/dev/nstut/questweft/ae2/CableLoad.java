package dev.nstut.questweft.ae2;

/** A cable bottleneck is not a sum of free channels along a route. */
final class CableLoad {
    private long peak = -1, least = -1;
    private boolean invalid;

    void include(boolean dense, int used) {
        long free = TickSamples.free(false, dense, used);
        if (free < 0) {
            invalid = true;
            return;
        }
        peak = Math.max(peak, TickSamples.percent(used, used + free));
        least = least < 0 ? free : Math.min(least, free);
    }

    long read(boolean utilization) { return invalid ? -1 : utilization ? peak : least; }
}
