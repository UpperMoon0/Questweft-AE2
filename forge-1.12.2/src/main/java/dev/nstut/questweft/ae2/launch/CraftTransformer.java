package dev.nstut.questweft.ae2.launch;

import net.minecraft.launchwrapper.IClassTransformer;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

/** Patch only the verified upstream method shape. Unknown revisions remain untouched. */
public final class CraftTransformer implements IClassTransformer, Opcodes {
    static final String TARGET = "appeng.tile.crafting.TileMolecularAssembler";
    static final String HOOK = "dev/nstut/questweft/ae2/CraftCredit";
    private static final String STACK = "Lnet/minecraft/item/ItemStack;";

    @Override public byte[] transform(String name, String mapped, byte[] original) {
        if (original != null && ("appeng.parts.automation.PartImportBus".equals(mapped)
                || "appeng.fluids.parts.PartFluidImportBus".equals(mapped)
                || "appeng.fluids.parts.PartFluidExportBus".equals(mapped)
                || "appeng.parts.automation.PartExportBus".equals(mapped))) {
            return traffic(original, mapped.endsWith("ImportBus"), mapped.startsWith("appeng.fluids."));
        }
        if (original != null && "appeng.me.cluster.implementations.CraftingCPUCluster".equals(mapped))
            return cpu(original);
        if (original == null || !TARGET.equals(mapped)) return original;
        ClassNode owner = new ClassNode();
        new ClassReader(original).accept(owner, 0);
        for (MethodNode method : owner.methods) {
            if (!method.name.equals("tickingRequest")) continue;
            if (!install(owner, method)) return original;
            ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
            owner.accept(writer);
            return writer.toByteArray();
        }
        return original;
    }

