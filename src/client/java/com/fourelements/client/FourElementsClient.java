package com.fourelements.client;

import com.fourelements.config.ModConfig;
import com.fourelements.network.BattleSyncPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public final class FourElementsClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientBattle battle = ClientBattle.create(ModConfig.load());
        ClientPlayNetworking.registerGlobalReceiver(BattleSyncPayload.ID,
                (payload, context) -> battle.receive(context.client(), payload));
        ClientTickEvents.END_CLIENT_TICK.register(battle::tick);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(() -> battle.end(client)));
    }
}
