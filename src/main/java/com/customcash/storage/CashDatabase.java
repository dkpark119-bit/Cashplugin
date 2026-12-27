package com.customcash.storage;

import com.customcash.CustomCashPlugin;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

public class CashDatabase {

    private final CustomCashPlugin plugin;
    private Connection connection;

    public CashDatabase(CustomCashPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean connect() {
        try {
            if (!plugin.getDataFolder().exists()) {
                plugin.getDataFolder().mkdirs();
            }
            Class.forName("org.sqlite.JDBC");
            File dbFile = new File(plugin.getDataFolder(), "data.db");
            connection = DriverManager.getConnection("jdbc:sqlite:" + dbFile.getAbsolutePath());

            try (Statement stmt = connection.createStatement()) {
                stmt.execute("PRAGMA journal_mode=WAL;");
                stmt.execute("PRAGMA synchronous=NORMAL;");
                stmt.execute(
                        "CREATE TABLE IF NOT EXISTS cash_accounts (" +
                        "uuid TEXT PRIMARY KEY, " +
                        "last_name TEXT NOT NULL, " +
                        "balance INTEGER NOT NULL DEFAULT 0, " +
                        "updated_at INTEGER NOT NULL" +
                        ");"
                );
                stmt.execute("CREATE INDEX IF NOT EXISTS idx_cash_last_name ON cash_accounts (LOWER(last_name));");
            }
            return true;
        } catch (Exception e) {
            plugin.getLogger().log(Level.SEVERE, "SQLite 데이터베이스 연결에 실패했습니다.", e);
            return false;
        }
    }

    public synchronized void close() {
        if (connection != null) {
            try {
                connection.close();
            } catch (SQLException e) {
                plugin.getLogger().log(Level.WARNING, "SQLite 연결 종료 중 오류가 발생했습니다.", e);
            }
            connection = null;
        }
    }

    public synchronized Map<UUID, Long> loadAllBalances() {
        Map<UUID, Long> result = new HashMap<>();
        String sql = "SELECT uuid, balance FROM cash_accounts";
        try (PreparedStatement ps = connection.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                try {
                    UUID uuid = UUID.fromString(rs.getString("uuid"));
                    long balance = Math.max(0L, rs.getLong("balance"));
                    result.put(uuid, balance);
                } catch (IllegalArgumentException ignored) {
                }
            }
        } catch (SQLException e) {
            plugin.getLogger().log(Level.SEVERE, "캐시 잔액 목록 로드 실패", e);
        }
        return result;
    }

    public synchronized Map<String, UUID> loadAllNameMap() {
        Map<String, UUID> result = new HashMap<>();
        String sql = "SELECT uuid, last_name FROM cash_accounts";
        try (PreparedStatement ps = connection.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                try {
                    UUID uuid = UUID.fromString(rs.getString("uuid"));
                    String name = rs.getString("last_name");
                    if (name != null && !name.isEmpty()) {
                        result.put(name.toLowerCase(), uuid);
                    }
                } catch (IllegalArgumentException ignored) {
                }
            }
        } catch (SQLException e) {
            plugin.getLogger().log(Level.SEVERE, "유저 이름 맵 로드 실패", e);
        }
        return result;
    }

    public synchronized void upsertAccount(UUID uuid, String lastName, long balance) {
        String sql =
                "INSERT INTO cash_accounts (uuid, last_name, balance, updated_at) " +
                "VALUES (?, ?, ?, ?) " +
                "ON CONFLICT(uuid) DO UPDATE SET " +
                "last_name = excluded.last_name, " +
                "balance = excluded.balance, " +
                "updated_at = excluded.updated_at;";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            ps.setString(2, lastName != null ? lastName : uuid.toString());
            ps.setLong(3, Math.max(0L, balance));
            ps.setLong(4, System.currentTimeMillis());
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().log(Level.SEVERE, "캐시 계정 저장 실패: " + uuid, e);
        }
    }

    public synchronized void updateBalance(UUID uuid, long balance) {
        String sql =
                "INSERT INTO cash_accounts (uuid, last_name, balance, updated_at) " +
                "VALUES (?, ?, ?, ?) " +
                "ON CONFLICT(uuid) DO UPDATE SET " +
                "balance = excluded.balance, " +
                "updated_at = excluded.updated_at;";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            ps.setString(2, uuid.toString());
            ps.setLong(3, Math.max(0L, balance));
            ps.setLong(4, System.currentTimeMillis());
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().log(Level.SEVERE, "캐시 잔액 업데이트 실패: " + uuid, e);
        }
    }
}
