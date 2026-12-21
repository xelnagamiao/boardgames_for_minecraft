//? if forge {
/*package cn.salasasa.boardgames.forge;

import cn.salasasa.boardgames.BoardGamesMod;
import cn.salasasa.boardgames.network.BoardGamePayloads;
import cn.salasasa.boardgames.network.DemoBoardControls;
import cn.salasasa.boardgames.platform.BoardGamesPlatform;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.registries.RegisterEvent;

import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.Consumer;

@Mod(BoardGamesMod.MOD_ID)
public final class ForgeBoardGamesMod {
    private static final String PROTOCOL = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            ResourceLocation.fromNamespaceAndPath(BoardGamesMod.MOD_ID, "main"),
            () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals
    );

    public static Consumer<BoardGamePayloads.OpenBoardScreenPayload> clientOpenBoardHandler = p -> {};
    public static Consumer<BoardGamePayloads.DemoHeldPayload> clientDemoHeldHandler = p -> {};

    public ForgeBoardGamesMod() {
        BoardGamesPlatform.init(new BoardGamesPlatform() {
            @Override
            public void sendToPlayer(ServerPlayer player, Object payload) {
                CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), payload);
            }

            @Override
            public CreativeModeTab.Builder creativeTabBuilder() {
                return CreativeModeTab.builder();
            }

            @Override
            public <T extends BlockEntity> BlockEntityType<T> createBlockEntityType(
                    BiFunction<BlockPos, BlockState, T> factory, Block... blocks) {
                return BlockEntityType.Builder.of(factory::apply, blocks).build(null);
            }
        });

        int id = 0;
        CHANNEL.registerMessage(id++, BoardGamePayloads.TableActionPayload.class,
                BoardGamePayloads.TableActionPayload::encode,
                BoardGamePayloads.TableActionPayload::decode,
                (msg, ctxSupplier) -> {
                    var ctx = ctxSupplier.get();
                    ctx.enqueueWork(() -> {
                        ServerPlayer player = ctx.getSender();
                        if (player != null) BoardGamesMod.handleTableAction(player, msg);
                    });
                    ctx.setPacketHandled(true);
                },
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(id++, BoardGamePayloads.DemoClickPayload.class,
                BoardGamePayloads.DemoClickPayload::encode,
                BoardGamePayloads.DemoClickPayload::decode,
                (msg, ctxSupplier) -> {
                    var ctx = ctxSupplier.get();
                    ctx.enqueueWork(() -> {
                        ServerPlayer player = ctx.getSender();
                        if (player != null) DemoBoardControls.handleClick(player, msg);
                    });
                    ctx.setPacketHandled(true);
                },
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(id++, BoardGamePayloads.OpenBoardScreenPayload.class,
                BoardGamePayloads.OpenBoardScreenPayload::encode,
                BoardGamePayloads.OpenBoardScreenPayload::decode,
                (msg, ctxSupplier) -> {
                    var ctx = ctxSupplier.get();
                    ctx.enqueueWork(() -> clientOpenBoardHandler.accept(msg));
                    ctx.setPacketHandled(true);
                },
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(id++, BoardGamePayloads.DemoHeldPayload.class,
                BoardGamePayloads.DemoHeldPayload::encode,
                BoardGamePayloads.DemoHeldPayload::decode,
                (msg, ctxSupplier) -> {
                    var ctx = ctxSupplier.get();
                    ctx.enqueueWork(() -> clientDemoHeldHandler.accept(msg));
                    ctx.setPacketHandled(true);
                },
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));

        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        modBus.addListener(this::onRegister);
        modBus.addListener(this::onBuildCreativeTab);

        MinecraftForge.EVENT_BUS.addListener(this::onChunkLoad);
        MinecraftForge.EVENT_BUS.addListener(this::onServerTick);
        MinecraftForge.EVENT_BUS.addListener(this::onPlayerLogout);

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

    private void onChunkLoad(ChunkEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel serverLevel && event.getChunk() instanceof LevelChunk levelChunk) {
            BoardGamesMod.onChunkLoad(serverLevel, levelChunk);
        }
    }

    private void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            DemoBoardControls.onServerTick(event.getServer());
        }
    }

    private void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            DemoBoardControls.onPlayerDisconnect(player);
        }
    }
}
*///?}
