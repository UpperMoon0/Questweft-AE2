package dev.nstut.questweft.ae2;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.AbstractInsnNode;
import static org.junit.jupiter.api.Assertions.*;

class CraftingContractTest {
    @Test void verifyCommitSequenceInPinnedDependency() throws Exception {
        ClassNode owner = new ClassNode();
        try (InputStream in = getClass().getResourceAsStream("/appeng/tile/crafting/MolecularAssemblerTileEntity.class")) {
            assertNotNull(in);
            new ClassReader(in).accept(owner, ClassReader.SKIP_FRAMES);
        }
        List<String> events = new ArrayList<>();
        for (org.objectweb.asm.tree.MethodNode method : owner.methods) {
            if (!method.name.equals("tickingRequest")) continue;
            for (AbstractInsnNode instruction : method.instructions.toArray()) {
                if (!(instruction instanceof MethodInsnNode)) continue;
                MethodInsnNode call = (MethodInsnNode)instruction;
                if (call.owner.equals("net/minecraftforge/fml/hooks/BasicEventHooks") &&
                        call.name.equals("firePlayerCraftingEvent")) events.add("capture");
                if (call.name.equals("setStackInSlot")) events.add("remainder");
                if (call.owner.equals("appeng/util/item/AEItemStack") && call.name.equals("fromItemStack"))
                    events.add("commit");
            }
        }
        assertEquals(Arrays.asList("capture", "remainder", "commit"), events);
    }
}
