package dev.fyredeft.deftfps.optimization.culling;

/** Stable six-direction index and bit representation for visibility masks. */
public enum Direction {
    DOWN(0, 0, -1, 0), UP(1, 0, 1, 0),
    NORTH(2, 0, 0, -1), SOUTH(3, 0, 0, 1),
    WEST(4, -1, 0, 0), EAST(5, 1, 0, 0);

    private final int index;
    private final int dx, dy, dz;
    Direction(int index, int dx, int dy, int dz) {
        this.index = index; this.dx = dx; this.dy = dy; this.dz = dz;
    }
    public int index() { return index; }
    public int bit() { return 1 << index; }
    public int dx() { return dx; }
    public int dy() { return dy; }
    public int dz() { return dz; }
    public Direction opposite() { return values()[index ^ 1]; }
}
