package com.abdur.necromancy.netherend;

import net.neoforged.fml.loading.LoadingModList;

/** The mods that own the two vanilla dimensions. Safe to ask at any point of start-up. */
public final class Companions {
    /** Stellarity owns the End. */
    public static boolean stellarity() {
        return loaded("stellarity");
    }

    /** Cult of Azazel owns the Nether. */
    public static boolean azazel() {
        return loaded("netherman");
    }

    private static boolean loaded(String id) {
        return LoadingModList.get().getModFileById(id) != null;
    }

    private Companions() {
    }
}
