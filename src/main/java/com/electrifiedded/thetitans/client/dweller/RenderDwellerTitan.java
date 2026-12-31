package com.electrifiedded.thetitans.client.dweller;

import com.electrifiedded.archaiclib.compat.ExterminatusCompat;
import com.electrifiedded.archaiclib.modern.geo.GeoAnimator;
import com.electrifiedded.archaiclib.modern.geo.GeoModel;
import com.electrifiedded.archaiclib.modern.geo.client.GeoRenderer;
import com.electrifiedded.archaiclib.modern.geo.client.GeoResources;
import com.electrifiedded.archaiclib.modern.geo.client.RenderGeoEntity;
import com.electrifiedded.thetitans.compat.dweller.DwellerTitanSpec;
import com.electrifiedded.thetitans.entity.titan.dweller.EntityDwellerTitan;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import org.lwjgl.opengl.GL11;

/** Body (the creature's new skin on a titan skeleton) + a second model of growths: horns, spikes, claws, tendrils, bone wings, burning core. */
public final class RenderDwellerTitan extends RenderGeoEntity<EntityDwellerTitan> {
    private static final ResourceLocation KIT = new ResourceLocation("thetitans", "textures/entity/dweller/kit.png"),
            KIT_GLOW = new ResourceLocation("thetitans", "textures/entity/dweller/kit_glow.png");

    /** Body pose of the titan that is being drawn. */
    private static GeoAnimator.Pose framePose;
    private static GeoModel frameModel;

    private final DwellerTitanSpec spec;

    private RenderDwellerTitan(RenderManager rm, DwellerTitanSpec s, GeoAnimator<EntityDwellerTitan> animator) {
        super(rm, s.geo, s.anim, animator, e -> s.texture, shadow(s));
        spec = s;
        scale(s.height / restHeight(s));
        addLayer(new Growths());
        if (s.eyes != null) glow(e -> e.isInvisible() ? null : s.eyes);
        if (s.id >= 326) translucent();
    }

    /** The fog of a normal view distance ends below the head of a 250-block titan: push it back while a titan is drawn. */
    @Override
    public void doRender(EntityDwellerTitan e, double x, double y, double z, float yaw, float partial) {
        float start = GL11.glGetFloat(GL11.GL_FOG_START), end = GL11.glGetFloat(GL11.GL_FOG_END), far = e.height * 1.7f;
        boolean push = end > 60 && end < far; // short fog = blindness, water: leave it alone
        if (push) { GlStateManager.setFogStart(Math.max(start, far * .55f)); GlStateManager.setFogEnd(far); }
        super.doRender(e, x, y, z, yaw, partial);
        if (push) { GlStateManager.setFogStart(start); GlStateManager.setFogEnd(end); }
    }

    private final class Growths implements LayerRenderer<EntityDwellerTitan> {
        @Override
        public void doRenderLayer(EntityDwellerTitan e, float swing, float amount, float partial, float age, float yaw, float pitch, float scale) {
            GeoModel model = GeoResources.model(spec.kit);
            if (model == null || framePose == null || e.isInvisible()) return;
            GeoAnimator.Pose pose = DwellerPose.growths(e, frameModel, model, framePose, partial);
            bindTexture(KIT);
            GlStateManager.color(1, 1, 1, 1);
            draw(model, pose);
            glow(e, model, pose, partial);
        }

