package com.electrifiedded.thetitans.entity.titan.dweller;

import com.electrifiedded.thetitans.compat.dweller.DwellerTitanSpec;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.math.AxisAlignedBB;
import static com.electrifiedded.thetitans.compat.dweller.DwellerTitanSpec.*;
import static com.electrifiedded.thetitans.entity.titan.dweller.AIDwellerTitanAnim.Style.*;

/**
 * Timed by EntityTitan's synchronized animation clock. Zero is reserved for idle, 23 is the death pose.
 * owner == null: shared by every dweller titan. range = how far past the titan's own edge (width / 2) the
 * move reaches; REACH means the arm reach (height * 0.35). The client pose (RenderDwellerTitan) uses
 * the same duration / hit ticks, so server impact and animation peak always coincide.
 */
public enum AIDwellerTitanAnim {
    STOMP(null, 20, 30, 60, 1, false, 0, 0, SLAM, 18),
    SWIPE(null, 21, 24, 40, 2, false, 0, 0, Style.SWIPE, 14),
    PHASE(null, 22, 60, 0, 0, false, 0, 0, ROAR, 24),
    /** Last stand of every titan (a third of health left): three blows that send shock waves out and bring the sky down. */
    CATACLYSM(null, 66, 110, 900, 3, true, 0, 80, SLAM, 40, 60, 80),
    // Cave Dweller
    CHARGE(CAVE, 30, 50, 200, 4, false, 12, 40, Style.CHARGE, 10, 40),
    CAVE_SCREAM(CAVE, 31, 40, 300, .5, false, 0, 40, ROAR, 20),
    CEILING_DROP(CAVE, 32, 60, 400, 5, true, 0, 40, LEAP, 45),
    // Steve Dweller
    BLOCK_THROW(STEVE, 33, 40, 120, 3, false, 16, 96, THROW, 26),
    MIMIC_MINE(STEVE, 34, 30, 300, 1, false, 0, 48, SLAM, 20),
    SHARD_BURST(STEVE, 35, 30, 200, 1.5, true, 8, 64, ROAR, 15),
    // Frank Mimicker
    VOICE_LURE(MIMICKER, 36, 20, 200, 0, false, 24, 128, ROAR, 10),
    GRAB_SLAM(MIMICKER, 37, 60, 300, 4.5, false, 0, -1, GRAB, 20, 45),
    BELLY_BITE(MIMICKER, 38, 50, 350, 6, true, 0, -1, GRAB, 35),
    // Assimilator
    TENDRIL_LASH(ASSIMILATOR, 39, 40, 100, 2, false, 0, 32, Style.SWIPE, 20, 22, 25, 28),
    ASSIMILATE(ASSIMILATOR, 40, 50, 400, 0, false, 0, 16, GRAB, 30),
    SPAWNLINGS(ASSIMILATOR, 41, 60, 600, 0, true, 0, 64, ROAR, 40),
    // Hydra
    TRIPLE_BITE(HYDRA, 42, 45, 120, 2.5, false, 0, -1, BITE, 15, 25, 35),
    HEAD_BREATH(HYDRA, 43, 40, 200, 2, false, 12, 64, ROAR, 20),
    KINGS_CALL(HYDRA, 44, 80, 900, 0, true, 0, 96, ROAR, 50),
    // Pale Hound
    POUNCE(HOUND, 45, 40, 120, 3, false, 10, 40, LEAP, 30),
    MAUL(HOUND, 46, 36, 60, 1.5, false, 0, -1, BITE, 10, 20, 30),
    DARKNESS_HOWL(HOUND, 47, 50, 500, 0, true, 0, 48, ROAR, 25),
    // The Man From The Fog
    FOG_RUSH(MAN, 48, 40, 140, 3, false, 10, 24, Style.CHARGE, 25),
    LONG_REACH(MAN, 49, 32, 100, 2, false, 6, 18, GRAB, 18),
    BLACKOUT(MAN, 50, 60, 400, 4, true, 0, 32, LUNGE, 40),
    // Antlers
    GORE(ANTLERS, 51, 36, 100, 3, false, 0, 10, SLAM, 22),
    FOREST_LEAP(ANTLERS, 52, 50, 180, 4, false, 10, 32, LEAP, 35),
    MAD_HUNT(ANTLERS, 53, 60, 360, 2, true, 0, 48, LUNGE, 24, 36, 48),
    // HybridVX
    BREACH(HYBRID, 54, 40, 120, 5, false, 0, 12, Style.CHARGE, 24),
    FOOTFALL(HYBRID, 55, 36, 180, 2, false, 0, 24, SLAM, 22),
    VOID_MAW(HYBRID, 56, 60, 400, 8, true, 0, 16, ROAR, 42),
    // Anomaly
    STATUE(ANOMALY, 57, 40, 120, 3, false, 0, 48, SLAM, 28),
    DARKNESS(ANOMALY, 58, 40, 200, 2, false, 0, 28, ROAR, 24),
    HUNT(ANOMALY, 59, 60, 360, 4, true, 0, 64, LUNGE, 30, 48),
    // The Knocker
    KNOCK(KNOCKER, 60, 50, 140, 1, false, 0, 20, SLAM, 20, 30, 40),
    WINDOW_WATCH(KNOCKER, 61, 36, 180, 2, false, 0, 32, ROAR, 20),
    INTRUDER(KNOCKER, 62, 60, 360, 5, true, 0, 96, LUNGE, 42),
    // Final Goatman
    FLANK(GOATMAN, 63, 44, 140, 3, false, 0, 32, LUNGE, 28),
    LURE(GOATMAN, 64, 60, 260, 2, false, 0, 64, ROAR, 34),
    FALSE_DEATH(GOATMAN, 65, 70, 480, 5, true, 0, 48, Style.FALSE_DEATH, 52);

