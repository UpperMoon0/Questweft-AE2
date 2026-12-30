package dev.nstut.questweft.ae2;

import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.stacks.KeyCounter;
import appeng.blockentity.crafting.CraftingBlockEntity;
import appeng.api.networking.crafting.ICraftingLink;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import java.lang.ref.WeakReference;

/** A synchronous push must reach an assembler, then both parties must accept it. */
public final class Dispatch {
    private static final ThreadLocal<Dispatch> ACTIVE = new ThreadLocal<>();
    private final WeakReference<CraftingCPUCluster> cluster;
    private final WeakReference<CraftingBlockEntity> machine;
    private final WeakReference<ICraftingLink> link;
    private final WeakReference<IPatternDetails> pattern;
    private boolean accepted;
    private boolean claimed;

    private Dispatch(CraftingCPUCluster cpu, ICraftingLink job, IPatternDetails plan) {
        cluster = new WeakReference<>(cpu);
        machine = new WeakReference<>(cpu.getSrc() != null && cpu.getSrc().machine().orElse(null)
                instanceof CraftingBlockEntity block ? block : null);
        link = new WeakReference<>(job);
        pattern = new WeakReference<>(plan);
    }

    public static boolean push(CraftingCPUCluster cpu, ICraftingLink job, ICraftingProvider provider,
                               IPatternDetails plan, KeyCounter[] inputs) {
        var previous = ACTIVE.get();
        var dispatch = new Dispatch(cpu, job, plan);
        ACTIVE.set(dispatch);
        try {
            dispatch.accepted = provider.pushPattern(plan, inputs);
            return dispatch.accepted;
        } finally {
            if (previous == null) ACTIVE.remove();
            else ACTIVE.set(previous);
        }
    }

    public static Dispatch claim(IPatternDetails plan) {
        var current = ACTIVE.get();
        if (current == null || current.claimed || current.pattern.get() != plan) return null;
        current.claimed = true;
        return current;
    }

    public CraftingBlockEntity source(IPatternDetails plan) {
        var cpu = cluster.get();
        var block = machine.get();
        var job = link.get();
        if (!accepted || plan == null || pattern.get() != plan || cpu == null || cpu.isDestroyed()
                || !cpu.isActive() || !cpu.isBusy() || block == null || block.isRemoved() || block.getCluster() != cpu
                || cpu.getSrc() == null || cpu.getSrc().machine().orElse(null) != block
                || job == null || cpu.craftingLogic.getLastLink() != job || job.isCanceled() || job.isDone()) return null;
        return block;
    }
}
