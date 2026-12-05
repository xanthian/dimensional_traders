package xanthian.dimensional_traders.entity;

import com.google.common.collect.ImmutableSet;
import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import xanthian.dimensional_traders.Initialise;
import xanthian.dimensional_traders.block.ModBlocks;
import xanthian.dimensional_traders.block.TraderBlock;
import java.util.stream.Collectors;

public final class ModVillagers {
    public static void registerTrades() {
        register("nether_trader", ModBlocks.NETHER_TRADER_STALL);
        register("end_trader", ModBlocks.END_TRADER_STALL);
    }
    private static void register(String name, Block stall) {
        var id = Identifier.fromNamespaceAndPath(Initialise.MOD_ID, name);
        var poi = ResourceKey.create(Registries.POINT_OF_INTEREST_TYPE, id);
        PoiTypes.register(BuiltInRegistries.POINT_OF_INTEREST_TYPE, poi,
                stall.getStateDefinition().getPossibleStates().stream()
                        .filter(state -> state.getValue(TraderBlock.HALF) == DoubleBlockHalf.LOWER)
                        .collect(Collectors.toSet()), 1, 1);
        Registry.register(BuiltInRegistries.VILLAGER_PROFESSION, id, new VillagerProfession(
                Component.translatable("entity.dimensional_traders.villager." + name),
                holder -> holder.is(poi), holder -> holder.is(poi), ImmutableSet.of(), ImmutableSet.of(),
                SoundEvents.VILLAGER_WORK_TOOLSMITH, Int2ObjectMaps.emptyMap()));
    }
}
