package dev.nstut.questweft.ae2;

import java.io.InputStream;
import org.junit.Test;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import static org.junit.Assert.*;

public class OperationIdentityTest {
    @Test public void assemblerCallbacksReuseTheSameSnapshot() throws Exception {
        ClassNode owner = new ClassNode();
        try (InputStream in = getClass().getResourceAsStream("/dev/nstut/questweft/ae2/CraftCredit.class")) {
            new ClassReader(in).accept(owner, ClassReader.SKIP_FRAMES);
        }
        int calls = 0;
        for (MethodNode method : owner.methods) {
            if (!method.name.equals("finish")) continue;
            for (AbstractInsnNode insn : method.instructions.toArray()) {
                if (!(insn instanceof LdcInsnNode)) continue;
                Object key = ((LdcInsnNode)insn).cst;
                if (!"questweft_ae2:assembly".equals(key) && !"questweft_ae2:requested_assembly".equals(key)) continue;
                AbstractInsnNode token = insn.getNext();
                assertEquals(Opcodes.ALOAD, token.getOpcode());
                assertEquals(2, ((VarInsnNode)token).var);
                calls++;
            }
        }
        assertEquals(2, calls);
    }
}
