package xanthian.dimensional_traders;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonArray;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Items;
import net.fabricmc.fabric.api.datagen.v1.DataGeneratorEntrypoint;
import net.fabricmc.fabric.api.datagen.v1.FabricDataGenerator;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import org.jspecify.annotations.NullMarked;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/** The small set of static resources is generated together, without duplicate definitions. */
@NullMarked
public final class DataGenerator implements DataGeneratorEntrypoint {
    @Override
    public void onInitializeDataGenerator(FabricDataGenerator generator) {
        generator.createPack().addProvider((DataProvider.Factory<Resources>) Resources::new);
    }
    private record Resources(PackOutput output) implements DataProvider {
        @Override
        public String getName() { return "Dimensional Traders resources"; }
        @Override
        public CompletableFuture<?> run(CachedOutput cache) {
            List<CompletableFuture<?>> writes = new ArrayList<>();
            var language = new JsonObject();
            language.addProperty("itemGroup.dimensional_traders", "Dimensional Traders");
            for (String dimension : List.of("nether", "end")) {
                String name = dimension + "_trader_stall";
                String title = dimension.equals("nether") ? "Nether" : "End";
                language.addProperty("block.dimensional_traders." + name, title + " Trading Stall");
                language.addProperty("entity.dimensional_traders.villager." + dimension + "_trader", title + " Trader");
                language.addProperty("message.dimensional_traders.visit_" + dimension,
                        "Visit the " + title + " before trading with this villager.");
                String base = dimension.equals("nether") ? "netherrack" : "end_stone";
                String top = dimension.equals("nether") ? "blackstone" : "obsidian";
                String roof = dimension.equals("nether") ? "cyan_carpet" : "magenta_carpet";
                String centre = dimension.equals("nether") ? "emerald" : "chorus_fruit";
                write(cache, writes, "data/dimensional_traders/recipe/" + name + ".json", """
                        {"type":"minecraft:crafting_shaped","category":"misc",
                         "key":{"B":"minecraft:%s","T":"minecraft:%s","R":"minecraft:%s","E":"minecraft:%s"},
                         "pattern":[" R ","ETE","BBB"],"result":{"id":"dimensional_traders:%s","count":1}}
                        """.formatted(base, top, roof, centre, name));
                write(cache, writes, "data/dimensional_traders/advancement/recipes/decorations/" + name + ".json", """
                        {"parent":"minecraft:recipes/root","criteria":{"has_material":{"trigger":"minecraft:inventory_changed",
                        "conditions":{"items":[{"items":"#dimensional_traders:%s_stall_materials"}]}}},"requirements":[["has_material"]],
                        "rewards":{"recipes":["dimensional_traders:%s"]}}
                        """.formatted(dimension, name));
                write(cache, writes, "data/dimensional_traders/loot_table/blocks/" + name + ".json", """
                        {"type":"minecraft:block","pools":[{"rolls":1,"entries":[{"type":"minecraft:item","name":"dimensional_traders:%s"}],
                         "conditions":[{"condition":"minecraft:match_tool","predicate":{"items":"#minecraft:pickaxes"}}]}]}
                        """.formatted(name));
                write(cache, writes, "assets/dimensional_traders/items/" + name + ".json", """
                        {"model":{"type":"minecraft:model","model":"dimensional_traders:item/%s"}}
                        """.formatted(name));
                writeStallModels(cache, writes, name);
                var materials = new JsonArray();
                var materialIds = new java.util.TreeSet<String>();
                BuiltInRegistries.BLOCK.forEach(block -> {
                    var id = BuiltInRegistries.BLOCK.getKey(block);
                    if (id.getNamespace().equals("minecraft") && block.asItem() != Items.AIR
                            && isDimensionMaterial(dimension, id.getPath())) {
                        materialIds.add(BuiltInRegistries.ITEM.getKey(block.asItem()).toString());
                    }
                });
                materialIds.forEach(materials::add);
                var tag = new JsonObject();
                tag.add("values", materials);
                writes.add(DataProvider.saveStable(cache, tag, output.getOutputFolder().resolve(
                        "data/dimensional_traders/tags/item/" + dimension + "_stall_materials.json")));
            }
            write(cache, writes, "data/minecraft/tags/block/mineable/pickaxe.json", """
                    {"values":["dimensional_traders:nether_trader_stall","dimensional_traders:end_trader_stall"]}
                    """);
            write(cache, writes, "data/minecraft/tags/point_of_interest_type/acquirable_job_site.json", """
                    {"values":["dimensional_traders:nether_trader","dimensional_traders:end_trader"]}
                    """);
            writes.add(DataProvider.saveStable(cache, language, output.getOutputFolder().resolve("assets/dimensional_traders/lang/en_us.json")));
            return CompletableFuture.allOf(writes.toArray(CompletableFuture[]::new));
        }
        private void write(CachedOutput cache, List<CompletableFuture<?>> writes, String path, String json) {
            writes.add(DataProvider.saveStable(cache, JsonParser.parseString(json), output.getOutputFolder().resolve(path)));
        }
        private void writeStallModels(CachedOutput cache, List<CompletableFuture<?>> writes, String name) {
            var variants = new JsonObject();
            // The detailed models face east at zero rotation. Keep their existing orientation.
            String[] facings = {"east", "south", "west", "north"};
            for (String half : List.of("lower", "upper")) {
                String model = "dimensional_traders:block/" + name + (half.equals("lower") ? "_bottom" : "_top");
                for (int quarterTurns = 0; quarterTurns < facings.length; quarterTurns++) {
                    var variant = new JsonObject();
                    variant.addProperty("model", model);
                    if (quarterTurns != 0) variant.addProperty("y", quarterTurns * 90);
                    variants.add("facing=" + facings[quarterTurns] + ",half=" + half, variant);
                }
            }
            var blockstate = new JsonObject();
            blockstate.add("variants", variants);
            writes.add(DataProvider.saveStable(cache, blockstate, output.getOutputFolder().resolve(
                    "assets/dimensional_traders/blockstates/" + name + ".json")));
            // Only the references and shared item transforms are generated; geometry stays editable in Blockbench.
            write(cache, writes, "assets/dimensional_traders/models/item/" + name + ".json", """
                    {"parent":"dimensional_traders:block/%s","gui_light":"front","display":{
                      "thirdperson_righthand":{"scale":[0.5,0.5,0.5]},
                      "thirdperson_lefthand":{"rotation":[0,180,0],"scale":[0.5,0.5,0.5]},
                      "firstperson_righthand":{"rotation":[-10,-90,0],"scale":[0.5,0.5,0.5]},
                      "firstperson_lefthand":{"rotation":[-10,90,0],"scale":[0.5,0.5,0.5]},
                      "ground":{"scale":[0.5,0.5,0.5]},
                      "gui":{"rotation":[16,-56,0],"translation":[0,-2.5,0],"scale":[0.5,0.5,0.6]},
                      "head":{"rotation":[0,90,0],"translation":[0,2.75,0]},
                      "fixed":{"rotation":[-180,90,-180],"translation":[0,-2.5,-2.5],"scale":[0.6,0.6,0.6]}
                    }}
                    """.formatted(name));
        }
        private static boolean isDimensionMaterial(String dimension, String name) {
            if (dimension.equals("end")) {
                return name.startsWith("end_stone") || name.startsWith("purpur") || name.startsWith("chorus")
                        || name.equals("end_rod") || name.equals("dragon_head");
            }
            return name.contains("nether") || name.contains("blackstone") || name.contains("basalt")
                    || name.contains("quartz") || name.contains("crimson_") || name.contains("warped_")
                    || name.startsWith("soul_") || name.startsWith("weeping_") || name.startsWith("twisting_")
                    || name.equals("glowstone") || name.equals("shroomlight") || name.equals("magma_block")
                    || name.equals("ancient_debris") || name.equals("crying_obsidian");
        }
    }
}
