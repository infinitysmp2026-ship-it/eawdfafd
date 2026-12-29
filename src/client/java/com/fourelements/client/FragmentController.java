package com.fourelements.client;

import com.fourelements.core.V3;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

/** Floating rock fragments: item entities that exist only on this client, never on the server. */
final class FragmentController {
    private static final int FIRST_ID = -424200;
    private static final Item[] ROCKS = {Items.COBBLESTONE, Items.COBBLED_DEEPSLATE, Items.MOSSY_COBBLESTONE,
            Items.RAW_GOLD_BLOCK, Items.STONE, Items.DIRT};

    private final ItemEntity[] fragments = new ItemEntity[12];

    void place(ClientWorld world, int index, V3 p) {
        ItemEntity e = fragments[index];
        if (e == null || e.isRemoved()) {
            e = new ItemEntity(world, p.x(), p.y(), p.z(), new ItemStack(ROCKS[index % ROCKS.length]));
            e.setId(FIRST_ID - index);
            e.setNoGravity(true);
            e.noClip = true;
            fragments[index] = e;
            world.addEntity(e);
        }
        e.setVelocity(0, 0, 0);
        e.setPosition(p.x(), p.y(), p.z());
    }

    void hide(ClientWorld world, int from, int to) {
        for (int i = from; i < to; i++) {
            if (fragments[i] != null) {
                if (world != null) world.removeEntity(FIRST_ID - i, Entity.RemovalReason.DISCARDED);
                fragments[i] = null;
            }
        }
    }

    void clear(ClientWorld world) {
        hide(world, 0, fragments.length);
    }
}
