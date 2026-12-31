package com.electrifiedded.thetitans.mixin;

import com.electrifiedded.thetitans.util.perf.ExplosionDropPool;

import net.minecraft.world.Explosion;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;


/** Merges the block drops of large explosions, see ExplosionDropPool. */
@Mixin(Explosion.class)
public abstract class MixinExplosion {
    @Shadow @Final private World world;
    @Shadow @Final private net.minecraft.entity.Entity exploder;

    @Inject(method = "doExplosionB", at = @At("HEAD"))
    private void thetitans$poolBegin(boolean spawnParticles, CallbackInfo ci) {
        ExplosionDropPool.begin(world);
    }

    @Inject(method = "doExplosionB", at = @At("RETURN"))
    private void thetitans$poolEnd(boolean spawnParticles, CallbackInfo ci) {
        ExplosionDropPool.end(world);
    }

    /**
     * Block drops of titan-made explosions (exploder is a titan, minion or their projectile) only drop with the
     * configured chance ("Titan Explosion Block Drop Chance", default 0). Container contents spilled when the block
     * is removed are not affected.
     */
    @org.spongepowered.asm.mixin.injection.Redirect(method = "doExplosionB", at = @At(value = "INVOKE", target = "Lnet/minecraft/block/Block;dropBlockAsItemWithChance(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;FI)V"))
    private void thetitans$titanBlastDrops(net.minecraft.block.Block block, World w, net.minecraft.util.math.BlockPos pos, net.minecraft.block.state.IBlockState state, float chance, int fortune) {
        if (exploder != null && exploder.getClass().getName().startsWith("com.electrifiedded.thetitans.")) {
            double keep = com.electrifiedded.thetitans.config.TitanConfig.titanBlastDropChance;
            if (keep <= 0.0D || (keep < 1.0D && w.rand.nextDouble() >= keep)) return;
        }
        block.dropBlockAsItemWithChance(w, pos, state, chance, fortune);
    }
}
