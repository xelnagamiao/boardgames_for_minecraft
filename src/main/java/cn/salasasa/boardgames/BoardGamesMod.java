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
import cn.salasasa.boardgames.platform.BoardGamesPlatform;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
//? if <26.4 {
import net.minecraft.world.level.block.SoundType;
//?} else {
/*import net.minecraft.world.level.block.sounds.BlockSoundSets;
*///?}
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.MapColor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Predicate;

public final class BoardGamesMod {
    public static final String MOD_ID = "boardgames_for_minecraft";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static BoardTableBlock SHOGI_TABLE_BLOCK;
    public static BoardTableBlock XIANGQI_TABLE_BLOCK;
    public static BoardTableBlock CHESS_TABLE_BLOCK;
    public static BoardTableBlock GO_TABLE_BLOCK;
    public static BoardgameFurnitureTableBlock BOARDGAME_TABLE_BLOCK;
    public static DemoBoardBlock DEMO_BOARD_BLOCK;
    private static final Predicate<net.minecraft.world.level.block.state.BlockState> BOARDGAME_TABLE_PREDICATE =
            state -> state.is(BOARDGAME_TABLE_BLOCK);

    public static BlockEntityType<BoardGameBlockEntity> BOARD_TABLE_BE;
    public static BlockEntityType<DemoBoardBlockEntity> DEMO_BOARD_BE;
    public static BlockEntityType<FurnitureTableBlockEntity> FURNITURE_TABLE_BE;
    public static EntityType<BoardSeatEntity> BOARD_SEAT_ENTITY;
    public static CreativeModeTab CREATIVE_TAB;

    private BoardGamesMod() {}

    public static void registerBlocks(BiConsumer<ResourceLocation, Block> registrar) {
        SHOGI_TABLE_BLOCK = createTableBlock("shogi_table", BoardGameType.SHOGI);
        XIANGQI_TABLE_BLOCK = createTableBlock("xiangqi_table", BoardGameType.XIANGQI);
        CHESS_TABLE_BLOCK = createTableBlock("chess_table", BoardGameType.CHESS);
        GO_TABLE_BLOCK = createTableBlock("go_table", BoardGameType.GO_19);
        BOARDGAME_TABLE_BLOCK = new BoardgameFurnitureTableBlock(woodProps("boardgame_table").dynamicShape());
        DEMO_BOARD_BLOCK = new DemoBoardBlock(woodProps("demo_board"));

        registrar.accept(id("shogi_table"), SHOGI_TABLE_BLOCK);
        registrar.accept(id("xiangqi_table"), XIANGQI_TABLE_BLOCK);
        registrar.accept(id("chess_table"), CHESS_TABLE_BLOCK);
        registrar.accept(id("go_table"), GO_TABLE_BLOCK);
        registrar.accept(id("boardgame_table"), BOARDGAME_TABLE_BLOCK);
        registrar.accept(id("demo_board"), DEMO_BOARD_BLOCK);
    }

    public static void registerItems(BiConsumer<ResourceLocation, Item> registrar) {
        registerBlockItem(registrar, "shogi_table", SHOGI_TABLE_BLOCK);
        registerBlockItem(registrar, "xiangqi_table", XIANGQI_TABLE_BLOCK);
        registerBlockItem(registrar, "chess_table", CHESS_TABLE_BLOCK);
        registerBlockItem(registrar, "go_table", GO_TABLE_BLOCK);
        registerBlockItem(registrar, "boardgame_table", BOARDGAME_TABLE_BLOCK);
        registerBlockItem(registrar, "demo_board", DEMO_BOARD_BLOCK);
    }

    private static void registerBlockItem(BiConsumer<ResourceLocation, Item> registrar, String name, Block block) {
        ResourceLocation key = id(name);
        Item.Properties props = new Item.Properties();
        //? if >=1.21.2 {
        /*props = props.setId(ResourceKey.create(Registries.ITEM, key)).useBlockDescriptionPrefix();
        *///?}
        registrar.accept(key, new BlockItem(block, props));
    }

