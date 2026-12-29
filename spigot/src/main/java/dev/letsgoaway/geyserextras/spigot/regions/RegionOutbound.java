package dev.letsgoaway.geyserextras.spigot.regions;

import org.geysermc.geyser.api.event.bedrock.SessionDefineNetworkChannelsEvent;
import org.geysermc.geyser.api.network.message.MessageHandler;
import org.geysermc.geyser.api.util.Identifier;
import org.geysermc.geyser.network.PacketChannelImpl;
import org.geysermc.mcprotocollib.protocol.codec.MinecraftPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.serverbound.inventory.*;
import org.geysermc.mcprotocollib.protocol.packet.ingame.serverbound.level.*;
import org.geysermc.mcprotocollib.protocol.packet.ingame.serverbound.player.*;

import java.util.LinkedHashMap;

/** Runs exclusively on the Java channel, ordered with Geyser's queued downstream writes. */
final class RegionOutbound {
    private Region region = Region.HOME;
    private boolean changing;
    private final LinkedHashMap<Integer, Region> confirmations = new LinkedHashMap<>();

    void register(SessionDefineNetworkChannelsEvent event) {
        var channel = new PacketChannelImpl(Identifier.of("geyserextras:regions"), true, MinecraftPacket.class);
        event.define(channel).serverbound(message -> {
            Object packet = message.packet();
            Object result = translate((MinecraftPacket) packet);
            if (result == null) return MessageHandler.State.HANDLED;
            return result == packet ? MessageHandler.State.UNHANDLED : message.replace(result);
        }).register();
    }

    void switchTo(Region next) {
        region = next;
        changing = true;
    }

    void confirmed() {
        changing = false;
    }

    void remember(int teleportId, Region destination) {
        confirmations.put(teleportId, destination);
        if (confirmations.size() > 64) confirmations.pollFirstEntry();
    }

    MinecraftPacket translate(MinecraftPacket packet) {
        if (packet instanceof ServerboundAcceptTeleportationPacket p) {
            Region target = confirmations.remove(p.getId());
            // Never apply a newer region's offset to a stale latency callback.
            return target == null ? null : p.withX(p.getX() + target.x()).withZ(p.getZ() + target.z());
        }
        if (region.equals(Region.HOME) && !changing) return packet;
        int x = region.x(), z = region.z();
        return switch (packet) {
            case ServerboundMovePlayerPosPacket p -> p.withX(p.getX() + x).withZ(p.getZ() + z);
            case ServerboundMovePlayerPosRotPacket p -> p.withX(p.getX() + x).withZ(p.getZ() + z);
            case ServerboundMoveVehiclePacket p -> changing ? null : p.withPosition(p.getPosition().add(x, 0, z));
            case ServerboundUseItemOnPacket p -> changing ? null : p.withPosition(region.real(p.getPosition()));
            case ServerboundPlayerActionPacket p -> switch (p.getAction()) {
                case START_DESTROY_BLOCK, CHANGE_DESTROY_DIRECTION, STOP_DESTROY_BLOCK, ABORT_DESTROY_BLOCK ->
                        changing ? null : p.withPosition(region.real(p.getPosition()));
                default -> p;
            };
            case ServerboundSignUpdatePacket p -> changing ? null : p.withPosition(region.real(p.getPosition()));
            case ServerboundPickItemFromBlockPacket p -> changing ? null : p.withPos(region.real(p.getPos()));
            case ServerboundSetCommandBlockPacket p -> changing ? null : p.withPosition(region.real(p.getPosition()));
            case ServerboundSetStructureBlockPacket p -> changing ? null : p.withPosition(region.real(p.getPosition()));
            case ServerboundSetJigsawBlockPacket p -> changing ? null : p.withPosition(region.real(p.getPosition()));
            case ServerboundBlockEntityTagQueryPacket p -> changing ? null : p.withPosition(region.real(p.getPosition()));
            default -> packet;
        };
    }
}
