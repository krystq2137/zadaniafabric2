package pl.zadania;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/**
 * Pakiet serwer -> klient z aktualnym stanem zadan gracza.
 * Format tekstu: pierwsza linia "ukonczone;wszystkie", kolejne "nazwa;postep;ilosc".
 */
public record QuestSyncPayload(String data) implements CustomPayload {

    public static final CustomPayload.Id<QuestSyncPayload> ID =
            new CustomPayload.Id<>(Identifier.of("zadania", "sync"));

    public static final PacketCodec<RegistryByteBuf, QuestSyncPayload> CODEC =
            PacketCodec.tuple(PacketCodecs.STRING, QuestSyncPayload::data, QuestSyncPayload::new);

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }
}
