package xanthian.dimensional_traders.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.server.packs.PackType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import org.jspecify.annotations.NullMarked;
import org.slf4j.LoggerFactory;
import xanthian.dimensional_traders.mixin.client.ModelPartAccessor;
import java.io.IOException;
import java.util.*;

/** Extrudes the texture's rounded brim silhouette instead of texturing a hollow rectangular box. */
@NullMarked
public final class RoundedHatBrim implements ClientModInitializer {
    private static final Map<ModelPart, List<ModelPart.Cube>> ORIGINAL = new WeakHashMap<>();
    private static final Map<Identifier, List<ModelPart.Cube>> MESHES = new HashMap<>();
    private static final ModelPart.Cube UV_REFERENCE = new ModelPart.Cube(30, 47, -8, -8, -6,
            16, 16, 1, 0, 0, 0, false, 64, 64, EnumSet.allOf(Direction.class));

    @Override public void onInitializeClient() {
        ResourceLoader.get(PackType.CLIENT_RESOURCES).registerReloadListener(
                Identifier.parse("dimensional_traders:hat_brims"), (ResourceManagerReloadListener) manager -> MESHES.clear());
    }

    public static void apply(ModelPart brim, Identifier profession) {
        apply(brim, profession, "villager");
    }

    public static void apply(ModelPart brim, Identifier profession, String textureType) {
        var accessor = (ModelPartAccessor) (Object) brim;
        var original = ORIGINAL.computeIfAbsent(brim, part -> accessor.dimensionalTraders$getCubes());
        if (original.isEmpty()) return; // Leave vanilla's intentionally hatless biome-layer model empty.
        if (!profession.getNamespace().equals("dimensional_traders")
                || !(profession.getPath().equals("nether_trader") || profession.getPath().equals("end_trader"))) {
            accessor.dimensionalTraders$setCubes(original);
            return;
        }
        var texture = profession.withPath(path -> "textures/entity/" + textureType + "/profession/" + path + ".png");
        accessor.dimensionalTraders$setCubes(MESHES.computeIfAbsent(texture, id -> {
            try (var stream = Minecraft.getInstance().getResourceManager().getResourceOrThrow(id).open();
                 var image = NativeImage.read(stream)) {
                return build(image);
            } catch (IOException | IllegalArgumentException e) {
                LoggerFactory.getLogger("dimensional_traders").warn("Cannot build rounded brim from {}; using original model", id, e);
                return original;
            }
        }));
    }

    public static List<ModelPart.Cube> build(NativeImage image) {
        if (image.getWidth() < 64 || image.getHeight() < 64) throw new IllegalArgumentException("Expected a villager texture atlas");
        boolean[][] solid = new boolean[16][16];
        for (int row = 0; row < 16; row++) for (int col = 0; col < 16; col++) {
            float[] uv = uv(Direction.NORTH, col - 7.5F, row - 7.5F, -6);
            int x = Math.min(image.getWidth() - 1, (int) (uv[0] * image.getWidth()));
            int y = Math.min(image.getHeight() - 1, (int) (uv[1] * image.getHeight()));
            solid[row][col] = (image.getPixel(x, y) >>> 24) >= 128;
        }
        var cubes = new ArrayList<ModelPart.Cube>();
        for (int row = 0; row < 16; row++) for (int col = 0; col < 16; col++) {
            if (!solid[row][col]) continue;
            var faces = EnumSet.of(Direction.NORTH, Direction.SOUTH);
            if (col == 0 || !solid[row][col - 1]) faces.add(Direction.WEST);
            if (col == 15 || !solid[row][col + 1]) faces.add(Direction.EAST);
            if (row == 0 || !solid[row - 1][col]) faces.add(Direction.DOWN);
            if (row == 15 || !solid[row + 1][col]) faces.add(Direction.UP);
            var cube = new ModelPart.Cube(0, 0, col - 8, row - 8, -6,
                    1, 1, 1, 0, 0, 0, false, 64, 64, faces);
            for (var polygon : cube.polygons) {
                Direction face = direction(polygon);
                for (int i = 0; i < polygon.vertices().length; i++) {
                    var vertex = polygon.vertices()[i];
                    // Surface UVs retain the original art; contour walls use the adjacent brim pixel.
                    float[] mapped = face.getAxis() == Direction.Axis.Z
                            ? uv(face, vertex.x(), vertex.y(), vertex.z())
                            : uv(Direction.NORTH, col - 7.5F, row - 7.5F, -6);
                    polygon.vertices()[i] = vertex.remap(mapped[0], mapped[1]);
                }
            }
            cubes.add(cube);
        }
        return List.copyOf(cubes);
    }

    private static Direction direction(ModelPart.Polygon polygon) {
        var normal = polygon.normal();
        for (var face : Direction.values()) {
            if (normal.x() == face.getStepX() && normal.y() == face.getStepY() && normal.z() == face.getStepZ()) return face;
        }
        throw new IllegalArgumentException("Unexpected cube face normal");
    }

    private static float[] uv(Direction face, float x, float y, float z) {
        for (var polygon : UV_REFERENCE.polygons) {
            if (direction(polygon) != face) continue;
            var a = polygon.vertices()[0];
            var b = polygon.vertices()[1];
            var d = polygon.vertices()[3];
            float dx = b.x() - a.x(), dy = b.y() - a.y(), dz = b.z() - a.z();
            float ex = d.x() - a.x(), ey = d.y() - a.y(), ez = d.z() - a.z();
            float s = ((x - a.x()) * dx + (y - a.y()) * dy + (z - a.z()) * dz) / (dx * dx + dy * dy + dz * dz);
            float t = ((x - a.x()) * ex + (y - a.y()) * ey + (z - a.z()) * ez) / (ex * ex + ey * ey + ez * ez);
            return new float[]{a.u() + s * (b.u() - a.u()) + t * (d.u() - a.u()), a.v() + s * (b.v() - a.v()) + t * (d.v() - a.v())};
        }
        throw new IllegalArgumentException("Missing reference face");
    }
}
