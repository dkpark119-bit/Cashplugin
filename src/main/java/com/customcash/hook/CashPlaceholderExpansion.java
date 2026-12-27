package com.customcash.hook;

import com.customcash.CustomCashPlugin;
import com.customcash.manager.CashManager;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class CashPlaceholderExpansion extends PlaceholderExpansion {

    private final CustomCashPlugin plugin;
    private final CashManager cashManager;

    public CashPlaceholderExpansion(CustomCashPlugin plugin, CashManager cashManager) {
        this.plugin = plugin;
        this.cashManager = cashManager;
    }

    @Override
    public @NotNull String getIdentifier() {
        return "customcash";
    }

    @Override
    public @NotNull String getAuthor() {
        return "CustomCash";
    }

    @Override
    public @NotNull String getVersion() {
        return plugin.getPluginMeta().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public @Nullable String onRequest(OfflinePlayer player, @NotNull String params) {
        if (player == null) {
            return "0";
        }
        long balance = cashManager.getBalance(player.getUniqueId());
        return switch (params.toLowerCase()) {
            case "balance" -> String.valueOf(balance);
            case "balance_formatted" -> cashManager.formatNumber(balance);
            case "balance_unit" -> cashManager.formatWithUnit(balance);
            default -> null;
        };
    }
}
