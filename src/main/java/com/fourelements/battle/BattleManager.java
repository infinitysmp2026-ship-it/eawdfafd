package com.fourelements.battle;

import com.fourelements.FourElementsMod;
import com.fourelements.config.ModConfig;
import com.fourelements.core.BattleState;
import com.fourelements.core.Choreography;
import com.fourelements.core.Timeline;
import com.fourelements.core.V3;
import com.fourelements.effects.SoundController;
import com.fourelements.effects.TerrainImpactManager;
import com.fourelements.effects.WeatherController;
import com.fourelements.network.BattleSyncPayload;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/** Server-authoritative battle state. One battle at a time. */
public final class BattleManager {
    private final ModConfig config;
    private final TerrainImpactManager terrain = new TerrainImpactManager();

    private Fighter attacker;
    private Fighter defender;

    private BattleState state = BattleState.IDLE;
    private ServerWorld world;
    private Timeline timeline;
    private int tick;
    private V3 attackerStart;
    private V3 defenderStart;
    private V3 landing;
    private double sink;

    public BattleManager(ModConfig config) {
        this.config = config;
    }

    public boolean isActive() {
        return state != BattleState.IDLE;
    }

    public Fighter attacker() { return attacker; }

    public Fighter defender() { return defender; }

    public BattleState state() { return state; }

    /** Returns an error message, or null on success. */
    public String setAttacker(ServerPlayerEntity player) {
        if (isActive()) return "Cannot change fighters during a battle";
        Fighter f = Fighter.of(player);
        if (defender != null && defender.uuid().equals(f.uuid())) return f.name() + " is already the defender";
        attacker = f;
        return null;
    }

    public String setDefender(ServerPlayerEntity player) {
        if (isActive()) return "Cannot change fighters during a battle";
        Fighter f = Fighter.of(player);
        if (attacker != null && attacker.uuid().equals(f.uuid())) return f.name() + " is already the attacker";
        defender = f;
        return null;
    }

    public String start(MinecraftServer server) {
        if (isActive()) return "A battle is already active";
        if (attacker == null) return "No attacker selected: /four-elements attacker <player>";
        if (defender == null) return "No defender selected: /four-elements defender <player>";
        ServerPlayerEntity a = attacker.find(server);
        ServerPlayerEntity d = defender.find(server);
        if (a == null) return "Attacker " + attacker.name() + " is offline";
        if (d == null) return "Defender " + defender.name() + " is offline";
        for (ServerPlayerEntity p : new ServerPlayerEntity[]{a, d}) {
            String name = p.getName().getString();
            if (!p.isAlive() || p.isSpectator()) return name + " must be alive and not spectating";
            if (p.hasVehicle() || p.isSleeping()) return name + " must not be riding or sleeping";
            if (!p.isOnGround()) return name + " must be standing on the ground";
        }
        if (a.getEntityWorld() != d.getEntityWorld()) return "Both fighters must be in the same dimension";

        V3 ap = Fighter.position(a);
        V3 dp = Fighter.position(d);
        double distance = ap.sub(dp).length();
        if (distance < 8 || distance > config.maxDistance) {
            return String.format("Fighters must be 8 to %d blocks apart (now %.1f)", config.maxDistance, distance);
        }
        if (Math.abs(ap.y() - dp.y()) > 4) return "Fighters must be within 4 blocks of the same height";
        ServerWorld w = a.getEntityWorld();
        if (w.raycast(new RaycastContext(vec(Choreography.chest(ap)), vec(Choreography.chest(dp)),
                RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, a)).getType()
                != HitResult.Type.MISS) {
            return "The fighters need a clear line of sight";
        }

        terrain.restoreNow(server);
        world = w;
        attackerStart = ap;
        defenderStart = dp;
        landing = AttackerController.findLanding(w, a, ap, dp, config.knockbackDistance);
        sink = 0;
        timeline = Timeline.forDistance(distance);
        tick = 0;
        state = BattleState.INITIALIZING;
        DefenderController.hold(a, ap, Choreography.yawTowards(ap, dp), true);
        DefenderController.hold(d, dp, Choreography.yawTowards(dp, ap), true);
        broadcast();
        return null;
    }

