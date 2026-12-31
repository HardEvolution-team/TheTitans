package com.electrifiedded.thetitans.entity.titan.dweller;

import com.electrifiedded.archaiclib.modern.entity.HunterMobility;
import com.electrifiedded.archaiclib.modern.horror.*;
import com.electrifiedded.thetitans.compat.dweller.DwellerTitanSpec;
import net.minecraft.block.BlockDoor;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import java.util.UUID;
import static com.electrifiedded.thetitans.compat.dweller.DwellerTitanSpec.*;

/** Server-side encounter state. Do not assign a combat target during the first sighting:
 * EntityTitan.setAttackTarget can issue a damage probe. */
final class DwellerEncounter {
    private static final FearMeter.Spec FEAR = FearMeter.spec("hybrid_vx");
    private final EntityDwellerTitan mob;
    private HunterMobility mobility;
    private UUID watched;
    private int stareEnd;

    DwellerEncounter(EntityDwellerTitan mob) { this.mob = mob; }

    boolean staring() { return stareEnd != 0; }

    boolean active() { return watched != null && staring(); }

    EntityPlayer observer() {
        if (!active()) return null;
        EntityPlayer player = mob.world.getPlayerEntityByUUID(watched);
        if (player != null && player.isEntityAlive() && !player.isCreative() && !player.isSpectator()
                && mob.getDistance(player) <= 160) return player;
        watched = null;
        stareEnd = 0;
        return null;
    }

    EntityAnimal prey() {
        EntityAnimal closest = null;
        double best = 64 * 64;
        for (EntityAnimal animal : mob.world.getEntitiesWithinAABB(EntityAnimal.class, mob.getEntityBoundingBox().grow(64))) {
            double d = mob.getDistanceSq(animal);
            if (animal.isEntityAlive() && d < best) { best = d; closest = animal; }
        }
        return closest;
    }

    boolean observe(EntityPlayer p, boolean distant) {
        DwellerTitanSpec s = mob.spec();
        int now = mob.ticksExisted;
        if (!p.getUniqueID().equals(watched)) {
            watched = p.getUniqueID();
            stareEnd = 0;
        }
        if (s == HYBRID && mob.getDistance(p) <= 48 && now % 20 == 0) FEAR.add(p, 1);
        if (VictimMemory.get(p, "thetitans", s.modid) == 0) {
            if (distant && stareEnd == 0) {
                stareEnd = now + 18;
                lure(p);
            }
            if (distant && now < stareEnd) {
                mob.motionX = mob.motionZ = 0;
                return true;
            }
            VictimMemory.add(p, "thetitans", s.modid, 1);
        }
        stareEnd = 0;
        return false;
    }

    private void lure(EntityPlayer p) {
        mob.roarUntil = mob.ticksExisted + 40;
        BlockPos pos = p.getPosition().offset(p.getHorizontalFacing().rotateY(), 12);
        SoundEvent sound = SoundEvents.AMBIENT_CAVE;
        switch (mob.spec()) {
            case KNOCKER: case HYBRID:
                sound = SoundEvents.ENTITY_ZOMBIE_ATTACK_DOOR_WOOD;
                for (BlockPos block : BlockPos.getAllInBoxMutable(p.getPosition().add(-8,-1,-8), p.getPosition().add(8,3,8))) {
                    if (mob.world.getBlockState(block).getBlock() instanceof BlockDoor || Breach.glass(mob.world.getBlockState(block))) {
                        pos = block.toImmutable();
                        break;
                    }
                }
                break;
            case GOATMAN: sound = DwellerMoves.goatVoice(mob, false); break;
            case MIMICKER: sound = SoundEvents.ENTITY_PLAYER_HURT; break;
            case STEVE: sound = SoundEvents.BLOCK_STONE_BREAK; break;
            default: break;
        }
        mob.world.playSound(null, pos, sound, SoundCategory.HOSTILE, 5, .5f);
    }

    void approach(EntityLivingBase target, double distance) {
        DwellerTitanSpec s = mob.spec();
        if (s == ANTLERS || s == MAN) {
            if (mobility == null) mobility = new HunterMobility(mob).clear((int)mob.height).swim(1.3);
            mobility.tick();
        }
        if (s == GOATMAN && !mob.world.isDaytime()) {
            mob.motionX *= .5 / .35;
            mob.motionZ *= .5 / .35;
        }
        if (s.id <= 325 && mob.ticksExisted % 80 == 0 && distance < 64)
            StalkerSense.snuffLights(mob.world, mob, mob.getPosition(), 32, 4);
    }
}
