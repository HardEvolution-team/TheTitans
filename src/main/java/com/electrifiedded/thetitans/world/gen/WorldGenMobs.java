package com.electrifiedded.thetitans.world.gen;

import com.electrifiedded.thetitans.TheTitans;
import com.electrifiedded.thetitans.config.TitanConfig;
import com.electrifiedded.thetitans.entity.titan.EntityBlazeTitan;
import com.electrifiedded.thetitans.entity.titan.EntityCaveSpiderTitan;
import com.electrifiedded.thetitans.entity.titan.EntityCreeperTitan;
import com.electrifiedded.thetitans.entity.titan.EntityGhastTitan;
import com.electrifiedded.thetitans.entity.titan.EntityMagmaCubeTitan;
import com.electrifiedded.thetitans.entity.titan.EntityPigZombieTitan;
import com.electrifiedded.thetitans.entity.titan.EntitySilverfishTitan;
import com.electrifiedded.thetitans.entity.titan.EntitySkeletonTitan;
import com.electrifiedded.thetitans.entity.titan.EntitySlimeTitan;
import com.electrifiedded.thetitans.entity.titan.EntitySpiderTitan;
import com.electrifiedded.thetitans.entity.titan.EntityTitan;
import com.electrifiedded.thetitans.entity.titan.EntityZombieTitan;
import com.electrifiedded.thetitans.util.Maths.Vec3;
import com.electrifiedded.thetitans.util.Maths;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldProviderEnd;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.IChunkGenerator;
import net.minecraftforge.fml.common.IWorldGenerator;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.function.Supplier;

public class WorldGenMobs implements IWorldGenerator {
    private final Map<EntityLivingBase, Vec3> birthPrev = new HashMap<EntityLivingBase, Vec3>();

    public void generate(Random random, int chunkX, int chunkZ, World world, IChunkGenerator chunkGenerator, IChunkProvider chunkProvider) {
        world.profiler.startSection("genTitanMobs");
        int dimensionID = world.provider.getDimension();
        switch (dimensionID) {
            case -1: emitGiant(random, world, chunkX, chunkZ, 33.0F, () -> new EntityMagmaCubeTitan(world), () -> new EntityGhastTitan(world), () -> new EntitySkeletonTitan(world).setSkeletonType(1), () -> new EntityBlazeTitan(world), () -> new EntityPigZombieTitan(world)); break;
            case TheTitans.DIMENSION_KEY_NOWHERE: break;
            case TheTitans.DIMENSION_KEY_VOID: break;
            default: emitGiant(random, world, chunkX, chunkZ, 33.0F, () -> new EntitySilverfishTitan(world), () -> new EntityCaveSpiderTitan(world), () -> new EntitySpiderTitan(world), () -> new EntityZombieTitan(world), () -> new EntitySkeletonTitan(world), () -> new EntityCreeperTitan(world), () -> new EntitySlimeTitan(world));
                if (dimensionID == 0) emitDweller(random, world, chunkX, chunkZ);
        }

        world.profiler.endSection();
    }

    public void removeEntity(EntityLivingBase entity) {
        if(entity != null && !birthPrev.isEmpty() && birthPrev.containsKey(entity)) {
            birthPrev.remove(entity);
            TheTitans.debug("Removed " + entity.getName() + " from the list");
        }
    }

    @SafeVarargs
    private final void emitGiant(Random rand, World world, int chunkX, int chunkZ, float chance, Supplier<? extends EntityLivingBase>... factories) {
        if (factories.length == 0)
            return;
        Maths.refreshRandom(rand);
        EntityLivingBase entity = null;
        Vec3 vectors = new Vec3(chunkX * 16 + 8, 0, chunkZ * 16 + 8);
        int attempts = 0;
        BlockPos spawn = world.getSpawnPoint();
        for (Vec3 last : birthPrev.values())
            if (vectors.distance(last) < TitanConfig.separationBirth)
            return;
        if (vectors.distance(0, 0, 0) >= TitanConfig.spawnProtection || !(world.provider instanceof WorldProviderEnd)) {
            if (vectors.distance(spawn.getX(), spawn.getY(), spawn.getZ()) > TitanConfig.spawnProtection)
                while (entity == null && attempts < 5) {
                // PERF — roll the chance FIRST, construct the (heavy) titan only when it actually spawns.
                if (Maths.chance(chance * 0.01F)) {
                    entity = factories[Maths.random(factories.length - 1)].get();
                    if (entity == null) {
                        attempts++;
                        continue;
                    }
                    vectors.yVec = world.getTopSolidOrLiquidBlock(new BlockPos((int)vectors.xVec, 0, (int)vectors.zVec)).getY();
                    // FIX — the clearing used to run BEFORE the titan was positioned, i.e. on its default box at
                    // world 0,0 (y 0..height): every worldgen titan spawn carved a pit at the origin (near spawn),
                    // and titans of different sizes stacked into a "shaft + room" hole. Position first, then clear.
                    entity.setLocationAndAngles(vectors.xVec + 0.5F + Maths.random(16), vectors.yVec, vectors.zVec + 0.5F + Maths.random(16), Maths.random(360.0F), 0.0F);
                    if (entity instanceof EntityTitan) {
                        ((EntityTitan) entity).wreckInAABBGriefingBypassBlocks(entity.getEntityBoundingBox());
                        ((EntityTitan) entity).onInitialSpawn(world.getDifficultyForLocation(new BlockPos(entity)), (IEntityLivingData)null);
                    }

                    TheTitans.debug(entity.getName() +  "[" + (birthPrev.size() - 1) + "] [" + vectors.distance(spawn.getX(), spawn.getY(), spawn.getZ()) +  "] spawned at X:" + entity.posX + ", Y:" + entity.posY + ", Z:" + entity.posZ);
                    world.spawnEntity(entity);
                    birthPrev.put(entity, vectors);
                    break;
                }

                else {
                    entity = null;
                    attempts++;
                }
            }

            Maths.refreshRandom();
        }
    }