    private static Vec3d vec(V3 v) {
        return new Vec3d(v.x(), v.y(), v.z());
    }

    public void stop(MinecraftServer server) {
        endBattle();
        terrain.restoreNow(server);
    }

    public void reset(MinecraftServer server) {
        stop(server);
        attacker = null;
        defender = null;
    }

    private void endBattle() {
        if (!isActive()) return;
        for (ServerPlayerEntity p : PlayerLookup.world(world)) {
            send(p, BattleSyncPayload.inactive());
        }
        state = BattleState.IDLE;
        world = null;
        timeline = null;
    }

    private void tick(MinecraftServer server) {
        terrain.tick(server);
        if (!isActive()) return;
        ServerPlayerEntity a = attacker.find(server);
        ServerPlayerEntity d = defender.find(server);
        if (a == null || d == null || !a.isAlive() || !d.isAlive()
                || a.getEntityWorld() != world || d.getEntityWorld() != world) {
            stop(server);
            server.getPlayerManager().broadcast(
                    Text.literal("Elemental Clash cancelled: a fighter left the battle"), false);
            return;
        }

        tick++;
        BattleState now = timeline.stateAt(tick);
        boolean changed = now != state;
        if (changed) {
            if (!state.canMoveTo(now)) {
                FourElementsMod.LOGGER.error("Invalid transition {} -> {}", state, now);
                stop(server);
                return;
            }
            if (now == BattleState.IDLE) {
                endBattle();
                terrain.scheduleRestore(config.craterRestoreSeconds * 20);
                return;
            }
            state = now;
        }

        if (tick == timeline.landTick() && config.crater) {
            BlockPos ground = BlockPos.ofFloored(landing.x(), landing.y() - 0.5, landing.z());
            sink = terrain.createCrater(world, ground, config.craterRadius, config.craterDepth);
            changed = true;
        }

        AttackerController.tick(a, timeline, tick, attackerStart, defenderStart, landing, sink);
        DefenderController.hold(d, defenderStart, Choreography.yawTowards(defenderStart, attackerStart), false);
        SoundController.tick(world, timeline, tick, attackerStart, defenderStart, landing);
        WeatherController.tick(world, timeline, tick, attackerStart, defenderStart, landing);

        if (changed || tick % 20 == 0) broadcast();
    }

    private BattleSyncPayload snapshot() {
        ServerPlayerEntity a = attacker.find(world.getServer());
        ServerPlayerEntity d = defender.find(world.getServer());
        return new BattleSyncPayload(true, tick, timeline.waveTicks, a == null ? -1 : a.getId(),
                d == null ? -1 : d.getId(), attackerStart, defenderStart, landing, sink);
    }

    private void broadcast() {
        BattleSyncPayload payload = snapshot();
        for (ServerPlayerEntity p : PlayerLookup.world(world)) {
            send(p, payload);
        }
    }

    private static void send(ServerPlayerEntity player, BattleSyncPayload payload) {
        if (ServerPlayNetworking.canSend(player, BattleSyncPayload.ID)) {
            ServerPlayNetworking.send(player, payload);
        }
    }

    public void registerEvents() {
        ServerTickEvents.END_SERVER_TICK.register(this::tick);
        ServerLifecycleEvents.SERVER_STARTED.register(terrain::recover);
        ServerLifecycleEvents.SERVER_STOPPING.register(this::reset);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            if (!isActive()) return;
            if (handler.player.getUuid().equals(attacker.uuid())
                    || handler.player.getUuid().equals(defender.uuid())) {
                stop(server);
            }
        });
        // Late joiners (and dimension changers, within a second) pick up the running battle.
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            if (isActive() && handler.player.getEntityWorld() == world) send(handler.player, snapshot());
        });
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (!isActive() || source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY)) return true;
            return !entity.getUuid().equals(attacker.uuid()) && !entity.getUuid().equals(defender.uuid());
        });
    }
}
