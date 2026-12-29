package dev.letsgoaway.geyserextras.spigot.regions;

import org.geysermc.geyser.session.GeyserSession;

final class RegionHud {
    static final String KEY = "gp_coords";
    private final GeyserSession session;
    private boolean visible;
    private boolean cooldownActive;
    private int lastX, lastY, lastZ;

    RegionHud(GeyserSession session) {
        this.session = session;
    }

    void update(Region region, int x, int y, int z) {
        var preferences = session.getPreferencesCache();
        if (region.equals(Region.HOME) || !session.isSpawned() || !preferences.isAllowShowCoordinates()
                || !preferences.isPrefersShowCoordinates() || session.isReducedDebugInfo()) {
            clear();
            return;
        }
        // Cooldown and coordinates share Bedrock's tip channel. Restore a stationary player's line once.
        boolean cooldown = session.isNeedAttackCooldownClear();
        boolean restore = cooldownActive && !cooldown;
        cooldownActive = cooldown;
        if (!restore && visible && x == lastX && y == lastY && z == lastZ) return;
        visible = true;
        lastX = x;
        lastY = y;
        lastZ = z;
        String label = session.locale().regionMatches(true, 0, "zh", 0, 2) ? "\u670d\u52a1\u7aef: " : "Server: ";
        session.sendJsonUIData(KEY, label + x + ", " + y + ", " + z);
    }

    void clear() {
        if (visible) session.sendJsonUIData(KEY, "");
        visible = false;
        cooldownActive = false;
    }
}
