package com.abdur.godtrades5050.client;

import com.abdur.godtrades5050.GodTrades5050;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Loads and interpolates the Mixamo dance keyframe animations (Dancing_Twerk & Hip_Hop_Dancing)
 * mapped onto Ricardo's untouched 10-bone rig.
 */
public final class RicardoDanceData {

    private static final ResourceLocation DANCE_LOC = ResourceLocation.fromNamespaceAndPath(
            GodTrades5050.MODID, "models/entity/ricardo_dances.bin"
    );

    public static final int Q_TORSO = 0;
    public static final int Q_HEAD = 1;
    public static final int Q_L_ARM = 2;
    public static final int Q_L_ELB = 3;
    public static final int Q_R_ARM = 4;
    public static final int Q_R_ELB = 5;
    public static final int Q_L_HIP = 6;
    public static final int Q_L_KNEE = 7;
    public static final int Q_R_HIP = 8;
    public static final int Q_R_KNEE = 9;
    public static final int Q_HIP_ROOT = 10;
    public static final int QUAT_COUNT = 11;

    public record DanceClip(float fps, int frameCount, float[] rootPos, float[] quats) {
        public float durationSec() {
            return Math.max(0.1F, (frameCount - 1) / fps);
        }
    }

    public static final class SampledPose {
        public float pelvisX;
        public float pelvisY;
        public float pelvisZ;
        public final Quaternionf[] quats = new Quaternionf[QUAT_COUNT];

        public SampledPose() {
            for (int i = 0; i < QUAT_COUNT; i++) {
                quats[i] = new Quaternionf();
            }
        }
    }

    private static volatile List<DanceClip> cachedClips;

    private RicardoDanceData() {
    }

    public static List<DanceClip> getClips() {
        List<DanceClip> current = cachedClips;
        if (current != null) {
            return current;
        }
        synchronized (RicardoDanceData.class) {
            if (cachedClips != null) {
                return cachedClips;
            }
            cachedClips = loadFromResources();
            return cachedClips;
        }
    }

    public static void sampleMedley(float timeSec, SampledPose out, SampledPose scratch) {
        List<DanceClip> clips = getClips();
        if (clips.isEmpty()) {
            out.pelvisX = 0.0F;
            out.pelvisY = 0.0F;
            out.pelvisZ = 0.0F;
            for (int i = 0; i < QUAT_COUNT; i++) {
                out.quats[i].identity();
            }
            return;
        }
        if (clips.size() == 1) {
            sampleClip(clips.get(0), timeSec, out);
            return;
        }

        // Play each Mixamo dance clip in full, crossfading smoothly over 1.25s between clips
        DanceClip c0 = clips.get(0);
        DanceClip c1 = clips.get(1);
        float d0 = c0.durationSec();
        float d1 = c1.durationSec();
        float total = d0 + d1;
        float t = ((timeSec % total) + total) % total;

        float fade = 1.25F;
        if (t < d0 - fade) {
            sampleClip(c0, t, out);
        } else if (t < d0) {
            float alpha = smootherstep01((t - (d0 - fade)) / fade);
            sampleClip(c0, t, out);
            sampleClip(c1, t - (d0 - fade), scratch);
            lerpPose(out, scratch, alpha, out);
        } else if (t < total - fade) {
            sampleClip(c1, t - d0, out);
        } else {
            float alpha = smootherstep01((t - (total - fade)) / fade);
            sampleClip(c1, t - d0, out);
            sampleClip(c0, t - (total - fade), scratch);
            lerpPose(out, scratch, alpha, out);
        }
    }

    private static void sampleClip(DanceClip clip, float sec, SampledPose out) {
        float dur = clip.durationSec();
        float wrapped = ((sec % dur) + dur) % dur;
        float f = wrapped * clip.fps();
        int f0 = Math.min(clip.frameCount() - 1, Math.max(0, (int) f));
        int f1 = (f0 + 1) % clip.frameCount();
        float alpha = f - (int) f;

        int r0 = f0 * 3;
        int r1 = f1 * 3;
        out.pelvisX = Mth.lerp(alpha, clip.rootPos()[r0], clip.rootPos()[r1]);
        out.pelvisY = Mth.lerp(alpha, clip.rootPos()[r0 + 1], clip.rootPos()[r1 + 1]);
        out.pelvisZ = Mth.lerp(alpha, clip.rootPos()[r0 + 2], clip.rootPos()[r1 + 2]);

        int qStride = QUAT_COUNT * 4;
        int qb0 = f0 * qStride;
        int qb1 = f1 * qStride;
        float[] qArr = clip.quats();
        Quaternionf qTmp = new Quaternionf();
        for (int i = 0; i < QUAT_COUNT; i++) {
            int i0 = qb0 + i * 4;
            int i1 = qb1 + i * 4;
            out.quats[i].set(qArr[i0], qArr[i0 + 1], qArr[i0 + 2], qArr[i0 + 3]);
            qTmp.set(qArr[i1], qArr[i1 + 1], qArr[i1 + 2], qArr[i1 + 3]);
            out.quats[i].slerp(qTmp, alpha);
        }
    }

    private static void lerpPose(SampledPose a, SampledPose b, float t, SampledPose out) {
        out.pelvisX = Mth.lerp(t, a.pelvisX, b.pelvisX);
        out.pelvisY = Mth.lerp(t, a.pelvisY, b.pelvisY);
        out.pelvisZ = Mth.lerp(t, a.pelvisZ, b.pelvisZ);
        for (int i = 0; i < QUAT_COUNT; i++) {
            out.quats[i].set(a.quats[i]).slerp(b.quats[i], t);
        }
    }

    private static float smootherstep01(float x) {
        float t = Mth.clamp(x, 0.0F, 1.0F);
        return t * t * t * (t * (t * 6.0F - 15.0F) + 10.0F);
    }

    private static List<DanceClip> loadFromResources() {
        Optional<Resource> res = Minecraft.getInstance().getResourceManager().getResource(DANCE_LOC);
        if (res.isEmpty()) {
            return List.of();
        }
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(res.get().open()))) {
            int numClips = in.readInt();
            List<DanceClip> clips = new ArrayList<>(numClips);
            for (int c = 0; c < numClips; c++) {
                float fps = in.readFloat();
                int frameCount = in.readInt();
                float[] rootPos = new float[frameCount * 3];
                float[] quats = new float[frameCount * QUAT_COUNT * 4];
                for (int f = 0; f < frameCount; f++) {
                    int rb = f * 3;
                    rootPos[rb] = in.readFloat();
                    rootPos[rb + 1] = in.readFloat();
                    rootPos[rb + 2] = in.readFloat();
                    int qb = f * QUAT_COUNT * 4;
                    for (int k = 0; k < QUAT_COUNT * 4; k++) {
                        quats[qb + k] = in.readFloat();
                    }
                }
                clips.add(new DanceClip(fps, frameCount, rootPos, quats));
            }
            return List.copyOf(clips);
        } catch (IOException e) {
            return List.of();
        }
    }
}
