package xanthian.dimensional_traders.config;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

public final class TradeConfig {
    private static final Logger LOGGER = LoggerFactory.getLogger("dimensional_traders");
    private static final String[] PROFESSIONS = {"nether_trader", "end_trader"};
    private static Map<String, List<TradeCsv.Row>> pools = Map.of();
    // Four uses and two offers per level require a restock during every promotion.
    // Explicit CSV XP or stock values may intentionally override that balance.
    // Full stock from ALL unlocked offers supplies 8, 32, 64, 96 XP at levels 1-4.
    // Including promotion overshoot: 8<10, 32<60, 66<80, 99<100 XP needed for the next promotion.
    private static final int[] XP = {0, 1, 3, 4, 4, 5};

    private TradeConfig() {}

    /** Called on every server start, after all mods have registered their items. */
    public static void load() {
        var loaded = new HashMap<String, List<TradeCsv.Row>>();
        Path root = FabricLoader.getInstance().getConfigDir().resolve("dimensional_traders/trades");
        for (String profession : PROFESSIONS) {
            for (int level = 1; level <= 5; level++) {
                String name = profession + "/level_" + level + ".csv";
                Path file = root.resolve(name);
                try {
                    Files.createDirectories(file.getParent());
                    if (!Files.exists(file)) {
                        try (var defaults = defaults(name)) { Files.copy(defaults, file); }
                    }
                    try (var reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                        loaded.put(name, validate(TradeCsv.parse(reader, error -> LOGGER.error("{}: {}", file, error)), file.toString()));
                    }
                } catch (IOException e) {
                    LOGGER.error("Cannot load {}; using bundled defaults for this file", file, e);
                    try (var reader = new InputStreamReader(defaults(name), StandardCharsets.UTF_8)) {
                        loaded.put(name, validate(TradeCsv.parse(reader, error -> LOGGER.error("Bundled {}: {}", name, error)), name));
                    } catch (IOException failure) { throw new IllegalStateException("Cannot load bundled trades " + name, failure); }
                }
            }
        }
        pools = Map.copyOf(loaded);
        LOGGER.info("Loaded {} dimensional trade pools ({} offers)", pools.size(), pools.values().stream().mapToInt(List::size).sum());
    }

    private static InputStream defaults(String name) throws IOException {
        var stream = TradeConfig.class.getResourceAsStream("/trades/" + name);
        if (stream == null) throw new IOException("Missing bundled trade file " + name);
        return stream;
    }

    private static List<TradeCsv.Row> validate(List<TradeCsv.Row> rows, String file) throws IOException {
        for (var row : rows) {
            try {
                Item input = item(row.input());
                Item output = item(row.output());
                if (row.inputAmount() > input.getDefaultInstance().getMaxStackSize()
                        || row.outputAmount() > output.getDefaultInstance().getMaxStackSize()) {
                    throw new IllegalArgumentException("Amount exceeds the item's stack limit");
                }
            } catch (IllegalArgumentException e) {
                throw new IOException(file + ": invalid trade " + row + ": " + e.getMessage(), e);
            }
        }
        return List.copyOf(rows);
    }

    private static Item item(String id) {
        var key = Identifier.parse(id);
        if (!BuiltInRegistries.ITEM.containsKey(key)) throw new IllegalArgumentException("Unknown item " + id);
        var item = BuiltInRegistries.ITEM.getValue(key);
        if (item == Items.AIR) throw new IllegalArgumentException("Air is not a trade item");
        return item;
    }

    /** Returns false for every profession owned by vanilla or another mod. */
    public static boolean addOffers(Villager villager) {
        var key = villager.getVillagerData().profession().unwrapKey().orElse(null);
        if (key == null || !key.identifier().getNamespace().equals("dimensional_traders")) return false;
        String profession = key.identifier().getPath();
        if (!Arrays.asList(PROFESSIONS).contains(profession)) return false;
        int level = villager.getVillagerData().level();
        if (level == 5) {
            ((xanthian.dimensional_traders.util.MasterTradeProtection) villager)
                    .dimensionalTraders$setMasterTradeStart(villager.getOffers().size());
        }
        var candidates = new ArrayList<>(pools.getOrDefault(profession + "/level_" + level + ".csv", List.of()));
        // Follow vanilla's two random offers per level, without duplicate selection.
        for (int i = 0; i < 2 && !candidates.isEmpty(); i++) {
            var row = candidates.remove(villager.getRandom().nextInt(candidates.size()));
            villager.getOffers().add(new MerchantOffer(new ItemCost(item(row.input()), row.inputAmount()),
                    new ItemStack(item(row.output()), row.outputAmount()), row.stockOrDefault(level < 5 ? 4 : 12), row.xpOrDefault(XP[level]), 0.05F));
        }
        return true;
    }
}
