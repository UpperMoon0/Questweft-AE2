package dev.nstut.questweft.ae2;

import java.io.IOException;
import java.util.ArrayList;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;

import static org.junit.jupiter.api.Assertions.*;

class AssemblerContractTest {
    @Test void boundAssemblerCommitsRemaindersBeforeReporting() throws IOException {
        var owner = new ClassNode();
        try (var in = getClass().getResourceAsStream("/appeng/blockentity/crafting/MolecularAssemblerBlockEntity.class")) {
            assertNotNull(in);
            new ClassReader(in).accept(owner, ClassReader.SKIP_FRAMES);
        }
        var tick = owner.methods.stream().filter(m -> m.name.equals("tickingRequest")).findFirst().orElseThrow();
        var events = new ArrayList<String>();
        for (var instruction : tick.instructions) {
            if (!(instruction instanceof MethodInsnNode call)) continue;
            if (call.owner.equals("appeng/crafting/CraftingEvent") && call.name.equals("fireAutoCraftingEvent"))
                events.add("capture");
            if (call.name.equals("setItemDirect")) events.add("remainder");
            if (call.owner.equals("appeng/api/stacks/AEItemKey") && call.name.equals("of")
                    && call.desc.equals("(Lnet/minecraft/world/item/ItemStack;)Lappeng/api/stacks/AEItemKey;"))
                events.add("commit");
        }
        assertEquals(java.util.List.of("capture", "remainder", "remainder", "commit"), events);
    }
}
