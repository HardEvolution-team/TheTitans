package com.electrifiedded.thetitans.command;

import com.electrifiedded.thetitans.compat.dweller.DwellerTitanSpec;
import java.util.Locale;
import net.minecraft.command.ICommandSender;
import net.minecraft.util.text.TextComponentString;
import com.electrifiedded.thetitans.TheTitans;
import com.electrifiedded.thetitans.entity.titan.dweller.*;
import net.minecraft.entity.monster.EntityIronGolem;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraftforge.common.util.FakePlayer;
import com.electrifiedded.archaiclib.modern.horror.VictimMemory;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import static com.electrifiedded.thetitans.entity.titan.dweller.AIDwellerTitanAnim.*;

final class DwellerBench {
    private EntityDwellerTitan titan;
    private EntityIronGolem front, back;
    private AIDwellerTitanAnim move;
    private int age;
    private boolean checked;

    static void run(ICommandSender sender, String name, boolean behavior) {
        WorldServer w = (WorldServer)sender.getEntityWorld();
        for (net.minecraft.entity.Entity entity : w.loadedEntityList) {
            if (!(entity instanceof EntityDwellerTitan) || !entity.getTags().contains("dwellerbench")) continue;
            EntityDwellerTitan t = (EntityDwellerTitan)entity;
            if (!t.spec().name.equalsIgnoreCase(name + "Titan") && !t.spec().modid.equalsIgnoreCase(name)) continue;
            DwellerBench test = new DwellerBench();
            test.titan = t;
            t.setNoAI(true);
            t.assignWaiting(false);
            if (behavior) {
                test.behavior(w, sender);
                return;
            }
            MinecraftForge.EVENT_BUS.register(test);
            sender.sendMessage(new TextComponentString("Testing " + t.spec().name));
            return;
        }
        sender.sendMessage(new TextComponentString("Missing tagged test titan: " + name));
    }

    private void behavior(WorldServer world, ICommandSender sender) {
        FakePlayer p = new FakePlayer(world, new GameProfile(UUID.randomUUID(), "DwellerTest"));
        p.setLocationAndAngles(titan.posX, titan.posY, titan.posZ + 52, 180, -15);
        int start = titan.ticksExisted;
        titan.motionX = titan.motionZ = 0;
        String result = "FAIL first encounter";
        try {
            titan.pursue(p);
            if (titan.getAttackTarget() != null || titan.getAnimID() != 0 || titan.motionZ != 0) return;
            trait("stare");
            // Separate victim, already familiar with this species. No world time manipulation.
            p = new FakePlayer(world, new GameProfile(UUID.randomUUID(), "DwellerSeen"));
            p.setLocationAndAngles(titan.posX, titan.posY, titan.posZ + 52, 180, -15);
            p.rotationYawHead = 180;
            VictimMemory.add(p, "thetitans", titan.spec().modid, 1);
            result = "FAIL freeze";
            titan.motionZ = .1;
            titan.pursue(p);
            if (titan.motionZ != 0) return;
            trait("freeze");
            result = "FAIL stalk";
            // Keep looking directly at it: the freeze must expire even under observation.
            titan.ticksExisted += 12;
            titan.pursue(p);
            if (titan.motionZ <= 0 || titan.getAnimID() != 0) { result += " motionZ=" + titan.motionZ + " anim=" + titan.getAnimID() + " " + titan.why(STOMP); return; }
            trait("stalk");
            titan.ticksExisted += 60;
            p.setPosition(titan.posX, titan.posY, titan.posZ + titan.width*.5 + 2);
            titan.pursue(p);
            if (titan.getAnimID() == 0) { result = "FAIL attack after stare"; return; }
            trait("attack");
            result = "BEHAVIOR OK";
        } finally {
            titan.setAttackTarget(null);
            titan.motionX = titan.motionZ = 0;
            titan.ticksExisted = start;
            titan.resetMoves();
            sender.sendMessage(new TextComponentString(titan.spec().name + " " + result));
            TheTitans.info("DWTEST " + titan.spec().name + " BEHAVIOR " + result);
        }
    }

