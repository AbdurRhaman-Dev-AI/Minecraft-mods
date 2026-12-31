package com.abdur.necromancy.ending;

import com.abdur.necromancy.registry.ModAncient;
import com.abdur.necromancy.registry.ModBosses;
import com.abdur.necromancy.registry.ModDemon;
import com.abdur.necromancy.registry.ModVoid;
import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;

/** The four relics, one to a pedestal. */
public enum Relic implements StringRepresentable {
    CROWN(() -> ModBosses.ETERNAL_FROST_CROWN.get()),
    KATANA(() -> ModDemon.INFERNAL_KATANA.get()),
    HEART(() -> ModAncient.HEART_OF_NATURE.get()),
    CORE(() -> ModVoid.VOID_CORE.get());

    private final Supplier<Item> item;

    Relic(Supplier<Item> item) {
        this.item = item;
    }

    public Item item() {
        return item.get();
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
