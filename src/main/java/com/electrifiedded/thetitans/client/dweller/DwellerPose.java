package com.electrifiedded.thetitans.client.dweller;

import com.electrifiedded.archaiclib.modern.geo.GeoAnimation;
import com.electrifiedded.archaiclib.modern.geo.GeoAnimator;
import com.electrifiedded.archaiclib.modern.geo.GeoModel;
import com.electrifiedded.archaiclib.modern.geo.Molang;
import com.electrifiedded.archaiclib.modern.geo.client.GeoResources;
import com.electrifiedded.thetitans.compat.dweller.DwellerTitanSpec;
import com.electrifiedded.thetitans.entity.titan.dweller.AIDwellerTitanAnim;
import com.electrifiedded.thetitans.entity.titan.dweller.EntityDwellerTitan;
import net.minecraft.util.ResourceLocation;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Poses the dweller titans. Clips of tools/titan_moves.py hold rotations in the frame of the bone's parent, so they are
 * composed in front of the creature's own idle rotation (matrices, not added Euler angles): the same swing looks the
 * same on every skeleton. The second model (growths) copies the body bones by name; its tendrils and wings sway,
 * trail behind the trunk ($lag) and spread or stab ($flare).
 */
final class DwellerPose {
    private DwellerPose() {}

    static final int RISE_TICKS = 40;
    private static final float FADE = 6;
    /** Dev screenshot mode (-Dthetitans.posetest=true): a titan named "pose:&lt;animation&gt;:&lt;tick&gt;" is frozen in that pose. */
    private static final boolean POSE_TEST = Boolean.getBoolean("thetitans.posetest");
    private static final Molang.Context NO_MOLANG = new Molang.Context() {
        @Override public double animTime() { return 0; }
        @Override public double lifeTime() { return 0; }
    };

    /** Client-side memory of one titan. */
    private static final class State {
        boolean asleep;
        int woke = -1000, stance, stanceStart;
        /** last stance clip, fading out */
        GeoAnimation old;
        float oldTime, oldEnd;
        // what plays in this frame
        GeoAnimation clip;
        float time, weight, reveal;
    }

    private static final Map<EntityDwellerTitan, State> STATES = new WeakHashMap<>();
    private static final Map<DwellerTitanSpec, Map<String, GeoAnimation>> MOVES = new EnumMap<>(DwellerTitanSpec.class);

    private static Map<String, GeoAnimation> moves(DwellerTitanSpec s) {
        return MOVES.computeIfAbsent(s, k -> GeoResources.animations(new ResourceLocation("thetitans", "animations/dweller/moves/" + k.modid + ".animation.json")));
    }

    // ------------------------------------------------------------------------------------------ which clip, which tick

    /** Name of the clip that plays now, its tick goes to time[0] (synced animation clock, not client time). */
    private static String current(EntityDwellerTitan e, State st, float partial, float[] time) {
        if (POSE_TEST && e.hasCustomName() && e.getCustomNameTag().startsWith("pose:")) {
            String[] f = e.getCustomNameTag().split(":");
            if (f.length == 3) {
                try { time[0] = Integer.parseInt(f[2]); return f[1]; } catch (NumberFormatException ignored) { }
            }
        }
        int id = e.getAnimID();
        if (id == AIDwellerTitanAnim.DEATH_ID || e.deathTicks > 0) {
            time[0] = (e.deathTicks > 0 ? e.deathTicks : e.getAnimTick()) + partial;
            return "death";
        }
        if (id != 0) {
            AIDwellerTitanAnim move = AIDwellerTitanAnim.byId(id);
            if (move == null) return null;
            time[0] = e.getAnimTick() + partial;
            return move == AIDwellerTitanAnim.PHASE ? "phase2" : "move." + move.name().toLowerCase(Locale.ROOT);
        }
        if (e.fetchWaiting()) { st.asleep = true; time[0] = e.ticksExisted + partial; return "dormant"; }
        if (st.asleep) { st.asleep = false; st.woke = e.ticksExisted; }
        if (e.ticksExisted - st.woke < RISE_TICKS) { time[0] = e.ticksExisted - st.woke + partial; return "rise"; }
        int stance = e.stance();
        if (st.stance != stance) { st.stance = stance; st.stanceStart = e.ticksExisted; }
        time[0] = e.ticksExisted - st.stanceStart + partial;
        switch (stance) {
            case EntityDwellerTitan.STANCE_STARE: return "stare_far";
            case EntityDwellerTitan.STANCE_FREEZE: return "freeze";
            case EntityDwellerTitan.STANCE_ROAR: return "roar";
            default: return null;
        }
    }

