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
        before.add(new MethodInsnNode(INVOKESTATIC, HOOK, "capture", "(" + plan + inventory + ")" + capture, false));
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
}
