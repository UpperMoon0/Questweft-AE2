package dev.nstut.questweft.ae2.launch;

import org.junit.Test;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import java.io.InputStream;
import static org.junit.Assert.*;

public class CraftTransformerTest {
    @Test public void patchActualReleaseExactlyOnce() throws Exception {
        String name = CraftTransformer.TARGET;
        try (InputStream in = getClass().getResourceAsStream("/" + name.replace('.', '/') + ".class")) {
            assertNotNull(in);
            ClassWriter writer = new ClassWriter(0);
            new ClassReader(in).accept(writer, 0);
            byte[] original = writer.toByteArray();
            CraftTransformer transformer = new CraftTransformer();
            assertSame(original, transformer.transform(name, "other.Class", original));
            byte[] patched = transformer.transform(name, name, original);
            assertNotSame(original, patched);
            assertSame(patched, transformer.transform(name, name, patched));
            ClassNode owner = new ClassNode();
            new ClassReader(patched).accept(owner, 0);
            int reports = 0;
            for (MethodNode method : owner.methods) {
                if (!method.name.equals("tickingRequest")) continue;
                for (AbstractInsnNode instruction : method.instructions.toArray()) {
                    if (!(instruction instanceof MethodInsnNode)) continue;
                    MethodInsnNode call = (MethodInsnNode)instruction;
                    if (call.owner.equals(CraftTransformer.HOOK) && call.name.equals("finish")) reports++;
                }
                new org.objectweb.asm.tree.analysis.Analyzer<>(new org.objectweb.asm.tree.analysis.BasicVerifier())
                        .analyze(owner.name, method);
            }
            assertEquals(1, reports);
        }
    }
    @Test public void verifyBothDeviceHooksAgainstPinnedNodes() throws Exception {
        for (String suffix : new String[]{"ImportBus", "ExportBus", "FluidImportBus", "FluidExportBus"}) {
            String name = (suffix.startsWith("Fluid") ? "appeng.fluids.parts.Part" : "appeng.parts.automation.Part") + suffix;
            try (InputStream in = getClass().getResourceAsStream("/" + name.replace('.', '/') + ".class")) {
                ClassWriter writer = new ClassWriter(0);
                new ClassReader(in).accept(writer, 0);
                byte[] original = writer.toByteArray();
                CraftTransformer transformer = new CraftTransformer();
                byte[] patched = transformer.transform(name, name, original);
                assertNotSame(original, patched);
                assertSame(patched, transformer.transform(name, name, patched));
                ClassNode owner = new ClassNode();
                new ClassReader(patched).accept(owner, 0);
                for (MethodNode method : owner.methods) if (method.name.equals("doBusWork") || method.name.equals("importStuff") || method.name.equals("pushItemIntoTarget")) {
                    new org.objectweb.asm.tree.analysis.Analyzer<>(new org.objectweb.asm.tree.analysis.BasicVerifier())
                            .analyze(owner.name, method);
                }
            }
        }
    }
}
