package com.customcash.listener;

import com.customcash.manager.CashManager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

public class PlayerJoinListener implements Listener {

    private final CashManager cashManager;

    public PlayerJoinListener(CashManager cashManager) {
        this.cashManager = cashManager;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        cashManager.registerOrUpdatePlayer(event.getPlayer());
    }
}