    /** Client pose family; the server only cares about timings. */
    public enum Style { SLAM, SWIPE, ROAR, CHARGE, LEAP, THROW, GRAB, BITE, LUNGE, FALSE_DEATH }

    public static final int DEATH_ID = 23, DEATH_TICKS = 80;
    static final int REACH = -1;

    public final DwellerTitanSpec owner;
    public final int id, duration, hit, cooldown, minRange, range;
    public final int[] hits;
    public final double mult;
    public final boolean phaseTwo;
    public final Style style;

    AIDwellerTitanAnim(DwellerTitanSpec owner, int id, int duration, int cooldown, double mult, boolean phaseTwo,
                       int minRange, int range, Style style, int... hits) {
        this.owner = owner;
        this.id = id;
        this.duration = duration;
        this.cooldown = cooldown;
        this.mult = mult;
        this.phaseTwo = phaseTwo;
        this.minRange = minRange;
        this.range = range;
        this.style = style;
        this.hits = hits;
        this.hit = hits[0];
    }

    public static AIDwellerTitanAnim byId(int id) {
        for (AIDwellerTitanAnim m : values()) if (m.id == id) return m;
        return null;
    }

    public int lastHit() { return hits[hits.length - 1]; }

    public boolean isHit(int tick) {
        for (int h : hits) if (h == tick) return true;
        return false;
    }

    public double radius(EntityDwellerTitan t) { return this == STOMP ? t.width * .5 + 8 : t.height * .35; }

    /** Farthest centre-to-centre distance at which the AI starts this move. */
    public double maxDistance(EntityDwellerTitan t) { return range == REACH ? SWIPE.radius(t) : t.width * .5 + range; }

    public double minDistance(EntityDwellerTitan t) { return minRange == 0 ? 0 : t.width * .5 + minRange; }

    void impact(EntityDwellerTitan t, int tick) {
        if (owner != null || this == CATACLYSM) {
            DwellerMoves.impact(t, this, tick);
            return;
        }
        if (this == PHASE) {
            t.playSound(SoundEvents.ENTITY_ENDERDRAGON_GROWL, 6, .5f);
            t.shakeUserCamerasNearby(64);
            DwellerQuake.start(t, t.posX, t.posZ, t.width * .5 + 40, (float)t.fetchAmountStrike(t.spec().damage * .5), 1.1);
            return;
        }
        if (this == STOMP) t.shakeUserCamerasNearby(48);
        t.playSound(this == STOMP ? SoundEvents.ENTITY_GENERIC_EXPLODE : SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 5, .5f);
        double r = radius(t), yaw = Math.toRadians(t.renderYawOffset);
        AxisAlignedBB box = new AxisAlignedBB(t.posX-r, t.posY-4, t.posZ-r, t.posX+r,
                t.posY + (this == STOMP ? 4 : t.height), t.posZ+r);
        for (EntityLivingBase victim : t.world.getEntitiesWithinAABB(EntityLivingBase.class, box)) {
            if (victim == t || !victim.isEntityAlive() || t.isOnSameTeam(victim)) continue;
            if (victim instanceof EntityPlayer && (((EntityPlayer)victim).isCreative() || ((EntityPlayer)victim).isSpectator())) continue;
            double x = victim.posX - t.posX, z = victim.posZ - t.posZ;
            double distance = Math.sqrt(x*x + z*z);
            if (distance > r || this == SWIPE && z*Math.cos(yaw)-x*Math.sin(yaw) < .5*distance) continue;
            t.strikeMobChoosen(victim, (float)t.fetchAmountStrike(t.spec().damage * mult), 2);
        }
        if (this == STOMP) DwellerQuake.start(t, t.posX, t.posZ, r + (t.inSecondPhase() ? 32 : 16), (float)t.fetchAmountStrike(t.spec().damage * .5), .8);
    }
}