    public static void registerBlockEntities(BiConsumer<ResourceLocation, BlockEntityType<?>> registrar) {
        var platform = BoardGamesPlatform.get();
        BOARD_TABLE_BE = platform.createBlockEntityType(BoardGameBlockEntity::new,
                SHOGI_TABLE_BLOCK, XIANGQI_TABLE_BLOCK, CHESS_TABLE_BLOCK, GO_TABLE_BLOCK);
        DEMO_BOARD_BE = platform.createBlockEntityType(DemoBoardBlockEntity::new, DEMO_BOARD_BLOCK);
        FURNITURE_TABLE_BE = platform.createBlockEntityType(FurnitureTableBlockEntity::new, BOARDGAME_TABLE_BLOCK);

        registrar.accept(id("board_table"), BOARD_TABLE_BE);
        registrar.accept(id("demo_board"), DEMO_BOARD_BE);
        registrar.accept(id("furniture_table"), FURNITURE_TABLE_BE);
    }

    public static void registerEntityTypes(BiConsumer<ResourceLocation, EntityType<?>> registrar) {
        ResourceLocation key = id("board_seat");
        var builder = EntityType.Builder.<BoardSeatEntity>of(BoardSeatEntity::new, MobCategory.MISC)
                .sized(0.78f, 0.18f)
                .clientTrackingRange(8)
                .updateInterval(20);
        //? if >=1.21.2 {
        /*BOARD_SEAT_ENTITY = builder.build(ResourceKey.create(Registries.ENTITY_TYPE, key));
        *///?} else {
        BOARD_SEAT_ENTITY = builder.build("board_seat");
        //?}
        registrar.accept(key, BOARD_SEAT_ENTITY);
    }

    public static void registerCreativeTabs(BiConsumer<ResourceLocation, CreativeModeTab> registrar) {
        CREATIVE_TAB = BoardGamesPlatform.get().creativeTabBuilder()
                .title(Component.translatable("itemGroup.boardgames_for_minecraft.main"))
                .icon(() -> new ItemStack(SHOGI_TABLE_BLOCK))
                .displayItems((params, output) -> fillFunctionalBlocksTab(output::accept))
                .build();
        registrar.accept(id("boardgames_tab"), CREATIVE_TAB);
    }

    public static void fillFunctionalBlocksTab(Consumer<ItemLike> output) {
        output.accept(SHOGI_TABLE_BLOCK);
        output.accept(XIANGQI_TABLE_BLOCK);
        output.accept(CHESS_TABLE_BLOCK);
        output.accept(GO_TABLE_BLOCK);
        output.accept(BOARDGAME_TABLE_BLOCK);
        output.accept(DEMO_BOARD_BLOCK);
    }

    public static void onChunkLoad(ServerLevel level, LevelChunk chunk) {
        var sections = chunk.getSections();
        var origin = chunk.getPos();
        var pos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < sections.length; i++) {
            var section = sections[i];
            if (section == null || section.hasOnlyAir() || !section.maybeHas(BOARDGAME_TABLE_PREDICATE)) continue;
            int sectionY = level.getSectionYFromSectionIndex(i) * 16;
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        if (!section.getBlockState(x, y, z).is(BOARDGAME_TABLE_BLOCK)) continue;
                        pos.set(origin.getMinBlockX() + x, sectionY + y, origin.getMinBlockZ() + z);
                        // Old saves have the table block but no renderer block entity yet.
                        BlockPos found = pos.immutable();
                        chunk.getBlockEntity(found, LevelChunk.EntityCreationType.IMMEDIATE);
                        level.scheduleTick(found, BOARDGAME_TABLE_BLOCK, 1);
                    }
                }
            }
        }
    }

    public static void handleTableAction(ServerPlayer player, BoardGamePayloads.TableActionPayload payload) {
        if (player.level().getBlockEntity(payload.pos()) instanceof BoardGameBlockEntity be) {
            be.handleAction(player, payload.action(), payload.arg());
        }
    }

    public static void logInitialized() {
        LOGGER.info("Initialized {} with shogi_table, xiangqi_table, chess_table, go_table, boardgame_table, and demo_board", MOD_ID);
    }

    private static BlockBehaviour.Properties woodProps(String name) {
        BlockBehaviour.Properties props = BlockBehaviour.Properties.of()
                .mapColor(MapColor.WOOD)
                .strength(2.0f, 3.0f)
                //? if >=26.4 {
                /*.sound(BlockSoundSets.WOOD)
                *///?} else {
                .sound(SoundType.WOOD)
                //?}
                .noOcclusion();
        //? if >=1.21.2 {
        /*props = props.setId(ResourceKey.create(Registries.BLOCK, id(name)));
        *///?}
        return props;
    }

    private static BoardTableBlock createTableBlock(String name, BoardGameType defaultType) {
        return new BoardTableBlock(defaultType, woodProps(name));
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
