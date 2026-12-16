package io.github.connerkward.bountylaw;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.neoforged.fml.ModList;

/** Cuffed Ported (cuffed_ported), optional: shackle an arrested player by command, by id. Fallback: Slowness. */
final class CuffedCompat {
    private CuffedCompat() {}

    static boolean present() {
        ModList ml = ModList.get();
        return ml != null && ml.isLoaded("cuffed_ported");
    }

    /** Returns true when the shackles command ran without error. */
    static boolean shackle(ServerPlayer target) {
        if (present()) {
            try {
                var server = target.getServer();
                String cmd = "cuffed " + target.getStringUUID() + " apply " + BountyConfig.cuffedItem() + " Leg";
                var src = server.createCommandSourceStack().withSuppressedOutput();
                int r = server.getCommands().getDispatcher().execute(cmd, src);
                if (r > 0) return true;
            } catch (Exception e) {
                BountyLaw.LOG.warn("Cuffed shackle command failed ({}); using the fallback", e.toString());
            }
        }
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20 * 30, 3));
        return false;
    }
}
