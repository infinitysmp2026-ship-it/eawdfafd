package com.fourelements.effects;

import com.fourelements.core.BattleState;
import com.fourelements.core.Timeline;
import com.fourelements.core.V3;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

/** One-shot vanilla sounds only, so there is never a loop left to stop. */
public final class SoundController {
    private SoundController() {}

    private static void play(ServerWorld world, V3 at, String id, float volume, float pitch) {
        world.playSound(null, at.x(), at.y(), at.z(), SoundEvent.of(Identifier.ofVanilla(id)),
                SoundCategory.PLAYERS, volume, pitch);
    }

    public static void tick(ServerWorld world, Timeline t, int tick, V3 attacker, V3 defender, V3 landing) {
        BattleState state = t.stateAt(tick);
        int local = tick - t.start(state);
        switch (state) {
            case INITIALIZING -> {
                if (local == 1) play(world, attacker, "block.beacon.activate", 2f, 0.6f);
            }
            case STORM_STARTING -> {
                if (local % 20 == 0) play(world, attacker, "item.elytra.flying", 0.5f, 0.6f);
            }
            case ATTACKER_SUMMONING -> {
                if (local == 0) play(world, attacker, "entity.evoker.prepare_summon", 2f, 0.7f);
            }
            case ELEMENTS_MANIFESTING, ATTACKER_HAND_SIGNS -> {
                // fire, water, air, earth, then ambience
                if (local % 40 == 0) play(world, attacker, "block.fire.ambient", 1.6f, 0.9f);
                if (local % 40 == 8) play(world, attacker, "block.water.ambient", 1.6f, 1.0f);
                if (local % 40 == 16) play(world, attacker, "entity.breeze.idle_air", 1.2f, 1.1f);
                if (local % 40 == 24) play(world, attacker, "block.gravel.break", 1.4f, 0.5f);
                if (local % 40 == 32) play(world, attacker, "block.beacon.ambient", 1.5f, 1.3f);
                if (state == BattleState.ELEMENTS_MANIFESTING && local == 60) {
                    play(world, attacker, "entity.blaze.shoot", 1.5f, 0.6f);
                    play(world, attacker, "item.trident.riptide_3", 1.2f, 0.7f);
                }
                if (state == BattleState.ATTACKER_HAND_SIGNS && local % 16 == 0) {
                    play(world, attacker, "block.respawn_anchor.charge", 1.5f, 0.6f + local / 80f);
                }
            }
            case ATTACK_LAUNCH -> {
                if (local == Timeline.RELEASE_DELAY) {
                    play(world, attacker, "entity.ender_dragon.shoot", 2.5f, 0.7f);
                    play(world, attacker, "entity.wind_charge.wind_burst", 2f, 0.6f);
                }
            }
            case DEFENDER_CLAP -> {
                if (local == Timeline.CLAP_DELAY) {
                    play(world, defender, "entity.firework_rocket.blast", 3f, 1.6f);
                    play(world, defender, "entity.player.attack.strong", 3f, 1.8f);
                }
            }
            case DEFENDER_SUMMONING -> {
                if (local == 0) {
                    play(world, defender, "entity.generic.explode", 2f, 1.2f);
                    play(world, defender, "block.beacon.power_select", 2f, 0.7f);
                }
                if (local % 20 == 10) play(world, defender, "block.beacon.ambient", 1.8f, 1.6f);
                if (local % 30 == 5) play(world, defender, "entity.breeze.idle_air", 1.4f, 0.8f);
            }
            case DEFENDER_HAND_MOVEMENT -> {
                if (local == 0) play(world, defender, "entity.warden.sonic_charge", 3f, 0.8f);
                if (local % 15 == 0) play(world, defender, "entity.breeze.slide", 1.5f, 0.7f + local / 60f);
            }
            case SONIC_WAVE_RELEASE -> {
                if (local == Timeline.WAVE_DELAY) {
                    play(world, defender, "entity.warden.sonic_boom", 4f, 0.8f);
                    play(world, defender, "entity.ender_dragon.growl", 1.5f, 1.4f);
                }
            }
            case ATTACKER_IMPACT -> {
                if (local == 0) {
                    play(world, attacker, "entity.generic.explode", 4f, 0.6f);
                    play(world, attacker, "entity.player.attack.knockback", 3f, 0.6f);
                }
                if (local == Timeline.LAND_DELAY) {
                    play(world, landing, "entity.generic.explode", 3f, 0.5f);
                    play(world, landing, "block.stone.break", 3f, 0.5f);
                    play(world, landing, "block.anvil.land", 1.5f, 0.5f);
                }
            }
            case FINISHING -> {
                if (local == 0) play(world, defender, "block.beacon.deactivate", 3f, 0.7f);
            }
            default -> {
            }
        }
    }
}
