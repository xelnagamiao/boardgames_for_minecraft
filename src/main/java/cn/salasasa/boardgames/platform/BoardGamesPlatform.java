package cn.salasasa.boardgames.platform;

import net.minecraft.core.BlockPos;
//? if >=1.20.5 {
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
//?}
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Objects;
import java.util.function.BiFunction;

/**
 * Minimal loader abstraction for common/server operations (Fabric / NeoForge / Forge).
 */
public interface BoardGamesPlatform {
    //? if >=1.20.5 {
    void sendToPlayer(ServerPlayer player, CustomPacketPayload payload);
    //?} else {
    /*void sendToPlayer(ServerPlayer player, Object payload);
    *///?}

    CreativeModeTab.Builder creativeTabBuilder();

    <T extends BlockEntity> BlockEntityType<T> createBlockEntityType(
            BiFunction<BlockPos, BlockState, T> factory, Block... blocks);

    final class Holder {
        private static BoardGamesPlatform instance;

        private Holder() {}
    }

    static void init(BoardGamesPlatform platform) {
        Holder.instance = Objects.requireNonNull(platform, "platform");
    }

    static BoardGamesPlatform get() {
        return Objects.requireNonNull(Holder.instance, "BoardGamesPlatform has not been initialized");
    }
}
