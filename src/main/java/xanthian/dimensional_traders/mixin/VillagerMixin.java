package xanthian.dimensional_traders.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.villager.Villager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xanthian.dimensional_traders.config.TradeConfig;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.spongepowered.asm.mixin.Unique;
import xanthian.dimensional_traders.util.MasterTradeProtection;

@Mixin(Villager.class)
abstract class VillagerMixin implements MasterTradeProtection {
    @Inject(method = "startTrading", at = @At("HEAD"), cancellable = true)
    private void dimensionalTraders$requireDimensionVisit(net.minecraft.world.entity.player.Player player, CallbackInfo ci) {
        var villager = (Villager) (Object) this;
        if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer
                && !xanthian.dimensional_traders.util.DimensionTradeAccess.canTrade(serverPlayer, villager)) {
            String dimension = xanthian.dimensional_traders.util.DimensionTradeAccess.requiredDimension(villager);
            serverPlayer.sendOverlayMessage(net.minecraft.network.chat.Component.translatable(
                    "message.dimensional_traders.visit_" + dimension));
            ci.cancel();
        }
    }

    @Unique private int dimensionalTraders$masterTradeStart = -1;

    @Override
    public void dimensionalTraders$setMasterTradeStart(int index) {
        dimensionalTraders$masterTradeStart = index;
    }

    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void dimensionalTraders$saveMasterTier(ValueOutput output, CallbackInfo ci) {
        if (dimensionalTraders$masterTradeStart >= 0) output.putInt("dimensional_traders_master_trade_start", dimensionalTraders$masterTradeStart);
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void dimensionalTraders$readMasterTier(ValueInput input, CallbackInfo ci) {
        dimensionalTraders$masterTradeStart = input.getIntOr("dimensional_traders_master_trade_start", -1);
    }

    @WrapOperation(method = "updateSpecialPrices", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/trading/MerchantOffer;addToSpecialPriceDiff(I)V"))
    private void dimensionalTraders$protectMasterPrices(MerchantOffer offer, int change, Operation<Void> original) {
        var villager = (Villager) (Object) this;
        var key = villager.getVillagerData().profession().unwrapKey();
        boolean dimensionalMaster = villager.getVillagerData().level() == 5 && key.isPresent()
                && key.get().identifier().getNamespace().equals("dimensional_traders")
                && (key.get().identifier().getPath().equals("nether_trader") || key.get().identifier().getPath().equals("end_trader"));
        if (dimensionalMaster && dimensionalTraders$masterTradeStart < 0) {
            // Older saves predate tier tracking; vanilla adds the final two offers at master.
            dimensionalTraders$masterTradeStart = Math.max(0, villager.getOffers().size() - 2);
        }
        if (dimensionalMaster && change < 0 && villager.getOffers().indexOf(offer) >= dimensionalTraders$masterTradeStart) return;
        original.call(offer, change);
    }
    // Invoked by Mixin via dimensional_traders.mixins.json; supplies these professions' CSV offers.
    @Inject(method = "updateTrades", at = @At("HEAD"), cancellable = true)
    private void dimensionalTraders$addOffers(ServerLevel level, CallbackInfo ci) {
        if (TradeConfig.addOffers((Villager) (Object) this)) ci.cancel();
    }
}
