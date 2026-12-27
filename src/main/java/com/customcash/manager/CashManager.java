package com.customcash.manager;

import com.customcash.CustomCashPlugin;
import com.customcash.api.CashAPI;
import com.customcash.storage.CashDatabase;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.text.DecimalFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

public class CashManager implements CashAPI {

    private static final DecimalFormat NUMBER_FORMAT = new DecimalFormat("#,###");
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter TIMESTAMP_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final CustomCashPlugin plugin;
    private final CashDatabase database;
    private final Map<UUID, Long> balances = new ConcurrentHashMap<>();
    private final Map<String, UUID> nameToUuid = new ConcurrentHashMap<>();
    private final Object balanceLock = new Object();

    public CashManager(CustomCashPlugin plugin, CashDatabase database) {
        this.plugin = plugin;
        this.database = database;
        loadCache();
    }

    private void loadCache() {
        balances.clear();
        nameToUuid.clear();
        balances.putAll(database.loadAllBalances());
        nameToUuid.putAll(database.loadAllNameMap());
    }

    public void registerOrUpdatePlayer(Player player) {
        UUID uuid = player.getUniqueId();
        String name = player.getName();
        long currentBalance;
        synchronized (balanceLock) {
            currentBalance = balances.computeIfAbsent(uuid, k -> Math.max(0L, plugin.getStartingBalance()));
            nameToUuid.put(name.toLowerCase(), uuid);
        }
        database.upsertAccount(uuid, name, currentBalance);
    }

    public UUID findUuidByName(String name) {
        if (name == null || name.isEmpty()) {
            return null;
        }
        Player online = Bukkit.getPlayerExact(name);
        if (online != null) {
            return online.getUniqueId();
        }
        UUID cached = nameToUuid.get(name.toLowerCase());
        if (cached != null) {
            return cached;
        }
        OfflinePlayer offline = Bukkit.getOfflinePlayerIfCached(name);
        if (offline != null) {
            return offline.getUniqueId();
        }
        return null;
    }

    public String getDisplayName(UUID uuid, String fallback) {
        Player online = Bukkit.getPlayer(uuid);
        if (online != null) {
            return online.getName();
        }
        OfflinePlayer offline = Bukkit.getOfflinePlayer(uuid);
        if (offline.getName() != null) {
            return offline.getName();
        }
        return fallback != null ? fallback : uuid.toString();
    }

    @Override
    public long getBalance(UUID uuid) {
        return balances.getOrDefault(uuid, Math.max(0L, plugin.getStartingBalance()));
    }

    @Override
    public boolean has(UUID uuid, long amount) {
        if (amount < 0) {
            return false;
        }
        return getBalance(uuid) >= amount;
    }

    @Override
    public void setBalance(UUID uuid, long amount, String reason) {
        long clamped = Math.max(0L, amount);
        long before;
        synchronized (balanceLock) {
            before = balances.getOrDefault(uuid, Math.max(0L, plugin.getStartingBalance()));
            balances.put(uuid, clamped);
        }
        Player online = Bukkit.getPlayer(uuid);
        if (online != null) {
            database.upsertAccount(uuid, online.getName(), clamped);
        } else {
            database.updateBalance(uuid, clamped);
        }
        writeLog("SET", uuid, clamped - before, before, clamped, reason);
    }

    @Override
    public long addBalance(UUID uuid, long amount, String reason) {
        if (amount <= 0) {
            return getBalance(uuid);
        }
        long before;
        long after;
        synchronized (balanceLock) {
            before = balances.getOrDefault(uuid, Math.max(0L, plugin.getStartingBalance()));
            if (Long.MAX_VALUE - before < amount) {
                after = Long.MAX_VALUE;
            } else {
                after = before + amount;
            }
            balances.put(uuid, after);
        }
        Player online = Bukkit.getPlayer(uuid);
        if (online != null) {
            database.upsertAccount(uuid, online.getName(), after);
        } else {
            database.updateBalance(uuid, after);
        }
        writeLog("ADD", uuid, amount, before, after, reason);
        return after;
    }

    @Override
    public boolean withdraw(UUID uuid, long amount, String reason) {
        if (amount <= 0) {
            return false;
        }
        long before;
        long after;
        synchronized (balanceLock) {
            before = balances.getOrDefault(uuid, Math.max(0L, plugin.getStartingBalance()));
            if (before < amount) {
                return false;
            }
            after = before - amount;
            balances.put(uuid, after);
        }
        Player online = Bukkit.getPlayer(uuid);
        if (online != null) {
            database.upsertAccount(uuid, online.getName(), after);
        } else {
            database.updateBalance(uuid, after);
        }
        writeLog("WITHDRAW", uuid, -amount, before, after, reason);
        return true;
    }

    @Override
    public String formatNumber(long amount) {
        return NUMBER_FORMAT.format(amount);
    }

    @Override
    public String formatWithUnit(long amount) {
        return formatNumber(amount) + getUnit();
    }

    @Override
    public String getUnit() {
        return plugin.getCurrencyUnit();
    }

    private synchronized void writeLog(String action, UUID uuid, long delta, long before, long after, String reason) {
        if (!plugin.isTransactionLogEnabled()) {
            return;
        }
        File logsDir = new File(plugin.getDataFolder(), "logs");
        if (!logsDir.exists()) {
            logsDir.mkdirs();
        }
        File logFile = new File(logsDir, LocalDate.now().format(DATE_FORMAT) + ".log");
        String playerName = getDisplayName(uuid, uuid.toString());
        String line = String.format("[%s] [%s] %s(%s) | 변동: %+d | %d -> %d | 사유: %s",
                LocalDateTime.now().format(TIMESTAMP_FORMAT),
                action,
                playerName,
                uuid,
                delta,
                before,
                after,
                reason != null ? reason : "-");
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(logFile, StandardCharsets.UTF_8, true))) {
            writer.write(line);
            writer.newLine();
        } catch (IOException e) {
            plugin.getLogger().log(Level.WARNING, "캐시 로그 기록 실패", e);
        }
    }
}
