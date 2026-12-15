package com.abdur.necromancy.client;

import com.abdur.necromancy.NecromancyMod;
import net.minecraft.resources.ResourceLocation;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.InputStream;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Loads baked animated 3D Hell Wolf meshes (magic -5: header, shared UVs, triangles,
 * pre-filtered emissive triangle indices, and N morph frames of positions + normals).
 */
public final class HellWolfModelData {

    private static final int MAGIC_ANIMATED = -5;
    private static final Map<String, AnimatedMesh> CACHE = new ConcurrentHashMap<>();

    public record AnimatedMesh(
            int vertexCount,
            int triangleCount,
            int emissiveTriangleCount,
            int frameCount,
            float[] u,
            float[] v,
            int[] indices,
            int[] emissiveIndices,
            float[][] posX,
            float[][] posY,
            float[][] posZ,
            float[][] normX,
            float[][] normY,
            float[][] normZ
    ) {
    }

    private HellWolfModelData() {
    }

    public static AnimatedMesh get(String resourcePath) {
        return CACHE.computeIfAbsent(resourcePath, HellWolfModelData::load);
    }

    private static AnimatedMesh load(String resourcePath) {
        ResourceLocation rl = ResourceLocation.fromNamespaceAndPath(NecromancyMod.MODID, resourcePath);
        String fullPath = "/assets/" + rl.getNamespace() + "/" + rl.getPath();
        try (InputStream raw = HellWolfModelData.class.getResourceAsStream(fullPath)) {
            if (raw == null) {
                throw new IllegalStateException("Missing animated entity mesh: " + fullPath);
            }
            try (DataInputStream in = new DataInputStream(new BufferedInputStream(raw, 65536))) {
                int magic = in.readInt();
                if (magic != MAGIC_ANIMATED) {
                    throw new IllegalStateException("Unsupported Hell Wolf mesh magic " + magic + " in " + fullPath);
                }
                int vCount = in.readInt();
                int tCount = in.readInt();
                int emTriCount = in.readInt();
                int fCount = in.readInt();

                float[] u = new float[vCount];
                float[] v = new float[vCount];
                for (int i = 0; i < vCount; i++) {
                    u[i] = in.readFloat();
                    v[i] = in.readFloat();
                }

                int[] indices = new int[tCount * 3];
                for (int i = 0; i < indices.length; i++) {
                    indices[i] = in.readInt();
                }

                int[] emissiveIndices = new int[emTriCount * 3];
                for (int i = 0; i < emissiveIndices.length; i++) {
                    emissiveIndices[i] = in.readInt();
                }

                float[][] posX = new float[fCount][vCount];
                float[][] posY = new float[fCount][vCount];
                float[][] posZ = new float[fCount][vCount];
                float[][] normX = new float[fCount][vCount];
                float[][] normY = new float[fCount][vCount];
                float[][] normZ = new float[fCount][vCount];

                for (int f = 0; f < fCount; f++) {
                    for (int i = 0; i < vCount; i++) {
                        posX[f][i] = in.readFloat();
                        posY[f][i] = in.readFloat();
                        posZ[f][i] = in.readFloat();
                        normX[f][i] = in.readFloat();
                        normY[f][i] = in.readFloat();
                        normZ[f][i] = in.readFloat();
                    }
                }
                return new AnimatedMesh(
                        vCount, tCount, emTriCount, fCount,
                        u, v, indices, emissiveIndices,
                        posX, posY, posZ, normX, normY, normZ
                );
            }
        } catch (Exception e) {
            throw new IllegalStateException("Failed to load Hell Wolf mesh " + fullPath, e);
        }
    }
}
