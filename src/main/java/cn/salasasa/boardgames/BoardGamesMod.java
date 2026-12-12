package cn.salasasa.boardgames;

import cn.salasasa.boardgames.block.BoardTableBlock;
import cn.salasasa.boardgames.block.BoardgameFurnitureTableBlock;
import cn.salasasa.boardgames.block.DemoBoardBlock;
import cn.salasasa.boardgames.blockentity.BoardGameBlockEntity;
import cn.salasasa.boardgames.blockentity.DemoBoardBlockEntity;
import cn.salasasa.boardgames.blockentity.FurnitureTableBlockEntity;
import cn.salasasa.boardgames.engine.BoardGameType;
import cn.salasasa.boardgames.entity.BoardSeatEntity;
import cn.salasasa.boardgames.network.BoardGamePayloads;
import cn.salasasa.boardgames.network.DemoBoardControls;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Registry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.MapColor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class BoardGamesMod implements ModInitializer {
    public static final String MOD_ID = "boardgames_for_minecraft";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static BoardTableBlock SHOGI_TABLE_BLOCK;
    public static BoardTableBlock XIANGQI_TABLE_BLOCK;
    public static BoardTableBlock CHESS_TABLE_BLOCK;
    public static BoardTableBlock GO_TABLE_BLOCK;
    public static BoardgameFurnitureTableBlock BOARDGAME_TABLE_BLOCK;
    public static DemoBoardBlock DEMO_BOARD_BLOCK;

    public static BlockEntityType<BoardGameBlockEntity> BOARD_TABLE_BE;
    public static BlockEntityType<DemoBoardBlockEntity> DEMO_BOARD_BE;
    public static BlockEntityType<FurnitureTableBlockEntity> FURNITURE_TABLE_BE;
    public static EntityType<BoardSeatEntity> BOARD_SEAT_ENTITY;
    public static CreativeModeTab CREATIVE_TAB;

    @Override
    public void onInitialize() {
        SHOGI_TABLE_BLOCK = registerTable("shogi_table", BoardGameType.SHOGI);
        XIANGQI_TABLE_BLOCK = registerTable("xiangqi_table", BoardGameType.XIANGQI);
        CHESS_TABLE_BLOCK = registerTable("chess_table", BoardGameType.CHESS);
        GO_TABLE_BLOCK = registerTable("go_table", BoardGameType.GO_19);
        BOARDGAME_TABLE_BLOCK = registerSimpleBlock("boardgame_table",
                new BoardgameFurnitureTableBlock(BlockBehaviour.Properties.of()
                        .mapColor(MapColor.WOOD).strength(2.0f, 3.0f).sound(SoundType.WOOD).noOcclusion().dynamicShape()));
        DEMO_BOARD_BLOCK = registerSimpleBlock("demo_board",
                new DemoBoardBlock(BlockBehaviour.Properties.of()
                        .mapColor(MapColor.WOOD).strength(2.0f, 3.0f).sound(SoundType.WOOD).noOcclusion()));

        BOARD_TABLE_BE = Registry.register(
                BuiltInRegistries.BLOCK_ENTITY_TYPE,
                id("board_table"),
                BlockEntityType.Builder.of(BoardGameBlockEntity::new,
                        SHOGI_TABLE_BLOCK, XIANGQI_TABLE_BLOCK, CHESS_TABLE_BLOCK, GO_TABLE_BLOCK).build(null)
        );
        DEMO_BOARD_BE = Registry.register(
                BuiltInRegistries.BLOCK_ENTITY_TYPE,
                id("demo_board"),
                BlockEntityType.Builder.of(DemoBoardBlockEntity::new, DEMO_BOARD_BLOCK).build(null)
        );
        FURNITURE_TABLE_BE = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, id("furniture_table"),
                BlockEntityType.Builder.of(FurnitureTableBlockEntity::new, BOARDGAME_TABLE_BLOCK).build(null));
        ServerChunkEvents.CHUNK_LOAD.register((level, chunk) -> {
            var sections = chunk.getSections();
            var origin = chunk.getPos();
            var pos = new BlockPos.MutableBlockPos();
            for (int i = 0; i < sections.length; i++) {
                var section = sections[i];
                if (!section.maybeHas(state -> state.is(BOARDGAME_TABLE_BLOCK))) continue;
                int sectionY = level.getSectionYFromSectionIndex(i) * 16;
                for (int y = 0; y < 16; y++) {
                    for (int z = 0; z < 16; z++) {
                        for (int x = 0; x < 16; x++) {
                            if (!section.getBlockState(x, y, z).is(BOARDGAME_TABLE_BLOCK)) continue;
                            pos.set(origin.getMinBlockX() + x, sectionY + y, origin.getMinBlockZ() + z);
                            // Old saves have the table block but no renderer block entity yet.
                            chunk.getBlockEntity(pos.immutable(), LevelChunk.EntityCreationType.IMMEDIATE);
                            level.scheduleTick(pos.immutable(), BOARDGAME_TABLE_BLOCK, 1);
                        }
                    }
                }
            }
        });

        BOARD_SEAT_ENTITY = Registry.register(
                BuiltInRegistries.ENTITY_TYPE,
                id("board_seat"),
                EntityType.Builder.<BoardSeatEntity>of(BoardSeatEntity::new, MobCategory.MISC)
                        .sized(0.78f, 0.18f)
                        .clientTrackingRange(8)
                        .updateInterval(20)
                        .build()
        );

        CREATIVE_TAB = Registry.register(
                BuiltInRegistries.CREATIVE_MODE_TAB,
                id("boardgames_tab"),
                FabricItemGroup.builder()
                        .title(Component.translatable("itemGroup.boardgames_for_minecraft.main"))
                        .icon(() -> new ItemStack(SHOGI_TABLE_BLOCK))
                        .displayItems((params, output) -> {
                            output.accept(SHOGI_TABLE_BLOCK);
                            output.accept(XIANGQI_TABLE_BLOCK);
                            output.accept(CHESS_TABLE_BLOCK);
                            output.accept(GO_TABLE_BLOCK);
                            output.accept(BOARDGAME_TABLE_BLOCK);
                            output.accept(DEMO_BOARD_BLOCK);
                        })
                        .build()
        );

        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(entries -> {
            entries.accept(SHOGI_TABLE_BLOCK);
            entries.accept(XIANGQI_TABLE_BLOCK);
            entries.accept(CHESS_TABLE_BLOCK);
            entries.accept(GO_TABLE_BLOCK);
            entries.accept(BOARDGAME_TABLE_BLOCK);
            entries.accept(DEMO_BOARD_BLOCK);
        });

        LOGGER.info("Initialized {} with shogi_table, xiangqi_table, chess_table, go_table, boardgame_table, and demo_board", MOD_ID);

        PayloadTypeRegistry.playC2S().register(BoardGamePayloads.TableActionPayload.TYPE, BoardGamePayloads.TableActionPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(BoardGamePayloads.OpenBoardScreenPayload.TYPE, BoardGamePayloads.OpenBoardScreenPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(BoardGamePayloads.DemoClickPayload.TYPE, BoardGamePayloads.DemoClickPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(BoardGamePayloads.DemoHeldPayload.TYPE, BoardGamePayloads.DemoHeldPayload.CODEC);
        DemoBoardControls.register();

        ServerPlayNetworking.registerGlobalReceiver(BoardGamePayloads.TableActionPayload.TYPE, (payload, context) -> {
            context.server().execute(() -> {
                var player = context.player();
                if (player.level().getBlockEntity(payload.pos()) instanceof BoardGameBlockEntity be) {
                    be.handleAction(player, payload.action(), payload.arg());
                }
            });
        });
    }

    private static <T extends net.minecraft.world.level.block.Block> T registerSimpleBlock(String name, T block) {
        ResourceLocation key = id(name);
        T reg = Registry.register(BuiltInRegistries.BLOCK, key, block);
        Registry.register(BuiltInRegistries.ITEM, key, new BlockItem(reg, new Item.Properties()));
        return reg;
    }

    private static BoardTableBlock registerTable(String name, BoardGameType defaultType) {
        ResourceLocation key = id(name);
        BoardTableBlock block = Registry.register(
                BuiltInRegistries.BLOCK,
                key,
                new BoardTableBlock(defaultType, BlockBehaviour.Properties.of()
                        .mapColor(MapColor.WOOD)
                        .strength(2.0f, 3.0f)
                        .sound(SoundType.WOOD)
                        .noOcclusion())
        );
        Registry.register(BuiltInRegistries.ITEM, key, new BlockItem(block, new Item.Properties()));
        return block;
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
