package com.electrifiedded.thetitans.entity.titan.horror;

import com.electrifiedded.thetitans.compat.dweller.DwellerTitanSpec;
import com.electrifiedded.thetitans.entity.titan.dweller.EntityDwellerTitan;
import net.minecraft.world.World;

public class EntityFinalGoatmanTitan extends EntityDwellerTitan {
    public EntityFinalGoatmanTitan(World world) { super(world); }
    @Override public DwellerTitanSpec spec() { return DwellerTitanSpec.GOATMAN; }
}
