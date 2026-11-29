package com.abdur.godtrades5050.client;

import com.abdur.godtrades5050.GodTrades5050;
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
 * Loads the untouched triangle mesh + 10-bone smooth skinning weights extracted
 * from ricardo_milos_de_gachimuchi.glb (6 parts, 20,347 triangles, zero distortion).
 */
public final class RicardoModelData {

    private static final ResourceLocation MESH_LOC = ResourceLocation.fromNamespaceAndPath(
            GodTrades5050.MODID, "models/entity/ricardo_mesh.bin"
    );

    public static final int BONE_TORSO = 0;
    public static final int BONE_HEAD = 1;
    public static final int BONE_L_UPPER_ARM = 2;
    public static final int BONE_L_FOREARM = 3;
    public static final int BONE_R_UPPER_ARM = 4;
    public static final int BONE_R_FOREARM = 5;
    public static final int BONE_L_THIGH = 6;
    public static final int BONE_L_SHIN = 7;
    public static final int BONE_R_THIGH = 8;
    public static final int BONE_R_SHIN = 9;
    public static final int BONE_COUNT = 10;

    public record MeshPart(
            int materialIndex,
            int vertexCount,
            float[] vertices, // 8 floats per vertex: [x, y, z, nx, ny, nz, u, v]
            byte[] bone0,
            byte[] bone1,
            float[] weight0,
            int[] indices
    ) {
    }

    private static volatile List<MeshPart> cachedParts;

    private RicardoModelData() {
    }

    public static List<MeshPart> getParts() {
        List<MeshPart> current = cachedParts;
        if (current != null) {
            return current;
        }
        synchronized (RicardoModelData.class) {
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
            int first = in.readInt();
            boolean skinnedV2 = (first == -1);
            int numParts = skinnedV2 ? in.readInt() : first;
            List<MeshPart> parts = new ArrayList<>(numParts);

            for (int p = 0; p < numParts; p++) {
                int matIdx = in.readInt();
                int numVerts = in.readInt();
                float[] verts = new float[numVerts * 8];
                byte[] b0 = new byte[numVerts];
                byte[] b1 = new byte[numVerts];
                float[] w0 = new float[numVerts];

                for (int i = 0; i < numVerts; i++) {
                    int base = i * 8;
                    for (int k = 0; k < 8; k++) {
                        verts[base + k] = in.readFloat();
                    }
                    if (skinnedV2) {
                        b0[i] = in.readByte();
                        b1[i] = in.readByte();
                        w0[i] = in.readFloat();
                    } else {
                        w0[i] = 1.0F;
                    }
                }

                int numIndices = in.readInt();
                int[] indices = new int[numIndices];
                for (int i = 0; i < numIndices; i++) {
                    indices[i] = in.readInt();
                }
                parts.add(new MeshPart(matIdx, numVerts, verts, b0, b1, w0, indices));
            }
            return List.copyOf(parts);
        } catch (IOException e) {
            return List.of();
        }
    }
}
