//? if fabric {
package cn.salasasa.boardgames.fabric;

import cn.salasasa.boardgames.BoardGamesMod;
import cn.salasasa.boardgames.client.BoardGamesClient;
import cn.salasasa.boardgames.client.platform.BoardGamesClientPlatform;
import cn.salasasa.boardgames.client.render.BoardTableBlockEntityRenderer;
import cn.salasasa.boardgames.client.render.DemoBoardBlockEntityRenderer;
import cn.salasasa.boardgames.client.render.FurnitureTableRenderer;
import cn.salasasa.boardgames.client.render.ZabutonSeatRenderer;
import cn.salasasa.boardgames.network.BoardGamePayloads;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
//? if <1.21.4 {
import net.fabricmc.fabric.api.client.model.loading.v1.FabricBakedModelManager;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.resources.ResourceLocation;
//?}
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
//? if <26.4 {
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
//?} else {
/*import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.core.Registry;
*///?}
//? if >=26.1 {
/*import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
*///?} else {
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
//?}
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public final class FabricBoardGamesClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        BoardGamesClientPlatform.init(new BoardGamesClientPlatform() {
            @Override
            public void sendToServer(CustomPacketPayload payload) {
                ClientPlayNetworking.send(payload);
            }

            @Override
            public boolean canSendToServer(CustomPacketPayload.Type<?> type) {
                return ClientPlayNetworking.canSend(type);
            }

            //? if <1.21.4 {
            @Override
            public BakedModel getHeldModel(ModelManager manager, ResourceLocation modelId) {
                return ((FabricBakedModelManager) manager).getModel(modelId);
            }
            //?}
        });

        //? if <1.21.4 {
        ModelLoadingPlugin.register(context -> context.addModels(BoardGamesClient.HELD_MODEL_IDS));
        //?}
        //? if >=26.4 {
        /*Registry.register(BuiltInClientRegistries.BLOCK_ENTITY_RENDERER, BoardGamesMod.id("board_table"),
                (net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider<cn.salasasa.boardgames.blockentity.BoardGameBlockEntity, BoardTableBlockEntityRenderer.State>) BoardTableBlockEntityRenderer::new);
        Registry.register(BuiltInClientRegistries.BLOCK_ENTITY_RENDERER, BoardGamesMod.id("demo_board"),
                (net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider<cn.salasasa.boardgames.blockentity.DemoBoardBlockEntity, DemoBoardBlockEntityRenderer.State>) DemoBoardBlockEntityRenderer::new);
        Registry.register(BuiltInClientRegistries.BLOCK_ENTITY_RENDERER, BoardGamesMod.id("furniture_table"),
                (net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider<cn.salasasa.boardgames.blockentity.FurnitureTableBlockEntity, FurnitureTableRenderer.State>) FurnitureTableRenderer::new);
        Registry.register(BuiltInClientRegistries.ENTITY_RENDERER, BoardGamesMod.id("board_seat"),
                (net.minecraft.client.renderer.entity.EntityRendererProvider<cn.salasasa.boardgames.entity.BoardSeatEntity>) ZabutonSeatRenderer::new);
        *///?} else {
        BlockEntityRenderers.register(BoardGamesMod.BOARD_TABLE_BE, BoardTableBlockEntityRenderer::new);
        BlockEntityRenderers.register(BoardGamesMod.DEMO_BOARD_BE, DemoBoardBlockEntityRenderer::new);
        BlockEntityRenderers.register(BoardGamesMod.FURNITURE_TABLE_BE, FurnitureTableRenderer::new);
        EntityRendererRegistry.register(BoardGamesMod.BOARD_SEAT_ENTITY, ZabutonSeatRenderer::new);
        //?}

        ClientTickEvents.END_CLIENT_TICK.register(BoardGamesClient::onClientTick);
        //? if >=26.4 {
        /*HudElementRegistry.addLast(BoardGamesMod.id("hud"), BoardGamesClient::onRenderHud);
        *///?} else if >=26.1 {
        /*HudElementRegistry.addLast(BoardGamesMod.id("hud"), (graphics, tickCounter) -> BoardGamesClient.onRenderHud(graphics));
        *///?} else {
        HudRenderCallback.EVENT.register((graphics, tickCounter) -> BoardGamesClient.onRenderHud(graphics));
        //?}

        ClientPlayNetworking.registerGlobalReceiver(BoardGamePayloads.OpenBoardScreenPayload.TYPE, (payload, context) ->
                context.client().execute(() -> BoardGamesClient.handleOpenBoardScreen(context.client(), payload)));
        ClientPlayNetworking.registerGlobalReceiver(BoardGamePayloads.DemoHeldPayload.TYPE, (payload, context) ->
                context.client().execute(() -> BoardGamesClient.handleDemoHeld(payload)));
    }
}
//?}
