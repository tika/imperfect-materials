package me.swpie.impat.lab.rules;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Item counting shared by the rules. */
public final class Items {
    private Items() {
    }

    public static Map<Identifier, Long> counts(List<ItemStack> stacks) {
        Map<Identifier, Long> counts = new TreeMap<>();
        for (ItemStack stack : stacks) {
            if (!stack.isEmpty()) add(counts, id(stack), stack.getCount());
        }
        return counts;
    }

    public static void add(Map<Identifier, Long> counts, Identifier item, long amount) {
        if (counts.merge(item, amount, Long::sum) == 0) counts.remove(item);
    }

    public static String describe(Map<Identifier, Long> counts) {
        return counts.isEmpty() ? "nothing" : String.join(", ", counts.entrySet().stream()
                .map(entry -> entry.getValue() + " × " + entry.getKey()).toList());
    }

    public static Identifier id(ItemStack item) {
        return BuiltInRegistries.ITEM.getKey(item.getItem());
    }
}
