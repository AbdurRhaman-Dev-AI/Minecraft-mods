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
 * Loads the untouched triangle mesh data extracted from ricardo_milos_de_gachimuchi.glb
 * (6 sub-meshes, 20,347 triangles, zero mesh distortion).
 */
public final class RicardoModelData {

    private static final ResourceLocation MESH_LOC = ResourceLocation.fromNamespaceAndPath(
            GodTrades5050.MODID, "models/entity/ricardo_mesh.bin"
    );

    public record MeshPart(int materialIndex, float[] vertices, int[] indices) {
        // vertices layout: 8 floats per vertex [x, y, z, nx, ny, nz, u, v]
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
            int numParts = in.readInt();
            List<MeshPart> parts = new ArrayList<>(numParts);
            for (int p = 0; p < numParts; p++) {
                int matIdx = in.readInt();
                int numVerts = in.readInt();
                float[] verts = new float[numVerts * 8];
                for (int v = 0; v < verts.length; v++) {
                    verts[v] = in.readFloat();
                }
                int numIndices = in.readInt();
                int[] indices = new int[numIndices];
                for (int i = 0; i < numIndices; i++) {
                    indices[i] = in.readInt();
                }
                parts.add(new MeshPart(matIdx, verts, indices));
            }
            return List.copyOf(parts);
        } catch (IOException e) {
            return List.of();
        }
    }
}
