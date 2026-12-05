package xanthian.dimensional_traders.block;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import xanthian.dimensional_traders.Initialise;

public final class ModBlocks {
    public static final Block NETHER_TRADER_STALL = register("nether_trader_stall", Blocks.BLACKSTONE);
    public static final Block END_TRADER_STALL = register("end_trader_stall", Blocks.END_STONE);

    private static Block register(String name, Block base) {
        var id = Identifier.fromNamespaceAndPath(Initialise.MOD_ID, name);
        var key = ResourceKey.create(Registries.BLOCK, id);
        Block block = Registry.register(BuiltInRegistries.BLOCK, key,
                new TraderBlock(BlockBehaviour.Properties.ofFullCopy(base).noOcclusion().setId(key)));
        Registry.register(BuiltInRegistries.ITEM, id, new BlockItem(block,
                new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).useBlockDescriptionPrefix()));
        return block;
    }
    public static void registerBlocks() {}
}