    private static State update(EntityDwellerTitan e, float partial) {
        State st = STATES.computeIfAbsent(e, k -> new State());
        float[] time = new float[1];
        String name = current(e, st, partial, time);
        GeoAnimation a = name == null ? null : moves(e.spec()).get(name);
        boolean stance = a != null && (name.equals("stare_far") || name.equals("freeze"));
        if (st.clip != a && st.clip != null && (st.clip.name.equals("stare_far") || st.clip.name.equals("freeze"))) {
            st.old = st.clip; st.oldTime = st.time; st.oldEnd = e.ticksExisted + partial + FADE;
        }
        st.clip = a;
        st.weight = stance ? Math.min(1, time[0] / FADE) : 1;
        double t = time[0] / 20.0;
        st.time = a == null ? 0 : (float)(a.loop == GeoAnimation.Loop.LOOP && a.length > 0 ? t % a.length : Math.max(0, Math.min(t, a.length)));
        st.reveal = "phase2".equals(name) ? smooth((time[0] - 18) / 16) : e.inSecondPhase() ? 1 : 0;
        return st;
    }

    private static float smooth(float v) { v = Math.max(0, Math.min(1, v)); return v * v * (3 - 2 * v); }

    /** Growing brightness of the inner fire: calm, second phase, the moment of the change. */
    static float heat(EntityDwellerTitan e, float partial) {
        State st = STATES.get(e);
        float age = e.ticksExisted + partial, reveal = st == null ? 0 : st.reveal;
        if (st != null && st.clip != null && st.clip.name.equals("death")) return Math.max(0, 1 - st.time / 4f);
        float base = .5f + .3f * reveal, beat = .16f + .12f * reveal;
        float heart = (float)Math.pow(.5 + .5 * Math.sin(age * (.09 + .07 * reveal) + e.getEntityId()), 3);
        boolean fury = st != null && st.clip != null && (st.clip.name.equals("phase2") || st.clip.name.equals("move.cataclysm"));
        return Math.min(1, base + beat * heart + (fury ? .25f : 0));
    }

    // ------------------------------------------------------------------------------------------ body

    private static final String[] HIDDEN = {"arm2_l", "arm2_r", "neck_extra4", "neck_extra5"};
    private static final String[] SHELL = {"skin_shards", "skin_band1", "skin_band2"};

    static void body(EntityDwellerTitan e, GeoModel m, GeoAnimator.Pose p, float partial) {
        State st = update(e, partial);
        for (String n : HIDDEN) scale(p.v, m.boneIndex(n), st.reveal);
        for (String n : SHELL) scale(p.v, m.boneIndex(n), 1 - st.reveal);
        float now = e.ticksExisted + partial;
        if (st.old != null) {
            if (now < st.oldEnd) apply(m, p.v, st.old, st.oldTime, (st.oldEnd - now) / FADE); else st.old = null;
        }
        if (st.clip != null) apply(m, p.v, st.clip, st.time, st.weight);
        else {
            int waist = m.boneIndex("titan_waist"), chest = m.boneIndex("titan_chest");
            float breath = (now + e.getEntityId() * 7) * .075f;
            if (waist >= 0) p.v[waist * 9] += .02f * (float)Math.sin(breath);
            if (chest >= 0) p.v[chest * 9] += .02f * (float)Math.sin(breath - .55f);
        }
    }

    private static void scale(float[] v, int bone, float s) {
        if (bone >= 0) v[bone * 9 + 6] = v[bone * 9 + 7] = v[bone * 9 + 8] = s;
    }

    private static void apply(GeoModel m, float[] v, GeoAnimation a, float t, float w) {
        float[] s = new float[9];
        for (GeoAnimation.BoneTracks bt : a.bones) {
            int i = m.boneIndex(bt.bone);
            if (i < 0) continue;
            sample(bt, t, s);
            if (bt.channels[0] != null) turn(m.bones[i], v, matrix(s[0] * w, s[1] * w, s[2] * w));
            for (int k = 3; k < 6; k++) v[i * 9 + k] += s[k] * w;
        }
    }

    private static void sample(GeoAnimation.BoneTracks bt, double t, float[] out) {
        out[0] = out[1] = out[2] = out[3] = out[4] = out[5] = 0; out[6] = out[7] = out[8] = 1;
        for (int ch = 0; ch < 3; ch++) if (bt.channels[ch] != null) bt.channels[ch].sample(t, NO_MOLANG, out, ch * 3);
    }

