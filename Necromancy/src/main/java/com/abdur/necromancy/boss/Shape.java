package com.abdur.necromancy.boss;

import java.util.List;
import net.minecraft.world.phys.Vec3;

/**
 * A flat area on the ground. The same shape draws the warning marker and decides who gets hit, so a player outside the
 * drawn lines is never hurt by it. {@code pad} is half the width of the victim.
 */
public sealed interface Shape {
    Vec3 center();

    /** No point of the shape is further from the centre than this. */
    double reach();

    boolean contains(double x, double z, double pad);

    /** Calls {@code out} for points on the border, about {@code step} blocks apart. */
    void outline(double step, Points out);

    interface Points {
        void add(double x, double z);
    }

    record Circle(Vec3 center, double radius) implements Shape {
        @Override
        public double reach() {
            return radius;
        }

        @Override
        public boolean contains(double x, double z, double pad) {
            return flat(x - center.x, z - center.z) <= radius + pad;
        }

        @Override
        public void outline(double step, Points out) {
            arc(center, radius, 0, Math.PI * 2, step, out);
        }
    }

    record Ring(Vec3 center, double inner, double outer) implements Shape {
        @Override
        public double reach() {
            return outer;
        }

        @Override
        public boolean contains(double x, double z, double pad) {
            double d = flat(x - center.x, z - center.z);
            return d <= outer + pad && d >= inner - pad;
        }

        @Override
        public void outline(double step, Points out) {
            arc(center, outer, 0, Math.PI * 2, step, out);
            if (inner > .5)
                arc(center, inner, 0, Math.PI * 2, step, out);
        }
    }

    /** A slice of a ring around {@code dir}, {@code half} degrees to each side. */
    record Sector(Vec3 center, Vec3 dir, double radius, double half, double inner) implements Shape {
        @Override
        public double reach() {
            return radius;
        }

        @Override
        public boolean contains(double x, double z, double pad) {
            double dx = x - center.x, dz = z - center.z, d = flat(dx, dz);
            if (d > radius + pad || d < inner - pad)
                return false;
            if (d < pad + .5)
                return inner <= 0;
            double cos = (dx * dir.x + dz * dir.z) / (d * flat(dir.x, dir.z));
            return Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, cos)))) <= half + Math.toDegrees(Math.atan2(pad, d));
        }

        @Override
        public void outline(double step, Points out) {
            double mid = Math.atan2(dir.z, dir.x), spread = Math.toRadians(half);
            arc(center, radius, mid - spread, mid + spread, step, out);
            if (inner > .5)
                arc(center, inner, mid - spread, mid + spread, step, out);
            if (half < 179.5)
                for (double side : new double[] {mid - spread, mid + spread})
                    line(center.x + Math.cos(side) * inner, center.z + Math.sin(side) * inner,
                            center.x + Math.cos(side) * radius, center.z + Math.sin(side) * radius, step, out);
        }
    }

    /** A straight lane from {@code start} along the flat direction {@code dir}. */
    record Strip(Vec3 start, Vec3 dir, double length, double halfWidth) implements Shape {
        @Override
        public Vec3 center() {
            return start.add(dir.x * length / 2, 0, dir.z * length / 2);
        }

        @Override
        public double reach() {
            return flat(length / 2, halfWidth);
        }

        @Override
        public boolean contains(double x, double z, double pad) {
            double dx = x - start.x, dz = z - start.z;
            double along = dx * dir.x + dz * dir.z, across = Math.abs(dz * dir.x - dx * dir.z);
            return along >= -pad && along <= length + pad && across <= halfWidth + pad;
        }

        @Override
        public void outline(double step, Points out) {
            double ex = start.x + dir.x * length, ez = start.z + dir.z * length, sx = -dir.z * halfWidth, sz = dir.x * halfWidth;
            line(start.x + sx, start.z + sz, ex + sx, ez + sz, step, out);
            line(start.x - sx, start.z - sz, ex - sx, ez - sz, step, out);
            line(start.x + sx, start.z + sz, start.x - sx, start.z - sz, step, out);
            line(ex + sx, ez + sz, ex - sx, ez - sz, step, out);
        }
    }

    record Many(List<Shape> parts) implements Shape {
        @Override
        public Vec3 center() {
            Vec3 sum = Vec3.ZERO;
            for (Shape part : parts)
                sum = sum.add(part.center());
            return sum.scale(1.0 / Math.max(1, parts.size()));
        }

        @Override
        public double reach() {
            Vec3 c = center();
            double reach = 0;
            for (Shape part : parts)
                reach = Math.max(reach, flat(part.center().x - c.x, part.center().z - c.z) + part.reach());
            return reach;
        }

        @Override
        public boolean contains(double x, double z, double pad) {
            for (Shape part : parts)
                if (part.contains(x, z, pad))
                    return true;
            return false;
        }

        @Override
        public void outline(double step, Points out) {
            for (Shape part : parts)
                part.outline(step, out);
        }
    }

    /** The whole arena circle except the safe spots. */
    record Outside(Vec3 center, double radius, List<Circle> safe) implements Shape {
        @Override
        public double reach() {
            return radius;
        }

        @Override
        public boolean contains(double x, double z, double pad) {
            if (flat(x - center.x, z - center.z) > radius + pad)
                return false;
            for (Circle spot : safe)
                if (spot.contains(x, z, pad))
                    return false;
            return true;
        }

        @Override
        public void outline(double step, Points out) {
            arc(center, radius, 0, Math.PI * 2, step * 2, out);
            for (Circle spot : safe)
                spot.outline(step, out);
        }
    }

    static double flat(double x, double z) {
        return Math.sqrt(x * x + z * z);
    }

    static void arc(Vec3 c, double r, double from, double to, double step, Points out) {
        int n = Math.max(6, (int) Math.ceil(r * (to - from) / step));
        for (int i = 0; i <= n; i++) {
            double a = from + (to - from) * i / n;
            out.add(c.x + Math.cos(a) * r, c.z + Math.sin(a) * r);
        }
    }

    static void line(double x0, double z0, double x1, double z1, double step, Points out) {
        int n = Math.max(1, (int) Math.ceil(flat(x1 - x0, z1 - z0) / step));
        for (int i = 0; i <= n; i++)
            out.add(x0 + (x1 - x0) * i / n, z0 + (z1 - z0) * i / n);
    }
}
