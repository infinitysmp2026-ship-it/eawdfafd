package com.fourelements.core;

public record V3(double x, double y, double z) {
    public static final V3 UP = new V3(0, 1, 0);

    public V3 add(V3 o) { return new V3(x + o.x, y + o.y, z + o.z); }
    public V3 add(double dx, double dy, double dz) { return new V3(x + dx, y + dy, z + dz); }
    public V3 sub(V3 o) { return new V3(x - o.x, y - o.y, z - o.z); }
    public V3 mul(double s) { return new V3(x * s, y * s, z * s); }
    public double length() { return Math.sqrt(x * x + y * y + z * z); }

    public V3 flatDirection() {
        double len = Math.sqrt(x * x + z * z);
        return len < 1.0e-6 ? new V3(0, 0, 1) : new V3(x / len, 0, z / len);
    }

    /** The horizontal right-hand side of someone facing this direction. */
    public V3 right() { return new V3(-z, 0, x); }

    public V3 lerp(V3 to, double t) { return add(to.sub(this).mul(t)); }
}
