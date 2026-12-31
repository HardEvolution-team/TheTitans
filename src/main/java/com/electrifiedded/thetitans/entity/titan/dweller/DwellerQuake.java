package com.electrifiedded.thetitans.entity.titan.dweller;

import com.electrifiedded.thetitans.entity.titan.mutant.EntityTitanThrownBlock;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;

/**
 * A ring of heaving ground that runs away from a blow (server side, ticked by the titan). It hits everyone once and
 * only at the ground: a victim that is in the air when the ring passes is safe. Without damage it is a warning ring
 * that closes in on the spot where a rock is about to land.
 */
final class DwellerQuake {
    private static final double SPEED = 2.4, JUMP = 1.1;

    private final double x, y, z, max, lift;
    private final float damage;
    private final java.util.Set<Integer> hit = new java.util.HashSet<>();
    private double r;
    private int age, warning;

    private DwellerQuake(double x, double y, double z, double r, double max, float damage, double lift) {
        this.x = x; this.y = y; this.z = z; this.r = r; this.max = max; this.damage = damage; this.lift = lift;
    }

    static void start(EntityDwellerTitan t, double x, double z, double max, float damage, double lift) {
        DwellerQuake q = new DwellerQuake(x, floor(t, x, z), z, Math.min(max * .5, t.width * .35), max, damage, lift);
        t.quakes.add(q);
        q.chunks(t);
    }

    static void warn(EntityDwellerTitan t, double x, double y, double z, double radius, int ticks) {
        DwellerQuake q = new DwellerQuake(x, y, z, 0, radius, 0, 0);
        q.warning = ticks;
        t.quakes.add(q);
    }

    /** Surface height, or the titan's own floor when it fights under a roof. */
    static double floor(EntityDwellerTitan t, double x, double z) {
        double g = DwellerMoves.ground(t, x, z, t.posY);
        return Math.abs(g - t.posY) > 16 ? t.posY : g;
    }

    /** @return false when the ring is spent */
    boolean tick(EntityDwellerTitan t) {
        age++;
        if (warning > 0) {
            if (age % 4 == 1) DwellerMoves.ring(t, EnumParticleTypes.FLAME, x, y + .3, z, max * (1.6 - .9 * age / warning), 16);
            return age < warning;
        }
        double from = r;
        r = Math.min(max, r + SPEED);
        for (EntityLivingBase e : DwellerMoves.around(t, x, z, r + .8, null)) {
            double d = Math.hypot(e.posX - x, e.posZ - z);
            if (d < from - .8 || Math.abs(e.posY - floor(t, e.posX, e.posZ)) > JUMP || !hit.add(e.getEntityId())) continue;
            t.strikeMobChoosen(e, damage, 1);
            if (e instanceof com.electrifiedded.thetitans.entity.titan.EntityTitan) continue;
            e.motionY = Math.max(e.motionY, lift);
            e.velocityChanged = true;
        }
        dust(t);
        return r < max;
    }

    /** Pieces of the ground thrown up and out by the blow. */
    private void chunks(EntityDwellerTitan t) {
        int n = 10;
        for (int i = 0; i < n; i++) {
            double a = (i + t.getRNG().nextDouble() * .7) * Math.PI * 2 / n, px = x + r * Math.cos(a), pz = z + r * Math.sin(a), py = floor(t, px, pz);
            BlockPos at = new BlockPos(px, py - 1, pz);
            if (!t.world.isBlockLoaded(at)) continue;
            IBlockState s = t.world.getBlockState(at);
            if (s.getMaterial() == Material.AIR || s.getMaterial().isLiquid()) continue;
            float size = Math.max(1.5f, t.height * .018f) * (.6f + t.getRNG().nextFloat() * .8f);
            double out = .3 + t.getRNG().nextDouble() * .5;
            EntityTitanThrownBlock b = new EntityTitanThrownBlock(t.world, t, s, size, 0).debris(Math.cos(a) * out, 1.1 + t.getRNG().nextDouble() * .7, Math.sin(a) * out);
            b.setPosition(px, py + .6, pz);
            t.world.spawnEntity(b);
        }
    }

    private void dust(EntityDwellerTitan t) {
        if (!(t.world instanceof WorldServer)) return;
        WorldServer w = (WorldServer)t.world;
        int n = Math.max(16, Math.min(56, (int)(r * 1.6)));
        for (int i = 0; i < n; i++) {
            double a = (i + (age & 1) * .5) * Math.PI * 2 / n, px = x + r * Math.cos(a), pz = z + r * Math.sin(a), py = floor(t, px, pz);
            BlockPos at = new BlockPos(px, py - 1, pz);
            if (!w.isBlockLoaded(at)) continue;
            IBlockState s = w.getBlockState(at);
            if (s.getMaterial() == Material.AIR) s = Blocks.STONE.getDefaultState();
            w.spawnParticle(EnumParticleTypes.BLOCK_DUST, true, px, py + .4, pz, 6, .6, .9, .6, .25, Block.getStateId(s));
            if (i % 3 == age % 3) w.spawnParticle(EnumParticleTypes.EXPLOSION_LARGE, true, px, py + 1.2, pz, 1, .8, .6, .8, 0);
        }
    }
}
