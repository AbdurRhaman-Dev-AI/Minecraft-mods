package com.abdur.godtechascension.client;

import com.abdur.godtechascension.GodTechAscension;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Loads the baked dual-material animated Jetpack + Backpack mesh extracted from jetpack_pack_v1.glb.
 */
public final class JetpackModelData {

    private static final ResourceLocation MESH_LOC = ResourceLocation.fromNamespaceAndPath(
            GodTechAscension.MODID, "models/armor/jetpack_mesh.bin"
    );

    public static final int BONE_CORE = 0;
    public static final int BONE_THRUSTER_L = 1;
    public static final int BONE_THRUSTER_R = 2;
    public static final int BONE_WING_L = 3;
    public static final int BONE_WING_R = 4;
    public static final int BONE_COUNT = 5;

    public record MeshPart(
            int materialIndex,
            int vertexCount,
            float[] vertices, // 8 floats per vertex: [x, y, z, nx, ny, nz, u, v]
            byte[] boneIds,   // 1 byte per vertex: BONE_*
            int[] indices
    ) {
    }

    private static volatile List<MeshPart> cachedParts;

    private JetpackModelData() {
    }

    public static List<MeshPart> getParts() {
        List<MeshPart> current = cachedParts;
        if (current != null) {
            return current;
        }
        synchronized (JetpackModelData.class) {
            if (cachedParts != null) {
                return cachedParts;
            }
            cachedParts = loadFromResources();
            return cachedParts;
        }
    }

    private static List<MeshPart> loadFromResources() {
        Optional<Resource> res = Minecraft.getInstance().getResourceManager().getResource(MESH_LOC);
        if (res.isEmpty()) {
            return List.of();
        }
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(res.get().open()))) {
            int magic = in.readInt();
            if (magic != -2) {
                return List.of();
            }
            int numParts = in.readInt();
            List<MeshPart> parts = new ArrayList<>(numParts);
            for (int p = 0; p < numParts; p++) {
                int matIdx = in.readInt();
                int numVerts = in.readInt();
                float[] verts = new float[numVerts * 8];
                byte[] bones = new byte[numVerts];
                for (int i = 0; i < numVerts; i++) {
                    int base = i * 8;
                    for (int k = 0; k < 8; k++) {
                        verts[base + k] = in.readFloat();
                    }
                    bones[i] = in.readByte();
                }
                int numIndices = in.readInt();
                int[] indices = new int[numIndices];
                for (int i = 0; i < numIndices; i++) {
                    indices[i] = in.readInt();
                }
                parts.add(new MeshPart(matIdx, numVerts, verts, bones, indices));
            }
            return List.copyOf(parts);
        } catch (IOException e) {
            return List.of();
        }
    }
}
