package xanthian.dimensional_traders.mixin.client;

import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;
import java.util.List;

@Mixin(ModelPart.class)
public interface ModelPartAccessor {
    @Accessor("cubes") List<ModelPart.Cube> dimensionalTraders$getCubes();
    @Mutable @Accessor("cubes") void dimensionalTraders$setCubes(List<ModelPart.Cube> cubes);
}
