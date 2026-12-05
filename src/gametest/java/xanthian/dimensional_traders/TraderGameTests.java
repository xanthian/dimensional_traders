package xanthian.dimensional_traders;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import xanthian.dimensional_traders.block.ModBlocks;
import xanthian.dimensional_traders.block.TraderBlock;
import xanthian.dimensional_traders.config.TradeConfig;

public class TraderGameTests {
    @GameTest
    public void defaultTradeRewardsAreUniqueAcrossLevels(GameTestHelper helper) throws Exception {
        for (String profession : new String[]{"nether_trader", "end_trader"}) {
            var soldItems = new java.util.HashSet<String>();
            var exchanges = new java.util.HashSet<String>();
            for (int level = 1; level <= 5; level++) {
                String path = "/trades/" + profession + "/level_" + level + ".csv";
                try (var reader = new java.io.InputStreamReader(java.util.Objects.requireNonNull(getClass().getResourceAsStream(path)), java.nio.charset.StandardCharsets.UTF_8)) {
                    var rows = xanthian.dimensional_traders.config.TradeCsv.parse(reader, error -> { throw new AssertionError(error); });
                    for (var row : rows) {
                        helper.assertTrue(exchanges.add(row.input() + "->" + row.output()), "No repeated exchange across levels for " + profession);
                        if (!row.output().equals("minecraft:emerald")) {
                            helper.assertTrue(soldItems.add(row.output()), "No repeated item reward across levels for " + profession + ": " + row.output());
                        }
                        if (level <= 2) helper.assertTrue(!row.input().equals("minecraft:emerald"), "Early payments remain dimensional resources");
                    }
                }
            }
        }
        helper.succeed();
    }
    @GameTest
    public void eachPlayerNeedsTheirOwnDimensionVisit(GameTestHelper helper) throws Exception {
        var player = helper.makeMockServerPlayerInLevel();
        var newcomer = helper.makeMockServerPlayerInLevel();
        var start = Villager.class.getDeclaredMethod("startTrading", net.minecraft.world.entity.player.Player.class);
        start.setAccessible(true);
        for (String dimension : new String[]{"nether", "end"}) {
            var trader = helper.spawn(EntityTypes.VILLAGER, 2, 2, 2);
            trader.setNoAi(true);
            trader.setVillagerData(trader.getVillagerData().withProfession(BuiltInRegistries.VILLAGER_PROFESSION.getOrThrow(
                    ResourceKey.create(Registries.VILLAGER_PROFESSION, Identifier.parse("dimensional_traders:" + dimension + "_trader")))).withLevel(5));
            helper.assertTrue(!xanthian.dimensional_traders.util.DimensionTradeAccess.canTrade(player, trader), "Unvisited dimension blocks even a master trader");
            start.invoke(trader, newcomer);
            helper.assertTrue(trader.getTradingPlayer() == null && newcomer.containerMenu == newcomer.inventoryMenu,
                    "Unqualified player cannot open the merchant screen");
            var milestone = java.util.Objects.requireNonNull(helper.getLevel().getServer().getAdvancements().get(
                    Identifier.parse("minecraft:story/enter_the_" + dimension)));
            for (String criterion : milestone.value().criteria().keySet()) player.getAdvancements().award(milestone, criterion);
            helper.assertTrue(xanthian.dimensional_traders.util.DimensionTradeAccess.canTrade(player, trader), "Vanilla visit advancement unlocks trading after returning home");
            helper.assertTrue(!xanthian.dimensional_traders.util.DimensionTradeAccess.canTrade(newcomer, trader), "Another player's visit does not unlock trading");
            trader.discard();
        }
        var farmer = helper.spawn(EntityTypes.VILLAGER, 3, 2, 3);
        farmer.setVillagerData(farmer.getVillagerData().withProfession(BuiltInRegistries.VILLAGER_PROFESSION.getOrThrow(VillagerProfession.FARMER)));
        helper.assertTrue(xanthian.dimensional_traders.util.DimensionTradeAccess.canTrade(newcomer, farmer), "Vanilla villagers are unaffected");
        helper.succeed();
    }
    @GameTest
    public void masterOffersRejectDiscountsAndSurviveSaving(GameTestHelper helper) throws Exception {
        var prices = Villager.class.getDeclaredMethod("updateSpecialPrices", net.minecraft.world.entity.player.Player.class);
        prices.setAccessible(true);
        var hero = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        hero.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.HERO_OF_THE_VILLAGE, 600, 4));
        for (String name : new String[]{"nether_trader", "end_trader"}) {
            var trader = helper.spawn(EntityTypes.VILLAGER, 2, 2, 2);
            trader.setNoAi(true);
            trader.setVillagerData(trader.getVillagerData().withProfession(BuiltInRegistries.VILLAGER_PROFESSION.getOrThrow(
                    ResourceKey.create(Registries.VILLAGER_PROFESSION, Identifier.parse("dimensional_traders:" + name)))));
            trader.getOffers();
            for (int level = 2; level <= 5; level++) {
                trader.setVillagerData(trader.getVillagerData().withLevel(level));
                TradeConfig.addOffers(trader);
            }
            int masterStart = trader.getOffers().size() - 2;
            trader.getGossips().add(hero.getUUID(), net.minecraft.world.entity.ai.gossip.GossipType.MAJOR_POSITIVE, 100);
            prices.invoke(trader, hero);
            for (int i = 0; i < trader.getOffers().size(); i++) {
                var offer = trader.getOffers().get(i);
                helper.assertTrue(i < masterStart ? offer.getSpecialPriceDiff() < 0 : offer.getSpecialPriceDiff() == 0,
                        "Only master-tier discounts are blocked, including Hero and reputation");
            }
            var saved = net.minecraft.world.level.storage.TagValueOutput.createWithContext(net.minecraft.util.ProblemReporter.DISCARDING, helper.getLevel().registryAccess());
            trader.saveWithoutId(saved);
            var tag = saved.buildResult();
            var restored = helper.spawn(EntityTypes.VILLAGER, 3, 2, 3);
            restored.load(net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), tag));
            prices.invoke(restored, hero);
            helper.assertTrue(restored.getOffers().getLast().getSpecialPriceDiff() == 0, "Protection survives entity save/load");
            var wire = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), helper.getLevel().registryAccess());
            try {
                net.minecraft.world.item.trading.MerchantOffers.STREAM_CODEC.encode(wire, restored.getOffers().copy());
                var received = net.minecraft.world.item.trading.MerchantOffers.STREAM_CODEC.decode(wire);
                helper.assertTrue(received.getLast().getCostA().getCount() == received.getLast().getBaseCostA().getCount(), "Client receives undiscounted master price");
            } finally { wire.release(); }
            // Pre-upgrade saves used vanilla's final two master offers, without the tracking field.
            tag.remove("dimensional_traders_master_trade_start");
            restored.load(net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), tag));
            prices.invoke(restored, hero);
            helper.assertTrue(restored.getOffers().getLast().getSpecialPriceDiff() == 0, "Existing default master villagers are protected");
            var disliked = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
            restored.getGossips().add(disliked.getUUID(), net.minecraft.world.entity.ai.gossip.GossipType.MAJOR_NEGATIVE, 100);
            prices.invoke(restored, disliked);
            helper.assertTrue(restored.getOffers().getLast().getSpecialPriceDiff() > 0, "Negative reputation still raises prices");
            trader.discard();
            restored.discard();
        }
        var farmer = helper.spawn(EntityTypes.VILLAGER, 4, 2, 4);
        farmer.setVillagerData(farmer.getVillagerData().withProfession(BuiltInRegistries.VILLAGER_PROFESSION.getOrThrow(VillagerProfession.FARMER)).withLevel(5));
        prices.invoke(farmer, hero);
        helper.assertTrue(farmer.getOffers().stream().anyMatch(offer -> offer.getSpecialPriceDiff() < 0), "Vanilla master villagers keep discounts");
        helper.succeed();
    }
    @GameTest
    public void malformedCsvUsesCompleteBundledPool(GameTestHelper helper) throws Exception {
        var root = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("dimensional_traders/trades");
        var file = root.resolve("nether_trader/level_1.csv");
        byte[] original = java.nio.file.Files.readAllBytes(file);
        var otherFile = root.resolve("end_trader/level_1.csv");
        byte[] otherOriginal = java.nio.file.Files.readAllBytes(otherFile);
        var profession = BuiltInRegistries.VILLAGER_PROFESSION.getOrThrow(ResourceKey.create(
                Registries.VILLAGER_PROFESSION, Identifier.parse("dimensional_traders:nether_trader")));
        java.util.List<xanthian.dimensional_traders.config.TradeCsv.Row> defaults;
        try (var source = new java.io.InputStreamReader(java.util.Objects.requireNonNull(getClass().getResourceAsStream(
                "/trades/nether_trader/level_1.csv")), java.nio.charset.StandardCharsets.UTF_8)) {
            defaults = xanthian.dimensional_traders.config.TradeCsv.parse(source, error -> { throw new AssertionError(error); });
        }
        String headerAndCustomTrade = "input,amount,output,amount,xp,stock\nminecraft:emerald,1,minecraft:diamond,64,20,30\n";
        String[] malformedFiles = {"", "wrong,header\n", headerAndCustomTrade + "too,few,columns\n",
                headerAndCustomTrade + "minecraft:emerald,0,minecraft:stone,1,1,8\n",
                headerAndCustomTrade + "missing_mod:no_item,1,minecraft:stone,1,1,8\n",
                headerAndCustomTrade + "minecraft:air,1,minecraft:stone,1,1,8\n",
                headerAndCustomTrade + "minecraft:emerald,1,minecraft:ender_pearl,17,1,8\n",
                headerAndCustomTrade + "minecraft:emerald,1,minecraft:stone,1,251,8\n",
                headerAndCustomTrade + "minecraft:emerald,1,minecraft:stone,1,1,0\n"};
        try {
            for (String malformed : malformedFiles) {
                java.nio.file.Files.writeString(file, malformed);
                TradeConfig.load();
                helper.assertTrue(java.nio.file.Files.readString(file).equals(malformed), "Malformed file is ignored without overwriting user edits");
                var trader = helper.spawn(EntityTypes.VILLAGER, 2, 2, 2);
                trader.setNoAi(true);
                trader.setVillagerData(trader.getVillagerData().withProfession(profession));
                helper.assertTrue(trader.getOffers().size() == 2, "Malformed file falls back to the complete default pool");
                for (var offer : trader.getOffers()) {
                    var row = new xanthian.dimensional_traders.config.TradeCsv.Row(
                            BuiltInRegistries.ITEM.getKey(offer.getBaseCostA().getItem()).toString(), offer.getBaseCostA().getCount(),
                            BuiltInRegistries.ITEM.getKey(offer.getResult().getItem()).toString(), offer.getResult().getCount(), offer.getXp(), offer.getMaxUses());
                    helper.assertTrue(defaults.contains(row), "Every fallback offer comes from bundled defaults, not the partial custom file");
                }
                trader.discard();
                helper.assertTrue(java.util.Arrays.equals(otherOriginal, java.nio.file.Files.readAllBytes(otherFile)), "Other CSVs are untouched");
            }
        } finally {
            java.nio.file.Files.write(file, original);
            TradeConfig.load();
        }
        helper.succeed();
    }
    @GameTest
    public void everyPromotionRequiresARestock(GameTestHelper helper) {
        for (String name : new String[]{"nether_trader", "end_trader"}) {
            var profession = BuiltInRegistries.VILLAGER_PROFESSION.getOrThrow(ResourceKey.create(
                    Registries.VILLAGER_PROFESSION, Identifier.parse("dimensional_traders:" + name)));
            for (int seed = 0; seed < 8; seed++) {
                var trader = helper.spawn(EntityTypes.VILLAGER, 2, 2, 2);
                trader.setNoAi(true);
                trader.setVillagerData(trader.getVillagerData().withProfession(profession));
                trader.getRandom().setSeed(seed);
                int restocks = 0;
                int transactions = 0;
                boolean restockedThisLevel = false;
                while (trader.getVillagerData().level() < 5 && transactions < 500) {
                    var next = trader.getOffers().stream().filter(offer -> !offer.isOutOfStock())
                            .max(java.util.Comparator.comparingInt(net.minecraft.world.item.trading.MerchantOffer::getXp));
                    if (next.isEmpty()) {
                        trader.restock();
                        restocks++;
                        restockedThisLevel = true;
                        helper.assertTrue(restocks <= 4, "Four restocks should suffice for the fastest route");
                    } else {
                        // Use vanilla's actual trade reward/level-up logic, including keeping earlier offers.
                        int previousLevel = trader.getVillagerData().level();
                        trader.notifyTrade(next.get());
                        transactions++;
                        if (trader.getVillagerData().level() > previousLevel) {
                            helper.assertTrue(restockedThisLevel, "Level " + previousLevel + " needs its own restock, even using older offers");
                            restockedThisLevel = false;
                        }
                    }
                }
                helper.assertTrue(trader.getVillagerData().level() == 5, "Trader reaches master");
                helper.assertTrue(restocks == 4, "Fastest tested route requires four restocks for " + name);
                trader.discard();
            }
        }
        helper.succeed();
    }
    @GameTest
    public void dimensionalMaterialsUnlockRecipes(GameTestHelper helper) {
        var inventory = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL).getInventory();
        for (String dimension : new String[]{"nether", "end"}) {
            var id = Identifier.parse("dimensional_traders:recipes/decorations/" + dimension + "_trader_stall");
            var advancement = java.util.Objects.requireNonNull(helper.getLevel().getServer().getAdvancements().get(id));
            var condition = (net.minecraft.advancements.triggers.InventoryChangeTrigger.TriggerInstance)
                    advancement.value().criteria().get("has_material").triggerInstance();
            var tag = net.minecraft.tags.TagKey.create(Registries.ITEM, Identifier.parse("dimensional_traders:" + dimension + "_stall_materials"));
            int matches = 0;
            for (var item : BuiltInRegistries.ITEM) {
                var stack = new net.minecraft.world.item.ItemStack(item);
                boolean expected = stack.is(tag);
                boolean actual = condition.matches(inventory, stack, 0, inventory.getContainerSize() - 1, 1);
                helper.assertTrue(actual == expected, "Recipe discovery must match the dimension tag for " + BuiltInRegistries.ITEM.getKey(item));
                if (actual) matches++;
            }
            helper.assertTrue(matches >= 10, "Dimension has a broad block palette for recipe discovery");
            helper.assertTrue(!condition.matches(inventory, new net.minecraft.world.item.ItemStack(Items.DIRT), 0, 35, 1), "Dirt must not unlock dimensional recipes");
            var sample = new net.minecraft.world.item.ItemStack(dimension.equals("end") ? Items.END_STONE : Items.NETHERRACK);
            helper.assertTrue(condition.matches(inventory, sample, 0, 35, 1), "Basic dimension stone unlocks recipe");
        }
        helper.succeed();
    }
    @GameTest
    public void stallsRequirePickaxes(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new net.minecraft.core.BlockPos(2, 2, 2));
        for (var block : new net.minecraft.world.level.block.Block[]{ModBlocks.NETHER_TRADER_STALL, ModBlocks.END_TRADER_STALL}) {
            for (var half : DoubleBlockHalf.values()) {
                var state = block.defaultBlockState().setValue(TraderBlock.HALF, half);
                for (var tool : new net.minecraft.world.item.ItemStack[]{net.minecraft.world.item.ItemStack.EMPTY,
                        new net.minecraft.world.item.ItemStack(Items.IRON_AXE), new net.minecraft.world.item.ItemStack(Items.WOODEN_PICKAXE),
                        new net.minecraft.world.item.ItemStack(Items.IRON_PICKAXE)}) {
                    var drops = net.minecraft.world.level.block.Block.getDrops(state, level, pos, null, null, tool);
                    boolean pickaxe = tool.is(net.minecraft.tags.ItemTags.PICKAXES);
                    helper.assertTrue(pickaxe ? drops.size() == 1 && drops.getFirst().is(block.asItem()) && drops.getFirst().getCount() == 1
                            : drops.isEmpty(), "Pickaxe-only drop for " + block + " " + half + " tool=" + tool + " drops=" + drops);
                }
                var explosion = new net.minecraft.world.level.storage.loot.LootParams.Builder(level)
                        .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, net.minecraft.world.phys.Vec3.atCenterOf(pos))
                        .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.TOOL, net.minecraft.world.item.ItemStack.EMPTY)
                        .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.EXPLOSION_RADIUS, 4F);
                helper.assertTrue(state.getDrops(explosion).isEmpty(), "Explosion never drops a stall");
            }
            for (var half : DoubleBlockHalf.values()) {
                helper.setBlock(2, 1, 2, net.minecraft.world.level.block.Blocks.STONE);
                helper.setBlock(2, 2, 2, block);
                helper.setBlock(2, 3, 2, block.defaultBlockState().setValue(TraderBlock.HALF, DoubleBlockHalf.UPPER));
                helper.destroyBlock(new net.minecraft.core.BlockPos(2, half == DoubleBlockHalf.LOWER ? 2 : 3, 2));
                helper.assertBlockPresent(net.minecraft.world.level.block.Blocks.AIR, 2, 2, 2);
                helper.assertBlockPresent(net.minecraft.world.level.block.Blocks.AIR, 2, 3, 2);
                helper.assertItemEntityNotPresent(block.asItem());
            }
        }
        helper.succeed();
    }
    @GameTest
    public void tradesAndRestocking(GameTestHelper helper) throws Exception {
        TradeConfig.load();
        for (String name : new String[]{"nether_trader", "end_trader"}) {
            var key = ResourceKey.create(Registries.VILLAGER_PROFESSION, Identifier.fromNamespaceAndPath(Initialise.MOD_ID, name));
            var profession = BuiltInRegistries.VILLAGER_PROFESSION.getOrThrow(key);
            for (int level = 1; level <= 5; level++) {
                Villager villager = helper.spawn(EntityTypes.VILLAGER, 2, 2, 2);
                villager.setNoAi(true);
                villager.setVillagerData(villager.getVillagerData().withProfession(profession).withLevel(level));
                var offers = villager.getOffers();
                helper.assertTrue(offers.size() == 2, "Two offers for " + name + " level " + level);
                for (var offer : offers) {
                    helper.assertTrue(!offer.getResult().isEmpty(), "Trade result must exist");
                    int expectedStock = level < 5 ? 4 : offer.getResult().is(Items.NETHERITE_SCRAP) || offer.getResult().is(Items.DIAMOND) ? 1
                            : offer.getResult().is(Items.SHULKER_SHELL) ? 2 : 12;
                    helper.assertTrue(offer.getMaxUses() == expectedStock, "Stock respects progression balance");
                    offer.setToOutOfStock();
                }
                villager.restock();
                helper.assertTrue(offers.stream().noneMatch(offer -> offer.isOutOfStock()), "Vanilla restock resets CSV offers");
                villager.discard();
            }
        }
        Villager farmer = helper.spawn(EntityTypes.VILLAGER, 3, 2, 3);
        farmer.setVillagerData(farmer.getVillagerData().withProfession(BuiltInRegistries.VILLAGER_PROFESSION.getOrThrow(VillagerProfession.FARMER)));
        helper.assertTrue(!TradeConfig.addOffers(farmer), "Vanilla profession is untouched");
        helper.assertTrue(!farmer.getOffers().isEmpty(), "Vanilla trades still generate");
        var csv = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir()
                .resolve("dimensional_traders/trades/nether_trader/level_1.csv");
        String original = java.nio.file.Files.readString(csv);
        try {
            String custom = "input,amount,output,amount,xp,stock\nminecraft:emerald,3,minecraft:stone,7,7,2\n";
            java.nio.file.Files.writeString(csv, custom);
            TradeConfig.load();
            helper.assertTrue(java.nio.file.Files.readString(csv).equals(custom), "Existing CSV is never overwritten");
            Villager customTrader = helper.spawn(EntityTypes.VILLAGER, 4, 2, 4);
            customTrader.setVillagerData(customTrader.getVillagerData().withProfession(BuiltInRegistries.VILLAGER_PROFESSION.getOrThrow(
                    ResourceKey.create(Registries.VILLAGER_PROFESSION, Identifier.parse("dimensional_traders:nether_trader")))));
            helper.assertTrue(customTrader.getOffers().size() == 1, "Custom pool replaces defaults");
            var offer = customTrader.getOffers().getFirst();
            helper.assertTrue(offer.getXp() == 7, "CSV villager XP overrides the level default");
            helper.assertTrue(offer.getMaxUses() == 2, "CSV stock overrides the level default");
            helper.assertTrue(offer.getResult().is(Items.STONE) && offer.getResult().getCount() == 7, "CSV output and amount applied");
            helper.assertTrue(offer.getBaseCostA().is(Items.EMERALD) && offer.getBaseCostA().getCount() == 3, "CSV payment applied");
            // Exercise the actual server-to-client packet codec, with a conflicting local CSV fixture.
            var localCsv = xanthian.dimensional_traders.config.TradeCsv.parse(new java.io.StringReader(
                    "input,amount,output,amount\nminecraft:emerald,1,minecraft:diamond,64\n"), error -> {
                throw new AssertionError(error);
            });
            helper.assertTrue(localCsv.getFirst().output().equals("minecraft:diamond"), "Local fixture differs from server");
            var packet = new net.minecraft.network.protocol.game.ClientboundMerchantOffersPacket(
                    1, customTrader.getOffers(), 1, customTrader.getVillagerXp(), true, true);
            var buffer = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), helper.getLevel().registryAccess());
            try {
                var codec = net.minecraft.network.protocol.game.ClientboundMerchantOffersPacket.STREAM_CODEC;
                codec.encode(buffer, packet);
                var received = codec.decode(buffer);
                // This is the same setOffers path used by ClientPacketListener.handleMerchantOffers.
                var menu = new net.minecraft.world.inventory.MerchantMenu(1, helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL).getInventory());
                menu.setOffers(received.getOffers());
                var displayed = menu.getOffers().getFirst();
                helper.assertTrue(displayed.getResult().is(Items.STONE) && displayed.getResult().getCount() == 7,
                        "Client menu receives server output, not conflicting local CSV output");
                helper.assertTrue(displayed.getBaseCostA().getCount() == 3, "Server price survives packet encoding");
                helper.assertTrue(displayed.getMaxUses() == offer.getMaxUses(), "Server stock survives packet encoding");
                helper.assertTrue(displayed.getXp() == 7, "Server CSV XP survives packet encoding");
            } finally { buffer.release(); }
            offer.increaseUses();
            helper.assertTrue(!offer.isOutOfStock(), "Custom offer still available after one of two uses");
            offer.increaseUses();
            helper.assertTrue(offer.isOutOfStock(), "Custom offer locks after exactly two uses");
            customTrader.restock();
            helper.assertTrue(!offer.isOutOfStock() && offer.getMaxUses() == 2, "Restock restores custom stock limit");
            java.nio.file.Files.writeString(csv, "input,amount,output,amount\n");
            TradeConfig.load();
            Villager emptyTrader = helper.spawn(EntityTypes.VILLAGER, 5, 2, 5);
            emptyTrader.setVillagerData(customTrader.getVillagerData());
            helper.assertTrue(emptyTrader.getOffers().isEmpty(), "Header-only file disables offers");
        } finally {
            java.nio.file.Files.writeString(csv, original);
            TradeConfig.load();
        }
        helper.succeed();
    }
    @GameTest
    public void bundledPoolsProvideDifferentVillagers(GameTestHelper helper) throws Exception {
        var root = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("dimensional_traders/trades");
        for (String name : new String[]{"nether_trader", "end_trader"}) {
            var profession = BuiltInRegistries.VILLAGER_PROFESSION.getOrThrow(ResourceKey.create(
                    Registries.VILLAGER_PROFESSION, Identifier.fromNamespaceAndPath(Initialise.MOD_ID, name)));
            for (int level = 1; level <= 5; level++) {
                String relative = name + "/level_" + level + ".csv";
                var file = root.resolve(relative);
                byte[] original = java.nio.file.Files.readAllBytes(file);
                try (var resource = getClass().getResourceAsStream("/trades/" + relative)) {
                    byte[] defaults = java.util.Objects.requireNonNull(resource).readAllBytes();
                    var rows = xanthian.dimensional_traders.config.TradeCsv.parse(new java.io.StringReader(
                            new String(defaults, java.nio.charset.StandardCharsets.UTF_8)), error -> { throw new AssertionError(error); });
                    helper.assertTrue(rows.size() >= (level <= 3 ? 5 : 3), "Enough candidate trades in " + relative);
                    helper.assertTrue(new java.util.HashSet<>(rows).size() == rows.size(), "No duplicate CSV rows in " + relative);
                    java.nio.file.Files.write(file, defaults);
                    TradeConfig.load();
                    var combinations = new java.util.HashSet<java.util.Set<String>>();
                    var seen = new java.util.HashSet<String>();
                    for (int seed = 0; seed < 32; seed++) {
                        var trader = helper.spawn(EntityTypes.VILLAGER, 2, 2, 2);
                        trader.setNoAi(true);
                        trader.setVillagerData(trader.getVillagerData().withProfession(profession).withLevel(level));
                        trader.getRandom().setSeed(seed);
                        var offers = trader.getOffers();
                        helper.assertTrue(offers.size() == 2, "Two offers selected from " + relative);
                        var selected = new java.util.HashSet<String>();
                        for (var offer : offers) {
                            var row = new xanthian.dimensional_traders.config.TradeCsv.Row(
                                    BuiltInRegistries.ITEM.getKey(offer.getBaseCostA().getItem()).toString(), offer.getBaseCostA().getCount(),
                                    BuiltInRegistries.ITEM.getKey(offer.getResult().getItem()).toString(), offer.getResult().getCount(), offer.getXp(), offer.getMaxUses());
                            helper.assertTrue(rows.contains(row), "Selected trade comes from CSV and passed item validation");
                            selected.add(row.toString());
                        }
                        helper.assertTrue(selected.size() == 2, "No repeated trade on the same level");
                        combinations.add(selected);
                        seen.addAll(selected);
                        trader.discard();
                    }
                    helper.assertTrue(combinations.size() > 1, "Different villagers receive different trade combinations");
                    helper.assertTrue(seen.size() == rows.size(), "Every candidate can be selected in " + relative);
                } finally {
                    java.nio.file.Files.write(file, original);
                    TradeConfig.load();
                }
            }
        }
        helper.succeed();
    }
    @GameTest
    public void onlyLowerHalfIsWorkstation(GameTestHelper helper) {
        for (var block : new net.minecraft.world.level.block.Block[]{ModBlocks.NETHER_TRADER_STALL, ModBlocks.END_TRADER_STALL}) {
            helper.assertTrue(PoiTypes.forState(block.defaultBlockState()).isPresent(), "Lower half has POI");
            helper.assertTrue(PoiTypes.forState(block.defaultBlockState().setValue(TraderBlock.HALF, DoubleBlockHalf.UPPER)).isEmpty(), "Upper half has no POI");
        }
        helper.succeed();
    }
}
