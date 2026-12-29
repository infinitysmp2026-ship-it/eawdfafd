package com.fourelements.effects;

import com.fourelements.FourElementsMod;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.WorldSavePath;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Temporary crater. Every removed block is written to a journal in the world folder BEFORE the world
 * is changed, so a crash is repaired on the next start.
 */
public final class TerrainImpactManager {
    private static final Set<Block> NATURAL = Set.of(Blocks.GRASS_BLOCK, Blocks.DIRT, Blocks.COARSE_DIRT,
            Blocks.PODZOL, Blocks.STONE, Blocks.GRANITE, Blocks.DIORITE, Blocks.ANDESITE, Blocks.DEEPSLATE,
            Blocks.TUFF, Blocks.NETHERRACK, Blocks.END_STONE);
    private static final int FLAGS = Block.NOTIFY_LISTENERS | Block.FORCE_STATE;

    private record Saved(String dimension, BlockPos pos, int rawState) {}

    private final List<Saved> saved = new ArrayList<>();
    private int restoreCountdown = -1;

    public static boolean isNatural(BlockState state) {
        return NATURAL.contains(state.getBlock());
    }

    /** Returns how many blocks deep the centre column became (0 = visual-only crater). */
    public int createCrater(ServerWorld world, BlockPos ground, int radius, int depth) {
        restoreNow(world.getServer());
        String dimension = world.getRegistryKey().getValue().toString();
        Set<BlockPos> removing = new java.util.LinkedHashSet<>();
        // Grass, ferns and snow resting on the surface go too (and come back), top layer first.
        for (int dy = 2; dy >= 1; dy--) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (dx * dx + dz * dz > radius * radius) continue;
                    BlockPos pos = ground.add(dx, dy, dz);
                    BlockState state = world.getBlockState(pos);
                    if (world.isPosLoaded(pos) && !state.isAir() && state.isReplaceable()
                            && state.getFluidState().isEmpty() && isNatural(world.getBlockState(ground.add(dx, 0, dz)))) {
                        removing.add(pos);
                    }
                }
            }
        }
        for (int dy = 0; dy < depth; dy++) {
            double r = radius * (1.0 - dy / (double) (depth + 1));
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (dx * dx + dz * dz > r * r) continue;
                    BlockPos pos = ground.add(dx, -dy, dz);
                    if (canRemove(world, pos, removing)) removing.add(pos);
                }
            }
        }
        for (BlockPos pos : removing) {
            saved.add(new Saved(dimension, pos, Block.getRawIdFromState(world.getBlockState(pos))));
        }
        // If the journal cannot be written, do not touch the world.
        if (!writeJournal(world.getServer())) {
            saved.clear();
            return 0;
        }
        for (BlockPos pos : removing) {
            world.setBlockState(pos, Blocks.AIR.getDefaultState(), FLAGS);
        }
        int centre = 0;
        while (centre < depth && removing.contains(ground.down(centre))) centre++;
        return centre;
    }

    private static boolean canRemove(ServerWorld world, BlockPos pos, Set<BlockPos> removing) {
        if (!world.isPosLoaded(pos) || !isNatural(world.getBlockState(pos))) return false;
        // Nothing may be resting on it: protects plants, structures, containers and torches.
        BlockPos above = pos.up();
        if (!removing.contains(above) && !world.getBlockState(above).isAir()) return false;
        // Never punch through into a cave, and never let fluids in.
        if (world.getBlockState(pos.down()).isAir()) return false;
        for (Direction direction : Direction.values()) {
            BlockState side = world.getBlockState(pos.offset(direction));
            if (!side.getFluidState().isEmpty()) return false;
            // Do not strip the support from wall torches, signs, ladders and the like.
            if (direction.getAxis().isHorizontal() && !side.isAir() && side.getCollisionShape(world, pos.offset(direction)).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    public void scheduleRestore(int ticks) {
        if (!saved.isEmpty()) restoreCountdown = ticks;
    }

    public void tick(MinecraftServer server) {
        if (restoreCountdown > 0 && --restoreCountdown == 0) restoreNow(server);
    }

    public void restoreNow(MinecraftServer server) {
        restoreCountdown = -1;
        if (saved.isEmpty()) return;
        List<Saved> failed = new ArrayList<>();
        // Bottom-up so every block has its support again.
        List<Saved> ordered = new ArrayList<>(saved);
        ordered.sort(java.util.Comparator.comparingInt(s -> s.pos().getY()));
        for (Saved entry : ordered) {
            RegistryKey<World> key = RegistryKey.of(RegistryKeys.WORLD, Identifier.of(entry.dimension()));
            ServerWorld world = server.getWorld(key);
            if (world == null) {
                failed.add(entry);
                continue;
            }
            // Writing on the server thread loads the chunk if needed. Keep anything a player placed.
            BlockState current = world.getBlockState(entry.pos());
            if (current.isAir() || current.isReplaceable()) {
                BlockState original = Block.getStateFromRawId(entry.rawState());
                if (!original.getCollisionShape(world, entry.pos()).isEmpty()) liftPlayers(world, entry.pos());
                world.setBlockState(entry.pos(), original, FLAGS);
            }
        }
        saved.clear();
        saved.addAll(failed);
        writeJournal(server);
    }

    private static void liftPlayers(ServerWorld world, BlockPos pos) {
        Box box = new Box(pos);
        for (ServerPlayerEntity player : world.getPlayers()) {
            if (!player.getBoundingBox().intersects(box)) continue;
            double y = pos.getY() + 1;
            while (y < pos.getY() + 4 && !world.isSpaceEmpty(player,
                    player.getBoundingBox().offset(0, y - player.getY(), 0))) {
                y++;
            }
            player.networkHandler.requestTeleport(player.getX(), y, player.getZ(), player.getYaw(), player.getPitch());
        }
    }

    /** Restores whatever a previous session left behind. */
    public void recover(MinecraftServer server) {
        saved.clear();
        Path path = journal(server);
        if (!Files.exists(path)) return;
        try {
            for (String line : Files.readAllLines(path)) {
                String[] p = line.split(" ");
                if (p.length != 5) continue;
                saved.add(new Saved(p[0], new BlockPos(Integer.parseInt(p[1]), Integer.parseInt(p[2]),
                        Integer.parseInt(p[3])), Integer.parseInt(p[4])));
            }
        } catch (IOException | NumberFormatException e) {
            FourElementsMod.LOGGER.error("Could not read crater journal {}", path, e);
            return;
        }
        restoreNow(server);
    }

    private static Path journal(MinecraftServer server) {
        return server.getSavePath(WorldSavePath.ROOT).resolve("four_elements_crater.txt");
    }

    private boolean writeJournal(MinecraftServer server) {
        Path path = journal(server);
        try {
            if (saved.isEmpty()) {
                Files.deleteIfExists(path);
                return true;
            }
            StringBuilder out = new StringBuilder();
            for (Saved s : saved) {
                out.append(s.dimension()).append(' ').append(s.pos().getX()).append(' ').append(s.pos().getY())
                        .append(' ').append(s.pos().getZ()).append(' ').append(s.rawState()).append('\n');
            }
            Path temp = path.resolveSibling(path.getFileName() + ".tmp");
            Files.writeString(temp, out);
            Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
            return true;
        } catch (IOException e) {
            FourElementsMod.LOGGER.error("Could not write crater journal {}", path, e);
            return false;
        }
    }
}