    private void trait(String name) {
        TheTitans.info("DWTEST " + titan.spec().name + " TRAIT " + name + " fired");
    }

    private EntityIronGolem target(double offset) {
        EntityIronGolem golem = new EntityIronGolem(titan.world);
        golem.setNoAI(true);
        golem.setNoGravity(true);
        golem.setPosition(titan.posX, titan.posY, titan.posZ + offset);
        golem.addTag("dwellerbench");
        return titan.world.spawnEntity(golem) ? golem : null;
    }

    private void clearTargets() {
        if (front != null) front.setDead();
        if (back != null) back.setDead();
        front = back = null;
    }

    private void finish(String result) {
        clearTargets();
        TheTitans.info("DWTEST " + titan.spec().name + " " + result);
        MinecraftForge.EVENT_BUS.unregister(this);
    }

    private int dying, sawDeathPose;

    private void die() {
        clearTargets();
        if (dummy != null) dummy.setDead();
        dying = 1;
        titan.setHealth(0);
    }

    private void dying(WorldServer world) {
        world.resetUpdateEntityTick();
        if (titan.getAnimID() == DEATH_ID) sawDeathPose = Math.max(sawDeathPose, titan.getAnimTick());
        if (!titan.isDead) {
            if (++dying > 400) finish("FAIL death timeout deathTicks=" + titan.deathTicks);
            return;
        }
        int bombs = world.getEntities(com.electrifiedded.thetitans.entity.titan.EntityItemBomb.class,
                b -> b.getDistance(titan) < 64).size();
        net.minecraft.item.Item unique = com.electrifiedded.thetitans.entity.titan.dweller.DwellerLoot.UNIQUE.get(titan.spec());
        int uniques = world.getEntities(net.minecraft.entity.item.EntityItem.class,
                i -> i.getDistance(titan) < 64 && unique != null && i.getItem().getItem() == unique).size();
        boolean ok = sawDeathPose >= DEATH_TICKS - 5 && bombs > 0 && (unique == null || uniques > 0);
        finish((ok ? "DONE DEATH OK" : "FAIL death") + " pose=" + sawDeathPose + " bombs=" + bombs + " unique=" + uniques);
    }

    private java.util.List<AIDwellerTitanAnim> plan;
    private int step = -1, wait;
    private EntityIronGolem dummy;

    private java.util.List<AIDwellerTitanAnim> plan() {
        java.util.List<AIDwellerTitanAnim> list = new java.util.ArrayList<>();
        list.add(STOMP);
        list.add(SWIPE);
        for (AIDwellerTitanAnim m : values()) if (m.owner == titan.spec() && !m.phaseTwo) list.add(m);
        list.add(PHASE);
        for (AIDwellerTitanAnim m : values()) if (m.owner == titan.spec() && m.phaseTwo) list.add(m);
        list.add(CATACLYSM);
        return list;
    }

    private double benchDistance(AIDwellerTitanAnim m) {
        double lo = m.minDistance(titan), hi = m.maxDistance(titan), half = titan.width * .5;
        double d = Math.max(lo + 2, Math.min(hi - 2, lo + (hi - lo) * .4));
        // keep the titan inside the loaded spawn area (moves that relocate it would leave the ticking range)
        d = Math.min(d, Math.max(lo + 2, half + 20));
        if (m == LURE) d = half + 2;
        if (m == VOID_MAW) d = Math.min(d, half + 4);
        return Math.max(half * .5 + 1, d);
    }

