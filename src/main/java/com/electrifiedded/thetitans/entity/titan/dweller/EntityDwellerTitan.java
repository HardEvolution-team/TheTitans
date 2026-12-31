package com.electrifiedded.thetitans.entity.titan.dweller;

import com.electrifiedded.thetitans.compat.dweller.DwellerTitanSpec;
import com.electrifiedded.thetitans.entity.titan.EntityTitan;
import net.minecraft.entity.SharedMonsterAttributes;
import com.electrifiedded.thetitans.entity.titan.EnumTitanStatus;
import com.electrifiedded.thetitans.entity.titan.ITitan;
import com.electrifiedded.thetitans.TheTitans;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.MathHelper;
import static com.electrifiedded.thetitans.entity.titan.dweller.AIDwellerTitanAnim.*;
import net.minecraft.world.World;

public abstract class EntityDwellerTitan extends EntityTitan {
    private final int[] ready = new int[values().length];
    private boolean enraged;
    private static final net.minecraft.network.datasync.DataParameter<Boolean> PHASE_TWO =
            net.minecraft.network.datasync.EntityDataManager.createKey(EntityDwellerTitan.class, net.minecraft.network.datasync.DataSerializers.BOOLEAN);

    /** Client pose outside moves: 0 none, 1 stare_far, 2 freeze, 3 roar (first sight / lure). */
    private static final net.minecraft.network.datasync.DataParameter<Byte> STANCE =
            net.minecraft.network.datasync.EntityDataManager.createKey(EntityDwellerTitan.class, net.minecraft.network.datasync.DataSerializers.BYTE);
    public static final int STANCE_STARE = 1, STANCE_FREEZE = 2, STANCE_ROAR = 3;
    int roarUntil;

    @Override protected void entityInit() {
        super.entityInit();
        dataManager.register(PHASE_TWO, false);
        dataManager.register(STANCE, (byte)0);
    }

    public int stance() { return dataManager.get(STANCE); }

    private void updateStance() {
        int s = getAnimID() != 0 ? 0 : ticksExisted < roarUntil ? STANCE_ROAR : encounter.staring() ? STANCE_STARE
                : ticksExisted < freezeUntil ? STANCE_FREEZE : 0;
        if (s != stance()) dataManager.set(STANCE, (byte)s);
    }

    public boolean inSecondPhase() { return dataManager.get(PHASE_TWO); }
    private int freezeUntil;
    private EntityLivingBase quarry;
    private int huntAt;
    // Move state shared with DwellerMoves (server only).
    EntityLivingBase moveTarget;
    net.minecraft.util.math.Vec3d moveFrom, moveTo, mark;
    int heldId = -1, howlPulses, reappearAt, reappearTarget = -1;
    final java.util.Set<Integer> chargeHit = new java.util.HashSet<>();
    /** Last move whose effect actually landed (bench check). */
    public int lastEffect, lastEffectTick;
    private boolean scripted;
    /** Server only: ground waves on their way and warning rings under falling rocks. */
    final java.util.List<DwellerQuake> quakes = new java.util.ArrayList<>();
    private int chain;
    private final DwellerEncounter encounter = new DwellerEncounter(this);

    // EntityTitan overrides isAIDisabled() to always return false.
    @Override public void setNoAI(boolean disabled) {
        super.setNoAI(disabled);
        scripted = disabled;
    }

    @Override public boolean isAIDisabled() { return scripted; }
    protected EntityDwellerTitan(World world) {
        super(world);
        DwellerTitanSpec s = spec();
        setSize(s.width, s.height);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(s.speed);
        getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(s.armor);
    }

    // Called during superclass initialization; must not depend on instance fields.
    public abstract DwellerTitanSpec spec();

    @Override public EnumTitanStatus fetchConditionGiant() { return EnumTitanStatus.AVERAGE; }

    @Override public double fetchAmountHp() { return super.fetchAmountHp() * spec().k * com.electrifiedded.thetitans.compat.dweller.DwellerTitans.hpMultiplier(); }

    @Override public boolean allowStrike() { return false; }
    @Override public boolean needsMove() { return false; }
    @Override public boolean isEntityInvulnerable(DamageSource source) {
        return getAnimID() == PHASE.id || super.isEntityInvulnerable(source);
    }

    /** Bench helper: forget cooldowns and any running move. */
    public void resetMoves() {
        java.util.Arrays.fill(ready, 0);
        setAnimID(0);
        setAnimTick(0);
        heldId = -1;
        moveTarget = null;
    }

