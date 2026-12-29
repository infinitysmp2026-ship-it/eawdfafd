package com.fourelements.client;

import com.fourelements.config.ModConfig;
import com.fourelements.core.Choreography;
import com.fourelements.core.Pose;
import com.fourelements.core.Poses;
import com.fourelements.core.Timeline;
import com.fourelements.network.BattleSyncPayload;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;

/** The client's copy of the battle. It holds one battle, so animations can never be doubled. */
public final class ClientBattle {
    private static ClientBattle instance;

    private final ModConfig config;
    private final ElementalEffects effects;
    private final ClientWeather weather = new ClientWeather();

    private BattleSyncPayload data;
    private Timeline timeline;
    private ClientWorld world;
    private int tick;
    private int previousTick;
    private Perspective savedPerspective;

    private ClientBattle(ModConfig config) {
        this.config = config;
        this.effects = new ElementalEffects(new ParticleManager(config.particleDensity));
    }

    static ClientBattle create(ModConfig config) {
        instance = new ClientBattle(config);
        return instance;
    }

    void receive(MinecraftClient client, BattleSyncPayload payload) {
        if (!payload.active()) {
            end(client);
            return;
        }
        boolean fresh = data == null || world != client.world;
        if (fresh) {
            end(client);
            world = client.world;
            tick = payload.tick();
            previousTick = tick - 1;
        } else if (Math.abs(payload.tick() - tick) > 2) {
            tick = payload.tick(); // only correct real drift, so one-off effects do not repeat
        }
        data = payload;
        timeline = new Timeline(payload.waveTicks());
    }

    void tick(MinecraftClient client) {
        if (data == null || client.isPaused()) return;
        if (client.world == null || client.world != world || tick >= timeline.total) {
            end(client);
            return;
        }
        tick++;
        weather.tick(world, timeline, tick);
        face(data.attackerId(), Choreography.yawTowards(data.attacker(), data.defender()));
        face(data.defenderId(), Choreography.yawTowards(data.defender(), data.attacker()));
        camera(client);
        effects.tick(world, client.player, timeline, data, Math.max(previousTick, tick - 3), tick);
        previousTick = Math.max(previousTick, tick);
    }

    private void face(int entityId, float yaw) {
        Entity entity = world.getEntityById(entityId);
        if (entity instanceof LivingEntity living) {
            living.setYaw(yaw);
            living.setBodyYaw(yaw);
            living.setHeadYaw(yaw);
        }
    }

    /** Fighters cannot see their own body in first person, so they watch from behind. */
    private void camera(MinecraftClient client) {
        if (!config.cinematicCamera || client.player == null || savedPerspective != null) return;
        int id = client.player.getId();
        if (id != data.attackerId() && id != data.defenderId()) return;
        savedPerspective = client.options.getPerspective();
        client.options.setPerspective(Perspective.THIRD_PERSON_BACK);
    }

    void end(MinecraftClient client) {
        if (savedPerspective != null) {
            client.options.setPerspective(savedPerspective);
            savedPerspective = null;
        }
        weather.restore(world);
        effects.clear(world);
        data = null;
        timeline = null;
        world = null;
    }

    /** Called by the model mixin. Null means "leave the vanilla animation alone". */
    public static Pose poseFor(int entityId, float partialTick) {
        ClientBattle b = instance;
        if (b == null || b.data == null) return null;
        float time = b.tick + partialTick;
        if (entityId == b.data.attackerId()) return Poses.attacker(b.timeline, time);
        if (entityId == b.data.defenderId()) return Poses.defender(b.timeline, time);
        return null;
    }
}
