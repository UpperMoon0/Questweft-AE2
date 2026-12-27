package dev.nstut.questweft.ae2;

/** Match registry item identity, independent of a cell's contents and upgrades. */
final class CellTotals<T> {
    private final T requested;
    private long installed, used, capacity;

    CellTotals(T requested) {
        this.requested = requested;
    }

    void include(T type, long bytes, long occupied) {
        if (requested != null && type != requested) return;
        installed++;
        capacity = TickSamples.add(capacity, bytes);
        used = TickSamples.add(used, occupied);
    }

    long read(String metric) {
        switch (metric) {
            case "cells": return installed;
            case "cell_capacity": return capacity;
            case "cell_used": return used;
            case "cell_percent": return TickSamples.percent(used, capacity);
            default: return -1;
        }
    }
}