    public String why(AIDwellerTitanAnim move) {
        return "anim=" + getAnimID() + " waiting=" + fetchWaiting() + " ticks=" + ticksExisted + " ready=" + ready[move.ordinal()]
                + " enraged=" + enraged + " dead=" + isDead + " hp=" + getHealth();
    }

    public boolean startMove(AIDwellerTitanAnim move) { return startMove(move, getAttackTarget()); }

    public boolean startMove(AIDwellerTitanAnim move, EntityLivingBase target) {
        if (world.isRemote || getAnimID() != 0 || fetchWaiting() || ticksExisted < ready[move.ordinal()]) return false;
        if (move.owner != null && (move.owner != spec() || move.phaseTwo && !enraged)) return false;
        if (move == CATACLYSM && (!enraged || getHealth() > getMaxHealth() * .35f)) return false;
        if (move == PHASE) {
            if (enraged || getHealth() > getMaxHealth() * .5f) return false;
            enraged = true;
            dataManager.set(PHASE_TWO, true);
            getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(spec().speed * 1.25);
        }
        ready[move.ordinal()] = ticksExisted + Math.round(move.cooldown * (enraged ? .7f : 1f));
        moveTarget = target;
        moveFrom = moveTo = mark = null;
        heldId = -1;
        chargeHit.clear();
        setAnimTick(0);
        setAnimID(move.id);
        return true;
    }

    // EntityTitan advances the animation clock after onLivingUpdate returns.
    @Override public void onUpdate() {
        super.onUpdate();
        if (!world.isRemote) updateStance();
        if (world.isRemote || !isEntityAlive() || fetchWaiting()) return;
        if (!quakes.isEmpty()) quakes.removeIf(q -> !q.tick(this));
        if (getAnimID() != 0) {
            for (AIDwellerTitanAnim move : values()) {
                if (move.id != getAnimID()) continue;
                motionX = motionZ = 0;
                DwellerMoves.tick(this, move, getAnimTick());
                if (move.isHit(getAnimTick())) move.impact(this, getAnimTick());
                if (getAnimTick() >= move.duration) {
                    setAnimID(0);
                    setAnimTick(0);
                    heldId = -1;
                    if (isInvisible()) setInvisible(false);
                    combo(move);
                }
                break;
            }
            return;
        }
        DwellerMoves.tickAfterMoves(this);
        if (isAIDisabled() || startMove(PHASE)) return;
        EntityLivingBase target = getAttackTarget();
        if (target != null && !eligible(target)) {
            setAttackTarget(null);
            target = null;
        }
        if (eligible(getRevengeTarget())) target = getRevengeTarget();
        if (target == null && ((ticksExisted + getEntityId()) % 10 == 0 || encounter.active())) {
            target = encounter.observer();
            if (target == null) target = world.getNearestAttackablePlayer(this, 144, 96);
            if (target == null) target = findPrey();
            if (target == null && spec() == DwellerTitanSpec.HOUND) target = encounter.prey();
        }
        if (!eligible(target)) return;
        pursue(target);
    }

    /** Second phase: a stomp or a swipe may run straight into another one, up to three in a row. */
    private void combo(AIDwellerTitanAnim done) {
        EntityLivingBase target = getAttackTarget();
        if (done != STOMP && done != SWIPE || !enraged || scripted || chain >= 2 || !eligible(target) || rand.nextInt(5) < 2) { chain = 0; return; }
        AIDwellerTitanAnim next = DwellerMoves.hdist(this, target) > SWIPE.radius(this) || done == SWIPE && rand.nextInt(3) == 0 ? STOMP : SWIPE;
        if (DwellerMoves.hdist(this, target) > STOMP.radius(this) + 16) { chain = 0; return; }
        DwellerMoves.face(this, target.posX, target.posZ);
        ready[next.ordinal()] = 0;
        chain = startMove(next, target) ? chain + 1 : 0;
    }

    private boolean eligible(EntityLivingBase e) {
        return DwellerMoves.valid(this, e) && getDistanceSq(e) <= 160*160 && e.posY < 256
                && !(e instanceof net.minecraft.entity.item.EntityArmorStand)
                && !e.getEntityData().getBoolean(DwellerMoves.CALLED_TAG)
                && (!(e instanceof EntityTitan) || !((EntityTitan)e).fetchWaiting() && ((EntityTitan)e).getInvulTime() <= 0);
    }

