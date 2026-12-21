//? if fabric {
package cn.salasasa.boardgames.fabric;

import cn.salasasa.boardgames.BoardGamesMod;
import cn.salasasa.boardgames.network.BoardGamePayloads;
import cn.salasasa.boardgames.network.DemoBoardControls;
import cn.salasasa.boardgames.platform.BoardGamesPlatform;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
//? if >=26.1 {
/*import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
*///?} else {
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
//?}
//? if >=1.20.5 {
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
//?} else {
/*import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
*///?}
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
//? if >=1.20.5 {
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
//?}
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import java.util.function.BiFunction;

public final class FabricBoardGamesMod implements ModInitializer {
    @Override
    public void onInitialize() {
        BoardGamesPlatform.init(new BoardGamesPlatform() {
            //? if >=1.20.5 {
            @Override
            public void sendToPlayer(ServerPlayer player, CustomPacketPayload payload) {
                ServerPlayNetworking.send(player, payload);
            }
            //?} else {
            /*@Override
            public void sendToPlayer(ServerPlayer player, Object payload) {
                var buf = PacketByteBufs.create();
                if (payload instanceof BoardGamePayloads.OpenBoardScreenPayload p) {
                    p.encode(buf);
                    ServerPlayNetworking.send(player, BoardGamePayloads.OPEN_BOARD_SCREEN_ID, buf);
                } else if (payload instanceof BoardGamePayloads.DemoHeldPayload p) {
                    p.encode(buf);
                    ServerPlayNetworking.send(player, BoardGamePayloads.DEMO_HELD_ID, buf);
                }
            }
            *///?}

            @Override
            public CreativeModeTab.Builder creativeTabBuilder() {
                //? if >=26.1 {
                /*return FabricCreativeModeTab.builder();
                *///?} else {
                return FabricItemGroup.builder();
                //?}
            }

            @Override
            public <T extends BlockEntity> BlockEntityType<T> createBlockEntityType(
                    BiFunction<BlockPos, BlockState, T> factory, Block... blocks) {
                return FabricBlockEntityTypeBuilder.create(factory::apply, blocks).build();
            }
        });

        BoardGamesMod.registerBlocks((id, block) -> Registry.register(BuiltInRegistries.BLOCK, id, block));
        BoardGamesMod.registerItems((id, item) -> Registry.register(BuiltInRegistries.ITEM, id, item));
        BoardGamesMod.registerBlockEntities((id, be) -> Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, id, be));
        BoardGamesMod.registerEntityTypes((id, entity) -> Registry.register(BuiltInRegistries.ENTITY_TYPE, id, entity));
        BoardGamesMod.registerCreativeTabs((id, tab) -> Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, id, tab));

        //? if >=26.1 {
        /*CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS)
                .register(entries -> BoardGamesMod.fillFunctionalBlocksTab(entries::accept));
        ServerChunkEvents.CHUNK_LOAD.register((level, chunk, isNew) -> BoardGamesMod.onChunkLoad(level, chunk));
        *///?} else {
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS)
                .register(entries -> BoardGamesMod.fillFunctionalBlocksTab(entries::accept));
        ServerChunkEvents.CHUNK_LOAD.register(BoardGamesMod::onChunkLoad);
        //?}
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                DemoBoardControls.onPlayerDisconnect(handler.player));
        ServerTickEvents.END_SERVER_TICK.register(DemoBoardControls::onServerTick);

        //? if >=26.1 {
        /*PayloadTypeRegistry.serverboundPlay().register(BoardGamePayloads.TableActionPayload.TYPE, BoardGamePayloads.TableActionPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(BoardGamePayloads.OpenBoardScreenPayload.TYPE, BoardGamePayloads.OpenBoardScreenPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(BoardGamePayloads.DemoClickPayload.TYPE, BoardGamePayloads.DemoClickPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(BoardGamePayloads.DemoHeldPayload.TYPE, BoardGamePayloads.DemoHeldPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(BoardGamePayloads.TableActionPayload.TYPE, (payload, context) ->
                context.server().execute(() -> BoardGamesMod.handleTableAction(context.player(), payload)));
        ServerPlayNetworking.registerGlobalReceiver(BoardGamePayloads.DemoClickPayload.TYPE, (payload, context) ->
                context.server().execute(() -> DemoBoardControls.handleClick(context.player(), payload)));
        *///?} else if >=1.20.5 {
        PayloadTypeRegistry.playC2S().register(BoardGamePayloads.TableActionPayload.TYPE, BoardGamePayloads.TableActionPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(BoardGamePayloads.OpenBoardScreenPayload.TYPE, BoardGamePayloads.OpenBoardScreenPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(BoardGamePayloads.DemoClickPayload.TYPE, BoardGamePayloads.DemoClickPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(BoardGamePayloads.DemoHeldPayload.TYPE, BoardGamePayloads.DemoHeldPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(BoardGamePayloads.TableActionPayload.TYPE, (payload, context) ->
                context.server().execute(() -> BoardGamesMod.handleTableAction(context.player(), payload)));
        ServerPlayNetworking.registerGlobalReceiver(BoardGamePayloads.DemoClickPayload.TYPE, (payload, context) ->
                context.server().execute(() -> DemoBoardControls.handleClick(context.player(), payload)));
        //?} else {
        /*ServerPlayNetworking.registerGlobalReceiver(BoardGamePayloads.TABLE_ACTION_ID, (server, player, handler, buf, sender) -> {
            var payload = BoardGamePayloads.TableActionPayload.decode(buf);
            server.execute(() -> BoardGamesMod.handleTableAction(player, payload));
        });
        ServerPlayNetworking.registerGlobalReceiver(BoardGamePayloads.DEMO_CLICK_ID, (server, player, handler, buf, sender) -> {
            var payload = BoardGamePayloads.DemoClickPayload.decode(buf);
            server.execute(() -> DemoBoardControls.handleClick(player, payload));
        });
        *///?}

        BoardGamesMod.logInitialized();
    }
}
//?}
