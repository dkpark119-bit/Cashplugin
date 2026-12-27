package com.customcash;

import com.customcash.api.CashAPI;
import com.customcash.command.CashCommand;
import com.customcash.hook.CashPlaceholderExpansion;
import com.customcash.listener.PlayerJoinListener;
import com.customcash.manager.CashManager;
import com.customcash.storage.CashDatabase;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

public class CustomCashPlugin extends JavaPlugin {

    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacyAmpersand();

    private CashDatabase database;
    private CashManager cashManager;

    private String prefix;
    private String currencyUnit;
    private long startingBalance;
    private boolean transactionLogEnabled;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        reloadPluginConfig();

        database = new CashDatabase(this);
        if (!database.connect()) {
            getLogger().severe("SQLite 초기화 실패로 CustomCashPlugin을 비활성화합니다.");
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }

        cashManager = new CashManager(this, database);

        // Bukkit ServicesManager에 공용 CashAPI 등록 (상점 플러그인 등에서 연동)
        Bukkit.getServicesManager().register(CashAPI.class, cashManager, this, ServicePriority.Normal);

        // 현재 접속 중인 플레이어 캐시 등록 (리로드 대응)
        for (Player player : Bukkit.getOnlinePlayers()) {
            cashManager.registerOrUpdatePlayer(player);
        }

        // 리스너 등록
        Bukkit.getPluginManager().registerEvents(new PlayerJoinListener(cashManager), this);

        // 명령어 등록
        CashCommand cashCommand = new CashCommand(this, cashManager);
        PluginCommand cmd = getCommand("캐시");
        if (cmd != null) {
            cmd.setExecutor(cashCommand);
            cmd.setTabCompleter(cashCommand);
        }

        // PlaceholderAPI 연동 (설치되어 있는 경우에만 자동 등록)
        if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
            new CashPlaceholderExpansion(this, cashManager).register();
            getLogger().info("PlaceholderAPI 연동이 활성화되었습니다. (%customcash_balance_formatted% 등)");
        }

        getLogger().info("CustomCashPlugin이 활성화되었습니다. (SQLite 저장소 사용)");
    }

    @Override
    public void onDisable() {
        Bukkit.getServicesManager().unregisterAll(this);
        if (database != null) {
            database.close();
        }
        getLogger().info("CustomCashPlugin이 안전하게 종료되었습니다.");
    }

    public void reloadPluginConfig() {
        reloadConfig();
        this.prefix = getConfig().getString("prefix", "&8[&b캐시&8] &r");
        this.currencyUnit = getConfig().getString("unit", "캐시");
        this.startingBalance = Math.max(0L, getConfig().getLong("starting-balance", 0L));
        this.transactionLogEnabled = getConfig().getBoolean("enable-transaction-log", true);
    }

    public CashManager getCashManager() {
        return cashManager;
    }

    public String getCurrencyUnit() {
        return currencyUnit;
    }

    public long getStartingBalance() {
        return startingBalance;
    }

    public boolean isTransactionLogEnabled() {
        return transactionLogEnabled;
    }

    public void sendMessage(CommandSender sender, String key, String... replacements) {
        String raw = getConfig().getString("messages." + key, "&c메시지를 찾을 수 없습니다: " + key);
        for (int i = 0; i + 1 < replacements.length; i += 2) {
            raw = raw.replace(replacements[i], replacements[i + 1]);
        }
        Component comp = LEGACY.deserialize(prefix + raw);
        sender.sendMessage(comp);
    }

    public void sendRaw(CommandSender sender, String text) {
        sender.sendMessage(LEGACY.deserialize(text));
    }
}
