package com.fourelements.network;

import com.fourelements.FourElementsMod;
import com.fourelements.core.V3;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/**
 * The only packet. Sent on state changes and once a second; clients derive every pose and
 * particle from it, so there is no per-tick traffic.
 */
public record BattleSyncPayload(boolean active, int tick, int waveTicks, int attackerId, int defenderId,
                                V3 attacker, V3 defender, V3 landing, double sink) implements CustomPayload {
    public static final CustomPayload.Id<BattleSyncPayload> ID =
            new CustomPayload.Id<>(Identifier.of(FourElementsMod.MOD_ID, "battle_sync"));

    public static final PacketCodec<RegistryByteBuf, BattleSyncPayload> CODEC = PacketCodec.of(
            BattleSyncPayload::write, BattleSyncPayload::read);

    public static BattleSyncPayload inactive() {
        V3 zero = new V3(0, 0, 0);
        return new BattleSyncPayload(false, 0, 4, -1, -1, zero, zero, zero, 0);
    }

    private void write(RegistryByteBuf buf) {
        buf.writeBoolean(active);
        buf.writeVarInt(tick);
        buf.writeVarInt(waveTicks);
        buf.writeInt(attackerId);
        buf.writeInt(defenderId);
        writeV3(buf, attacker);
        writeV3(buf, defender);
        writeV3(buf, landing);
        buf.writeDouble(sink);
    }

    private static BattleSyncPayload read(RegistryByteBuf buf) {
        return new BattleSyncPayload(buf.readBoolean(), buf.readVarInt(), buf.readVarInt(), buf.readInt(),
                buf.readInt(), readV3(buf), readV3(buf), readV3(buf), buf.readDouble());
    }

    private static void writeV3(RegistryByteBuf buf, V3 v) {
        buf.writeDouble(v.x());
        buf.writeDouble(v.y());
        buf.writeDouble(v.z());
    }

    private static V3 readV3(RegistryByteBuf buf) {
        return new V3(buf.readDouble(), buf.readDouble(), buf.readDouble());
    }

    public static void register() {
        PayloadTypeRegistry.playS2C().register(ID, CODEC);
    }

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
