package dev.nstut.questweft.ae2;

import java.io.InputStream;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

public class CpuContractTest {
    private static final String OWNER = "appeng/crafting/execution/CraftingCpuLogic";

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
                assertEquals("finishJob", method.name);
                assertEquals("(Z)V", method.desc);
                terminal++;
            }
        }
        assertEquals(1, terminal);
        assertTrue(cancellation > 0);
    }

    @Test void onlyFinalOutputIsOfferedToRequesterAndAcceptanceIsReturnedVerbatim() throws Exception {
        ClassNode cpu = read(OWNER);
        MethodNode insert = cpu.methods.stream().filter(m -> m.name.equals("insert")).findFirst().orElseThrow();
        boolean matchedFinal = false;
        int offers = 0;
        for (var instruction : insert.instructions) {
            if (instruction instanceof FieldInsnNode field && field.name.equals("finalOutput")) matchedFinal = true;
            if (instruction instanceof MethodInsnNode call && call.owner.equals("appeng/crafting/CraftingLink")
                    && call.name.equals("insert")) {
                assertTrue(matchedFinal);
                assertEquals("(Lappeng/api/stacks/AEKey;JLappeng/api/config/Actionable;)J", call.desc);
                offers++;
            }
        }
        assertEquals(1, offers);
        var link = read("appeng/crafting/CraftingLink");
        var route = link.methods.stream().filter(m -> m.name.equals("insert")).findFirst().orElseThrow();
        int requests = 0;
        for (var instruction : route.instructions) {
            if (instruction instanceof MethodInsnNode call && call.name.equals("insertCraftedItems")) {
                assertEquals(org.objectweb.asm.Opcodes.LRETURN, call.getNext().getOpcode());
                requests++;
            }
        }
        assertEquals(1, requests);
    }

    private ClassNode read(String owner) throws Exception {
        var node = new ClassNode();
        try (var stream = getClass().getResourceAsStream("/" + owner + ".class")) {
            assertNotNull(stream);
            new ClassReader(stream).accept(node, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        }
        return node;
    }
}
