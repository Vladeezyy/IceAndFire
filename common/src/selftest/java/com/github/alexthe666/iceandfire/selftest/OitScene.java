package com.github.alexthe666.iceandfire.selftest;

import com.github.alexthe666.iceandfire.entity.EntityStoneStatue;
import com.github.alexthe666.iceandfire.entity.IafEntityRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

/** SCENE_ONLY=oit: ghosts by night and by day and a cracked stone statue, without and with "Improved Transparency" (#14: a crash). */
class OitScene {
    static final boolean ONLY = "oit".equals(System.getenv("SCENE_ONLY"));

    static int steps(int t0) {
        DevScene.at(t0, mc -> DevScene.server(mc, p -> {
            ServerLevel level = (ServerLevel) p.level();
            for (int i = 0; i < 3; i++) {
                ((Mob) DevScene.place(level, IafEntityRegistry.GHOST.get(), DevScene.stage.offset(i * 2 - 4, 0, 0), 0)).setNoAi(true);
            }
            LivingEntity hydra = (LivingEntity) DevScene.place(level, IafEntityRegistry.TROLL.get(), DevScene.stage.offset(4, 0, 0), 0);
            EntityStoneStatue statue = EntityStoneStatue.buildStatueEntity(hydra);
            statue.absSnapTo(hydra.getX(), hydra.getY(), hydra.getZ(), 0, 0);
            statue.setCrackAmount(6);
            hydra.discard();
            level.addFreshEntity(statue);
            p.getAbilities().flying = true;
            p.onUpdateAbilities();
            DevScene.look(p, DevScene.stage.offset(0, 2, 8), DevScene.stage.offset(0, 1, 0));
        }));
        int t = t0 + 30;
        boolean[] was = new boolean[1];
        for (String time : new String[]{"night", "day"}) {
            for (boolean improved : new boolean[]{false, true}) {
                DevScene.at(t, mc -> {
                    was[0] |= mc.options.improvedTransparency().get();
                    mc.options.improvedTransparency().set(improved);
                    DevScene.server(mc, p -> mc.getSingleplayerServer().getCommands().performPrefixedCommand(mc.getSingleplayerServer().createCommandSourceStack(), "time set " + time));
                });
                DevScene.at(t + 45, mc -> DevScene.shot(mc, "oit_" + time + (improved ? "_improved" : "")));
                DevScene.at(t + 46, mc -> DevScene.check("ghosts and cracks drawn, " + time + ", improved transparency " + improved, mc.options.improvedTransparency().get() == improved, improved));
                t += 50;
            }
        }
        DevScene.at(t, mc -> mc.options.improvedTransparency().set(was[0]));
        return t + 2;
    }
}
