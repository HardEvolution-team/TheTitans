package com.electrifiedded.thetitans.compat.dweller;

import com.electrifiedded.thetitans.entity.titan.dweller.*;
import com.electrifiedded.thetitans.entity.titan.horror.*;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.Loader;

public enum DwellerTitanSpec {
    CAVE(320, "cave_dweller", EntityCaveDwellerTitan.class, 60, 6, .5, 0),
    STEVE(321, "steve_dweller", EntitySteveDwellerTitan.class, 200, 6, .45, 0),
    MIMICKER(322, "mimicer", EntityMimickerTitan.class, 150, 8, .5, 0),
    ASSIMILATOR(323, "assimilator", EntityAssimilatorTitan.class, 600, 9, .59, 0),
    HYDRA(324, "hydra", EntityHydraTitan.class, 600, 6, .55, 0),
    HOUND(325, "pale_hound", EntityPaleHoundTitan.class, 80, 20, .7, 10),
    MAN(326, "man", EntityManFromTheFogTitan.class, 300, 15, .35, 0, .5f, .9f,
            "the_man_from_the_fog", "entities/stalker", "entities/stalker_glow", "stare", "crawl_2"),
    ANTLERS(327, "antlers", EntityAntlersTitan.class, 300, 10, .2, 0, .6f, 1.5f,
            "forestwhistler", "entities/defaultforestwhistler", "entities/textureglow", "animation.forest_whistler.idle", "animation.forest_whistler.walk"),
    HYBRID(328, "hybrid_vx", EntityHybridVXTitan.class, 150, 1, .17, 2, .7f, 2.8f,
            "amalgamation", "entities/amalgam", "entities/amalgam_glow", "animation.amalgamation.idle", "animation.amalgamation.walk"),
    ANOMALY(329, "anomaly_rephased", EntityAnomalyTitan.class, 1024, 3, .3, 100, .6f, 1.8f,
            "anomaly_hunt", "entities/anomaly_hunt_new", null, "idle", "run"),
    KNOCKER(330, "the_knocker", EntityKnockerTitan.class, 50, 4, .3, 0, .6f, 1.8f,
            null, "entities/the_knocker", "entities/the_knocker_glow", "idle", "walk"),
    GOATMAN(331, "goatman", EntityFinalGoatmanTitan.class, 500, 5, .35, 2, 1f, 2.4f,
            "goatman", "entity/goatman_texture", "entity/goatman_eyes_texture", "animation.goatman.calm_idle", "animation.goatman.calm_move");

    public final int id, hp, damage, armor;
    public final double speed, k;
    public final float width, height;
    public final String modid, name, idle, walk;
    public final Class<? extends EntityDwellerTitan> type;
    public final ResourceLocation geo, kit, anim, texture, eyes;
    public final int ember;

    DwellerTitanSpec(int id, String modid, Class<? extends EntityDwellerTitan> type,
                     int hp, int damage, double speed, int armor) {
        this(id, modid, type, hp, damage, speed, armor, .5f, 2.7f, modid,
                "entity/" + modid + "_texture", "entity/" + modid + "_eyes_texture",
                "animation." + modid + ".calm_idle", "animation." + modid + ".calm_move");
    }

    DwellerTitanSpec(int id, String modid, Class<? extends EntityDwellerTitan> type,
                     int hp, int damage, double speed, int armor, float width, float height,
                     String model, String texture, String eyes, String idle, String walk) {
        // Same ratio as every vanilla titan: Zombie Titan = zombie (2 blocks) * 48 = 96.
        // A titan is GIANT_SCALE times the creature as it is seen standing (idle pose, render scale included),
        // so a 2.5-block Man From The Fog becomes 119 blocks and towers over the Zombie Titan.
        this.height = GIANT_SCALE * visualHeight(id);
        this.width = Math.max(16, width * GIANT_SCALE);
        this.idle = idle;
        this.walk = walk;
        this.id = id;
        this.modid = modid;
        this.type = type;
        this.name = type.getSimpleName().substring("Entity".length());
        this.hp = hp;
        this.damage = damage;
        this.speed = speed * .6;
        this.armor = armor * 2;
        k = hp; // Same AVERAGE-tier HP per original health point as the adult Zombie Titan.
        // Bodies, skins and growths are ours (tools/titan_geo.py); what may not be bundled comes from the creature's own mod:
        // the Anomaly model, the animations of Man / Antlers / Goatman / Anomaly and the skins of Antlers / Anomaly / Knocker / Goatman.
        geo = id == 329 ? new ResourceLocation(modid, "geo/" + model + ".geo.json") : own("geo/dweller/" + modid + "_titan.geo.json");
        kit = own("geo/dweller/" + modid + "_kit.geo.json");
        anim = id < 326 || id == 328 || id == 330 ? own("animations/dweller/" + modid + "_titan.animation.json") :
                new ResourceLocation(modid, "animations/" + model + ".animation.json");
        boolean skin = id <= 326 || id == 328;
        this.texture = skin ? own("textures/entity/dweller/" + modid + ".png") : new ResourceLocation(modid, "textures/" + texture + ".png");
        this.eyes = skin ? own("textures/entity/dweller/" + modid + "_eyes.png") : eyes == null ? null : new ResourceLocation(modid, "textures/" + eyes + ".png");
        ember = ember(id);
    }

    private static ResourceLocation own(String path) { return new ResourceLocation("thetitans", path); }

    /** Colour of the fire inside the titan's growths (EMBER in tools/titan_kit.py). */
    private static int ember(int id) {
        switch (id) {
            case 320: return 0x73D9FF;
            case 321: return 0xFF4033;
            case 322: return 0xFF801F;
            case 323: return 0xFF1F1A;
            case 324: return 0xFFB833;
            case 325: return 0xFF141F;
            case 326: return 0xCCB8FF;
            case 327: return 0x73FF59;
            case 328: return 0xFF33BF;
            case 330: return 0xFFD94D;
            case 331: return 0xFF6114;
            default: return 0xFFFFFF;
        }
    }

    public static final float GIANT_SCALE = 48;

    /** Standing height of the original creature in blocks (calm idle pose, original render scale). */
    static float visualHeight(int id) {
        switch (id) {
            case 320: return 1.933f;  // Cave Dweller (crouched crawler)
            case 321: return 2.438f;  // Steve Dweller
            case 322: return 5.339f;  // Frank Mimicker
            case 323: return 4.336f;  // Assimilator
            case 324: return 3.667f;  // Hydra
            case 325: return 3.650f;  // Pale Hound
            case 326: return 2.482f;  // The Man From The Fog
            case 327: return 4.744f;  // Antlers (Forest Whistler)
            case 328: return 3.348f;  // HybridVX amalgamation
            case 329: return 2.733f;  // Anomaly (hunt form)
            case 330: return 2.0f;    // The Knocker (player-sized biped)
            case 331: return 3.240f;  // Final Goatman (rendered at 1.5)
            default: return 2.0f;
        }
    }

    public boolean enabled() { return Loader.isModLoaded(modid); }
}
