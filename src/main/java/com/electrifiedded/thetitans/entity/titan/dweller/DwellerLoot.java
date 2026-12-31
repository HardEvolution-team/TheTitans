package com.electrifiedded.thetitans.entity.titan.dweller;

import com.electrifiedded.thetitans.TheTitans;
import com.electrifiedded.thetitans.compat.dweller.DwellerTitanSpec;
import com.electrifiedded.thetitans.entity.titan.EntityItemBomb;
import com.electrifiedded.thetitans.entity.titan.EntityXPBomb;
import com.electrifiedded.thetitans.registry.TitanGear;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.EnumRarity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Dweller titan drops: the Zombie Titan's titanic loot table plus one material item per dweller (plan section 6). */
@Mod.EventBusSubscriber(modid = TheTitans.MODID_V)
public final class DwellerLoot {
    private DwellerLoot() {}

    public static final Map<DwellerTitanSpec, Item> UNIQUE = new EnumMap<>(DwellerTitanSpec.class);
    public static final List<Item> ALL = new ArrayList<>();

    private static String uniqueName(DwellerTitanSpec s) {
        switch (s) {
            case CAVE: return "titanic_dweller_horn";
            case STEVE: return "titanic_steve_shard";
            case MIMICKER: return "mimic_voicebox";
            case ASSIMILATOR: return "assimilated_core";
            case HYDRA: return "dweller_king_crown";
            case HOUND: return "pale_fang";
            default: return null;
        }
    }

    @SubscribeEvent public static void registerItems(RegistryEvent.Register<Item> event) {
        for (DwellerTitanSpec s : DwellerTitanSpec.values()) {
            String name = uniqueName(s);
            if (name == null || !s.enabled()) continue;
            Item it = new Item() {
                @Override public EnumRarity getRarity(ItemStack stack) { return EnumRarity.EPIC; }
                @Override public boolean hasEffect(ItemStack stack) { return true; }
            };
            it.setRegistryName(new ResourceLocation(TheTitans.MODID_V, name));
            it.setTranslationKey(name);
            it.setCreativeTab(TheTitans.armorsPageGiant);
            UNIQUE.put(s, it);
            ALL.add(it);
            event.getRegistry().register(it);
        }
    }

    private static void bomb(EntityDwellerTitan t, ItemStack stack, int stacks, int total) {
        for (int i = 0; i < stacks; i++) {
            EntityItemBomb bomb = new EntityItemBomb(t.world, t.posX, t.posY + 6, t.posZ);
            bomb.assignStackStackMob(stack.copy());
            bomb.assignTotalStack(total);
            t.world.spawnEntity(bomb);
        }
    }

    static void drop(EntityDwellerTitan t, int looting) {
        java.util.Random r = t.getRNG();
        for (int i = 0; i < 16; i++) {
            EntityXPBomb xp = new EntityXPBomb(t.world, t.posX, t.posY + 4, t.posZ);
            xp.setPosition(t.posX, t.posY + 4, t.posZ);
            ++xp.motionY;
            xp.assignTotalXP(12000);
            t.world.spawnEntity(xp);
        }
        bomb(t, new ItemStack(Items.BONE), 2, 16 + r.nextInt(16 + looting) + looting);
        bomb(t, new ItemStack(Items.COAL), 4, 32 + r.nextInt(32 + looting) + looting);
        bomb(t, new ItemStack(Items.EMERALD), 2, 8 + r.nextInt(8 + looting) + looting);
        bomb(t, new ItemStack(Items.DIAMOND), 2, 8 + r.nextInt(8 + looting) + looting);
        bomb(t, new ItemStack(Items.IRON_INGOT), 2, 32 + r.nextInt(32 + looting) + looting);
        bomb(t, new ItemStack(TitanGear.harcadium), 1, 4 + r.nextInt(4 + looting) + looting);
        if (r.nextInt(10) == 0) bomb(t, new ItemStack(Blocks.BEDROCK), 1, 1);
        Item unique = UNIQUE.get(t.spec());
        if (unique != null) t.entityDropItem(new ItemStack(unique), 4);
    }
}
