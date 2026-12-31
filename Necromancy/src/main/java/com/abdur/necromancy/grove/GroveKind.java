package com.abdur.necromancy.grove;

import net.minecraft.world.level.material.MapColor;

public enum GroveKind {
    AURORA("aurora", MapColor.COLOR_CYAN, 12),
    SAKURA("sakura", MapColor.COLOR_MAGENTA, 11),
    CRYSTAL("crystal", MapColor.SNOW, 13),
    ECLIPSE("eclipse", MapColor.COLOR_ORANGE, 12);

    public final String id;
    public final MapColor color;
    public final int light;

    GroveKind(String id, MapColor color, int light) {
        this.id = "grove_" + id;
        this.color = color;
        this.light = light;
    }
}
