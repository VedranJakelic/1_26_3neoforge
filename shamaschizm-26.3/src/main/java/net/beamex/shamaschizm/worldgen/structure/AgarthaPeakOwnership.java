package net.beamex.shamaschizm.worldgen.structure;

import java.util.function.IntBinaryOperator;

/** Deterministic local summit election, independent of chunk generation order. */
final class AgarthaPeakOwnership {
    private AgarthaPeakOwnership() {}

    static boolean owns(int chunkX, int chunkZ, int height, IntBinaryOperator peakHeight) {
        // 41x35 rotated templates fit within +/-24 blocks of their chunk center.
        // Reject competing starts <=3 chunks away on both axes. Surviving starts
        // are at least 64 blocks apart on one axis, leaving the footprints clear.
        for (int radius = 1; radius <= 3; radius++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) continue;
                    int x = chunkX + dx, z = chunkZ + dz;
                    int otherHeight = peakHeight.applyAsInt(x, z);
                    if (otherHeight > height || (otherHeight == height
                            && (x < chunkX || (x == chunkX && z < chunkZ)))) return false;
                }
            }
        }
        return true;
    }
}
