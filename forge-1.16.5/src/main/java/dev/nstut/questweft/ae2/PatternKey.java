package dev.nstut.questweft.ae2;

import java.nio.charset.StandardCharsets;
import java.util.TreeSet;
import java.util.UUID;
import net.minecraft.item.ItemStack;
import net.minecraft.command.Commands;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.util.text.event.ClickEvent;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.nbt.INBT;
import net.minecraft.nbt.ListNBT;
import net.minecraft.util.ResourceLocation;

/** Encoded layout identity. Keep list order and sort compound keys, including nested inputs. */
public final class PatternKey {
    private PatternKey() {}

    static void commands(net.minecraftforge.event.RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("questweft")
                .then(Commands.literal("ae-pattern").executes(context -> {
                    ItemStack stack = context.getSource().getPlayerOrException().getMainHandItem();
                    ResourceLocation key = stack.getItem() instanceof appeng.items.misc.EncodedPatternItem
                            ? of(stack) : null;
                    if (key == null) {
                        context.getSource().sendFailure(new TranslationTextComponent("questweft_ae2.hold_pattern"));
                        return 0;
                    }
                    String value = key.toString();
                    context.getSource().sendSuccess(new StringTextComponent(value).withStyle(style ->
                            style.withClickEvent(new ClickEvent(ClickEvent.Action.COPY_TO_CLIPBOARD, value))), false);
                    return 1;
                })));
    }

    public static ResourceLocation of(ItemStack pattern) {
        if (pattern == null || !(pattern.getItem() instanceof appeng.items.misc.EncodedPatternItem)
                || !pattern.hasTag() || pattern.getTag().contains("recipe")
                || !pattern.getTag().contains("in", 9) || !pattern.getTag().contains("out", 9)) return null;
        return fromTag(pattern.getTag());
    }

    static ResourceLocation fromTag(CompoundNBT tag) {
        StringBuilder encoded = new StringBuilder();
        append(encoded, tag);
        UUID id = UUID.nameUUIDFromBytes(encoded.toString().getBytes(StandardCharsets.UTF_8));
        return new ResourceLocation("questweft_ae2", "pattern/" + id);
    }

    private static void append(StringBuilder out, INBT tag) {
        if (tag instanceof CompoundNBT) {
            CompoundNBT compound = (CompoundNBT)tag;
            out.append('{');
            for (String key : new TreeSet<>(compound.getAllKeys())) {
                out.append(key.length()).append(':').append(key);
                append(out, compound.get(key));
            }
            out.append('}');
        } else if (tag instanceof ListNBT) {
            out.append('[');
            for (INBT value : (ListNBT)tag) append(out, value);
            out.append(']');
        } else {
            String value = tag.toString();
            out.append(tag.getId()).append('/').append(value.length()).append(':').append(value);
        }
    }
}
