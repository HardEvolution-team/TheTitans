package com.electrifiedded.thetitans.compat.dweller;

import com.electrifiedded.thetitans.TheTitans;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.registry.EntityRegistry;

public final class DwellerTitans {
    public static final java.util.Set<DwellerTitanSpec> REGISTERED = java.util.EnumSet.noneOf(DwellerTitanSpec.class);

    public static double hpMultiplier() {
        return TheTitans.config.get("dweller_titans", "HP Multiplier", 1.0D, "Health multiplier of every dweller/horror titan.", 0.01D, 100D).getDouble();
    }

    public static boolean naturalSpawn() {
        return TheTitans.config.get("dweller_titans", "Natural Spawn", false, "Dweller titans spawn on their own below Y=40 in big caves (Zombie Titan chance / 4).").getBoolean();
    }

    public static void registerEntities() {
        for (DwellerTitanSpec s : DwellerTitanSpec.values()) {
            if (s.id < 326) register(s);
        }
    }

    private static boolean thrownBlock;

    public static void register(DwellerTitanSpec s) {
        if (!s.enabled()) return;
        if (!TheTitans.config.get("dweller_titans", "Enable " + s.name, true,
                "Register the " + s.name + " (needs mod " + s.modid + ").").setRequiresMcRestart(true).getBoolean()) return;
        if (!thrownBlock && !com.electrifiedded.thetitans.compat.mutant.MutantTitans.loaded()) {
            thrownBlock = true;
            EntityRegistry.registerModEntity(new ResourceLocation(TheTitans.MODID_V, "TitanThrownBlock"),
                    com.electrifiedded.thetitans.entity.titan.mutant.EntityTitanThrownBlock.class,
                    TheTitans.MODID_V + ".TitanThrownBlock", 340, TheTitans.modInstance, 512, 1, true);
        }
        com.electrifiedded.archaiclib.modern.horror.Hearing.enable();
        EntityRegistry.registerModEntity(new ResourceLocation(TheTitans.MODID_V, s.name), s.type,
                TheTitans.MODID_V + "." + s.name, s.id, TheTitans.modInstance, 1024, 3, true,
                0x282328, (0x714338 + (s.id - 320) * 0x132215) & 0xFFFFFF);
        REGISTERED.add(s);
        if (TheTitans.config.hasChanged()) TheTitans.config.save();
    }
}
