package xanthian.dimensional_traders.util;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

public final class DimensionTradeAccess {
    private DimensionTradeAccess() {}

    public static @Nullable String requiredDimension(Villager villager) {
        var key = villager.getVillagerData().profession().unwrapKey();
        if (key.isEmpty() || !key.get().identifier().getNamespace().equals("dimensional_traders")) return null;
        return switch (key.get().identifier().getPath()) {
            case "nether_trader" -> "nether";
            case "end_trader" -> "end";
            default -> null;
        };
    }

    public static boolean canTrade(ServerPlayer player, Villager villager) {
        String dimension = requiredDimension(villager);
        if (dimension == null) return true;
        if (player.level().dimension().equals(dimension.equals("nether") ? Level.NETHER : Level.END)) return true;
        var advancement = player.level().getServer().getAdvancements().get(Identifier.parse(
                "minecraft:story/enter_the_" + dimension));
        return advancement != null && player.getAdvancements().getOrStartProgress(advancement).isDone();
    }
}
