//? if neoforge {
/*package cn.salasasa.boardgames.client.neoforge;

import cn.salasasa.boardgames.BoardGamesMod;
import cn.salasasa.boardgames.client.BoardGamesClient;
import cn.salasasa.boardgames.client.platform.BoardGamesClientPlatform;
import cn.salasasa.boardgames.client.render.BoardTableBlockEntityRenderer;
import cn.salasasa.boardgames.client.render.DemoBoardBlockEntityRenderer;
import cn.salasasa.boardgames.client.render.FurnitureTableRenderer;
import cn.salasasa.boardgames.client.render.ZabutonSeatRenderer;
import cn.salasasa.boardgames.neoforge.NeoForgeBoardGamesMod;
import net.minecraft.client.Minecraft;
//? if <1.21.4 {
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.ModelEvent;
//?}
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
//? if >=26.4 {
/^import net.minecraft.client.core.registries.ClientRegistries;
import net.neoforged.neoforge.client.event.RenderHudEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
^///?} else {
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
//?}
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

@Mod(value = BoardGamesMod.MOD_ID, dist = Dist.CLIENT)
public final class NeoForgeBoardGamesClient {
    public NeoForgeBoardGamesClient(IEventBus modBus) {
        BoardGamesClientPlatform.init(new BoardGamesClientPlatform() {
            @Override
            public void sendToServer(CustomPacketPayload payload) {
                //? if >=1.21.5 {
                /^net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(payload);
                ^///?} else {
                PacketDistributor.sendToServer(payload);
                //?}
            }

            @Override
            public boolean canSendToServer(CustomPacketPayload.Type<?> type) {
                var conn = Minecraft.getInstance().getConnection();
                return conn != null && conn.hasChannel(type);
            }

            //? if <1.21.4 {
            @Override
            public BakedModel getHeldModel(ModelManager manager, ResourceLocation modelId) {
                return manager.getModel(ModelResourceLocation.standalone(modelId));
            }
            //?}
        });

        NeoForgeBoardGamesMod.clientOpenBoardHandler = payload ->
                BoardGamesClient.handleOpenBoardScreen(Minecraft.getInstance(), payload);
        NeoForgeBoardGamesMod.clientDemoHeldHandler = BoardGamesClient::handleDemoHeld;

        //? if <1.21.4 {
        modBus.addListener(NeoForgeBoardGamesClient::onRegisterAdditionalModels);
        //?}
        //? if >=26.4 {
        /^modBus.addListener(NeoForgeBoardGamesClient::onRegisterClient);
        ^///?} else {
        modBus.addListener(NeoForgeBoardGamesClient::onRegisterRenderers);
        //?}

        NeoForge.EVENT_BUS.addListener(NeoForgeBoardGamesClient::onClientTick);
        //? if >=26.4 {
        /^NeoForge.EVENT_BUS.addListener(NeoForgeBoardGamesClient::onRenderHud);
        ^///?} else {
        NeoForge.EVENT_BUS.addListener(NeoForgeBoardGamesClient::onRenderGui);
        //?}
    }

    //? if <1.21.4 {
    private static void onRegisterAdditionalModels(ModelEvent.RegisterAdditional event) {
        for (ResourceLocation id : BoardGamesClient.HELD_MODEL_IDS) {
            event.register(ModelResourceLocation.standalone(id));
        }
    }
    //?}

    //? if >=26.4 {
    /^private static void onRegisterClient(RegisterEvent event) {
        event.register(ClientRegistries.BLOCK_ENTITY_RENDERER, helper -> {
            helper.register(BoardGamesMod.id("board_table"),
                    (net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider<cn.salasasa.boardgames.blockentity.BoardGameBlockEntity, BoardTableBlockEntityRenderer.State>) BoardTableBlockEntityRenderer::new);
            helper.register(BoardGamesMod.id("demo_board"),
                    (net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider<cn.salasasa.boardgames.blockentity.DemoBoardBlockEntity, DemoBoardBlockEntityRenderer.State>) DemoBoardBlockEntityRenderer::new);
            helper.register(BoardGamesMod.id("furniture_table"),
                    (net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider<cn.salasasa.boardgames.blockentity.FurnitureTableBlockEntity, FurnitureTableRenderer.State>) FurnitureTableRenderer::new);
        });
        event.register(ClientRegistries.ENTITY_RENDERER, helper ->
                helper.register(BoardGamesMod.id("board_seat"),
                        (net.minecraft.client.renderer.entity.EntityRendererProvider<cn.salasasa.boardgames.entity.BoardSeatEntity>) ZabutonSeatRenderer::new));
    }

    private static void onRenderHud(RenderHudEvent.Post event) {
        BoardGamesClient.onRenderHud(event.getGuiGraphics());
    }
    ^///?} else {
    private static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(BoardGamesMod.BOARD_TABLE_BE, BoardTableBlockEntityRenderer::new);
        event.registerBlockEntityRenderer(BoardGamesMod.DEMO_BOARD_BE, DemoBoardBlockEntityRenderer::new);
        event.registerBlockEntityRenderer(BoardGamesMod.FURNITURE_TABLE_BE, FurnitureTableRenderer::new);
        event.registerEntityRenderer(BoardGamesMod.BOARD_SEAT_ENTITY, ZabutonSeatRenderer::new);
    }

    private static void onRenderGui(RenderGuiEvent.Post event) {
        BoardGamesClient.onRenderHud(event.getGuiGraphics());
    }
    //?}

    private static void onClientTick(ClientTickEvent.Post event) {
        BoardGamesClient.onClientTick(Minecraft.getInstance());
    }
}
*///?}
