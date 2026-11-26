package live.elitecraft.gmate.network;

import live.elitecraft.gmate.config.GmateConfig;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public final class GmateHandshake {
    public record HelloPayload(byte version) implements CustomPacketPayload {
        public static final Type<HelloPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("gmate", "hello"));
        public static final StreamCodec<FriendlyByteBuf, HelloPayload> CODEC =
            StreamCodec.of((buf, p) -> buf.writeByte(p.version()), buf -> new HelloPayload(buf.readByte()));
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record CosmeticSyncPayload(String payload) implements CustomPacketPayload {
        public static final Type<CosmeticSyncPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("gmate", "cosmetic"));
        public static final StreamCodec<FriendlyByteBuf, CosmeticSyncPayload> CODEC =
            StreamCodec.of((buf, p) -> buf.writeUtf(p.payload(), 160), buf -> new CosmeticSyncPayload(buf.readUtf(160)));
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static void register() {
        PayloadTypeRegistry.serverboundPlay().register(HelloPayload.TYPE,
            StreamCodec.of((buf, p) -> HelloPayload.CODEC.encode(buf, p), HelloPayload.CODEC::decode));
        PayloadTypeRegistry.serverboundPlay().register(CosmeticSyncPayload.TYPE,
            StreamCodec.of((buf, p) -> CosmeticSyncPayload.CODEC.encode(buf, p), CosmeticSyncPayload.CODEC::decode));

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            if (ClientPlayNetworking.canSend(HelloPayload.TYPE)) ClientPlayNetworking.send(new HelloPayload((byte) 1));
            GmateConfig c = GmateConfig.get();
            sendCosmeticSync(c.equippedHatId, c.equippedCapeId, "");
        });
    }

    public static void sendCosmeticSync(String hatId, String capeId, String emoteId) {
        try {
            if (ClientPlayNetworking.canSend(CosmeticSyncPayload.TYPE)) {
                ClientPlayNetworking.send(new CosmeticSyncPayload(
                    (hatId == null ? "" : hatId) + "|" + (capeId == null ? "" : capeId) + "|" + (emoteId == null ? "" : emoteId)
                ));
            }
        } catch (Throwable ignored) {}
    }
}
