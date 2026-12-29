package dev.letsgoaway.geyserextras.spigot.regions;

import org.cloudburstmc.math.vector.Vector2d;
import org.cloudburstmc.math.vector.Vector3d;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.protocol.bedrock.packet.MovePlayerPacket;
import org.cloudburstmc.protocol.bedrock.packet.RespawnPacket;
import org.cloudburstmc.protocol.bedrock.packet.SetEntityMotionPacket;
import org.geysermc.geyser.session.GeyserSession;
import org.geysermc.geyser.session.cache.TeleportCache;
import org.geysermc.geyser.util.ChunkUtils;
import org.geysermc.geyser.util.DimensionUtils;
import org.geysermc.geyser.util.MathUtils;
import org.geysermc.mcprotocollib.protocol.data.game.entity.player.PositionElement;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.ClientboundRespawnPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.entity.player.ClientboundPlayerPositionPacket;

/** Mutated on the Geyser session loop. The backend tick consumes refresh requests. */
final class RegionSession {
    private final GeyserSession session;
    private final int half;
    private final RegionHud hud;
    final RegionOutbound outbound = new RegionOutbound();
    volatile Region region = Region.HOME;
    private volatile boolean awaitingPosition;
    private Vector2d border = Vector2d.ZERO;
    private volatile long refresh;
    private long refreshed;

    RegionSession(GeyserSession session, int half) {
        this.session = session;
        this.half = half;
        this.hud = new RegionHud(session);
    }

    void border(double x, double z) {
        border = Vector2d.from(x, z);
    }

    ClientboundRespawnPacket respawn(ClientboundRespawnPacket packet) {
        hud.clear();
        return packet;
    }

    static Vector3d destination(ClientboundPlayerPositionPacket packet, Vector3f local, Region current) {
        var flags = packet.getRelatives();
        return packet.getPosition().add(
                flags.contains(PositionElement.X) ? (double) local.getX() + current.x() : 0,
                flags.contains(PositionElement.Y) ? local.getY() : 0,
                flags.contains(PositionElement.Z) ? (double) local.getZ() + current.z() : 0);
    }

    ClientboundPlayerPositionPacket teleport(ClientboundPlayerPositionPacket packet) {
        if (!session.isLoggedIn()) return packet;
        var player = session.getPlayerEntity();
        if (player.getVehicle() != null) {
            remember(packet.getId());
            return packet;
        }
        var real = destination(packet, player.position(), region);
        var next = Region.at(real.getX(), real.getZ(), half);
        boolean switching = !region.equals(next);
        if (switching && session.isSpawned()) {
            // The spawn branch of Geyser's translator expects absolute angles and motion.
            var flags = packet.getRelatives();
            float yaw = packet.getYRot() + (flags.contains(PositionElement.Y_ROT) ? player.getYaw() : 0);
            float pitch = MathUtils.clamp(packet.getXRot() + (flags.contains(PositionElement.X_ROT) ? player.getPitch() : 0), -90, 90);
            var velocity = packet.getDeltaMovement().toFloat().add(
                    flags.contains(PositionElement.DELTA_X) ? player.getMotion().getX() : 0,
                    flags.contains(PositionElement.DELTA_Y) ? player.getMotion().getY() : 0,
                    flags.contains(PositionElement.DELTA_Z) ? player.getMotion().getZ() : 0);
            if (flags.contains(PositionElement.ROTATE_DELTA)) {
                velocity = MathUtils.xYRot(velocity, (float) Math.toRadians(player.getPitch() - pitch),
                        (float) Math.toRadians(player.getYaw() - yaw));
            }
            changeRegion(next);
            player.setMotion(velocity);
            packet = packet.withYRot(yaw).withXRot(pitch).withRelatives(java.util.List.of());
        } else if (switching) {
            changeRegion(next);
        }
        remember(packet.getId());
        if (!switching && region.equals(Region.HOME)) return packet;
        return packet.withPosition(next.local(real)).withRelatives(packet.getRelatives().stream()
                .filter(f -> f != PositionElement.X && f != PositionElement.Y && f != PositionElement.Z).toList());
    }

