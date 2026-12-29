package caldoris.palette;

import net.minecraft.client.particle.EffectRenderer;
import net.minecraft.client.particle.EntityFX;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.world.World;

public class FilteringEffectRenderer extends EffectRenderer {
    public FilteringEffectRenderer(World world, TextureManager textures) {
        super(world, textures);
    }

    @Override
    public EntityFX spawnEffectParticle(int particleId, double x, double y, double z, double xSpeed, double ySpeed, double zSpeed, int... parameters) {
        if (Particles.isDisabled(particleId)) return null;
        return super.spawnEffectParticle(particleId, x, y, z, xSpeed, ySpeed, zSpeed, parameters);
    }
}
