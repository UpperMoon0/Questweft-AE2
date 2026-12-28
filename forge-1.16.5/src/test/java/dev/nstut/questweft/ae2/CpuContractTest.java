package dev.nstut.questweft.ae2;

import java.io.InputStream;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

public class CpuContractTest {
    private static final String OWNER = "appeng/me/cluster/implementations/CraftingCPUCluster";

    @Test public void onlyTerminalMethodMarksTheLinkDone() throws Exception {
        ClassNode owner = new ClassNode();
        try (InputStream stream = getClass().getResourceAsStream("/" + OWNER + ".class")) {
            assertNotNull(stream);
            new ClassReader(stream).accept(owner, ClassReader.SKIP_FRAMES);
        }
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
