package cn.salasasa.boardgames.client.mixin;

import cn.salasasa.boardgames.BoardGamesMod;
import net.fabricmc.fabric.api.client.model.loading.v1.FabricBakedModelManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ItemRenderer.class)
abstract class HeldBlockItemMixin {
    @ModifyVariable(method = "render", at = @At("HEAD"), argsOnly = true)
    private BakedModel boardgames$heldModel(BakedModel inventoryModel, ItemStack stack, ItemDisplayContext view) {
        if (!view.firstPerson() && view != ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                && view != ItemDisplayContext.THIRD_PERSON_RIGHT_HAND) return inventoryModel;
        var itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (!(itemId.getNamespace().equals(BoardGamesMod.MOD_ID))) return inventoryModel;
        var manager = Minecraft.getInstance().getModelManager();
        var model = ((FabricBakedModelManager) manager).getModel(BoardGamesMod.id("held/" + itemId.getPath()));
        return model == manager.getMissingModel() ? inventoryModel : model;
    }
}
