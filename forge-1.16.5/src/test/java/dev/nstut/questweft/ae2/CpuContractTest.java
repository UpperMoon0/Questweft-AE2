package dev.nstut.questweft.ae2;

import java.io.InputStream;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

public class CpuContractTest {
    private static final String OWNER = "appeng/me/cluster/implementations/CraftingCPUCluster";

    private ClassNode cluster() throws Exception {
        ClassNode owner = new ClassNode();
        try (InputStream stream = getClass().getResourceAsStream("/" + OWNER + ".class")) {
            assertNotNull(stream);
            new ClassReader(stream).accept(owner, ClassReader.SKIP_FRAMES);
        }
        return owner;
    }

    @Test public void terminalDeliveriesFollowFinalOutputDecrement() throws Exception {
        // Verify both branches that can synchronously complete a request in AE2 8.4.7.
        StringBuilder events = new StringBuilder();
        for (MethodNode method : cluster().methods) {
            if (!method.name.equals("injectItems")) continue;
            boolean remaining = false;
            for (AbstractInsnNode insn : method.instructions.toArray()) {
                if (insn instanceof FieldInsnNode)
                    remaining = ((FieldInsnNode)insn).name.equals("finalOutput");
                if (!(insn instanceof MethodInsnNode)) continue;
                MethodInsnNode call = (MethodInsnNode)insn;
                if (remaining && call.name.equals("decStackSize")) events.append("decrement ");
                if (call.owner.equals("appeng/crafting/CraftingLink") && call.name.equals("injectItems"))
                    events.append("offer ");
                if (call.owner.equals(OWNER) && call.name.equals("completeJob")) events.append("complete ");
            }
        }
        assertEquals("offer offer decrement offer complete decrement offer complete ", events.toString());
    }

    @Test public void planAndRootExistBeforeSuccessfulReturns() throws Exception {
        ClassNode owner = cluster();
        assertTrue(owner.fields.stream().anyMatch(f -> f.name.equals("tasks") && f.desc.equals("Ljava/util/Map;")));
        StringBuilder events = new StringBuilder();
        for (MethodNode method : owner.methods) {
            if (!method.name.equals("submitJob")) continue;
            for (AbstractInsnNode insn : method.instructions.toArray()) {
                if (insn instanceof MethodInsnNode && ((MethodInsnNode)insn).name.equals("setJob"))
                    events.append("plan ");
                if (insn.getOpcode() == org.objectweb.asm.Opcodes.PUTFIELD
                        && ((FieldInsnNode)insn).name.equals("finalOutput")) events.append("root ");
                if (insn.getOpcode() == org.objectweb.asm.Opcodes.ARETURN) events.append("exit ");
            }
        }
        assertEquals("exit exit exit plan root exit exit exit ", events.toString());
    }

    @Test public void onlyTerminalMethodMarksTheLinkDone() throws Exception {
        ClassNode owner = cluster();
        int terminal = 0;
        int cancellation = 0;
        for (MethodNode method : owner.methods) {
            for (AbstractInsnNode insn : method.instructions.toArray()) {
                if (!(insn instanceof MethodInsnNode)) continue;
                MethodInsnNode call = (MethodInsnNode)insn;
                if (call.name.equals("cancel") && call.owner.endsWith("CraftingLink")) cancellation++;
                if (!call.name.equals("markDone")) continue;
                assertEquals("appeng/crafting/CraftingLink", call.owner);
                assertEquals("completeJob", method.name);
                assertEquals("()V", method.desc);
                terminal++;
            }
        }
        assertEquals(1, terminal);
        assertTrue(cancellation > 0);
    }

}
