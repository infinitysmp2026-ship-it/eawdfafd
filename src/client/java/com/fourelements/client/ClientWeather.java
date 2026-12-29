package com.fourelements.client;

import com.fourelements.core.BattleState;
import com.fourelements.core.Choreography;
import com.fourelements.core.Timeline;
import net.minecraft.client.world.ClientWorld;

/** Darkens the sky and brings rain on this client only. */
final class ClientWeather {
    private boolean applied;
    private float rain;
    private float thunder;

    void tick(ClientWorld world, Timeline t, int tick) {
        if (!applied) {
            rain = world.getRainGradient(1f);
            thunder = world.getThunderGradient(1f);
            applied = true;
        }
        int storm = t.start(BattleState.STORM_STARTING);
        float in = (float) Choreography.smooth((tick - storm) / 50.0);
        float out = (float) Choreography.smooth((t.total - tick) / 40.0);
        float amount = Math.min(in, out);
        world.setRainGradient(rain + (1 - rain) * amount);
        world.setThunderGradient(thunder + (1 - thunder) * amount);
        // elemental sky flashes
        if (tick == t.releaseTick() || tick == t.blockedTick() || tick == t.waveTick() || tick == t.hitTick()
                || (amount > 0.9f && tick % 73 == 0)) {
            world.setLightningTicksLeft(3);
        }
    }

    void restore(ClientWorld world) {
        if (applied && world != null) {
            world.setRainGradient(rain);
            world.setThunderGradient(thunder);
        }
        applied = false;
    }
}
