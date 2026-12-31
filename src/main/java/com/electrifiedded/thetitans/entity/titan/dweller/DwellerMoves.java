package com.electrifiedded.thetitans.entity.titan.dweller;

import com.electrifiedded.archaiclib.modern.horror.FearMeter;
import com.electrifiedded.archaiclib.modern.horror.StalkerSense;
import com.electrifiedded.thetitans.TheTitans;
import com.electrifiedded.thetitans.compat.dweller.DwellerTitanSpec;
import com.electrifiedded.thetitans.entity.titan.EntityTitan;
import com.electrifiedded.thetitans.entity.titan.mutant.EntityTitanThrownBlock;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingExperienceDropEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.EntityEntry;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import static com.electrifiedded.thetitans.entity.titan.dweller.AIDwellerTitanAnim.*;

/** Server side of the 36 individual dweller/horror titan moves (DWELLER_TITANS_PLAN.md section 5) and of the shared CATACLYSM. */
@Mod.EventBusSubscriber(modid = TheTitans.MODID_V)
public final class DwellerMoves {
    private DwellerMoves() {}

    /** Forge-data flag on creatures a dweller titan called in: no loot, no xp. */
    public static final String CALLED_TAG = "thetitans:dweller_called";
    private static final FearMeter.Spec FEAR = FearMeter.spec("hybrid_vx");

    // ---------------------------------------------------------------- helpers

    static boolean valid(EntityDwellerTitan t, Entity e) {
        if (!(e instanceof EntityLivingBase) || e == t || !e.isEntityAlive() || t.isOnSameTeam(e)) return false;
        if (e instanceof EntityPlayer && (((EntityPlayer)e).isCreative() || ((EntityPlayer)e).isSpectator())) return false;
        return !(e instanceof com.electrifiedded.thetitans.entity.titan.EntityTitanPart
                && ((com.electrifiedded.thetitans.entity.titan.EntityTitanPart)e).getParent() == t);
    }

    static List<EntityLivingBase> around(EntityDwellerTitan t, double x, double z, double r, Predicate<EntityLivingBase> filter) {
        AxisAlignedBB box = new AxisAlignedBB(x-r, t.posY-8, z-r, x+r, t.posY+t.height, z+r);
        List<EntityLivingBase> out = new ArrayList<>();
        for (EntityLivingBase e : t.world.getEntitiesWithinAABB(EntityLivingBase.class, box)) {
            if (!valid(t, e)) continue;
            double dx = e.posX-x, dz = e.posZ-z;
            if (dx*dx + dz*dz <= r*r && (filter == null || filter.test(e))) out.add(e);
        }
        return out;
    }

    static List<EntityPlayer> players(EntityDwellerTitan t, double r) {
        List<EntityPlayer> out = new ArrayList<>();
        for (EntityLivingBase e : around(t, t.posX, t.posZ, r, e -> e instanceof EntityPlayer)) out.add((EntityPlayer)e);
        return out;
    }

    static float damage(EntityDwellerTitan t, AIDwellerTitanAnim m) { return (float)t.fetchAmountStrike(t.spec().damage * m.mult); }

    static int strike(EntityDwellerTitan t, AIDwellerTitanAnim m, double x, double z, double r, int knock, Predicate<EntityLivingBase> filter) {
        int n = 0;
        for (EntityLivingBase e : around(t, x, z, r, filter)) {
            t.strikeMobChoosen(e, damage(t, m), knock);
            n++;
        }
        return n;
    }

    /** Unit vector the titan faces (yaw 0 = +Z, vanilla convention). */
    static Vec3d facing(EntityDwellerTitan t) {
        double yaw = Math.toRadians(t.renderYawOffset);
        return new Vec3d(-Math.sin(yaw), 0, Math.cos(yaw));
    }

    static boolean ahead(EntityDwellerTitan t, Entity e, double halfAngleDeg) {
        Vec3d f = facing(t);
        double dx = e.posX-t.posX, dz = e.posZ-t.posZ, d = Math.sqrt(dx*dx+dz*dz);
        return d < 1e-3 || (dx*f.x + dz*f.z) / d >= Math.cos(Math.toRadians(halfAngleDeg));
    }

    static void face(EntityDwellerTitan t, double x, double z) {
        t.rotationYawHead = t.rotationYaw = t.renderYawOffset = (float)Math.toDegrees(MathHelper.atan2(z-t.posZ, x-t.posX)) - 90;
    }

    static SoundEvent goatVoice(EntityDwellerTitan t, boolean scream) {
        String key = "goatman:" + (scream ? "scream_" : "distant_voice_") + (1 + t.getRNG().nextInt(4));
        SoundEvent event = SoundEvent.REGISTRY.getObject(new net.minecraft.util.ResourceLocation(key));
        return event != null ? event : scream ? SoundEvents.ENTITY_ENDERDRAGON_GROWL : SoundEvents.AMBIENT_CAVE;
    }

    static void sound(EntityDwellerTitan t, SoundEvent s, float volume, float pitch) {
        // A 200-block titan's mouth is outside the audible radius of a ground-level player.
        t.world.playSound(null, t.posX, t.posY + Math.min(20, t.height * .35), t.posZ, s, SoundCategory.HOSTILE, volume, pitch);
    }

    static void soundAt(EntityDwellerTitan t, BlockPos pos, SoundEvent s, float pitch) {
        t.world.playSound(null, pos, s, SoundCategory.HOSTILE, 5, pitch);
    }

    static void particles(EntityDwellerTitan t, EnumParticleTypes type, double x, double y, double z, int n, double spread) {
        if (t.world instanceof WorldServer) ((WorldServer)t.world).spawnParticle(type, true, x, y, z, n, spread, spread * .5, spread, .05);
    }

    /** Horizontal centre distance (EntityTitan.getDistance measures to its body, not centre-to-centre). */
    static double hdist(Entity a, Entity b) { return Math.hypot(a.posX-b.posX, a.posZ-b.posZ); }

    static boolean griefing(EntityDwellerTitan t) { return t.world.getGameRules().getBoolean("mobGriefing"); }

    /** Moves the titan through the air or along the ground without collision checks (the titan is bigger than terrain). */
    static void place(EntityDwellerTitan t, double x, double y, double z) {
        t.motionX = t.motionY = t.motionZ = 0;
        t.fallDistance = 0;
        t.setPosition(x, y, z);
    }

    static double ground(EntityDwellerTitan t, double x, double z, double fallback) {
        BlockPos top = t.world.getHeight(new BlockPos(x, 0, z));
        return t.world.isBlockLoaded(top) && top.getY() > 0 ? top.getY() : fallback;
    }

    static void fire(EntityDwellerTitan t, AIDwellerTitanAnim m) {
        t.lastEffect = m.id;
        t.lastEffectTick = t.ticksExisted;
    }