    private void remember(int id) {
        var target = region;
        onJavaChannel(() -> outbound.remember(id, target));
    }

    private void onJavaChannel(Runnable task) {
        var loop = session.getDownstream().getSession().getChannel().eventLoop();
        if (loop.inEventLoop()) task.run();
        else loop.execute(task);
    }

    boolean needsTick(int x, int z) {
        return awaitingPosition || !region.equals(Region.HOME) || !Region.at(x, z, half).equals(Region.HOME);
    }

    void tick(int x, int y, int z) {
        if (session.isClosed() || !session.isSpawned()) return;
        // Movement is gated by Geyser's TeleportCache, but block actions are processed before movement.
        if (awaitingPosition && session.getUnconfirmedTeleport() == null) {
            awaitingPosition = false;
            onJavaChannel(outbound::confirmed);
        }
        var target = Region.at(x, z, half);
        var player = session.getPlayerEntity();
        if (!target.equals(region) && session.getUnconfirmedTeleport() == null && player.getBedPosition() == null) {
            var real = player.position().toDouble().add(region.x(), 0, region.z());
            // A late location sample must not undo a newer teleport or a boundary reversal.
            if (target.equals(Region.at(real.getX(), real.getZ(), half))) {
                wrap(target, target.local(real).toFloat());
            }
        }
        if (target.equals(region)) hud.update(region, x, y, z);
    }

    private void changeRegion(Region next) {
        hud.clear();
        session.getChunkCache().clear();
        session.getEntityCache().removeAllEntities();
        session.getItemFrameCache().clear();
        session.getLodestoneCache().clear();
        session.getPistonCache().clear();
        session.getSkullCache().clear();
        session.getBlockBreakHandler().reset();
        if (session.isSpawned()) {
            int id = session.getBedrockDimension().bedrockId();
            DimensionUtils.fastSwitchDimension(session, DimensionUtils.getTemporaryDimension(id, id));
            DimensionUtils.fastSwitchDimension(session, id);
        }
        awaitingPosition = true;
        region = next;
        // Keep the old offset until all previously queued Java writes are processed.
        onJavaChannel(() -> outbound.switchTo(next));
        session.getWorldBorder().setCenter(border.sub(next.x(), next.z()));
        session.getWorldBorder().update();
        session.setLastChunkPosition(null);
        refresh++;
    }

    private void wrap(Region next, Vector3f position) {
        var player = session.getPlayerEntity();
        var motion = player.getMotion();
        var velocity = player.getLastTickEndVelocity();
        changeRegion(next);
        player.setPosition(position);
        player.setMotion(motion);
        player.setLastTickEndVelocity(velocity);
        // This is client-only. No synthetic teleport acknowledgement goes to Paper.
        session.setUnconfirmedTeleport(new TeleportCache(session, position, motion, player.getPitch(),
                player.getYaw(), -1, TeleportCache.TeleportType.KEEP_VELOCITY));
        var ready = new RespawnPacket();
        ready.setState(RespawnPacket.State.SERVER_READY);
        ready.setPosition(player.bedrockPosition());
        session.sendUpstreamPacket(ready);
        player.updateBedrockMetadata();
        var move = new MovePlayerPacket();
        move.setMode(MovePlayerPacket.Mode.RESPAWN);
        move.setRuntimeEntityId(player.geyserId());
        move.setPosition(player.bedrockPosition());
        move.setRotation(player.bedrockRotation());
        session.sendUpstreamPacket(move);
        var speed = new SetEntityMotionPacket();
        speed.setRuntimeEntityId(player.geyserId());
        speed.setMotion(motion);
        session.sendUpstreamPacket(speed);
        session.setSpawned(true);
        ChunkUtils.updateChunkPosition(session, position.toInt());
    }

    boolean takeRefresh() {
        long requested = refresh;
        if (requested == refreshed) return false;
        refreshed = requested;
        return true;
    }
}