    private EntityLivingBase findPrey() {
        EntityLivingBase best = null;
        double score = Double.MAX_VALUE;
        for (EntityLivingBase e : world.getEntitiesWithinAABB(EntityLivingBase.class, getEntityBoundingBox().grow(128, 48, 128))) {
            if (!eligible(e) || !(TheTitans.ffaModeTitans && e instanceof EntityTitan || ITitan.forAThingToKillSearch.apply(e))) continue;
            double d = getDistanceSq(e) * (e instanceof EntityTitan ? .25 : 1);
            if (d < score) { best = e; score = d; }
        }
        return best;
    }

    public void pursue(EntityLivingBase target) {
        if (world.isRemote || getAnimID() != 0 || fetchWaiting()) return;
        double x = target.posX-posX, z = target.posZ-posZ;
        double distance = Math.sqrt(x*x + z*z);
        rotationYawHead = rotationYaw = renderYawOffset = (float)Math.toDegrees(MathHelper.atan2(z, x)) - 90;
        boolean distant = distance > width*.5 + 24 && !enraged && getRevengeTarget() != target;
        if (target instanceof EntityPlayer && encounter.observe((EntityPlayer)target, distant)) return;
        if (target != quarry) {
            quarry = target;
            freezeUntil = ticksExisted + (distant && target instanceof EntityPlayer ? 9 : 0);
            huntAt = freezeUntil + 16;
        }
        if (target != getAttackTarget()) setAttackTarget(target);
        // One short pause per encounter. Looking at the titan cannot renew it.
        if (target instanceof EntityPlayer && distant && ticksExisted < huntAt) {
            if (ticksExisted < freezeUntil) {
                motionX = motionZ = 0;
                return;
            }
            double speed = getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).getAttributeValue() * .5 / distance;
            motionX = x * speed;
            motionZ = z * speed;
            encounter.approach(target, distance);
            return;
        }
        freezeUntil = 0;
        if (distance <= CATACLYSM.maxDistance(this) && startMove(CATACLYSM, target)) return;
        if (special(target, distance)) return;
        if (distance <= STOMP.radius(this) && (distance > SWIPE.radius(this) || rand.nextBoolean()) && startMove(STOMP)) return;
        if (distance <= SWIPE.radius(this) && startMove(SWIPE)) return;
        if (distance <= STOMP.radius(this) && startMove(STOMP)) return;
        if (distance > width * .5 + 2) {
            double speed = MathHelper.clamp(getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).getAttributeValue()*3, .48, 1.15);
            double step = speed / distance;
            motionX = x * step;
            motionZ = z * step;
            encounter.approach(target, distance);
        } else {
            motionX = motionZ = 0;
        }
    }

    /** Weighted by distance: picks one of this titan's own moves that fits the current range. */
    private boolean special(EntityLivingBase target, double distance) {
        java.util.List<AIDwellerTitanAnim> fit = new java.util.ArrayList<>();
        for (AIDwellerTitanAnim m : values()) {
            if (m.owner != spec() || m.phaseTwo && !enraged || ticksExisted < ready[m.ordinal()]) continue;
            if (distance < m.minDistance(this) || distance > m.maxDistance(this)) continue;
            if (m == LURE) return startMove(m, target);
            fit.add(m);
            if (m.phaseTwo) fit.add(m);
        }
        return !fit.isEmpty() && startMove(fit.get(rand.nextInt(fit.size())), target);
    }

    // ---------------------------------------------------------------- death (80-tick pose, then the usual titan end)

    @Override protected void whenDeathUpdateGiant() {
        ++deathTicks;
        motionX = motionZ = 0;
        if (world.isRemote) return;
        if (deathTicks == 1) {
            setInvisible(false);
            heldId = -1;
            setAnimID(DEATH_ID);
            setAnimTick(0);
            playSound(net.minecraft.init.SoundEvents.ENTITY_ENDERDRAGON_DEATH, 6, .6f);
        }
        if (deathTicks == DEATH_TICKS - 20) shakeUserCamerasNearby(64);
        if (deathTicks >= DEATH_TICKS + 20) setDead();
    }

    @Override protected void dropFewItems(boolean recentlyHit, int looting) {
        if (deathTicks <= 0) return;
        DwellerLoot.drop(this, looting);
    }

    @Override public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        tag.setBoolean("DwellerEnraged", enraged);
        for (AIDwellerTitanAnim move : values()) tag.setInteger("DwellerCD" + move.id, Math.max(0, ready[move.ordinal()] - ticksExisted));
    }

    @Override public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        enraged = tag.getBoolean("DwellerEnraged");
        dataManager.set(PHASE_TWO, enraged);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(spec().speed * (enraged ? 1.25 : 1));
        for (AIDwellerTitanAnim move : values()) ready[move.ordinal()] = ticksExisted + tag.getInteger("DwellerCD" + move.id);
    }
}
