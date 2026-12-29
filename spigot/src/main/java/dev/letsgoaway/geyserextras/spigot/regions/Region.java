package dev.letsgoaway.geyserextras.spigot.regions;

import org.cloudburstmc.math.vector.Vector3d;
import org.cloudburstmc.math.vector.Vector3i;

/** Only the player's position selects a region. Everything in view uses that same offset. */
record Region(int x, int z) {
    static final Region HOME = new Region(0, 0);

    static Region at(double x, double z, int half) {
        if (half < 16 || half > 65536 || half % 16 != 0) {
            throw new IllegalArgumentException("bedrock-region-half-width must be a multiple of 16 between 16 and 65536");
        }
        int width = 2 * half;
        // Floor first: adding half to a double immediately below the edge can round it up.
        int dx = Math.floorDiv((int) Math.floor(x) + half, width) * width;
        int dz = Math.floorDiv((int) Math.floor(z) + half, width) * width;
        return dx == 0 && dz == 0 ? HOME : new Region(dx, dz);
    }

    String name(int half) {
        return (1 + x / (half * 2)) + "-" + (1 - z / (half * 2));
    }

    Vector3d local(Vector3d real) {
        return real.sub(x, 0, z);
    }

    Vector3i local(Vector3i real) {
        return real.sub(x, 0, z);
    }

    Vector3i real(Vector3i local) {
        return local.add(x, 0, z);
    }
}
