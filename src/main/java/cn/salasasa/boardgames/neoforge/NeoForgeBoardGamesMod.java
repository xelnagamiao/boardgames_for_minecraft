//? if neoforge {
/*package cn.salasasa.boardgames.neoforge;

import cn.salasasa.boardgames.BoardGamesMod;
import cn.salasasa.boardgames.network.BoardGamePayloads;
import cn.salasasa.boardgames.network.DemoBoardControls;
import cn.salasasa.boardgames.platform.BoardGamesPlatform;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

import java.util.function.BiFunction;
import java.util.function.Consumer;

@Mod(BoardGamesMod.MOD_ID)
public final class NeoForgeBoardGamesMod {
    public static Consumer<BoardGamePayloads.OpenBoardScreenPayload> clientOpenBoardHandler = p -> {};
    public static Consumer<BoardGamePayloads.DemoHeldPayload> clientDemoHeldHandler = p -> {};

    public NeoForgeBoardGamesMod(IEventBus modBus) {
        BoardGamesPlatform.init(new BoardGamesPlatform() {
            @Override
            public void sendToPlayer(ServerPlayer player, CustomPacketPayload payload) {
                PacketDistributor.sendToPlayer(player, payload);
            }

            @Override
            public CreativeModeTab.Builder creativeTabBuilder() {
                return CreativeModeTab.builder();
            }

            @Override
            public <T extends BlockEntity> BlockEntityType<T> createBlockEntityType(
                    BiFunction<BlockPos, BlockState, T> factory, Block... blocks) {
                //? if >=1.21.2 {
                /^return new BlockEntityType<>(factory::apply, blocks);
                ^///?} else {
                return BlockEntityType.Builder.of(factory::apply, blocks).build(null);
                //?}
            }
        });

        modBus.addListener(this::onRegister);
        modBus.addListener(this::onBuildCreativeTab);
        modBus.addListener(this::onRegisterPayloads);

        NeoForge.EVENT_BUS.addListener(this::onChunkLoad);
        NeoForge.EVENT_BUS.addListener(this::onServerTick);
        NeoForge.EVENT_BUS.addListener(this::onPlayerLogout);

        BoardGamesMod.logInitialized();
    }

    private void onRegister(RegisterEvent event) {
        event.register(Registries.BLOCK, helper -> BoardGamesMod.registerBlocks(helper::register));
        event.register(Registries.ITEM, helper -> BoardGamesMod.registerItems(helper::register));
        event.register(Registries.BLOCK_ENTITY_TYPE, helper -> BoardGamesMod.registerBlockEntities(helper::register));
        event.register(Registries.ENTITY_TYPE, helper -> BoardGamesMod.registerEntityTypes(helper::register));
        event.register(Registries.CREATIVE_MODE_TAB, helper -> BoardGamesMod.registerCreativeTabs(helper::register));
    }

    private void onBuildCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().equals(CreativeModeTabs.FUNCTIONAL_BLOCKS)) {
            BoardGamesMod.fillFunctionalBlocksTab(event::accept);
        }
    }

    private void onRegisterPayloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToServer(
                BoardGamePayloads.TableActionPayload.TYPE,
                BoardGamePayloads.TableActionPayload.CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer player) {
                        BoardGamesMod.handleTableAction(player, payload);
                    }
                })
        );
        registrar.playToServer(
                BoardGamePayloads.DemoClickPayload.TYPE,
                BoardGamePayloads.DemoClickPayload.CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer player) {
                        DemoBoardControls.handleClick(player, payload);
                    }
                })
        );
        registrar.playToClient(
                BoardGamePayloads.OpenBoardScreenPayload.TYPE,
                BoardGamePayloads.OpenBoardScreenPayload.CODEC,
                (payload, context) -> context.enqueueWork(() -> clientOpenBoardHandler.accept(payload))
        );
        registrar.playToClient(
                BoardGamePayloads.DemoHeldPayload.TYPE,
                BoardGamePayloads.DemoHeldPayload.CODEC,
                (payload, context) -> context.enqueueWork(() -> clientDemoHeldHandler.accept(payload))
        );
    }

    private void onChunkLoad(ChunkEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel serverLevel && event.getChunk() instanceof LevelChunk levelChunk) {
            BoardGamesMod.onChunkLoad(serverLevel, levelChunk);
        }
    }

    private void onServerTick(ServerTickEvent.Post event) {
        DemoBoardControls.onServerTick(event.getServer());
    }

    private void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            DemoBoardControls.onPlayerDisconnect(player);
        }
    }
}
*///?}
