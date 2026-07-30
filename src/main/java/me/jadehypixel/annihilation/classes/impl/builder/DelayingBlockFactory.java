package me.jadehypixel.annihilation.classes.impl.builder;

import me.jadehypixel.annihilation.classes.item.ClassItemDefinition;
import me.jadehypixel.annihilation.classes.item.ClassItemFactory;
import me.jadehypixel.annihilation.classes.item.ClassItemPolicy;
import me.jadehypixel.annihilation.classes.item.ItemHand;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Canonical item definition shared by Builder drops and the Weapons shop. */
public final class DelayingBlockFactory {
    private static final ClassItemDefinition DEFINITION =
            new ClassItemDefinition(
                    BuilderClass.DELAYING_BLOCK,
                    "minecraft:sea_lantern",
                    1,
                    "Delaying Block",
                    List.of(
                            "Enemies breaking blocks within 5 blocks receive Mining Fatigue II.",
                            "Cannot be placed within 7 blocks of another Delaying Block."),
                    Map.of("minecraft:unbreaking", 1),
                    true,
                    Optional.empty(),
                    new ClassItemPolicy(
                            false,
                            true,
                            false,
                            Set.of(ItemHand.MAIN_HAND)));

    private DelayingBlockFactory() {
    }

    public static ClassItemDefinition definition() {
        return DEFINITION;
    }

    public static ItemStack create(ClassItemFactory items) {
        return items.create(DEFINITION);
    }
}