    /** Puts a rotation (parent frame) in front of what the bone already does. */
    private static void turn(GeoModel.Bone b, float[] v, double[] delta) {
        int o = b.index * 9;
        double[] r = mul(delta, matrix(b.rotX + v[o], b.rotY + v[o + 1], b.rotZ + v[o + 2]));
        double sy = -r[6], x, y, z;
        if (Math.abs(sy) < .99999) { x = Math.atan2(r[7], r[8]); y = Math.asin(sy); z = Math.atan2(r[3], r[0]); }
        else { x = 0; y = Math.copySign(Math.PI / 2, sy); z = Math.atan2(-r[1], r[4]); }
        v[o] = (float)x - b.rotX; v[o + 1] = (float)y - b.rotY; v[o + 2] = (float)z - b.rotZ;
    }

    // ------------------------------------------------------------------------------------------ growths

    private static final int BODY = 0, STILL = 1, TENDRIL = 2, WING = 3, HALO = 4;

    /** What each bone of the growth model is; worked out once per loaded model. */
    private static final class Kit {
        GeoModel body, kit;
        int[] kind, source, link;
        float[] side, phase;
        boolean[] late;
        double[][] frame, inverse;
        final GeoAnimator.Pose pose = new GeoAnimator.Pose();
    }

    private static final Map<DwellerTitanSpec, Kit> KITS = new EnumMap<>(DwellerTitanSpec.class);

    private static Kit kit(DwellerTitanSpec s, GeoModel body, GeoModel kit) {
        Kit k = KITS.get(s);
        if (k != null && k.body == body && k.kit == kit) return k;
        int n = kit.bones.length;
        k = new Kit();
        k.body = body; k.kit = kit;
        k.kind = new int[n]; k.source = new int[n]; k.link = new int[n]; k.side = new float[n]; k.phase = new float[n]; k.late = new boolean[n];
        k.frame = new double[n][]; k.inverse = new double[n][];
        k.pose.v = new float[n * 9]; k.pose.hidden = new boolean[n];
        double[][] world = idleFrames(s, body);
        Map<String, Float> phases = new HashMap<>();
        for (GeoModel.Bone b : kit.bones) {
            int i = b.index;
            k.pose.hidden[i] = b.hiddenByDefault;
            k.source[i] = body.boneIndex(b.name);
            if (k.source[i] >= 0 || !b.name.startsWith("kit")) continue;
            k.kind[i] = b.name.contains("_tend") ? TENDRIL : b.name.contains("_wing") ? WING : b.name.contains("_halo") ? HALO : STILL;
            k.late[i] = b.name.startsWith("kit2_") && (b.parent < 0 || !kit.bones[b.parent].name.startsWith("kit2_"));
            int cut = b.name.lastIndexOf('_');
            String chain = b.name;
            if (cut > 0 && b.name.substring(cut + 1).matches("\\d+")) { chain = b.name.substring(0, cut); k.link[i] = Integer.parseInt(b.name.substring(cut + 1)); }
            k.side[i] = Math.abs(b.pivotX) < .5f ? 0 : Math.signum(b.pivotX);
            k.phase[i] = phases.computeIfAbsent(chain, c -> phases.size() * 1.7f);
            int root = b.parent;
            while (root >= 0 && kit.bones[root].name.startsWith("kit")) root = kit.bones[root].parent;
            int home = root < 0 ? -1 : body.boneIndex(kit.bones[root].name);
            k.frame[i] = home < 0 ? matrix(0, 0, 0) : world[home];
            k.inverse[i] = transpose(k.frame[i]);
        }
        KITS.put(s, k);
        return k;
    }

    /** World rotation of every body bone at the start of the idle animation. */
    private static double[][] idleFrames(DwellerTitanSpec s, GeoModel m) {
        double[][] w = new double[m.bones.length][];
        float[] v = new float[m.bones.length * 9], out = new float[9];
        GeoAnimation idle = GeoResources.animations(s.anim).get(s.idle);
        if (idle != null) for (GeoAnimation.BoneTracks bt : idle.bones) {
            int i = m.boneIndex(bt.bone);
            if (i < 0) continue;
            sample(bt, 0, out);
            System.arraycopy(out, 0, v, i * 9, 9);
        }
        for (GeoModel.Bone b : m.bones) {
            int o = b.index * 9;
            double[] r = matrix(b.rotX + v[o], b.rotY + v[o + 1], b.rotZ + v[o + 2]);
            w[b.index] = b.parent < 0 ? r : mul(w[b.parent], r);
        }
        return w;
    }