    // ------------------------------------------------------------ dweller titans (config dweller_titans / Natural Spawn)

    /**
     * Plan section 7: off by default; when on, only below Y=40 in a big cave, at a quarter of the Zombie Titan's
     * chance (33% per roll shared by 7 overworld titans -> 33/7/4 %). The titan rises from the cave floor through
     * the rock like a buried statue; no blocks are cleared (a 60-250 block titan would hollow out a mountain).
     */
    private void emitDweller(Random rand, World world, int chunkX, int chunkZ) {
        java.util.Set<com.electrifiedded.thetitans.compat.dweller.DwellerTitanSpec> pool = com.electrifiedded.thetitans.compat.dweller.DwellerTitans.REGISTERED;
        if (pool.isEmpty() || !com.electrifiedded.thetitans.compat.dweller.DwellerTitans.naturalSpawn()) return;
        if (rand.nextFloat() * 100F >= 33.0F / 7F / 4F) return;
        Vec3 vectors = new Vec3(chunkX * 16 + 8, 0, chunkZ * 16 + 8);
        BlockPos spawn = world.getSpawnPoint();
        if (vectors.distance(spawn.getX(), spawn.getY(), spawn.getZ()) <= TitanConfig.spawnProtection) return;
        for (Vec3 last : birthPrev.values()) if (vectors.distance(last) < TitanConfig.separationBirth) return;
        BlockPos floor = caveFloor(world, rand, chunkX * 16 + 8, chunkZ * 16 + 8);
        if (floor == null) return;
        com.electrifiedded.thetitans.compat.dweller.DwellerTitanSpec s = pool.toArray(new com.electrifiedded.thetitans.compat.dweller.DwellerTitanSpec[0])[rand.nextInt(pool.size())];
        EntityLivingBase entity;
        try {
            entity = s.type.getConstructor(World.class).newInstance(world);
        } catch (ReflectiveOperationException ex) {
            TheTitans.debug("dweller titan " + s.name + " cannot be created: " + ex);
            return;
        }
        entity.setLocationAndAngles(floor.getX() + .5, floor.getY(), floor.getZ() + .5, rand.nextFloat() * 360F, 0F);
        ((EntityTitan) entity).onInitialSpawn(world.getDifficultyForLocation(floor), null);
        world.spawnEntity(entity);
        birthPrev.put(entity, vectors);
        TheTitans.debug(entity.getName() + " spawned in a cave at " + floor);
    }

    /** Air at least 6 high over a solid floor below Y=40, open 7 blocks to every side ("big cave"). */
    static BlockPos caveFloor(World world, Random rand, int cx, int cz) {
        for (int attempt = 0; attempt < 6; attempt++) {
            // stays inside the 2x2 chunks loaded while populating (no cascading generation): base+1 .. base+24
            int x = cx + rand.nextInt(10), z = cz + rand.nextInt(10);
            for (int y = 39; y > 6; y--) {
                BlockPos p = new BlockPos(x, y, z);
                if (!world.isAirBlock(p) || !world.getBlockState(p.down()).isSideSolid(world, p.down(), net.minecraft.util.EnumFacing.UP)) continue;
                if (open(world, p)) return p;
            }
        }
        return null;
    }

    private static boolean open(World world, BlockPos p) {
        for (int dy = 0; dy < 6; dy++)
            for (int dx = -7; dx <= 7; dx += 7)
                for (int dz = -7; dz <= 7; dz += 7)
                    if (!world.isAirBlock(p.add(dx, dy, dz))) return false;
        return true;
    }
}
