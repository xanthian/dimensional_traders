package xanthian.dimensional_traders;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import org.slf4j.LoggerFactory;
import com.mojang.brigadier.arguments.StringArgumentType;

/** Test-only commands, enabled solely for the loopback multiplayer test server. */
public class CsvSyncTestServer implements ModInitializer {
    @Override public void onInitialize() {
        if (!Boolean.getBoolean("dimensional_traders.csvSyncServer")) return;
        CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) -> dispatcher.register(
                Commands.literal("csvsynctest").then(Commands.argument("scenario", StringArgumentType.word()).executes(context -> {
                    var player = context.getSource().getPlayerOrException();
                    String scenario = StringArgumentType.getString(context, "scenario");
                    boolean nether = scenario.endsWith("nether");
                    int cost = nether ? 3 : 4;
                    var output = nether ? Items.STONE : Items.OBSIDIAN;
                    int amount = nether ? 7 : 2;
                    if (scenario.startsWith("verify_")) {
                        LoggerFactory.getLogger("CsvSyncTest").info("CSV SYNC INVENTORY: {} output={}, emeralds={}, diamonds={}",
                                scenario, player.getInventory().countItem(output), player.getInventory().countItem(Items.EMERALD), player.getInventory().countItem(Items.DIAMOND));
                        if (player.getInventory().countItem(output) != amount
                                || player.getInventory().countItem(Items.EMERALD) != 0
                                || player.getInventory().countItem(Items.DIAMOND) != 0) {
                            throw new IllegalStateException("CSV SYNC FAIL: incorrect server inventory for " + scenario);
                        }
                        LoggerFactory.getLogger("CsvSyncTest").info("CSV SYNC PASS: {} received {} {} and paid {} emeralds; no diamonds",
                                scenario, amount, BuiltInRegistries.ITEM.getKey(output), cost);
                        return 1;
                    }
                    player.closeContainer();
                    player.getInventory().clearContent();
                    player.getInventory().setItem(0, new ItemStack(Items.EMERALD, cost));
                    Villager trader = EntityTypes.VILLAGER.create(player.level(), EntitySpawnReason.COMMAND);
                    trader.setPos(player.getX(), player.getY(), player.getZ() + 1);
                    trader.setNoAi(true);
                    trader.setVillagerData(trader.getVillagerData().withProfession(BuiltInRegistries.VILLAGER_PROFESSION.getOrThrow(
                            ResourceKey.create(Registries.VILLAGER_PROFESSION, Identifier.parse("dimensional_traders:" + scenario + "_trader")))));
                    player.level().addFreshEntity(trader);
                    try {
                        var start = Villager.class.getDeclaredMethod("startTrading", net.minecraft.world.entity.player.Player.class);
                        start.setAccessible(true);
                        var milestone = java.util.Objects.requireNonNull(player.level().getServer().getAdvancements().get(
                                Identifier.parse("minecraft:story/enter_the_" + scenario)));
                        for (String criterion : milestone.value().criteria().keySet()) player.getAdvancements().revoke(milestone, criterion);
                        start.invoke(trader, player);
                        if (player.containerMenu != player.inventoryMenu || trader.getTradingPlayer() != null) {
                            throw new IllegalStateException("Unvisited player opened dimensional trades");
                        }
                        for (String criterion : milestone.value().criteria().keySet()) player.getAdvancements().award(milestone, criterion);
                        start.invoke(trader, player);
                        if (player.containerMenu == player.inventoryMenu) throw new IllegalStateException("Qualified player could not trade");
                    } catch (ReflectiveOperationException e) {
                        throw new IllegalStateException("Cannot exercise vanilla trading entry point", e);
                    }
                    LoggerFactory.getLogger("CsvSyncTest").info("CSV SYNC OPEN: {} server CSV {} emeralds -> {} {}", scenario, cost, amount, BuiltInRegistries.ITEM.getKey(output));
                    return 1;
                }))));
    }
}
