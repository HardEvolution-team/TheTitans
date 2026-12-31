package com.electrifiedded.thetitans.compat.horror;

import com.electrifiedded.thetitans.compat.dweller.DwellerTitanSpec;
import com.electrifiedded.thetitans.compat.dweller.DwellerTitans;

public final class HorrorTitans {
    public static void registerEntities() {
        for (DwellerTitanSpec s : DwellerTitanSpec.values()) {
            if (s.id >= 326) DwellerTitans.register(s);
        }
    }
}
