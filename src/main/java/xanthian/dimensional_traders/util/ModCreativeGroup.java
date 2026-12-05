package xanthian.dimensional_traders.util;

import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import xanthian.dimensional_traders.Initialise;
import xanthian.dimensional_traders.block.ModBlocks;

public final class ModCreativeGroup {
    public static final CreativeModeTab ITEM_GROUP = Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB,
            Identifier.fromNamespaceAndPath(Initialise.MOD_ID, "dimensional_traders"), FabricCreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.dimensional_traders"))
                    .icon(() -> new ItemStack(Blocks.EMERALD_BLOCK))
                    .displayItems((context, entries) -> {
                        entries.accept(ModBlocks.END_TRADER_STALL);
                        entries.accept(ModBlocks.NETHER_TRADER_STALL);
                    }).build());
    public static void registerItemGroup() {}
}
