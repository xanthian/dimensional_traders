package xanthian.dimensional_traders;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.model.npc.VillagerModel;
import net.minecraft.client.renderer.entity.state.VillagerRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.npc.villager.VillagerData;
import net.minecraft.world.entity.npc.villager.VillagerType;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import xanthian.dimensional_traders.mixin.client.ModelPartAccessor;

public class RoundedHatClientTest implements FabricClientGameTest {
    @Override public void runTest(ClientGameTestContext context) {
        if (!Boolean.getBoolean("dimensional_traders.hatTest")) return;
        context.runOnClient(client -> {
            var model = new VillagerModel(VillagerModel.createBodyModel().getRoot().bake(64, 64));
            var brim = model.getHead().getChild("hat").getChild("hat_rim");
            var accessor = (ModelPartAccessor) (Object) brim;
            var original = accessor.dimensionalTraders$getCubes();
            for (String name : new String[]{"nether_trader", "end_trader"}) {
                var state = new VillagerRenderState();
                state.villagerData = new VillagerData(BuiltInRegistries.VILLAGER_TYPE.getOrThrow(VillagerType.PLAINS),
                        BuiltInRegistries.VILLAGER_PROFESSION.getOrThrow(ResourceKey.create(Registries.VILLAGER_PROFESSION,
                                Identifier.parse("dimensional_traders:" + name))), 1);
                model.setupAnim(state);
                var cubes = accessor.dimensionalTraders$getCubes();
                if (cubes.size() < 100 || cubes.size() >= 256) throw new AssertionError("Expected a rounded, extruded pixel silhouette");
                for (var cube : cubes) {
                    if (cube.minX == -8 && cube.minY == -8) throw new AssertionError("Square corner must stay empty");
                    if (cube.maxZ - cube.minZ != 1) throw new AssertionError("Brim thickness preserved");
                    if (cube.polygons.length < 2) throw new AssertionError("Missing top or bottom face");
                }
                state.villagerData = state.villagerData.withProfession(BuiltInRegistries.VILLAGER_PROFESSION.getOrThrow(VillagerProfession.FARMER));
                model.setupAnim(state);
                if (accessor.dimensionalTraders$getCubes() != original) throw new AssertionError("Vanilla brim was not restored");
            }
            var zombieModel = new net.minecraft.client.model.monster.zombie.ZombieVillagerModel<net.minecraft.client.renderer.entity.state.ZombieVillagerRenderState>(
                    net.minecraft.client.model.monster.zombie.ZombieVillagerModel.createBodyLayer().bakeRoot());
            var zombieBrim = zombieModel.getHead().getChild("hat").getChild("hat_rim");
            var zombieAccessor = (ModelPartAccessor) (Object) zombieBrim;
            var zombieOriginal = zombieAccessor.dimensionalTraders$getCubes();
            for (String name : new String[]{"nether_trader", "end_trader"}) {
                var state = new net.minecraft.client.renderer.entity.state.ZombieVillagerRenderState();
                state.villagerData = new VillagerData(BuiltInRegistries.VILLAGER_TYPE.getOrThrow(VillagerType.PLAINS),
                        BuiltInRegistries.VILLAGER_PROFESSION.getOrThrow(ResourceKey.create(Registries.VILLAGER_PROFESSION,
                                Identifier.parse("dimensional_traders:" + name))), 1);
                zombieModel.setupAnim(state);
                var cubes = zombieAccessor.dimensionalTraders$getCubes();
                if (cubes.size() < 100 || cubes.size() >= 256) throw new AssertionError("Zombie brim must follow its rounded texture silhouette");
                for (var cube : cubes) {
                    if (cube.minX == -8 && cube.minY == -8) throw new AssertionError("Zombie brim has square corners");
                    if (cube.maxZ - cube.minZ != 1) throw new AssertionError("Zombie brim thickness changed");
                }
                state.villagerData = state.villagerData.withProfession(BuiltInRegistries.VILLAGER_PROFESSION.getOrThrow(VillagerProfession.FARMER));
                zombieModel.setupAnim(state);
                if (zombieAccessor.dimensionalTraders$getCubes() != zombieOriginal) throw new AssertionError("Vanilla zombie brim was not restored");
            }
        });
        try (var world = context.worldBuilder().create()) {
            context.runOnClient(client -> client.options.fov().set(35));
            world.getServer().runCommand("time set noon");
            world.getServer().runCommand("weather clear");
            world.getServer().runCommand("fill -5 99 -5 5 99 5 minecraft:grass_block");
            world.getServer().runCommand("summon minecraft:villager 0 100 0 {NoAI:1b,Invulnerable:1b,Rotation:[0f,0f],VillagerData:{type:\"minecraft:plains\",profession:\"dimensional_traders:nether_trader\",level:1}}");
            world.getServer().runCommand("gamemode spectator @a");
            world.getServer().runCommand("tp @a 0 102 2.8 180 35");
            context.waitTicks(60);
            world.getConnection().waitForChunksRender();
            context.takeScreenshot("rounded-nether-brim-top");
            world.getServer().runCommand("tp @a 0 100 2 180 0");
            context.waitTicks(40);
            context.takeScreenshot("rounded-nether-brim-front");
            world.getServer().runCommand("data merge entity @e[type=minecraft:villager,limit=1] {VillagerData:{profession:\"dimensional_traders:end_trader\"}}");
            world.getServer().runCommand("tp @a 0 102 2.8 180 35");
            context.waitTicks(40);
            context.takeScreenshot("rounded-end-brim-top");
            world.getServer().runCommand("tp @a 0 100 2 180 0");
            context.waitTicks(40);
            context.takeScreenshot("rounded-end-brim-front");
            world.getServer().runCommand("kill @e[type=minecraft:villager]");
            world.getServer().runCommand("difficulty normal");
            world.getServer().runCommand("time set midnight");
            world.getServer().runCommand("effect give @a minecraft:night_vision infinite 0 true");
            world.getServer().runCommand("summon minecraft:zombie_villager 0 100 0 {NoAI:1b,Invulnerable:1b,PersistenceRequired:1b,Rotation:[0f,0f],VillagerData:{type:\"minecraft:plains\",profession:\"dimensional_traders:nether_trader\",level:1}}");
            for (String name : new String[]{"nether", "end"}) {
                world.getServer().runCommand("data merge entity @e[type=minecraft:zombie_villager,limit=1] {VillagerData:{profession:\"dimensional_traders:" + name + "_trader\"}}");
                world.getServer().runCommand("tp @a 0 102 2.8 180 35");
                context.waitTicks(40);
                context.takeScreenshot("rounded-zombie-" + name + "-brim-top");
                world.getServer().runCommand("tp @a 0 100 2 180 0");
                context.waitTicks(40);
                context.takeScreenshot("rounded-zombie-" + name + "-brim-front");
            }
        }
    }
}