    @SubscribeEvent public void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        WorldServer world = (WorldServer)titan.world;
        world.resetUpdateEntityTick();
        if (dying > 0) { dying(world); return; }
        if (++age > 3000 || titan.isDead) { finish("FAIL timeout/dead at " + move + " age=" + age + " wait=" + wait + " " + titan.why(move) + " pos=" + titan.getPositionVector() + " added=" + titan.isAddedToWorld()); return; }
        if (age < 8) return;
        if (plan == null) plan = plan();
        if (move != null && move.owner != null) { special(world); return; }
        if (titan.getAnimID() == 0) titan.rotationYawHead = titan.renderYawOffset = titan.rotationYaw = 0;
        if (titan.getAnimID() == 0) {
            if (move != null && !checked) { finish("FAIL missed hit " + move); return; }
            if (move != null && titan.startMove(move)) { finish("FAIL cooldown " + move); return; }
            if (++step >= plan.size()) { die(); return; }
            move = plan.get(step);
            checked = false;
            if (move.owner != null) { wait = 0; return; }
            if (move == PHASE) titan.setHealth(titan.getMaxHealth() * .49f);
            if (!titan.startMove(move)) { finish("FAIL start " + move + " " + titan.why(move)); return; }
            return;
        }
        if (move == null) return;
        int tick = titan.getAnimTick();
        if (tick == move.hit - 2 && move != PHASE) {
            front = target(4);
            back = target(-4);
            if (front == null || back == null) { finish("FAIL target spawn"); return; }
        }
        if (front != null && tick < move.hit && (front.isDead || back.isDead || front.getHealth() < front.getMaxHealth() || back.getHealth() < back.getMaxHealth())) {
            finish("FAIL early " + move + " tick=" + tick + " front=" + front.getHealth() + " by " + front.getLastDamageSource() + " back=" + back.getHealth() + " by " + back.getLastDamageSource()); return;
        }
        if (tick != move.hit) return;
        if (move == PHASE) {
            checked = titan.isEntityInvulnerable(net.minecraft.util.DamageSource.GENERIC);
        } else {
            checked = front != null && front.getHealth() < front.getMaxHealth() && (back.getHealth() < back.getMaxHealth()) == (move != SWIPE);
        }
        if (!checked) { finish("FAIL impact " + move + " health=" + (front == null ? "-" : front.getHealth()+"/"+back.getHealth()+" dead="+front.isDead+" dist="+front.getDistance(titan)) + " damage=" + titan.fetchAmountStrike(titan.spec().damage)); return; }
        TheTitans.info("DWTEST " + titan.spec().name + " OK " + move.id + " hit=" + tick);
        clearTargets();
    }

    /** Individual move: dummy golem in range, move started on it, effect must land on a hit tick (or its projectile later). */
    private void special(WorldServer world) {
        if (wait == 0) {
            titan.rotationYawHead = titan.renderYawOffset = titan.rotationYaw = 0;
            titan.setHealth(titan.getMaxHealth() * (move.phaseTwo ? .49f : 1f));
            dummy = target(benchDistance(move));
            if (dummy == null) { finish("FAIL target spawn " + move); return; }
            titan.lastEffect = 0;
            if (!titan.startMove(move, dummy)) { finish("FAIL start " + move + " " + titan.why(move)); return; }
            wait = 1;
            return;
        }
        wait++;
        boolean landed = titan.lastEffect == move.id || move.mult > 0 && (dummy.isDead || dummy.getHealth() < dummy.getMaxHealth());
        if (titan.getAnimID() == move.id) {
            if (landed && !checked) {
                checked = true;
                TheTitans.info("DWTEST " + titan.spec().name + " OK " + move.id + " " + move + " tick=" + titan.getAnimTick()
                        + " hits=" + java.util.Arrays.toString(move.hits));
            }
            return;
        }
        if (!checked && landed) {
            checked = true;
            TheTitans.info("DWTEST " + titan.spec().name + " OK " + move.id + " " + move + " (projectile, " + wait + " ticks)");
        }
        if (!checked && wait < move.duration + 60) return;
        if (dummy != null) dummy.setDead();
        dummy = null;
        if (!checked) { finish("FAIL impact " + move + " dist=" + benchDistance(move)); return; }
        if (titan.startMove(move, null)) { finish("FAIL cooldown " + move); return; }
        if (++step >= plan.size()) { die(); return; }
        move = plan.get(step);
        checked = false;
        wait = 0;
        if (move == PHASE) {
            titan.setHealth(titan.getMaxHealth() * .49f);
            if (!titan.startMove(move)) finish("FAIL start " + move + " " + titan.why(move));
        } else if (move == CATACLYSM) {
            titan.setHealth(titan.getMaxHealth() * .3f);
            if (!titan.startMove(move)) finish("FAIL start " + move + " " + titan.why(move));
        } else if (move.owner == null && !titan.startMove(move)) finish("FAIL start " + move + " " + titan.why(move));
    }

    static void table(ICommandSender sender) {
        net.minecraft.util.math.BlockPos spawn = sender.getEntityWorld().getSpawnPoint();
        sender.sendMessage(new TextComponentString("spawn=" + spawn.getX() + "," + spawn.getZ() + "\n"));
        for (DwellerTitanSpec s : DwellerTitanSpec.values()) {
            sender.sendMessage(new TextComponentString(String.format(Locale.ROOT,
                    "%s HP=%d K=%.2f DMG=%d height=%.1f width=%.1f speed=%.3f armor=%d enabled=%b\n",
                    s.name, s.hp, s.k, s.damage, s.height, s.width, s.speed, s.armor, s.enabled())));
            animCheck(sender, s);
        }
    }

    /** Plan section 13.3: generated json length must equal the server move duration (else FAIL). */
    static void animCheck(ICommandSender sender, DwellerTitanSpec s) {
        String path = "/assets/thetitans/animations/dweller/moves/" + s.modid + ".animation.json";
        java.util.Map<String, com.electrifiedded.archaiclib.modern.geo.GeoAnimation> anims;
        try (java.io.InputStream in = DwellerBench.class.getResourceAsStream(path)) {
            if (in == null) { sender.sendMessage(new TextComponentString("ANIM " + s.name + " FAIL missing " + path + "\n")); return; }
            anims = com.electrifiedded.archaiclib.modern.geo.GeoAnimation.parseFile(
                    new String(org.apache.commons.io.IOUtils.toByteArray(in), java.nio.charset.StandardCharsets.UTF_8));
        } catch (java.io.IOException ex) {
            sender.sendMessage(new TextComponentString("ANIM " + s.name + " FAIL " + ex + "\n"));
            return;
        }
        StringBuilder out = new StringBuilder();
        int passed = 0;
        java.util.Map<String, Integer> want = new java.util.LinkedHashMap<>();
        for (AIDwellerTitanAnim m : AIDwellerTitanAnim.values())
            if (m.owner == null || m.owner == s) want.put(m == PHASE ? "phase2" : "move." + m.name().toLowerCase(Locale.ROOT), m.duration);
        want.put("death", AIDwellerTitanAnim.DEATH_TICKS + 20);
        for (String state : new String[]{"roar", "dormant", "rise", "stare_far", "freeze"}) want.put(state, -1);
        for (java.util.Map.Entry<String, Integer> w : want.entrySet()) {
            com.electrifiedded.archaiclib.modern.geo.GeoAnimation a = anims.get(w.getKey());
            int json = a == null ? -1 : (int)Math.round(a.length * 20);
            boolean ok = a != null && (w.getValue() < 0 || json == w.getValue());
            if (ok) passed++;
            else out.append(' ').append(w.getKey()).append(" len json=").append(json).append(" server=").append(w.getValue());
        }
        out.insert(0, "ANIM " + s.name + " " + passed + "/" + want.size() + (passed == want.size() ? " OK" : " FAIL"));
        out.append('\n');
        sender.sendMessage(new TextComponentString(out.toString()));
    }
}
