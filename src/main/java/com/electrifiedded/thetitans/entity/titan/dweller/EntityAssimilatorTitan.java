package com.electrifiedded.thetitans.entity.titan.dweller;

import com.electrifiedded.thetitans.compat.dweller.DwellerTitanSpec;
import net.minecraft.world.World;

public class EntityAssimilatorTitan extends EntityDwellerTitan {
    public EntityAssimilatorTitan(World world) { super(world); }
    @Override public DwellerTitanSpec spec() { return DwellerTitanSpec.ASSIMILATOR; }
}
