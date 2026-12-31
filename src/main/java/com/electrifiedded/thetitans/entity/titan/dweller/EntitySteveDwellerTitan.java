package com.electrifiedded.thetitans.entity.titan.dweller;

import com.electrifiedded.thetitans.compat.dweller.DwellerTitanSpec;
import net.minecraft.world.World;

public class EntitySteveDwellerTitan extends EntityDwellerTitan {
    public EntitySteveDwellerTitan(World world) { super(world); }
    @Override public DwellerTitanSpec spec() { return DwellerTitanSpec.STEVE; }
}
