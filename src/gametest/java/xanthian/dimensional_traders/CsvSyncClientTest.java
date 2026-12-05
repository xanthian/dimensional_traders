package xanthian.dimensional_traders;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.protocol.game.ServerboundSelectTradePacket;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Items;
import java.nio.file.Files;

public class CsvSyncClientTest implements FabricClientGameTest {
    @Override public void runTest(ClientGameTestContext context) {
        if (Boolean.getBoolean("dimensional_traders.hatTest")) return;
        try {
            for (String name : new String[]{"nether", "end"}) {
                var file = FabricLoader.getInstance().getConfigDir().resolve("dimensional_traders/trades/" + name + "_trader/level_1.csv");
                // Loom clears the client test directory before launch, so stage fixtures inside the test.
                Files.createDirectories(file.getParent());
                Files.writeString(file, "input,amount,output,amount\nminecraft:emerald,1,minecraft:diamond,64\n");
                String csv = Files.readString(file);
                if (!csv.contains("minecraft:diamond,64")) throw new AssertionError("Expected conflicting client CSV: " + file);
            }
            context.runOnClient(client -> ConnectScreen.startConnecting(new TitleScreen(), client,
                    ServerAddress.parseString("127.0.0.1:25575"),
                    new ServerData("CSV sync test", "127.0.0.1:25575", ServerData.Type.OTHER), false, null));
            context.waitFor(client -> client.player != null && client.level != null && client.getConnection() != null, 1200);
            context.waitTicks(40);
            for (String name : new String[]{"nether", "end"}) {
                boolean nether = name.equals("nether");
                var output = nether ? Items.STONE : Items.OBSIDIAN;
                int amount = nether ? 7 : 2;
                int cost = nether ? 3 : 4;
                context.runOnClient(client -> client.getConnection().sendCommand("csvsynctest " + name));
                context.waitFor(client -> client.gui.screen() instanceof MerchantScreen
                        && client.player.containerMenu instanceof MerchantMenu menu && !menu.getOffers().isEmpty(), 400);
                context.runOnClient(client -> {
                    MerchantMenu menu = (MerchantMenu) client.player.containerMenu;
                    if (menu.getOffers().size() != 1) throw new AssertionError("Expected single server offer");
                    var offer = menu.getOffers().getFirst();
                    if (!offer.getResult().is(output) || offer.getResult().getCount() != amount
                            || !offer.getBaseCostA().is(Items.EMERALD) || offer.getBaseCostA().getCount() != cost) {
                        throw new AssertionError("Client did not receive server CSV offer for " + name);
                    }
                    menu.setSelectionHint(0);
                    menu.tryMoveItems(0);
                    client.getConnection().send(new ServerboundSelectTradePacket(0));
                });
                context.waitFor(client -> client.player.containerMenu.getSlot(2).getItem().is(output), 200);
                context.takeScreenshot("csv-sync-" + name + "-server-offer");
                context.runOnClient(client -> client.gameMode.handleContainerInput(client.player.containerMenu.containerId,
                        2, 0, ContainerInput.QUICK_MOVE, client.player));
                context.waitFor(client -> client.player.getInventory().countItem(output) == amount, 200);
                // Inventory clicks are predicted locally; allow the remote server to process the trade first.
                context.waitTicks(20);
                context.runOnClient(client -> {
                    client.player.closeContainer();
                    client.getConnection().sendCommand("csvsynctest verify_" + name);
                });
                context.waitTicks(40);
            }
            context.waitTicks(100);
            context.runOnClient(client -> {
                if (client.getConnection() == null || client.player == null) throw new AssertionError("Client disconnected or crashed after trades");
            });
            org.slf4j.LoggerFactory.getLogger("CsvSyncTest").info("CSV SYNC CLIENT PASS: both real multiplayer trades used server CSVs; connection remained alive");
            context.runOnClient(client -> client.getConnection().getConnection().disconnect(net.minecraft.network.chat.Component.literal("CSV test complete")));
            context.waitFor(client -> client.level == null, 200);
            context.setScreen(TitleScreen::new);
        } catch (Exception e) { throw new RuntimeException(e); }
    }
}
