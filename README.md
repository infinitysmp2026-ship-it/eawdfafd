# Four Elements - Elemental Clash (Fabric, Minecraft 1.21.11)

**Status: source complete, not yet compiled or run in Minecraft.** See the testing report below.

## Build the JAR
Either way the first build downloads Minecraft and Fabric, so it takes a while.

- **On your computer:** install JDK 21, open this folder in a terminal, run `./gradlew build`
  (Windows: `gradlew.bat build`).
- **On GitHub:** push this folder to a repository. The included workflow (`.github/workflows/build.yml`)
  builds it; download `four-elements-jar` from the run under the Actions tab. Check that the hidden
  `.github` folder was uploaded.

Local output: `build/libs/four-elements-1.0.0.jar`.

## Install
1. Install Fabric Loader for 1.21.11 (0.18.1 or newer; built against 0.20.1).
2. Put Fabric API (0.141.6+1.21.11) and the mod JAR in `mods/`.
3. On multiplayer, the server **and every viewer** need both JARs.

## Commands (operator / gamemaster level)
| Command | Effect |
|---|---|
| `/four-elements attacker <player>` | Choose the attacker |
| `/four-elements defender <player>` | Choose the defender |
| `/four-elements start` | Run the whole sequence (about 32 seconds) |
| `/four-elements stop` | Cancel, clean up, restore terrain at once |
| `/four-elements reset` | Stop and clear both selections |
| `/four-elements status` | Show fighters and state |

To start: two different online players, both standing on the ground in the same dimension,
8 to 40 blocks apart, within 4 blocks of the same height, with a clear line of sight.
A flat, open grass or stone area looks best. Put a wall about 6 blocks behind the attacker for the
"against the wall" finish.

## Config: `config/four_elements.properties`
`crater`, `craterRadius` (2-6), `craterDepth` (1-3), `craterRestoreSeconds` (5-600), `maxDistance`,
`knockbackDistance`, `particleDensity` (0.1-2, per client), `cinematicCamera` (per client).

## How it works
The server owns the state machine (`BattleManager`, `Timeline`) and sends one small packet on each
state change and once a second. Each client computes poses and particles from the battle tick.
Weather darkening and rain are client-only, so the world's weather is never changed. Lightning is
cosmetic. Fighters take no damage during a battle (except `/kill` and the void).

Crater blocks are limited to grass, dirt, stone and similar natural blocks with nothing solid on top.
They are journalled to `<world>/four_elements_crater.txt` before removal, so a crash is repaired at
the next start. **A floor you built from plain dirt or stone counts as eligible** (it is restored
later); set `crater=false` if that matters. If no block qualifies, only the particle crater shows.

## Limitations and substitutions
- The player model has no elbows, knees or fingers. Hand signs are arm positions, and the kneel is
  one leg forward, one folded back, body lowered.
- No custom fog, screen distortion shader or dynamic lighting. Glow and transparency are particle
  effects; darkness comes from the thunder sky.
- Rock fragments are client-only floating item models.
- Vanilla sounds only; all are one-shots, so nothing keeps looping after a stop.
- Vanilla rain is not drawn in dry biomes; extra water particles stand in.
- One battle per server at a time.

## Testing report
Where this was written, the Fabric and Mojang download servers were blocked, so Minecraft and its
libraries were unavailable.

| Check | Result |
|---|---|
| Choreography and state-machine tests (`gradlew coreTest`): transition rules, 4 distances, no pose pops, no knockback teleports, wave meets target | **Passed** (8539 checks, plain Java 21) |
| All 25 Java files parse; JSON files valid | **Passed** |
| Main Minecraft/Fabric signatures compared with Yarn 1.21.11+build.6 docs | Partial: several calls rest on knowledge of the API only |
| Compile the mod / produce JAR | **Not done** |
| Commands, selection, start, stop, reset | **Not tested** |
| Full battle sequence and how it looks and sounds | **Not tested** |
| Multiplayer sync, cleanup, terrain restore, runtime errors | **Not tested** |

Expect possible compile errors on the first build, and tuning of poses, timing and particle amounts
once you have seen it in game. Test in a throwaway world first.

### In-game checklist
1. Try `start` with nobody selected, and the same player as both fighters: both must be refused.
2. Run a full battle with a second client watching.
3. `stop` during the hand signs, and again after the crater appears.
4. Disconnect a fighter mid-battle.
5. Close the game while the crater is open, reopen, and check the ground is repaired.
