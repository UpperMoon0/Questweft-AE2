package dev.nstut.questweft.ae2;

import java.io.InputStream;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

public class PushedPlanTest {
    @Test public void pushedPlanIsSetOnDispatchAndCanClearBeforeCompletion() throws Exception {
        ClassNode owner = new ClassNode();
        try (InputStream in = getClass().getResourceAsStream("/appeng/blockentity/crafting/MolecularAssemblerBlockEntity.class")) {
            assertNotNull(in);
            new ClassReader(in).accept(owner, ClassReader.SKIP_FRAMES);
        }
        boolean dispatch = false, event = false, reset = false;
        for (MethodNode method : owner.methods) {
            for (AbstractInsnNode instruction : method.instructions.toArray()) {
                if (instruction instanceof MethodInsnNode && method.name.equals("tickingRequest")) {
                    String call = ((MethodInsnNode)instruction).name;
                    if (call.equals("firePlayerCraftingEvent") || call.equals("fireAutoCraftingEvent")) event = true;
                }
                if (instruction.getOpcode() != Opcodes.PUTFIELD) continue;
                FieldInsnNode field = (FieldInsnNode)instruction;
                if (!field.name.equals("forcePlan") || !field.desc.equals("Z")) continue;
                int value = field.getPrevious().getOpcode();
                if (method.name.equals("pushPattern") && value == Opcodes.ICONST_1) dispatch = true;
                if (method.name.equals("tickingRequest") && event && value == Opcodes.ICONST_0) reset = true;
            }
        }
        assertTrue(dispatch);
        assertTrue(reset);
    }
}
