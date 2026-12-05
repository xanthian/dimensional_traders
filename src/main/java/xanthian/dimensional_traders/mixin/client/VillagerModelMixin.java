package xanthian.dimensional_traders.mixin.client;

import net.minecraft.client.model.npc.VillagerModel;
import net.minecraft.client.renderer.entity.state.VillagerRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xanthian.dimensional_traders.client.RoundedHatBrim;

@Mixin(VillagerModel.class)
abstract class VillagerModelMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/VillagerRenderState;)V", at = @At("TAIL"))
    private void dimensionalTraders$roundedBrim(VillagerRenderState state, CallbackInfo ci) {
        if (state.getVillagerData() == null) return;
        var key = state.getVillagerData().profession().unwrapKey();
        if (key.isEmpty()) return;
        var head = ((VillagerModel) (Object) this).getHead();
        if (head.hasChild("hat") && head.getChild("hat").hasChild("hat_rim")) {
            RoundedHatBrim.apply(head.getChild("hat").getChild("hat_rim"), key.get().identifier());
        }
    }
}
