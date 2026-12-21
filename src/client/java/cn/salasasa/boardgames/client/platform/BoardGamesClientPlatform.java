package cn.salasasa.boardgames.client.platform;

//? if <1.21.4 {
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.resources.ResourceLocation;
//?}
//? if >=1.20.5 {
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
//?}

import java.util.Objects;

/**
 * Minimal loader abstraction for client-only operations (Fabric / NeoForge / Forge).
 */
public interface BoardGamesClientPlatform {
    //? if >=1.20.5 {
    void sendToServer(CustomPacketPayload payload);

    boolean canSendToServer(CustomPacketPayload.Type<?> type);
    //?} else {
    /*void sendToServer(Object payload);

    boolean canSendToServer(ResourceLocation id);
    *///?}

    //? if <1.21.4 {
    BakedModel getHeldModel(ModelManager manager, ResourceLocation modelId);
    //?}

    final class Holder {
        private static BoardGamesClientPlatform instance;

        private Holder() {}
    }

    static void init(BoardGamesClientPlatform platform) {
        Holder.instance = Objects.requireNonNull(platform, "platform");
    }

    static BoardGamesClientPlatform get() {
        return Objects.requireNonNull(Holder.instance, "BoardGamesClientPlatform has not been initialized");
    }
}
