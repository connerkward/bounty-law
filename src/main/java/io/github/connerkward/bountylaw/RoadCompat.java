package io.github.connerkward.bountylaw;

import java.lang.reflect.Method;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.fml.ModList;

/** Caravan Roads (tradewind_caravan_roads), optional: is a position near a road? Reflection, so no compile dependency. */
final class RoadCompat {
    private RoadCompat() {}

    private static boolean failed;
    private static Method isAvailable, decor, nearestRoad;

    static boolean present() {
        ModList ml = ModList.get();
        return ml != null && ml.isLoaded("tradewind_caravan_roads") && !failed;
    }

    static boolean broken() { return failed; }

    static boolean nearRoad(ServerLevel level, BlockPos pos, double radius) {
        if (radius <= 0 || !present()) return false;
        try {
            if (nearestRoad == null) {
                Class<?> core = Class.forName("dev.connerward.caravanroads.api.CaravanCore");
                Class<?> view = Class.forName("dev.connerward.caravanroads.api.DecorView");
                isAvailable = core.getMethod("isAvailable");
                decor = core.getMethod("decor", ServerLevel.class);
                nearestRoad = view.getMethod("nearestRoad", BlockPos.class, double.class);
            }
            if (!(Boolean) isAvailable.invoke(null)) return false;
            Object view = decor.invoke(null, level);
            return view != null && ((Optional<?>) nearestRoad.invoke(view, pos, radius)).isPresent();
        } catch (Throwable t) {
            failed = true;
            BountyLaw.LOG.warn("Caravan Roads compat is off: its API did not resolve ({})", t.toString());
            return false;
        }
    }
}
