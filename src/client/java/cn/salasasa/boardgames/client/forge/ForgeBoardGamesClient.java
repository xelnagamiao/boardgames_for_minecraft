//? if forge {
/*package cn.salasasa.boardgames.client.forge;

import cn.salasasa.boardgames.BoardGamesMod;
import cn.salasasa.boardgames.client.BoardGamesClient;
import cn.salasasa.boardgames.client.platform.BoardGamesClientPlatform;
import cn.salasasa.boardgames.client.render.BoardTableBlockEntityRenderer;
import cn.salasasa.boardgames.client.render.DemoBoardBlockEntityRenderer;
import cn.salasasa.boardgames.client.render.FurnitureTableRenderer;
import cn.salasasa.boardgames.client.render.ZabutonSeatRenderer;
import cn.salasasa.boardgames.forge.ForgeBoardGamesMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = BoardGamesMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ForgeBoardGamesClient {
    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        BoardGamesClientPlatform.init(new BoardGamesClientPlatform() {
            @Override
            public void sendToServer(Object payload) {
                ForgeBoardGamesMod.CHANNEL.sendToServer(payload);
            }

            @Override
            public boolean canSendToServer(ResourceLocation id) {
                return Minecraft.getInstance().getConnection() != null;
            }

            @Override
            public BakedModel getHeldModel(ModelManager manager, ResourceLocation modelId) {
                return manager.getModel(modelId);
            }
        });

        ForgeBoardGamesMod.clientOpenBoardHandler = payload ->
                BoardGamesClient.handleOpenBoardScreen(Minecraft.getInstance(), payload);
        ForgeBoardGamesMod.clientDemoHeldHandler = BoardGamesClient::handleDemoHeld;
    }

    @SubscribeEvent
    public static void onRegisterAdditionalModels(ModelEvent.RegisterAdditional event) {
        for (ResourceLocation id : BoardGamesClient.HELD_MODEL_IDS) {
            event.register(id);
        }
    }

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(BoardGamesMod.BOARD_TABLE_BE, BoardTableBlockEntityRenderer::new);
        event.registerBlockEntityRenderer(BoardGamesMod.DEMO_BOARD_BE, DemoBoardBlockEntityRenderer::new);
        event.registerBlockEntityRenderer(BoardGamesMod.FURNITURE_TABLE_BE, FurnitureTableRenderer::new);
        event.registerEntityRenderer(BoardGamesMod.BOARD_SEAT_ENTITY, ZabutonSeatRenderer::new);
    }

    @Mod.EventBusSubscriber(modid = BoardGamesMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
    public static final class ForgeEvents {
        @SubscribeEvent
        public static void onClientTick(TickEvent.ClientTickEvent event) {
            if (event.phase == TickEvent.Phase.END) {
                BoardGamesClient.onClientTick(Minecraft.getInstance());
            }
        }

        @SubscribeEvent
        public static void onRenderGui(RenderGuiOverlayEvent.Post event) {
            if (event.getOverlay() == VanillaGuiOverlay.HOTBAR.type()) {
                BoardGamesClient.onRenderHud(event.getGuiGraphics());
            }
        }
    }
}
*///?}
