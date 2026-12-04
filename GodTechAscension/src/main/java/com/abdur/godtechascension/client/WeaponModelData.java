package com.abdur.godtechascension.client;

import com.abdur.godtechascension.GodTechAscension;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.InputStream;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Loads baked binary 3D triangle meshes converted from the uploaded weapon/tool GLB models.
 */
public final class WeaponModelData {

    private static final Logger LOGGER = LoggerFactory.getLogger(WeaponModelData.class);
    private static final int MAGIC_HEADER = -3;
    private static final Map<String, BakedMesh> CACHE = new ConcurrentHashMap<>();

    public record BakedMesh(
            int vertexCount,
            int triangleCount,
            float[] posX,
            float[] posY,
            float[] posZ,
            float[] normX,
            float[] normY,
            float[] normZ,
            float[] u,
            float[] v,
            int[] indices,
            float midX,
            float midY,
            float midZ
    ) {
    }

    private WeaponModelData() {
    }

    public static BakedMesh get(String resourcePath) {
        return CACHE.computeIfAbsent(resourcePath, WeaponModelData::load);
    }

    private static BakedMesh load(String resourcePath) {
        ResourceLocation loc = ResourceLocation.fromNamespaceAndPath(GodTechAscension.MODID, resourcePath);
        String cpPath = "assets/" + loc.getNamespace() + "/" + loc.getPath();
        try (InputStream raw = GodTechAscension.class.getClassLoader().getResourceAsStream(cpPath)) {
            if (raw == null) {
                LOGGER.warn("Missing 3D weapon mesh {}", cpPath);
                return null;
            }
            DataInputStream dis = new DataInputStream(new BufferedInputStream(raw));
            int magic = dis.readInt();
            if (magic != MAGIC_HEADER) {
                LOGGER.warn("Invalid weapon mesh header {} in {}", magic, cpPath);
                return null;
            }
            int vCount = dis.readInt();
            int tCount = dis.readInt();
            float[] px = new float[vCount];
            float[] py = new float[vCount];
            float[] pz = new float[vCount];
            float[] nx = new float[vCount];
            float[] ny = new float[vCount];
            float[] nz = new float[vCount];
            float[] uu = new float[vCount];
            float[] vv = new float[vCount];
            float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE, minZ = Float.MAX_VALUE;
            float maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE, maxZ = -Float.MAX_VALUE;
            for (int i = 0; i < vCount; i++) {
                float x = dis.readFloat();
                float y = dis.readFloat();
                float z = dis.readFloat();
                px[i] = x;
                py[i] = y;
                pz[i] = z;
                nx[i] = dis.readFloat();
                ny[i] = dis.readFloat();
                nz[i] = dis.readFloat();
                uu[i] = dis.readFloat();
                vv[i] = dis.readFloat();
                if (x < minX) minX = x;
                if (y < minY) minY = y;
                if (z < minZ) minZ = z;
                if (x > maxX) maxX = x;
                if (y > maxY) maxY = y;
                if (z > maxZ) maxZ = z;
            }
            int idxLen = tCount * 3;
            int[] idx = new int[idxLen];
            for (int i = 0; i < idxLen; i++) {
                idx[i] = dis.readInt();
            }
            return new BakedMesh(
                    vCount, tCount, px, py, pz, nx, ny, nz, uu, vv, idx,
                    0.5F * (minX + maxX), 0.5F * (minY + maxY), 0.5F * (minZ + maxZ)
            );
        } catch (Exception ex) {
            LOGGER.error("Failed loading 3D weapon mesh {}", cpPath, ex);
            return null;
        }
    }
}