    static Vec3d around(Entity target, double angleOffsetDeg, double dist, EntityDwellerTitan t) {
        double base = Math.atan2(t.posZ-target.posZ, t.posX-target.posX) + Math.toRadians(angleOffsetDeg);
        return new Vec3d(target.posX + Math.cos(base)*dist, 0, target.posZ + Math.sin(base)*dist);
    }

    static void relocate(EntityDwellerTitan t, Vec3d at, Entity look) {
        double y = ground(t, at.x, at.z, t.posY);
        t.setPositionAndUpdate(at.x, y, at.z);
        if (look != null) face(t, look.posX, look.posZ);
        particles(t, EnumParticleTypes.SMOKE_LARGE, at.x, y + 4, at.z, 60, t.width * .4);
    }

    static Vec3d mouth(EntityDwellerTitan t) {
        return new Vec3d(t.posX + facing(t).x * t.width * .3, t.posY + t.height * .85, t.posZ + facing(t).z * t.width * .3);
    }

    static void beam(EntityDwellerTitan t, EnumParticleTypes type, Vec3d from, Vec3d to, int steps) {
        for (int s = 0; s <= steps; s++) {
            Vec3d p = lerp(from, to, s / (double)steps);
            particles(t, type, p.x, p.y, p.z, 4, .5);
        }
    }

