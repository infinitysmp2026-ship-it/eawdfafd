package com.fourelements.client;

import com.fourelements.core.BattleState;
import com.fourelements.core.Choreography;
import com.fourelements.core.Timeline;
import com.fourelements.core.V3;
import com.fourelements.network.BattleSyncPayload;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.ParticleTypes;

import static com.fourelements.client.ParticleManager.EARTH;

/** Everything visual, derived from the battle tick. */
final class ElementalEffects {
    private final ParticleManager particles;
    private final FragmentController fragments = new FragmentController();

    ElementalEffects(ParticleManager particles) {
        this.particles = particles;
    }

    void clear(ClientWorld world) {
        fragments.clear(world);
    }

    private static boolean crossed(int moment, int previous, int tick) {
        return previous < moment && tick >= moment;
    }

    void tick(ClientWorld world, ClientPlayerEntity viewer, Timeline t, BattleSyncPayload d, int previous, int tick) {
        particles.begin(world);
        V3 attacker = d.attacker();
        V3 defender = d.defender();
        V3 toDefender = defender.sub(attacker).flatDirection();
        V3 toAttacker = toDefender.mul(-1);

        storm(viewer, t, tick);
        attackerElements(world, t, tick, attacker, toDefender);
        projectile(t, previous, tick, attacker, defender);
        clap(t, previous, tick, defender, toAttacker);
        defenderElements(world, t, tick, defender, toAttacker);
        sonicWave(t, previous, tick, attacker, defender);
        impact(t, previous, tick, d);
    }

    private void storm(ClientPlayerEntity viewer, Timeline t, int tick) {
        if (viewer == null || tick < t.start(BattleState.STORM_STARTING)
                || tick > t.start(BattleState.FINISHING)) return;
        V3 me = new V3(viewer.getX(), viewer.getY(), viewer.getZ());
        for (int i = 0; i < 4; i++) { // low storm clouds
            particles.color(0x2B2F3A, me.add(particles.jitter(18), 13 + particles.jitter(2), particles.jitter(18)),
                    0.5, 4f);
        }
        for (int i = 0; i < 5; i++) { // driving rain, visible even in dry biomes
            particles.add(ParticleTypes.FALLING_WATER,
                    me.add(particles.jitter(9), 4 + particles.jitter(2), particles.jitter(9)), 0);
        }
        V3 wind = new V3(0.45, 0, 0.15);
        particles.add(ParticleTypes.CLOUD, me.add(particles.jitter(14), 1 + particles.jitter(2),
                particles.jitter(14)), 0, wind);
        if (tick % 3 == 0) {
            particles.rubble(me.add(particles.jitter(10), 0.3, particles.jitter(10)), 0.2, new V3(0.3, 0.2, 0.1));
            particles.add(ParticleTypes.SMALL_FLAME,
                    me.add(particles.jitter(12), 2 + particles.jitter(2), particles.jitter(12)), 0, wind);
        }
    }

    private void attackerElements(ClientWorld world, Timeline t, int tick, V3 attacker, V3 forward) {
        int appear = t.start(BattleState.ELEMENTS_MANIFESTING);
        int signs = t.start(BattleState.ATTACKER_HAND_SIGNS);
        int launch = t.start(BattleState.ATTACK_LAUNCH);
        if (tick < appear || tick >= t.releaseTick()) {
            fragments.hide(world, 0, 6);
            return;
        }
        double angle = Choreography.orbitAngle(tick, signs, 80);
        double arrive = (tick - appear) / 60.0;
        double gather = Choreography.smooth((tick - launch) / (double) Timeline.RELEASE_DELAY);
        double charge = Choreography.clamp01((tick - signs) / 100.0);
        V3 hands = Choreography.attackerHands(attacker, forward);
        for (int e = 0; e < 4; e++) {
            double a = angle + e * Math.PI / 2;
            V3 ring = Choreography.backRing(attacker, forward, a, 2.3);
            V3 around = hands.add(forward.right().mul(Math.cos(a * 2) * 0.65)).add(0, Math.sin(a * 2) * 0.65, 0);
            V3 position = arrive < 1
                    ? Choreography.descend(attacker, forward, e, arrive, ring)
                    : ring.lerp(around, gather);
            particles.element(e, position, 0.2 + charge * 0.12, tick);
            // trail along the path just travelled
            for (int s = 1; s <= 5; s++) {
                V3 trail = arrive < 1
                        ? Choreography.descend(attacker, forward, e, arrive - s * 0.012, ring)
                        : Choreography.backRing(attacker, forward, a - s * 0.13, 2.3).lerp(around, gather);
                particles.dust(e, trail, 0.08, (float) (1.4 - s * 0.18 + charge * 0.6));
            }
            if (e == EARTH) {
                for (int f = 0; f < 6; f++) {
                    double b = tick * 0.12 + f * Math.PI / 3;
                    fragments.place(world, f, position.add(Math.cos(b) * 0.8, Math.sin(b * 2) * 0.3 - 0.2,
                            Math.sin(b) * 0.8));
                }
            }
        }
        if (arrive >= 1) { // the glowing circle itself
            V3 centre = Choreography.backRing(attacker, forward, 0, 0);
            particles.ring(ParticleTypes.END_ROD, centre, forward.right(), V3.UP, 2.3, 5, angle * 0.7);
        }
        if (tick >= signs) {
            for (int i = 0; i < 2 + charge * 8; i++) { // energy drawn into the hands
                V3 from = hands.add(particles.jitter(1.8), particles.jitter(1.8), particles.jitter(1.8));
                particles.add(ParticleTypes.END_ROD, from, 0, hands.sub(from).mul(0.09));
            }
            particles.color(0xFFF3C0, hands, 0.1 + charge * 0.2, (float) (1 + charge * 1.5));
        }
    }

