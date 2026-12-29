package com.fourelements;

import com.fourelements.battle.BattleManager;
import com.fourelements.command.FourElementsCommand;
import com.fourelements.config.ModConfig;
import com.fourelements.network.BattleSyncPayload;
import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class FourElementsMod implements ModInitializer {
    public static final String MOD_ID = "four_elements";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        ModConfig config = ModConfig.load();
        BattleSyncPayload.register();
        BattleManager manager = new BattleManager(config);
        manager.registerEvents();
        FourElementsCommand.register(manager);
        LOGGER.info("Four Elements - Elemental Clash ready");
    }
}
