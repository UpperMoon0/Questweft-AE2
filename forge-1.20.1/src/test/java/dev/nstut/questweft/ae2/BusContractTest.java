package dev.nstut.questweft.ae2;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import static org.junit.jupiter.api.Assertions.*;

class BusContractTest {
    private List<String> insertions(String strategy, String owner) throws IOException {
        var type = new ClassNode();
        var path = "/appeng/parts/automation/Storage" + strategy + "Strategy.class";
        try (var in = getClass().getResourceAsStream(path)) {
            assertNotNull(in);
            new ClassReader(in).accept(type, ClassReader.SKIP_FRAMES);
        }
        var method = type.methods.stream().filter(m -> m.name.equals("transfer")).findFirst().orElseThrow();
        var actions = new ArrayList<String>();
        String action = "";
        for (var instruction : method.instructions) {
            if (instruction instanceof FieldInsnNode field && field.owner.equals("appeng/api/config/Actionable")) {
                action = field.name;
            }
            if (instruction instanceof MethodInsnNode call && call.owner.equals(owner) && call.name.equals("insert")) {
                actions.add(action);
                action = "";
            }
        }
        return actions;
    }

    @Test void importReportsOnlyTheSecondNetworkInsertion() throws IOException {
        assertEquals(List.of("SIMULATE", "MODULATE"), insertions("Import", "appeng/api/storage/MEStorage"));
    }

    @Test void exportDistinguishesCapacityProbeFromCommit() throws IOException {
        assertEquals(List.of("SIMULATE", "MODULATE"), insertions("Export", "appeng/parts/automation/HandlerStrategy"));
    }
}