    private boolean install(ClassNode owner, MethodNode method) {
        String plan = "Lappeng/api/networking/crafting/ICraftingPatternDetails;";
        String inventory = "Lnet/minecraft/inventory/InventoryCrafting;";
        String capture = "L" + HOOK + ";";
        if (owner.fields.stream().noneMatch(f -> "myPlan".equals(f.name) && plan.equals(f.desc))
                || owner.fields.stream().noneMatch(f -> "craftingInv".equals(f.name) && inventory.equals(f.desc))
                || owner.fields.stream().noneMatch(f -> "forcePlan".equals(f.name) && "Z".equals(f.desc))
                || owner.fields.stream().anyMatch(f -> "questweft$craft".equals(f.name))) return false;
        MethodInsnNode event = null, commit = null;
        boolean remainder = false;
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode)instruction;
            if (call.owner.equals(HOOK)) return false;
            if (call.owner.equals("net/minecraftforge/fml/common/FMLCommonHandler") && call.name.equals("firePlayerCraftingEvent")) {
                if (event != null) return false;
                event = call;
            }
            if (event != null && call.name.equals("setStackInSlot")) remainder = true;
            if (call.owner.equals("appeng/util/item/AEItemStack") && call.name.equals("fromItemStack")
                    && call.desc.equals("(" + STACK + ")Lappeng/util/item/AEItemStack;")) {
                if (!remainder || commit != null) return false;
                commit = call;
            }
        }
        if (event == null || commit == null) return false;
        // Store a transient snapshot on this assembler. The successful path can clear myPlan.
        owner.fields.add(new FieldNode(ACC_PRIVATE | ACC_TRANSIENT, "questweft$craft", capture, null, null));
        InsnList before = new InsnList();
        before.add(new VarInsnNode(ALOAD, 0));
        before.add(new VarInsnNode(ALOAD, 0));
        before.add(new FieldInsnNode(GETFIELD, owner.name, "myPlan", plan));
        before.add(new VarInsnNode(ALOAD, 0));
        before.add(new FieldInsnNode(GETFIELD, owner.name, "craftingInv", inventory));
        before.add(new VarInsnNode(ALOAD, 0));
        before.add(new FieldInsnNode(GETFIELD, owner.name, "forcePlan", "Z"));
        before.add(new MethodInsnNode(INVOKESTATIC, HOOK, "capture", "(" + plan + inventory + "Z)" + capture, false));
        before.add(new FieldInsnNode(PUTFIELD, owner.name, "questweft$craft", capture));
        method.instructions.insertBefore(event, before);

        InsnList after = new InsnList();
        after.add(new InsnNode(DUP));
        after.add(new VarInsnNode(ALOAD, 0));
        after.add(new VarInsnNode(ALOAD, 0));
        after.add(new FieldInsnNode(GETFIELD, owner.name, "questweft$craft", capture));
        after.add(new VarInsnNode(ALOAD, 0));
        after.add(new InsnNode(ACONST_NULL));
        after.add(new FieldInsnNode(PUTFIELD, owner.name, "questweft$craft", capture));
        after.add(new MethodInsnNode(INVOKESTATIC, HOOK, "finish",
                "(" + STACK + "Lnet/minecraft/tileentity/TileEntity;" + capture + ")V", false));
        method.instructions.insertBefore(commit, after);
        return true;
    }

    private static byte[] traffic(byte[] original, boolean inbound, boolean fluid) {
        ClassNode owner = new ClassNode();
        new ClassReader(original).accept(owner, 0);
        String hook = "dev/nstut/questweft/ae2/Traffic";
        java.util.Set<String> installed = new java.util.HashSet<>();
        for (MethodNode method : owner.methods) {
            if (!method.name.equals(fluid ? "doBusWork" : inbound ? "importStuff" : "pushItemIntoTarget")) continue;
            for (AbstractInsnNode insn : method.instructions.toArray()) {
                if (!(insn instanceof MethodInsnNode)) continue;
                MethodInsnNode call = (MethodInsnNode)insn;
                if (call.owner.equals(hook)) return original;
                String target = "L" + call.owner + ";" + call.name + call.desc;
                String name;
                if (fluid && !inbound && target.equals("Lnet/minecraftforge/fluids/capability/IFluidHandler;fill(Lnet/minecraftforge/fluids/FluidStack;Z)I")) name = "deliverFluid";
                else if (inbound && target.equals("Lappeng/util/Platform;poweredInsert(Lappeng/api/networking/energy/IEnergySource;Lappeng/api/storage/IMEInventory;Lappeng/api/storage/data/IAEStack;Lappeng/api/networking/security/IActionSource;)Lappeng/api/storage/data/IAEStack;")) name = "powered";
                else if (inbound && target.equals("Lappeng/api/storage/IMEMonitor;injectItems(Lappeng/api/storage/data/IAEStack;Lappeng/api/config/Actionable;Lappeng/api/networking/security/IActionSource;)Lappeng/api/storage/data/IAEStack;")) name = fluid ? "acceptFluid" : "retry";
                else if (!inbound && target.equals("Lappeng/util/InventoryAdaptor;addItems(Lnet/minecraft/item/ItemStack;)Lnet/minecraft/item/ItemStack;")) name = "deliver";
                else continue;
                if (!installed.add(name)) return original;
                String receiver = call.getOpcode() == INVOKESTATIC ? "" : "L" + call.owner + ";";
                String signature = "(" + receiver + call.desc.substring(1).replace(")", "Lappeng/parts/AEBasePart;)");
                method.instructions.insertBefore(insn, new VarInsnNode(ALOAD, 0));
                method.instructions.set(insn, new MethodInsnNode(INVOKESTATIC, hook, name, signature, false));
            }
        }
        if (installed.size() != (inbound && !fluid ? 2 : 1)) return original;
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        owner.accept(writer);
        return writer.toByteArray();
    }

    private static byte[] cpu(byte[] original) {
        ClassNode owner = new ClassNode();
        new ClassReader(original).accept(owner, 0);
        String output = "Lappeng/api/storage/data/IAEItemStack;";
        boolean hasOutput = false, hasState = false;
        for (FieldNode field : owner.fields) {
            if ("finalOutput".equals(field.name) && output.equals(field.desc)) hasOutput = true;
            if ("isComplete".equals(field.name) && "Z".equals(field.desc)) hasState = true;
        }
        if (!hasOutput || !hasState) return original;
        for (MethodNode method : owner.methods) {
            if (!"completeJob".equals(method.name) || !"()V".equals(method.desc)) continue;
            MethodInsnNode match = null;
            for (AbstractInsnNode insn : method.instructions.toArray()) {
                if (insn.getOpcode() != INVOKEVIRTUAL) continue;
                MethodInsnNode call = (MethodInsnNode) insn;
                if (!"appeng/crafting/CraftingLink".equals(call.owner) || !"markDone".equals(call.name)
                        || !"()V".equals(call.desc)) continue;
                if (match != null) return original;
                match = call;
            }
            if (match == null) return original;
            InsnList args = new InsnList();
            args.add(new VarInsnNode(ALOAD, 0));
            args.add(new VarInsnNode(ALOAD, 0));
            args.add(new FieldInsnNode(GETFIELD, owner.name, "finalOutput", output));
            args.add(new VarInsnNode(ALOAD, 0));
            args.add(new FieldInsnNode(GETFIELD, owner.name, "isComplete", "Z"));
            method.instructions.insertBefore(match, args);
            method.instructions.set(match, new MethodInsnNode(INVOKESTATIC, "dev/nstut/questweft/ae2/CpuCredit",
                    "commit", "(Lappeng/crafting/CraftingLink;L" + owner.name + ";" + output + "Z)V", false));
            ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
            owner.accept(writer);
            return writer.toByteArray();
        }
        return original;
    }
}
