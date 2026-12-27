package com.customcash.api;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.RegisteredServiceProvider;

import java.util.UUID;

/**
 * 외부 플러그인(예: 상점 플러그인)에서 캐시 시스템에 접근하기 위한 공용 API.
 */
public interface CashAPI {

    /**
     * Bukkit ServicesManager를 통해 등록된 CashAPI 인스턴스를 반환합니다.
     * 캐시 플러그인이 로드되지 않았으면 null을 반환합니다.
     */
    static CashAPI get() {
        RegisteredServiceProvider<CashAPI> provider =
                Bukkit.getServicesManager().getRegistration(CashAPI.class);
        return provider != null ? provider.getProvider() : null;
    }

    long getBalance(UUID uuid);

    default long getBalance(OfflinePlayer player) {
        return getBalance(player.getUniqueId());
    }

    boolean has(UUID uuid, long amount);

    default boolean has(OfflinePlayer player, long amount) {
        return has(player.getUniqueId(), amount);
    }

    void setBalance(UUID uuid, long amount, String reason);

    default void setBalance(UUID uuid, long amount) {
        setBalance(uuid, amount, "API_SET");
    }

    default void setBalance(OfflinePlayer player, long amount, String reason) {
        setBalance(player.getUniqueId(), amount, reason);
    }

    long addBalance(UUID uuid, long amount, String reason);

    default long addBalance(UUID uuid, long amount) {
        return addBalance(uuid, amount, "API_ADD");
    }

    default long addBalance(OfflinePlayer player, long amount, String reason) {
        return addBalance(player.getUniqueId(), amount, reason);
    }

    /**
     * 잔액이 충분할 경우 원자적으로 차감하고 true를 반환합니다.
     * 잔액이 부족하거나 금액이 잘못된 경우 차감하지 않고 false를 반환합니다.
     */
    boolean withdraw(UUID uuid, long amount, String reason);

    default boolean withdraw(UUID uuid, long amount) {
        return withdraw(uuid, amount, "API_WITHDRAW");
    }

    default boolean withdraw(OfflinePlayer player, long amount, String reason) {
        return withdraw(player.getUniqueId(), amount, reason);
    }

    String formatNumber(long amount);

    String formatWithUnit(long amount);

    String getUnit();
}