    private void projectile(Timeline t, int previous, int tick, V3 attacker, V3 defender) {
        V3 forward = defender.sub(attacker).flatDirection();
        if (crossed(t.releaseTick(), previous, tick)) {
            particles.add(ParticleTypes.EXPLOSION, Choreography.attackerHands(attacker, forward), 0.3);
        }
        if (tick >= t.releaseTick() && tick < t.blockedTick()) {
            V3 centre = Choreography.projectile(t, tick, attacker, defender);
            for (int i = 0; i < 16; i++) particles.add(ParticleTypes.END_ROD, centre, 0.35);
            for (int e = 0; e < 4; e++) {
                for (int s = 0; s < 5; s++) {
                    double a = tick * 0.55 + e * Math.PI / 2 - s * 0.35;
                    V3 p = centre.add(forward.mul(-s * 0.35))
                            .add(forward.right().mul(Math.cos(a) * 1.15)).add(0, Math.sin(a) * 1.15, 0);
                    if (s == 0) particles.element(e, p, 0.3, tick);
                    else particles.dust(e, p, 0.1, 2f - s * 0.25f);
                }
            }
        }
        if (crossed(t.blockedTick(), previous, tick)) {
            V3 at = Choreography.barrier(attacker, defender);
            particles.add(ParticleTypes.EXPLOSION_EMITTER, at, 0);
            for (int e = 0; e < 4; e++) {
                for (int i = 0; i < 30; i++) particles.dust(e, at, 1.6, 2f);
            }
        }
    }

    private void clap(Timeline t, int previous, int tick, V3 defender, V3 forward) {
        int since = tick - t.clapTick();
        V3 hands = Choreography.attackerHands(defender, forward);
        if (crossed(t.clapTick(), previous, tick)) {
            particles.add(ParticleTypes.EXPLOSION, hands, 0);
            for (int e = 0; e < 4; e++) {
                for (int i = 0; i < 14; i++) particles.element(e, hands, 0.5, i);
            }
        }
        if (since >= 0 && since < 10) { // circular shockwave
            V3 flat = new V3(1, 0, 0), deep = new V3(0, 0, 1);
            particles.ring(ParticleTypes.CLOUD, defender.add(0, 0.2, 0), flat, deep, 0.6 + since * 0.55, 28, 0);
            particles.ring(ParticleTypes.END_ROD, hands, forward.right(), V3.UP, 0.3 + since * 0.3, 18, 0);
        }
    }

    private void defenderElements(ClientWorld world, Timeline t, int tick, V3 defender, V3 forward) {
        int summon = t.start(BattleState.DEFENDER_SUMMONING);
        int move = t.start(BattleState.DEFENDER_HAND_MOVEMENT);
        if (tick < summon || tick >= t.waveTick()) {
            fragments.hide(world, 6, 12);
            return;
        }
        double formed = Choreography.smooth((tick - summon) / 40.0);
        double focus = Choreography.smooth((tick - move) / (double) t.duration(BattleState.DEFENDER_HAND_MOVEMENT));
        double angle = Choreography.orbitAngle(tick, move, 40);
        V3 hand = Choreography.defenderHand(t, tick, defender, forward);
        for (int e = 0; e < 4; e++) {
            for (int s = 0; s < 6; s++) {
                double a = angle + e * Math.PI / 2 - s * 0.16;
                V3 behind = Choreography.backRing(defender, forward, a, 1.6);
                V3 around = Choreography.bodyRing(defender, a, 1.9);
                V3 p = behind.lerp(around, formed);
                V3 spiral = hand.add(forward.right().mul(Math.cos(a * 2) * (1 - focus * 0.7)))
                        .add(0, Math.sin(a * 2) * (1 - focus * 0.7), 0);
                p = p.lerp(spiral, focus * 0.7);
                if (s == 0) particles.element(e, p, 0.22, tick);
                else particles.dust(e, p, 0.06, 1.7f - s * 0.2f);
                if (s == 0 && e == EARTH) {
                    for (int f = 0; f < 6; f++) {
                        double b = angle + f * Math.PI / 3;
                        V3 rock = Choreography.bodyRing(defender, b, 2.2 - focus * 1.1).lerp(hand, focus * 0.5);
                        fragments.place(world, 6 + f, rock.add(0, -0.4, 0));
                    }
                }
            }
        }
        if (tick >= move) { // combined energy at the hand
            for (int i = 0; i < 4 + focus * 20; i++) {
                particles.add(ParticleTypes.END_ROD, hand, 0.08 + focus * 0.3);
            }
            particles.color(0x7FF6FF, hand, 0.3 + focus * 0.3, 2.5f);
        }
    }