    static void ring(EntityDwellerTitan t, EnumParticleTypes type, double x, double y, double z, double r, int n) {
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / n;
            particles(t, type, x + r * Math.cos(a), y, z + r * Math.sin(a), 1, .1);
        }
    }

    // Middle of the Mimicker's hands during the hold: {tick, forward, up}, in titan heights. Measured on the generated animation.
    private static final double[][] SLAM_HANDS = {{20, .61, .24}, {25, .61, .60}, {30, .16, 1.06}, {35, -.12, 1.07}, {40, -.25, 1.0}, {45, .50, .13}};
    private static final double[][] BITE_HANDS = {{15, .61, .61}, {19, .60, .53}, {23, .49, .67}, {27, .36, .73}, {31, .34, .72}, {35, .40, .50}};

    private static double[] hand(AIDwellerTitanAnim m, int tick) {
        double[][] k = m == BELLY_BITE ? BITE_HANDS : SLAM_HANDS;
        for (int i = 1; i < k.length; i++) if (tick <= k[i][0]) {
            double f = Math.max(0, (tick - k[i-1][0]) / (k[i][0] - k[i-1][0]));
            return new double[]{k[i-1][1] + (k[i][1] - k[i-1][1]) * f, k[i-1][2] + (k[i][2] - k[i-1][2]) * f};
        }
        return new double[]{k[k.length-1][1], k[k.length-1][2]};
    }

    /** Rocks from the sky around (x, z); every landing point is marked by a burning ring until the rock arrives. */
    static void rocks(EntityDwellerTitan t, IBlockState state, double x, double z, int n, double spread, float size, float damage) {
        for (int i = 0; i < n; i++) {
            double a = t.getRNG().nextDouble() * Math.PI * 2, d = i == 0 ? 0 : spread * Math.sqrt(t.getRNG().nextDouble());
            double tx = x + Math.cos(a) * d, tz = z + Math.sin(a) * d, y = DwellerQuake.floor(t, tx, tz);
            int flight = 28 + t.getRNG().nextInt(14);
            EntityTitanThrownBlock b = new EntityTitanThrownBlock(t.world, t, state, size * (.75f + t.getRNG().nextFloat() * .5f), damage).rock();
            b.setPosition(tx + (t.getRNG().nextDouble() - .5) * 24, y + 56, tz + (t.getRNG().nextDouble() - .5) * 24);
            b.aimAt(tx, y, tz, flight);
            t.world.spawnEntity(b);
            DwellerQuake.warn(t, tx, y, tz, size * 1.4, flight);
        }
    }

    // ---------------------------------------------------------------- CATACLYSM: same three blows, own disaster for each titan

    private static IBlockState rubble(DwellerTitanSpec s) {
        switch (s) {
            case STEVE: return Blocks.OBSIDIAN.getDefaultState();
            case MIMICKER: return Blocks.SOUL_SAND.getDefaultState();
            case ASSIMILATOR: return Blocks.NETHER_WART_BLOCK.getDefaultState();
            case HYDRA: return Blocks.NETHERRACK.getDefaultState();
            case HOUND: return Blocks.BONE_BLOCK.getDefaultState();
            case MAN: return Blocks.COAL_BLOCK.getDefaultState();
            case ANTLERS: return Blocks.LOG.getDefaultState();
            case HYBRID: return Blocks.END_STONE.getDefaultState();
            case ANOMALY: return Blocks.BEDROCK.getDefaultState();
            case KNOCKER: return Blocks.PLANKS.getDefaultState();
            case GOATMAN: return Blocks.MAGMA.getDefaultState();
            default: return Blocks.STONE.getDefaultState();
        }
    }

    private static void cataclysmTick(EntityDwellerTitan t, EntityLivingBase target, int tick) {
        double half = t.width * .5;
        if (tick == 3) { sound(t, SoundEvents.ENTITY_WITHER_SPAWN, 10, .45f); t.shakeUserCamerasNearby(48); }
        if (tick < 40 && tick % 4 == 0) ring(t, EnumParticleTypes.FLAME, t.posX, t.posY + .5, t.posZ, half + 40 - tick * .8, 48); // drawn in: run
        if (target == null || !target.isEntityAlive()) return;
        if (t.spec() == DwellerTitanSpec.ANOMALY && (tick == 50 || tick == 70))
            relocate(t, around(target, tick == 50 ? 120 : -120, half + 6, t), target);
        if (t.spec() == DwellerTitanSpec.HYBRID && tick > 20 && tick < 80 && tick % 2 == 0)
            for (EntityLivingBase e : around(t, t.posX, t.posZ, half + 48, e -> !(e instanceof EntityTitan))) {
                Vec3d pull = new Vec3d(t.posX-e.posX, 0, t.posZ-e.posZ).normalize().scale(.22);
                e.motionX += pull.x;
                e.motionZ += pull.z;
                e.velocityChanged = true;
            }
        if (tick == 46 || tick == 66) face(t, target.posX, target.posZ);
    }

    private static void cataclysm(EntityDwellerTitan t, EntityLivingBase target, int tick) {
        int k = tick == CATACLYSM.hits[0] ? 0 : tick == CATACLYSM.hits[1] ? 1 : 2;
        double half = t.width * .5, far = half + 28 + 14 * k;
        t.shakeUserCamerasNearby(96);
        sound(t, SoundEvents.ENTITY_GENERIC_EXPLODE, 10, .4f - .05f * k);
        particles(t, EnumParticleTypes.EXPLOSION_LARGE, t.posX, t.posY + 1, t.posZ, 30, half);
        if (strike(t, CATACLYSM, t.posX, t.posZ, half + 8, 3, null) > 0) fire(t, CATACLYSM);
        DwellerQuake.start(t, t.posX, t.posZ, far, damage(t, CATACLYSM) * .35f, 1.2);
        List<EntityLivingBase> marks = new ArrayList<>(players(t, half + 80));
        if (target != null && target.isEntityAlive() && !marks.contains(target)) marks.add(target);
        float size = MathHelper.clamp(t.height * .025f, 2.5f, 5);
        for (EntityLivingBase e : marks.subList(0, Math.min(6, marks.size())))
            rocks(t, rubble(t.spec()), e.posX, e.posZ, 3 + 2 * k, 14, size, damage(t, CATACLYSM) * .3f);
        for (EntityLivingBase e : around(t, t.posX, t.posZ, far, e -> !(e instanceof EntityTitan))) curse(t, e, k);
        if (k != 2) return;
        if (t.spec() == DwellerTitanSpec.ASSIMILATOR) call(t, target, DwellerTitanSpec.ASSIMILATOR.modid, 2);
        if (t.spec() == DwellerTitanSpec.MIMICKER) t.heal(t.getMaxHealth() * .03f);
    }

    /** What the cataclysm leaves on everyone it reaches. */
    private static void curse(EntityDwellerTitan t, EntityLivingBase e, int k) {
        switch (t.spec()) {
            case CAVE: case MAN: e.addPotionEffect(new PotionEffect(MobEffects.BLINDNESS, 60)); break;
            case STEVE: e.addPotionEffect(new PotionEffect(MobEffects.MINING_FATIGUE, 200, 1)); break;
            case MIMICKER: e.addPotionEffect(new PotionEffect(MobEffects.NAUSEA, 160)); break;
            case ASSIMILATOR: e.addPotionEffect(new PotionEffect(MobEffects.POISON, 80, 1)); break;
            case HYDRA: e.addPotionEffect(new PotionEffect(MobEffects.WITHER, 80, 1)); break;
            case HOUND: e.addPotionEffect(new PotionEffect(MobEffects.SLOWNESS, 80, 2)); break;
            case ANTLERS: e.motionY += .6 + .3 * k; e.velocityChanged = true; break;
            case ANOMALY: e.addPotionEffect(new PotionEffect(MobEffects.WEAKNESS, 120, 1)); break;
            case KNOCKER: soundAt(t, e.getPosition(), SoundEvents.ENTITY_ZOMBIE_ATTACK_DOOR_WOOD, .4f + .1f * k); e.addPotionEffect(new PotionEffect(MobEffects.SLOWNESS, 40, 3)); break;
            case GOATMAN: e.setFire(4 + 2 * k); break;
            default: break;
        }
    }

    // ---------------------------------------------------------------- per tick (continuous parts)

    /** Called every animation tick before the hit check. */
    static void tick(EntityDwellerTitan t, AIDwellerTitanAnim m, int tick) {
        EntityLivingBase target = t.moveTarget;
        switch (m) {
            case CHARGE: {
                if (tick == 10) {
                    Vec3d f = target != null ? new Vec3d(target.posX-t.posX, 0, target.posZ-t.posZ).normalize() : facing(t);
                    t.moveFrom = t.getPositionVector();
                    t.moveTo = t.moveFrom.add(f.scale(30));
                    sound(t, SoundEvents.ENTITY_POLAR_BEAR_WARNING, 6, .5f);
                }
                if (tick > 10 && tick <= 40 && t.moveTo != null) {
                    Vec3d p = lerp(t.moveFrom, t.moveTo, (tick-10) / 30.0);
                    place(t, p.x, ground(t, p.x, p.z, t.posY), p.z);
                    Vec3d f = t.moveTo.subtract(t.moveFrom).normalize();
                    double r = t.width * .5;
                    if (griefing(t)) {
                        double fx = p.x + f.x * r, fz = p.z + f.z * r;
                        t.destroyBlocksInAABB(new AxisAlignedBB(fx-r*.6, t.posY+1, fz-r*.6, fx+r*.6, t.posY + t.height*.4, fz+r*.6));
                    }
                    if (tick % 3 == 1) {
                        int n = 0;
                        for (EntityLivingBase e : around(t, p.x, p.z, r + 4, null)) {
                            if (t.chargeHit.add(e.getEntityId())) { t.strikeMobChoosen(e, damage(t, m), 4); n++; }
                        }
                        if (n > 0) fire(t, m);
                        t.shakeUserCamerasNearby(32);
                    }
                }
                break;
            }
            case CATACLYSM: {
                cataclysmTick(t, target, tick);
                break;
            }
            case HEAD_BREATH: {
                // the heads keep sweeping after the first burst
                if (tick > 20 && tick <= 33 && tick % 3 == 0) {
                    Vec3d f = facing(t), side = new Vec3d(f.z, 0, -f.x);
                    double sweep = (tick - 26) / 7.0 * t.width * .5, far = t.width * .5 + 30;
                    for (int h = -1; h <= 1; h++) beam(t, EnumParticleTypes.FLAME, mouth(t).add(side.scale(h * t.width * .2)),
                            new Vec3d(t.posX + f.x * far + side.x * (sweep + h * 5), t.posY + 1, t.posZ + f.z * far + side.z * (sweep + h * 5)), 14);
                }
                break;
            }
            case CEILING_DROP: {
                if (tick == 10) {
                    t.moveFrom = t.getPositionVector();
                    t.moveTo = target != null ? target.getPositionVector() : t.moveFrom.add(facing(t).scale(16));
                    sound(t, SoundEvents.ENTITY_ENDERDRAGON_FLAP, 6, .5f);
                }
                if (tick > 10 && tick <= 45 && t.moveTo != null) {
                    if (tick == 30 && target != null) t.moveTo = target.getPositionVector();
                    if (tick >= 30 && tick % 3 == 0) ring(t, EnumParticleTypes.FLAME, t.moveTo.x, ground(t, t.moveTo.x, t.moveTo.z, t.moveFrom.y) + .3, t.moveTo.z, t.width * .5 + 12, 40);
                    double f = (tick-10) / 35.0;
                    Vec3d p = lerp(t.moveFrom, t.moveTo, f < .6 ? 0 : (f-.6) / .4);
                    double groundY = ground(t, p.x, p.z, t.moveFrom.y);
                    double lift = f < .6 ? Math.sin(f / .6 * Math.PI / 2) * 30 : 30 * (1 - (f-.6) / .4);
                    place(t, p.x, groundY + lift, p.z);
                }
                break;
            }
            case POUNCE: case FOREST_LEAP: {
                int start = m == POUNCE ? 10 : 15, end = m.hit;
                if (tick == start) {
                    t.moveFrom = t.getPositionVector();
                    Vec3d goal = target != null ? target.getPositionVector() : t.moveFrom.add(facing(t).scale(24));
                    Vec3d d = goal.subtract(t.moveFrom);
                    double max = m == POUNCE ? 40 : 32, len = Math.sqrt(d.x*d.x + d.z*d.z);
                    double keep = Math.max(0, len - t.width * .3);
                    t.moveTo = t.moveFrom.add(len < 1e-3 ? Vec3d.ZERO : new Vec3d(d.x, 0, d.z).scale(Math.min(max, keep) / len));
                    sound(t, m == POUNCE ? SoundEvents.ENTITY_WOLF_GROWL : SoundEvents.ENTITY_HORSE_ANGRY, 6, .5f);
                }
                if (tick > start && tick <= end && t.moveTo != null) {
                    double f = (tick-start) / (double)(end-start);
                    Vec3d p = lerp(t.moveFrom, t.moveTo, f);
                    double g = ground(t, p.x, p.z, t.moveFrom.y);
                    if (tick % 3 == 0) ring(t, EnumParticleTypes.FLAME, t.moveTo.x, ground(t, t.moveTo.x, t.moveTo.z, t.moveFrom.y) + .3, t.moveTo.z, t.width * .5 + 6, 40);
                    place(t, p.x, g + Math.sin(f * Math.PI) * (m == POUNCE ? 16 : 24), p.z);
                }
                break;
            }
            case FOG_RUSH: {
                if (tick == 2) {
                    t.moveFrom = t.getPositionVector();
                    Vec3d goal = target != null ? target.getPositionVector() : t.moveFrom.add(facing(t).scale(24));
                    Vec3d d = new Vec3d(goal.x - t.posX, 0, goal.z - t.posZ);
                    double len = d.length(), go = Math.min(24, Math.max(0, len - t.width * .4));
                    t.moveTo = t.moveFrom.add(len < 1e-3 ? Vec3d.ZERO : d.scale(go / len));
                    particles(t, EnumParticleTypes.CLOUD, t.posX, t.posY + 6, t.posZ, 80, t.width * .5);
                }
                if (tick > 2 && tick <= 25 && t.moveTo != null) {
                    Vec3d p = lerp(t.moveFrom, t.moveTo, smooth((tick-2) / 23.0));
                    place(t, p.x, ground(t, p.x, p.z, t.posY), p.z);
                    if (tick % 4 == 0) particles(t, EnumParticleTypes.CLOUD, p.x, p.y + 4, p.z, 30, t.width * .5);
                }
                break;
            }
            case GRAB_SLAM: case BELLY_BITE: case LONG_REACH: {
                Entity held = t.heldId < 0 ? null : t.world.getEntityByID(t.heldId);
                int release = m == GRAB_SLAM ? 45 : m == BELLY_BITE ? 35 : 18;
                if (m == BELLY_BITE && tick == 15 && target != null && hdist(t, target) <= m.maxDistance(t) + 8)
                    t.heldId = target.getEntityId();
                if (held instanceof EntityLivingBase && held.isEntityAlive() && tick < release) {
                    Vec3d f = facing(t);
                    double[] hand = hand(m, tick);
                    Vec3d to = new Vec3d(t.posX + f.x * hand[0] * t.height, t.posY + hand[1] * t.height, t.posZ + f.z * hand[0] * t.height);
                    double f2 = Math.min(1, (tick - (m == BELLY_BITE ? 14 : 19)) / 4.0);
                    Vec3d at = lerp(held.getPositionVector(), to, f2);
                    held.setPositionAndUpdate(at.x, at.y, at.z);
                    held.motionX = held.motionY = held.motionZ = 0;
                    held.fallDistance = 0;
                    if (held instanceof EntityPlayerMP) ((EntityPlayerMP)held).connection.setPlayerLocation(at.x, at.y, at.z, held.rotationYaw, held.rotationPitch);
                }
                break;
            }
            case VOID_MAW: {
                if (tick >= 20 && tick < 42) {
                    for (EntityLivingBase e : around(t, t.posX, t.posZ, t.width * .5 + 16, null)) {
                        if (e instanceof EntityTitan) continue;
                        Vec3d pull = new Vec3d(t.posX-e.posX, 0, t.posZ-e.posZ).normalize().scale(.35);
                        e.motionX += pull.x;
                        e.motionZ += pull.z;
                        e.velocityChanged = true;
                    }
                    if (tick % 4 == 0) particles(t, EnumParticleTypes.PORTAL, t.posX, t.posY + t.height * .4, t.posZ, 120, t.width * .5 + 8);
                }
                break;
            }
            case LURE: {
                if (tick == 2) for (EntityPlayer p : players(t, m.maxDistance(t)))
                    soundAt(t, p.getPosition().offset(p.getHorizontalFacing().getOpposite(), 7), goatVoice(t, false), .8f);
                if (tick >= 14 && tick < 30) {
                    for (EntityPlayer p : players(t, m.maxDistance(t))) {
                        Vec3d pull = new Vec3d(t.posX-p.posX, 0, t.posZ-p.posZ).normalize().scale(.12);
                        p.motionX += pull.x;
                        p.motionZ += pull.z;
                        p.velocityChanged = true;
                    }
                }
                if (tick >= 34 && tick <= 50 && tick % 2 == 0) {
                    double radius = t.width*.5 + (tick-34)*4;
                    for (int i=0; i<36; i++) {
                        double a = i*Math.PI/18;
                        particles(t, EnumParticleTypes.CLOUD, t.posX+radius*Math.cos(a), t.posY+2, t.posZ+radius*Math.sin(a), 3, 1);
                    }
                }
                break;
            }
            case STATUE: {
                if (tick == 1) {
                    t.mark = target != null ? target.getPositionVector() : t.getPositionVector().add(facing(t).scale(t.width));
                    sound(t, SoundEvents.BLOCK_STONE_PLACE, 6, .4f);
                }
                if (t.mark != null && tick % 5 == 0 && tick < 28)
                    particles(t, EnumParticleTypes.SPELL_WITCH, t.mark.x, t.mark.y + 1, t.mark.z, 40, 3);
                break;
            }
            case HUNT: case INTRUDER: {
                int vanish = m == HUNT ? 12 : 30;
                if (tick == vanish) {
                    t.setInvisible(true);
                    sound(t, SoundEvents.ENTITY_ENDERMEN_TELEPORT, 6, .4f);
                    particles(t, EnumParticleTypes.SMOKE_LARGE, t.posX, t.posY + t.height * .5, t.posZ, 150, t.width * .5);
                }
                if (m == HUNT && target != null && (tick == 28 || tick == 46))
                    relocate(t, around(target, tick == 28 ? 90 : -90, t.width * .5 + 4, t), target);
                if (m == INTRUDER && tick == 40 && target != null) {
                    BlockPos behind = target instanceof EntityPlayer ?
                            StalkerSense.behind(t.world, (EntityPlayer)target, t.width * .5 + 4, 15, t.height) : null;
                    relocate(t, behind != null ? new Vec3d(behind) : around(target, 180, t.width * .5 + 4, t), target);
                }
                if (tick == m.duration - 1) t.setInvisible(false);
                break;
            }
            case BLACKOUT: {
                if (tick == 30 && target != null) relocate(t, around(target, 90, t.width * .5 + 6, t), target);
                break;
            }
            case FLANK: {
                if (tick == 10 && target != null) relocate(t, around(target, t.getRNG().nextBoolean() ? 90 : -90, t.width * .5 + 6, t), target);
                break;
            }
            case MAD_HUNT: {
                if ((tick == 20 || tick == 32 || tick == 44) && target != null) {
                    Vec3d d = new Vec3d(target.posX-t.posX, 0, target.posZ-t.posZ);
                    double len = d.length(), go = Math.min(10, Math.max(0, len - t.width * .4));
                    if (len > 1e-3) relocate(t, t.getPositionVector().add(d.scale(go / len)), target);
                }
                break;
            }
            default: break;
        }
    }

    // ---------------------------------------------------------------- impacts (hit ticks)

    static void impact(EntityDwellerTitan t, AIDwellerTitanAnim m, int tick) {
        EntityLivingBase target = t.moveTarget;
        double reach = SWIPE.radius(t), half = t.width * .5;
        switch (m) {
            case CATACLYSM:
                cataclysm(t, target, tick);
                break;
            case CHARGE:
                if (tick == 40) { t.shakeUserCamerasNearby(64); sound(t, SoundEvents.ENTITY_GENERIC_EXPLODE, 6, .5f); DwellerQuake.start(t, t.posX, t.posZ, half + 18, damage(t, m) * .4f, .8); }
                break;
            case CAVE_SCREAM: {
                sound(t, SoundEvents.ENTITY_GHAST_SCREAM, 8, .35f);
                for (EntityPlayer p : players(t, half + 40)) {
                    p.addPotionEffect(new PotionEffect(MobEffects.BLINDNESS, 160));
                    p.addPotionEffect(new PotionEffect(MobEffects.SLOWNESS, 160, 1));
                    t.strikeMobChoosen(p, damage(t, m), 0);
                }
                if (griefing(t)) StalkerSense.snuffLights(t.world, t, t.getPosition(), 24, 64);
                if (target != null && !(target instanceof EntityPlayer) && hdist(t, target) <= half + 40) t.strikeMobChoosen(target, damage(t, m), 0);
                // the scream shakes the roof loose
                for (EntityLivingBase e : target == null ? new ArrayList<EntityLivingBase>(players(t, half + 40)) : java.util.Collections.singletonList(target))
                    if (hdist(t, e) <= half + 40) rocks(t, Blocks.STONE.getDefaultState(), e.posX, e.posZ, t.inSecondPhase() ? 6 : 3, 9, 2.5f, damage(t, m));
                fire(t, m);
                break;
            }
            case CEILING_DROP:
                t.shakeUserCamerasNearby(64);
                sound(t, SoundEvents.ENTITY_GENERIC_EXPLODE, 8, .4f);
                particles(t, EnumParticleTypes.EXPLOSION_LARGE, t.posX, t.posY + 1, t.posZ, 30, 12);
                if (strike(t, m, t.posX, t.posZ, half + 12, 3, null) > 0) fire(t, m);
                DwellerQuake.start(t, t.posX, t.posZ, half + 34, damage(t, m) * .4f, 1.0);
                break;
            case BLOCK_THROW: {
                BlockPos at = new BlockPos(t.posX + facing(t).x * (half + 3), t.posY - 1, t.posZ + facing(t).z * (half + 3));
                IBlockState state = t.world.getBlockState(at);
                if (state.getMaterial().isLiquid() || state.getBlockHardness(t.world, at) < 0 || t.world.isAirBlock(at)) state = Blocks.DIRT.getDefaultState();
                if (griefing(t)) for (BlockPos p : BlockPos.getAllInBoxMutable(at.add(-1, -2, -1), at.add(1, 0, 1)))
                    if (t.world.getBlockState(p).getBlockHardness(t.world, p) >= 0) t.world.setBlockToAir(p);
                float size = Math.min(14f, Math.max(3f, t.height * .06f));
                EntityTitanThrownBlock b = new EntityTitanThrownBlock(t.world, t, state, size, damage(t, m)).rock();
                double sx = t.posX + facing(t).x * half, sy = t.posY + t.height * .7, sz = t.posZ + facing(t).z * half;
                b.setPosition(sx, sy - size * .5, sz);
                Vec3d goal = target != null ? target.getPositionVector() : t.getPositionVector().add(facing(t).scale(48));
                b.aimAt(goal.x, goal.y, goal.z, MathHelper.clamp((int)(Math.hypot(goal.x-sx, goal.z-sz) / 4), 10, 40));
                t.world.spawnEntity(b);
                sound(t, SoundEvents.ENTITY_IRONGOLEM_ATTACK, 6, .5f);
                fire(t, m);
                break;
            }
            case MIMIC_MINE: {
                if (target == null) break;
                BlockPos c = new BlockPos(target);
                soundAt(t, c, SoundEvents.BLOCK_STONE_BREAK, .5f);
                if (griefing(t)) for (BlockPos p : BlockPos.getAllInBoxMutable(c.add(-2, -6, -2), c.add(2, -1, 2))) {
                    IBlockState s = t.world.getBlockState(p);
                    if (!s.getBlock().isAir(s, t.world, p) && s.getBlockHardness(t.world, p) >= 0 && !s.getMaterial().isLiquid()) t.world.setBlockToAir(p);
                }
                particles(t, EnumParticleTypes.BLOCK_DUST, c.getX(), c.getY(), c.getZ(), 1, 2);
                if (strike(t, m, target.posX, target.posZ, 3, 0, null) > 0) fire(t, m);
                break;
            }
            case SHARD_BURST: {
                Vec3d f = facing(t);
                double base = Math.atan2(f.z, f.x);
                for (int i = 0; i < 12; i++) {
                    double a = base + Math.toRadians(-55 + 10 * i);
                    double sx = t.posX + Math.cos(a) * half, sy = t.posY + t.height * .6, sz = t.posZ + Math.sin(a) * half;
                    double dist = 24 + (target != null ? Math.min(40, hdist(t, target)) : 16);
                    EntityTitanThrownBlock b = new EntityTitanThrownBlock(t.world, t, Blocks.HARDENED_CLAY.getDefaultState(), 2.5f, damage(t, m)).rock();
                    b.setPosition(sx, sy, sz);
                    double ty = target != null ? target.posY : t.posY;
                    b.aimAt(t.posX + Math.cos(a) * dist, ty, t.posZ + Math.sin(a) * dist, 14);
                    t.world.spawnEntity(b);
                }
                sound(t, SoundEvents.BLOCK_GLASS_BREAK, 8, .4f);
                fire(t, m);
                break;
            }
            case VOICE_LURE: {
                SoundEvent[] lies = {SoundEvents.ENTITY_PLAYER_HURT, SoundEvents.BLOCK_WOODEN_DOOR_OPEN, SoundEvents.BLOCK_STONE_STEP, SoundEvents.ENTITY_VILLAGER_AMBIENT};
                for (EntityPlayer p : players(t, half + 128)) {
                    BlockPos side = p.getPosition().offset(p.getHorizontalFacing().rotateY(), 10 + t.getRNG().nextInt(8));
                    soundAt(t, side, lies[t.getRNG().nextInt(lies.length)], .8f);
                    p.addPotionEffect(new PotionEffect(MobEffects.NAUSEA, 200));
                }
                if (target != null) target.addPotionEffect(new PotionEffect(MobEffects.NAUSEA, 200));
                fire(t, m);
                break;
            }
            case GRAB_SLAM: {
                if (tick == 20) {
                    if (target != null && hdist(t, target) <= reach + target.width && !(target instanceof EntityTitan)) {
                        t.heldId = target.getEntityId();
                        sound(t, SoundEvents.ENTITY_IRONGOLEM_ATTACK, 6, .5f);
                    }
                    break;
                }
                Entity held = t.heldId < 0 ? null : t.world.getEntityByID(t.heldId);
                t.heldId = -1;
                EntityLivingBase victim = held instanceof EntityLivingBase ? (EntityLivingBase)held :
                        target != null && hdist(t, target) <= reach + target.width ? target : null;
                t.shakeUserCamerasNearby(48);
                sound(t, SoundEvents.ENTITY_GENERIC_EXPLODE, 6, .5f);
                DwellerQuake.start(t, t.posX + facing(t).x * t.height * .5, t.posZ + facing(t).z * t.height * .5, 28, damage(t, m) * .3f, .9);
                if (victim != null) {
                    if (held != null) {
                        Vec3d f = facing(t);
                        double x = t.posX + f.x * (half + 4), z = t.posZ + f.z * (half + 4);
                        victim.setPositionAndUpdate(x, ground(t, x, z, t.posY) + 1, z);
                        victim.motionY = -2;
                    }
                    t.strikeMobChoosen(victim, damage(t, m), 1);
                    fire(t, m);
                }
                break;
            }
            case BELLY_BITE: {
                Entity held = t.heldId < 0 ? null : t.world.getEntityByID(t.heldId);
                t.heldId = -1;
                EntityLivingBase victim = held instanceof EntityLivingBase ? (EntityLivingBase)held : target;
                if (victim == null || hdist(t, victim) > reach + victim.width + 8) break;
                float before = victim.getHealth();
                t.strikeMobChoosen(victim, damage(t, m), 1);
                t.heal(Math.max(0, before - victim.getHealth()) * .5f + damage(t, m) * .05f);
                sound(t, SoundEvents.ENTITY_GENERIC_EAT, 8, .4f);
                fire(t, m);
                break;
            }
            case TENDRIL_LASH: {
                if (target == null) break;
                int i = 0;
                for (int k = 0; k < m.hits.length; k++) if (m.hits[k] == tick) i = k;
                double a = Math.toRadians(i * 90 + 45);
                double x = target.posX + Math.cos(a) * 2.5, z = target.posZ + Math.sin(a) * 2.5;
                particles(t, EnumParticleTypes.CRIT, x, target.posY + 1, z, 20, 1);
                sound(t, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 5, .4f);
                if (strike(t, m, x, z, 4, 1, null) > 0) fire(t, m);
                break;
            }
            case ASSIMILATE: {
                EntityLivingBase prey = null;
                double best = Double.MAX_VALUE;
                for (EntityLivingBase e : around(t, t.posX, t.posZ, half + 16, e -> !(e instanceof EntityPlayer) && !(e instanceof EntityTitan))) {
                    double d = t.getDistanceSq(e);
                    if (d < best) { best = d; prey = e; }
                }
                if (prey == null) break;
                particles(t, EnumParticleTypes.SPELL_MOB, prey.posX, prey.posY + 1, prey.posZ, 60, 1.5);
                prey.attackEntityFrom(DamageSource.causeMobDamage(t).setDamageBypassesArmor(), Float.MAX_VALUE);
                if (prey.isEntityAlive()) prey.setDead();
                t.heal(t.getMaxHealth() * .05f);
                sound(t, SoundEvents.ENTITY_GENERIC_EAT, 8, .3f);
                fire(t, m);
                break;
            }
            case SPAWNLINGS:
                if (call(t, target, DwellerTitanSpec.ASSIMILATOR.modid, 3) > 0) fire(t, m);
                sound(t, SoundEvents.ENTITY_SLIME_SQUISH, 8, .3f);
                break;
            case TRIPLE_BITE:
            case MAUL: {
                sound(t, SoundEvents.ENTITY_WOLF_GROWL, 6, .4f);
                double r = reach;
                if (strike(t, m, t.posX + facing(t).x * half, t.posZ + facing(t).z * half, r, 1, e -> ahead(t, e, 75)) > 0) fire(t, m);
                break;
            }
            case HEAD_BREATH: {
                if (target == null) break;
                int heads = t.inSecondPhase() ? 5 : 3;
                Vec3d mouth = new Vec3d(t.posX, t.posY + t.height * .85, t.posZ);
                int hitCount = 0;
                for (int h = 0; h < heads; h++) {
                    Vec3d side = new Vec3d(facing(t).z, 0, -facing(t).x).scale((h - (heads-1) / 2.0) * t.width * .2);
                    Vec3d from = mouth.add(side), to = target.getPositionVector().add(new Vec3d(0, target.height * .5, 0)).add(side.scale(.3));
                    Vec3d step = to.subtract(from);
                    for (int s = 0; s <= 12; s++) {
                        Vec3d p = from.add(step.scale(s / 12.0));
                        particles(t, EnumParticleTypes.SMOKE_LARGE, p.x, p.y, p.z, 4, .4);
                    }
                    for (EntityLivingBase e : around(t, to.x, to.z, 3, null)) {
                        t.strikeMobChoosen(e, damage(t, m), 0);
                        e.addPotionEffect(new PotionEffect(MobEffects.WITHER, 100, 1));
                        hitCount++;
                    }
                }
                sound(t, SoundEvents.ENTITY_WITHER_SHOOT, 6, .4f);
                if (hitCount > 0) fire(t, m);
                break;
            }
            case KINGS_CALL: {
                sound(t, SoundEvents.ENTITY_ENDERDRAGON_GROWL, 8, .4f);
                int n = 0;
                for (DwellerTitanSpec s : DwellerTitanSpec.values())
                    if (s.id <= 325 && s.enabled()) n += call(t, target, s.modid, 1);
                if (n > 0) fire(t, m);
                break;
            }
            case POUNCE:
                t.shakeUserCamerasNearby(48);
                sound(t, SoundEvents.ENTITY_GENERIC_EXPLODE, 6, .6f);
                if (strike(t, m, t.posX, t.posZ, half + 6, 2, null) > 0) fire(t, m);
                DwellerQuake.start(t, t.posX, t.posZ, half + 22, damage(t, m) * .4f, .8);
                break;
            case DARKNESS_HOWL:
                sound(t, SoundEvents.ENTITY_WOLF_HOWL, 8, .3f);
                for (EntityPlayer p : players(t, half + 48)) p.addPotionEffect(new PotionEffect(MobEffects.BLINDNESS, 60));
                t.howlPulses = 4;
                t.reappearAt = t.ticksExisted + 100;
                t.reappearTarget = target == null ? -1 : target.getEntityId();
                fire(t, m);
                break;
            case FOG_RUSH:
                sound(t, SoundEvents.ENTITY_PLAYER_ATTACK_STRONG, 6, .4f);
                if (strike(t, m, t.posX + facing(t).x * half, t.posZ + facing(t).z * half, reach * .8, 3, e -> ahead(t, e, 80)) > 0) fire(t, m);
                break;
            case LONG_REACH: {
                if (target == null || hdist(t, target) > half + 18 + reach * .5 || target instanceof EntityTitan) {
                    if (target != null && hdist(t, target) <= half + 18 + reach * .5) { t.strikeMobChoosen(target, damage(t, m), 0); fire(t, m); }
                    break;
                }
                Vec3d f = facing(t);
                double x = t.posX + f.x * (half + 3), z = t.posZ + f.z * (half + 3);
                target.setPositionAndUpdate(x, ground(t, x, z, target.posY), z);
                t.strikeMobChoosen(target, damage(t, m), 0);
                sound(t, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 6, .4f);
                fire(t, m);
                break;
            }
            case BLACKOUT:
                for (EntityPlayer p : players(t, half + 32)) p.addPotionEffect(new PotionEffect(MobEffects.BLINDNESS, 80));
                sound(t, SoundEvents.ENTITY_PLAYER_ATTACK_STRONG, 6, .4f);
                if (strike(t, m, t.posX + facing(t).x * half, t.posZ + facing(t).z * half, reach, 3, null) > 0) fire(t, m);
                break;
            case GORE: {
                sound(t, SoundEvents.ENTITY_HORSE_ANGRY, 6, .4f);
                int n = 0;
                for (EntityLivingBase e : around(t, t.posX, t.posZ, half + 10, e -> ahead(t, e, 90))) {
                    t.strikeMobChoosen(e, damage(t, m), 1);
                    if (!(e instanceof EntityTitan)) { e.motionY += 2.5; e.velocityChanged = true; }
                    n++;
                }
                if (n > 0) fire(t, m);
                break;
            }
            case FOREST_LEAP:
                t.shakeUserCamerasNearby(48);
                sound(t, SoundEvents.ENTITY_GENERIC_EXPLODE, 6, .5f);
                if (strike(t, m, t.posX, t.posZ, half + 7, 2, null) > 0) fire(t, m);
                DwellerQuake.start(t, t.posX, t.posZ, half + 26, damage(t, m) * .4f, .9);
                break;
            case MAD_HUNT:
                sound(t, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 6, .5f);
                if (strike(t, m, t.posX + facing(t).x * half, t.posZ + facing(t).z * half, reach * .7, 1, null) > 0) fire(t, m);
                break;
            case BREACH: {
                sound(t, SoundEvents.ENTITY_ZOMBIE_BREAK_DOOR_WOOD, 8, .4f);
                rocks(t, Blocks.PLANKS.getDefaultState(), t.posX + facing(t).x * (half + 10), t.posZ + facing(t).z * (half + 10), 4, 10, 2.5f, damage(t, m) * .15f);
                int n = 0;
                Vec3d f = facing(t);
                for (EntityLivingBase e : around(t, t.posX, t.posZ, half + 12, e -> ahead(t, e, 45))) {
                    t.strikeMobChoosen(e, damage(t, m), 4);
                    if (!(e instanceof EntityTitan)) { e.motionX += f.x * 2; e.motionZ += f.z * 2; e.velocityChanged = true; }
                    n++;
                }
                if (n > 0) fire(t, m);
                break;
            }
            case FOOTFALL: {
                for (EntityPlayer p : players(t, half + 24)) {
                    for (int i = 0; i < 3; i++)
                        soundAt(t, p.getPosition().add(t.getRNG().nextInt(13) - 6, 0, t.getRNG().nextInt(13) - 6), SoundEvents.BLOCK_GRAVEL_STEP, .5f);
                    FEAR.add(p, 20);
                }
                t.shakeUserCamerasNearby(32);
                if (strike(t, m, t.posX, t.posZ, half + 24, 1, null) > 0) fire(t, m);
                DwellerQuake.start(t, t.posX, t.posZ, half + 48, damage(t, m) * .4f, .7);
                break;
            }
            case VOID_MAW:
                sound(t, SoundEvents.ENTITY_GENERIC_EAT, 8, .3f);
                if (strike(t, m, t.posX, t.posZ, half + 6, 0, null) > 0) fire(t, m);
                break;
            case STATUE: {
                Vec3d at = t.mark != null ? t.mark : t.getPositionVector();
                sound(t, SoundEvents.ENTITY_IRONGOLEM_ATTACK, 6, .4f);
                particles(t, EnumParticleTypes.EXPLOSION_LARGE, at.x, at.y + 1, at.z, 6, 3);
                if (strike(t, m, at.x, at.z, 6, 2, null) > 0) fire(t, m);
                t.mark = null;
                break;
            }
            case DARKNESS: {
                sound(t, SoundEvents.ENTITY_WITHER_AMBIENT, 6, .3f);
                for (EntityPlayer p : players(t, half + 28)) p.addPotionEffect(new PotionEffect(MobEffects.BLINDNESS, 100));
                particles(t, EnumParticleTypes.SMOKE_LARGE, t.posX, t.posY + 2, t.posZ, 300, half + 14);
                if (strike(t, m, t.posX, t.posZ, half + 28, 0, null) > 0) fire(t, m);
                break;
            }
            case HUNT:
                sound(t, SoundEvents.ENTITY_PLAYER_ATTACK_STRONG, 6, .4f);
                if (target != null) face(t, target.posX, target.posZ);
                if (strike(t, m, t.posX + facing(t).x * half, t.posZ + facing(t).z * half, reach * .8, 2, null) > 0) fire(t, m);
                break;
            case KNOCK: {
                soundAt(t, target != null ? target.getPosition() : t.getPosition(), SoundEvents.ENTITY_ZOMBIE_ATTACK_DOOR_WOOD, .4f);
                Vec3d f = facing(t);
                int n = 0;
                for (EntityLivingBase e : around(t, t.posX, t.posZ, half + 20, null)) {
                    double dx = e.posX-t.posX, dz = e.posZ-t.posZ;
                    double along = dx*f.x + dz*f.z, across = Math.abs(dx*f.z - dz*f.x);
                    if (along < 0 || across > 4) continue;
                    t.strikeMobChoosen(e, damage(t, m), 2);
                    n++;
                }
                for (int s = 0; s < 10; s++) particles(t, EnumParticleTypes.CRIT, t.posX + f.x * (half + s * 2), t.posY + 1, t.posZ + f.z * (half + s * 2), 6, 1);
                if (n > 0) fire(t, m);
                break;
            }
            case WINDOW_WATCH: {
                sound(t, SoundEvents.ENTITY_ELDER_GUARDIAN_CURSE, 6, .4f);
                int n = 0;
                for (EntityLivingBase e : around(t, t.posX, t.posZ, half + 32, e -> ahead(t, e, 30))) {
                    e.addPotionEffect(new PotionEffect(MobEffects.SLOWNESS, 80, 1));
                    t.strikeMobChoosen(e, damage(t, m), 0);
                    n++;
                }
                if (n > 0) fire(t, m);
                break;
            }
            case INTRUDER:
                t.setInvisible(false);
                sound(t, SoundEvents.ENTITY_ZOMBIE_BREAK_DOOR_WOOD, 8, .4f);
                if (strike(t, m, t.posX, t.posZ, half + 8, 3, null) > 0) fire(t, m);
                DwellerQuake.start(t, t.posX, t.posZ, half + 26, damage(t, m) * .4f, .8);
                break;
            case FLANK:
                sound(t, SoundEvents.ENTITY_HORSE_ANGRY, 6, .4f);
                if (strike(t, m, t.posX + facing(t).x * half, t.posZ + facing(t).z * half, reach * .8, 2, null) > 0) fire(t, m);
                break;
            case LURE:
                sound(t, goatVoice(t, true), 12, .55f);
                t.shakeUserCamerasNearby(88);
                for (EntityPlayer p : players(t, m.maxDistance(t)))
                    p.addPotionEffect(new PotionEffect(MobEffects.BLINDNESS, 34));
                if (strike(t, m, t.posX, t.posZ, m.maxDistance(t), 4, null) > 0) fire(t, m);
                break;
            case FALSE_DEATH:
                t.shakeUserCamerasNearby(48);
                sound(t, goatVoice(t, true), 10, .66f);
                if (strike(t, m, t.posX, t.posZ, half + 14, 3, null) > 0) fire(t, m);
                DwellerQuake.start(t, t.posX, t.posZ, half + 34, damage(t, m) * .4f, 1.0);
                break;
            default: break;
        }
    }

    /** Pale Hound's howl keeps pulsing blindness, then the hound comes back from behind its victim. */
    static void tickAfterMoves(EntityDwellerTitan t) {
        if (t.howlPulses > 0 && t.ticksExisted % 20 == 0) {
            t.howlPulses--;
            for (EntityPlayer p : players(t, t.width * .5 + 48)) p.addPotionEffect(new PotionEffect(MobEffects.BLINDNESS, 40));
            if (t.howlPulses == 3) {
                Vec3d away = t.getPositionVector().subtract(facing(t).scale(60));
                relocate(t, away, null);
            }
        }
        if (t.reappearAt != 0 && t.ticksExisted >= t.reappearAt) {
            t.reappearAt = 0;
            Entity victim = t.world.getEntityByID(t.reappearTarget);
            if (victim instanceof EntityPlayer) {
                BlockPos behind = StalkerSense.behind(t.world, (EntityPlayer)victim, t.width * .5 + 10, 25, t.height);
                if (behind != null) relocate(t, new Vec3d(behind), victim);
            } else if (victim != null) relocate(t, around(victim, 180, t.width * .5 + 10, t), victim);
        }
    }

    /** Spawns creatures of a loaded dweller mod (by registry namespace) around the target. No loot, no xp. */
    static int call(EntityDwellerTitan t, EntityLivingBase target, String modid, int count) {
        List<EntityEntry> kinds = new ArrayList<>();
        for (EntityEntry e : ForgeRegistries.ENTITIES.getValuesCollection()) {
            ResourceLocation id = e.getRegistryName();
            if (id != null && modid.equals(id.getNamespace()) && EntityLiving.class.isAssignableFrom(e.getEntityClass())
                    && !EntityTitan.class.isAssignableFrom(e.getEntityClass())) kinds.add(e);
        }
        if (kinds.isEmpty()) return 0;
        Entity around = target != null ? target : t;
        int n = 0;
        for (int i = 0; i < count; i++) {
            Entity e = kinds.get(0).newInstance(t.world);
            if (!(e instanceof EntityLiving)) continue;
            double a = t.getRNG().nextDouble() * Math.PI * 2, d = 6 + t.getRNG().nextDouble() * 6;
            double x = around.posX + Math.cos(a) * d, z = around.posZ + Math.sin(a) * d;
            e.setLocationAndAngles(x, ground(t, x, z, around.posY), z, t.getRNG().nextFloat() * 360, 0);
            e.getEntityData().setBoolean(CALLED_TAG, true);
            if (target != null) ((EntityLiving)e).setAttackTarget(target);
            if (t.world.spawnEntity(e)) n++;
            particles(t, EnumParticleTypes.SMOKE_LARGE, x, e.posY + 1, z, 20, 1);
        }
        return n;
    }

    @SubscribeEvent public static void onDrops(LivingDropsEvent event) {
        if (event.getEntity().getEntityData().getBoolean(CALLED_TAG)) event.setCanceled(true);
    }

    @SubscribeEvent public static void onXp(LivingExperienceDropEvent event) {
        if (event.getEntity().getEntityData().getBoolean(CALLED_TAG)) event.setCanceled(true);
    }

    static Vec3d lerp(Vec3d a, Vec3d b, double f) { return a.add(b.subtract(a).scale(f)); }

    static double smooth(double v) { v = Math.max(0, Math.min(1, v)); return v*v*(3-2*v); }
}