        private void glow(EntityDwellerTitan e, GeoModel model, GeoAnimator.Pose pose, float partial) {
            float heat = DwellerPose.heat(e, partial);
            if (heat <= .01f) return;
            Minecraft mc = Minecraft.getMinecraft();
            float oldX = OpenGlHelper.lastBrightnessX, oldY = OpenGlHelper.lastBrightnessY;
            boolean shaders = ExterminatusCompat.shadersActive();
            if (shaders) ExterminatusCompat.beginStage(ExterminatusCompat.STAGE_EYES);
            try {
                bindTexture(KIT_GLOW);
                GlStateManager.enableBlend();
                GlStateManager.disableAlpha();
                GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
                GlStateManager.disableLighting();
                GlStateManager.depthMask(false);
                OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240f, 240f);
                GlStateManager.color((spec.ember >> 16 & 255) / 255f * heat, (spec.ember >> 8 & 255) / 255f * heat, (spec.ember & 255) / 255f * heat, 1);
                mc.entityRenderer.setupFogColor(true);
                if (!shaders) mc.entityRenderer.disableLightmap();
                draw(model, pose);
            } finally {
                if (shaders) ExterminatusCompat.endStage(ExterminatusCompat.STAGE_EYES);
                else mc.entityRenderer.enableLightmap();
                mc.entityRenderer.setupFogColor(false);
                OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, oldX, oldY);
                GlStateManager.depthMask(true);
                GlStateManager.enableLighting();
                GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
                GlStateManager.disableBlend();
                GlStateManager.enableAlpha();
                GlStateManager.color(1, 1, 1, 1);
            }
        }

        /** Same matrix as RenderGeoEntity.renderGeo. */
        private void draw(GeoModel model, GeoAnimator.Pose pose) {
            GlStateManager.pushMatrix();
            GlStateManager.translate(0, 1.501f, 0);
            GlStateManager.scale(-1, -1, 1);
            GlStateManager.disableCull();
            GeoRenderer.render(model, pose);
            GlStateManager.enableCull();
            GlStateManager.popMatrix();
        }

        /** Hurt flash covers the growths too. */
        @Override public boolean shouldCombineTextures() { return true; }
    }

    // Vanilla renderShadow walks (2r)^2*r blocks every frame: width/2 (~14 for the Anomaly) froze the client.
    private static float shadow(DwellerTitanSpec s) { return Math.min(4f, s.width / 2); }

    public static void register() {
        for (DwellerTitanSpec s : DwellerTitanSpec.values()) {
            if (!s.enabled()) continue;
            GeoAnimator<EntityDwellerTitan> gait = new GeoAnimator<EntityDwellerTitan>()
                    .controller("body", 6, (e, c) -> GeoAnimator.Request.loop(e.getAnimID() == 0 && !e.fetchWaiting()
                            && e.stance() == 0 && e.deathTicks == 0 && e.limbSwingAmount > .15f ? s.walk : s.idle));
            // Slow the original creature's gait, never the combat clock. Stationary attacks
            // must not inherit run cycles from teleports, lunges or knockback.
            double pace = Math.max(.26, Math.min(.50, 45 / s.height));
            GeoAnimator<EntityDwellerTitan> animator = new GeoAnimator<EntityDwellerTitan>()
                    .hook((e, m, p, pt) -> {
                        double time = (e.ticksExisted + pt) * pace / 20;
                        // first frame: start the clip in the past, or the titan would unfold from its T-pose
                        if (gait.state(e)[0].currentName() == null) gait.animate(e, m, GeoResources.animations(s.anim), time - 1, pt, p);
                        gait.animate(e, m, GeoResources.animations(s.anim), time, pt, p);
                        DwellerPose.body(e, m, p, pt);
                        framePose = p;
                        frameModel = m;
                    });
            RenderingRegistry.registerEntityRenderingHandler(s.type, rm -> new RenderDwellerTitan(rm, s, animator));
        }
    }

    // Top of the creature's body in blocks (model units, render scale 1) in calm_idle, phase-2 parts and growths not counted.
    // Render scale = titan height / this, so the body is exactly GIANT_SCALE x the creature; horns and wings rise above it.
    private static float restHeight(DwellerTitanSpec s) {
        switch (s) {
            case CAVE: return 1.917f;
            case STEVE: return 1.875f;
            case MIMICKER: return 4.723f;
            case ASSIMILATOR: return 3.482f;
            case HYDRA: return 4.556f;
            case HOUND: return 3.191f;
            case MAN: return 2.482f;
            case ANTLERS: return 4.744f;
            case HYBRID: return 3.348f;
            case ANOMALY: return 2.733f;
            case GOATMAN: return 2.160f;
            default: return 2.0f;
        }
    }
}
