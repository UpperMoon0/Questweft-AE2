package dev.nstut.questweft.ae2;

import java.io.InputStream;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.*;
import org.junit.Test;
import static org.junit.Assert.*;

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

    @Test public void legacyRewriterIsIdempotentAndVerifiable() throws Exception {
        try (InputStream stream = getClass().getResourceAsStream("/" + OWNER + ".class")) {
            byte[] input = com.google.common.io.ByteStreams.toByteArray(stream);
            String name = OWNER.replace('/', '.');
            dev.nstut.questweft.ae2.launch.CraftTransformer transformer =
                    new dev.nstut.questweft.ae2.launch.CraftTransformer();
            byte[] transformed = transformer.transform(name, name, input);
            assertNotSame(input, transformed);
            assertSame(transformed, transformer.transform(name, name, transformed));
            ClassNode owner = new ClassNode();
            new ClassReader(transformed).accept(owner, 0);
            int calls = 0;
            for (MethodNode method : owner.methods) {
                if (!method.name.equals("completeJob")) continue;
                new org.objectweb.asm.tree.analysis.Analyzer<>(new org.objectweb.asm.tree.analysis.BasicVerifier())
                        .analyze(owner.name, method);
                for (AbstractInsnNode insn : method.instructions.toArray()) {
                    if (!(insn instanceof MethodInsnNode)) continue;
                    MethodInsnNode call = (MethodInsnNode)insn;
                    if (call.owner.endsWith("/CpuCredit") && call.name.equals("commit")) calls++;
                }
            }
            assertEquals(1, calls);
        }
    }
}
