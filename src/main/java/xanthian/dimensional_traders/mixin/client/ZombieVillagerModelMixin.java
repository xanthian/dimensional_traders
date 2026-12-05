package xanthian.dimensional_traders.mixin.client;

import net.minecraft.client.model.monster.zombie.ZombieVillagerModel;
import net.minecraft.client.renderer.entity.state.ZombieVillagerRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xanthian.dimensional_traders.client.RoundedHatBrim;

@Mixin(ZombieVillagerModel.class)
abstract class ZombieVillagerModelMixin {
    // Zombie villagers inherit setupAnim from HumanoidModel; this override runs during that setup.
    @Inject(method = "setupAttackAnimation(Lnet/minecraft/client/renderer/entity/state/ZombieVillagerRenderState;)V", at = @At("TAIL"))
    private void dimensionalTraders$roundedZombieBrim(ZombieVillagerRenderState state, CallbackInfo ci) {
        if (state.getVillagerData() == null) return;
        var key = state.getVillagerData().profession().unwrapKey();
        if (key.isEmpty()) return;
        var head = ((ZombieVillagerModel<?>) (Object) this).getHead();
        if (head.hasChild("hat") && head.getChild("hat").hasChild("hat_rim")) {
            RoundedHatBrim.apply(head.getChild("hat").getChild("hat_rim"), key.get().identifier(), "zombie_villager");
        }
    }
}
