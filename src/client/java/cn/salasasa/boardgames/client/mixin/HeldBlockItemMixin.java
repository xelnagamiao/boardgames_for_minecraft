package cn.salasasa.boardgames.client.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
//? if <1.21.4 {
import cn.salasasa.boardgames.BoardGamesMod;
import cn.salasasa.boardgames.client.platform.BoardGamesClientPlatform;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
//?}

//? if <1.21.4 {
@Mixin(ItemRenderer.class)
//?} else {
/*@Mixin(Minecraft.class)
*///?}
abstract class HeldBlockItemMixin {
    //? if <1.21.4 {
    @ModifyVariable(method = "render", at = @At("HEAD"), argsOnly = true)
    private BakedModel boardgames$heldModel(BakedModel inventoryModel, ItemStack stack, ItemDisplayContext view) {
        if (!view.firstPerson() && view != ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                && view != ItemDisplayContext.THIRD_PERSON_RIGHT_HAND) return inventoryModel;
        var itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (!(itemId.getNamespace().equals(BoardGamesMod.MOD_ID))) return inventoryModel;
        var manager = Minecraft.getInstance().getModelManager();
        var model = BoardGamesClientPlatform.get().getHeldModel(manager, BoardGamesMod.id("held/" + itemId.getPath()));
        return model == null || model == manager.getMissingModel() ? inventoryModel : model;
    }
    //?}
}