    static GeoAnimator.Pose growths(EntityDwellerTitan e, GeoModel body, GeoModel model, GeoAnimator.Pose p, float partial) {
        Kit k = kit(e.spec(), body, model);
        State st = STATES.get(e);
        float reveal = st == null ? 0 : st.reveal, now = e.ticksExisted + partial + e.getEntityId() * 13;
        GeoAnimation.BoneTracks lag = null, flare = null;
        if (st != null && st.clip != null) for (GeoAnimation.BoneTracks bt : st.clip.bones) {
            if (bt.bone.equals("$lag")) lag = bt; else if (bt.bone.equals("$flare")) flare = bt;
        }
        float[] a = new float[9], b = new float[9], v = k.pose.v;
        float open = 0, stab = 0;
        // json x is mirrored for positions only when drawn, so the raw values come back here
        if (flare != null) { sample(flare, st.time, a); open = a[3] * st.weight; stab = a[4] * st.weight; }
        for (GeoModel.Bone bone : model.bones) {
            int i = bone.index, o = i * 9;
            if (k.source[i] >= 0) { System.arraycopy(p.v, k.source[i] * 9, v, o, 9); continue; }
            for (int c = 0; c < 6; c++) v[o + c] = 0;
            v[o + 6] = v[o + 7] = v[o + 8] = k.late[i] ? reveal : 1;
            if (k.kind[i] <= STILL) continue;
            double x = 0, y = 0, z = 0; // about: sideways axis (+ = tips forward), up, front
            int j = k.link[i];
            float side = k.side[i];
            if (lag != null && k.kind[i] != HALO) {
                sample(lag, Math.max(0, st.time - j * .075), a);
                sample(lag, Math.max(0, st.time - (j + 1) * .075), b);
                // sampled in render space (-x, -y, z)
                x = -(b[0] - a[0]) * st.weight; y = -(b[1] - a[1]) * st.weight; z = (b[2] - a[2]) * st.weight;
            }
            double[] d;
            if (k.kind[i] == TENDRIL) {
                double wave = now * .07 - j * .55 + k.phase[i], amp = .035 + .012 * j;
                d = mul(axis(0, 0, -1, .8 * z + side * .07 * open + amp * Math.sin(wave)),
                        mul(axis(0, 1, 0, y + amp * .8 * Math.sin(wave * .83 + 1.3)), axis(-1, 0, 0, .9 * x + .09 * stab + amp * Math.cos(wave * .71))));
            } else if (k.kind[i] == WING) {
                int q = Math.min(j, 2);
                double wave = now * .045 + k.phase[i] * .4 - q * .6;
                d = mul(axis(0, 0, -1, side * (q == 0 ? -.28 : q == 1 ? .22 : .3) * open + side * .035 * Math.sin(wave)),
                        axis(-1, 0, 0, .5 * x + (q == 0 ? .75 : q == 1 ? .1 : -.55) * stab + .03 * Math.cos(wave)));
            } else {
                d = axis(0, 0, 1, now * (.008 + .012 * reveal) * (j % 2 == 0 ? 1 : -1));
            }
            turn(bone, v, mul(k.inverse[i], mul(d, k.frame[i])));
        }
        return k.pose;
    }

    // ------------------------------------------------------------------------------------------ 3x3, row major

    private static double[] matrix(double rx, double ry, double rz) {
        double cx = Math.cos(rx), sx = Math.sin(rx), cy = Math.cos(ry), sy = Math.sin(ry), cz = Math.cos(rz), sz = Math.sin(rz);
        return new double[]{cz * cy, cz * sy * sx - sz * cx, cz * sy * cx + sz * sx,
                sz * cy, sz * sy * sx + cz * cx, sz * sy * cx - cz * sx,
                -sy, cy * sx, cy * cx};
    }

    /** Rotation about a unit coordinate axis with sign. */
    private static double[] axis(int x, int y, int z, double t) { return matrix(x * t, y * t, z * t); }

    private static double[] mul(double[] a, double[] b) {
        double[] r = new double[9];
        for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) r[i * 3 + j] = a[i * 3] * b[j] + a[i * 3 + 1] * b[j + 3] + a[i * 3 + 2] * b[j + 6];
        return r;
    }

    private static double[] transpose(double[] m) { return new double[]{m[0], m[3], m[6], m[1], m[4], m[7], m[2], m[5], m[8]}; }
}