    private void sonicWave(Timeline t, int previous, int tick, V3 attacker, V3 defender) {
        if (tick < t.waveTick() || tick > t.hitTick() + 4) return;
        V3 forward = attacker.sub(defender).flatDirection();
        V3 right = forward.right();
        V3 front = Choreography.waveFront(t, tick, attacker, defender);
        V3 origin = Choreography.waveFront(t, t.waveTick(), attacker, defender);
        double travelled = front.sub(origin).length();
        double radius = Math.min(3.6, 0.9 + travelled * 0.16);

        if (crossed(t.waveTick(), previous, tick)) {
            particles.add(ParticleTypes.EXPLOSION_EMITTER, origin, 0);
            particles.add(ParticleTypes.GUST, origin, 0);
        }
        particles.add(ParticleTypes.SONIC_BOOM, front, 0.1);
        for (int i = 0; i < 20; i++) particles.color(i % 2 == 0 ? 0xFFFFFF : 0x7FF6FF, front, 0.55, 3f);
        particles.ring(ParticleTypes.END_ROD, front, right, V3.UP, radius, 36, tick * 0.3);
        // fading rings trailing behind read as expanding transparent shells
        for (int r = 1; r <= 3; r++) {
            V3 behind = front.add(forward.mul(-r * 1.4));
            if (behind.sub(origin).length() > travelled) continue;
            particles.ring(ParticleTypes.CLOUD, behind, right, V3.UP, radius * (1 + r * 0.18), 18, -tick * 0.2);
        }
        for (int e = 0; e < 4; e++) {
            for (int s = 0; s < 10; s++) {
                double back = Math.min(travelled, s * 0.45);
                double a = tick * 0.7 + e * Math.PI / 2 - s * 0.45;
                V3 p = front.add(forward.mul(-back)).add(right.mul(Math.cos(a) * radius * 0.8))
                        .add(0, Math.sin(a) * radius * 0.8, 0);
                if (s < 2) particles.element(e, p, 0.25, tick + s);
                else particles.dust(e, p, 0.1, 2.2f - s * 0.15f);
            }
        }
    }

    private void impact(Timeline t, int previous, int tick, BattleSyncPayload d) {
        V3 hit = Choreography.chest(d.attacker());
        if (crossed(t.hitTick(), previous, tick)) {
            particles.add(ParticleTypes.EXPLOSION_EMITTER, hit, 0);
            for (int e = 0; e < 4; e++) {
                for (int i = 0; i < 40; i++) particles.dust(e, hit, 2.2, 2.5f);
            }
        }
        if (tick >= t.hitTick() && tick < t.landTick()) {
            V3 feet = Choreography.attackerFeet(t, tick, d.attacker(), d.landing(), d.sink());
            for (int i = 0; i < 10; i++) particles.add(ParticleTypes.CLOUD, Choreography.chest(feet), 0.5);
        }
        int since = tick - t.landTick();
        if (since < 0 || since > 90) return;
        V3 ground = d.landing().add(0, 0.2 - d.sink(), 0);
        V3 x = new V3(1, 0, 0), z = new V3(0, 0, 1);
        if (crossed(t.landTick(), previous, tick)) {
            particles.add(ParticleTypes.EXPLOSION_EMITTER, ground, 0);
            for (int i = 0; i < 220; i++) { // flying stone
                double a = i * 2.39996;
                particles.rubble(ground.add(Math.cos(a) * (i % 5), 0.6, Math.sin(a) * (i % 5)), 0.3,
                        new V3(Math.cos(a) * 0.5, 0.6 + particles.jitter(0.3), Math.sin(a) * 0.5));
            }
        }
        if (since < 14) { // ground shockwave
            particles.ring(ParticleTypes.POOF, d.landing().add(0, 0.2, 0), x, z, 1 + since * 0.8, 40, 0);
        }
        // cracked-earth lines; these are also the whole crater when no blocks may be removed
        if (since % 4 == 0) {
            for (int ray = 0; ray < 9; ray++) {
                double a = ray * Math.PI * 2 / 9 + 0.2;
                for (double r = 1; r < 6.5; r += 0.5) {
                    double bend = a + Math.sin(r * 2.7 + ray) * 0.14;
                    particles.color(r < 3 ? 0xFF7A1A : 0x2A211A,
                            d.landing().add(Math.cos(bend) * r, r < 3.5 ? 0.1 - d.sink() : 0.1, Math.sin(bend) * r),
                            0.05, 1.2f);
                }
            }
        }
        if (since < 60) {
            for (int i = 0; i < 4; i++) {
                particles.color(0x8A7660, ground.add(particles.jitter(3.5), 0.4, particles.jitter(3.5)), 0.4, 4f);
            }
            particles.add(ParticleTypes.LARGE_SMOKE, ground, 2.0);
        }
    }
}
