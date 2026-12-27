package com.customcash.command;

import com.customcash.CustomCashPlugin;
import com.customcash.manager.CashManager;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class CashCommand implements CommandExecutor, TabCompleter {

    private final CustomCashPlugin plugin;
    private final CashManager cashManager;

    public CashCommand(CustomCashPlugin plugin, CashManager cashManager) {
        this.plugin = plugin;
        this.cashManager = cashManager;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (args.length == 0) {
            if (!(sender instanceof Player player)) {
                plugin.sendMessage(sender, "player-only");
                return true;
            }
            if (!sender.hasPermission("customcash.use")) {
                plugin.sendMessage(sender, "no-permission");
                return true;
            }
            long balance = cashManager.getBalance(player.getUniqueId());
            plugin.sendMessage(sender, "balance-self",
                    "{amount}", cashManager.formatNumber(balance),
                    "{unit}", cashManager.getUnit());
            return true;
        }

        String sub = args[0].toLowerCase();

        switch (sub) {
            case "확인", "check" -> handleCheck(sender, args);
            case "지급", "give", "add" -> handleGive(sender, args);
            case "차감", "take", "remove" -> handleTake(sender, args);
            case "설정", "set" -> handleSet(sender, args);
            case "리로드", "reload" -> handleReload(sender);
            case "도움말", "help" -> sendHelp(sender);
            default -> sendHelp(sender);
        }
        return true;
    }

    private void handleCheck(CommandSender sender, String[] args) {
        if (!sender.hasPermission("customcash.check") && !sender.hasPermission("customcash.admin")) {
            plugin.sendMessage(sender, "no-permission");
            return;
        }
        if (args.length < 2) {
            plugin.sendRaw(sender, "&e사용법: &f/캐시 확인 <유저>");
            return;
        }
        UUID targetUuid = cashManager.findUuidByName(args[1]);
        if (targetUuid == null) {
            plugin.sendMessage(sender, "player-not-found", "{player}", args[1]);
            return;
        }
        long balance = cashManager.getBalance(targetUuid);
        String displayName = cashManager.getDisplayName(targetUuid, args[1]);
        plugin.sendMessage(sender, "balance-other",
                "{player}", displayName,
                "{amount}", cashManager.formatNumber(balance),
                "{unit}", cashManager.getUnit());
    }

    private void handleGive(CommandSender sender, String[] args) {
        if (!sender.hasPermission("customcash.admin")) {
            plugin.sendMessage(sender, "no-permission");
            return;
        }
        if (args.length < 3) {
            plugin.sendRaw(sender, "&e사용법: &f/캐시 지급 <유저> <금액>");
            return;
        }
        UUID targetUuid = cashManager.findUuidByName(args[1]);
        if (targetUuid == null) {
            plugin.sendMessage(sender, "player-not-found", "{player}", args[1]);
            return;
        }
        Long amount = parseAmount(args[2]);
        if (amount == null || amount <= 0) {
            plugin.sendMessage(sender, "positive-amount-only");
            return;
        }
        long after = cashManager.addBalance(targetUuid, amount, "CMD_GIVE by " + sender.getName());
        String displayName = cashManager.getDisplayName(targetUuid, args[1]);
        plugin.sendMessage(sender, "give-success",
                "{player}", displayName,
                "{amount}", cashManager.formatNumber(amount),
                "{balance}", cashManager.formatNumber(after),
                "{unit}", cashManager.getUnit());

        Player targetOnline = Bukkit.getPlayer(targetUuid);
        if (targetOnline != null && !targetOnline.equals(sender)) {
            plugin.sendMessage(targetOnline, "give-notify",
                    "{amount}", cashManager.formatNumber(amount),
                    "{balance}", cashManager.formatNumber(after),
                    "{unit}", cashManager.getUnit());
        }
    }

    private void handleTake(CommandSender sender, String[] args) {
        if (!sender.hasPermission("customcash.admin")) {
            plugin.sendMessage(sender, "no-permission");
            return;
        }
        if (args.length < 3) {
            plugin.sendRaw(sender, "&e사용법: &f/캐시 차감 <유저> <금액>");
            return;
        }
        UUID targetUuid = cashManager.findUuidByName(args[1]);
        if (targetUuid == null) {
            plugin.sendMessage(sender, "player-not-found", "{player}", args[1]);
            return;
        }
        Long amount = parseAmount(args[2]);
        if (amount == null || amount <= 0) {
            plugin.sendMessage(sender, "positive-amount-only");
            return;
        }
        boolean success = cashManager.withdraw(targetUuid, amount, "CMD_TAKE by " + sender.getName());
        if (!success) {
            long current = cashManager.getBalance(targetUuid);
            plugin.sendMessage(sender, "take-not-enough",
                    "{balance}", cashManager.formatNumber(current),
                    "{unit}", cashManager.getUnit());
            return;
        }
        long after = cashManager.getBalance(targetUuid);
        String displayName = cashManager.getDisplayName(targetUuid, args[1]);
        plugin.sendMessage(sender, "take-success",
                "{player}", displayName,
                "{amount}", cashManager.formatNumber(amount),
                "{balance}", cashManager.formatNumber(after),
                "{unit}", cashManager.getUnit());

        Player targetOnline = Bukkit.getPlayer(targetUuid);
        if (targetOnline != null && !targetOnline.equals(sender)) {
            plugin.sendMessage(targetOnline, "take-notify",
                    "{amount}", cashManager.formatNumber(amount),
                    "{balance}", cashManager.formatNumber(after),
                    "{unit}", cashManager.getUnit());
        }
    }

    private void handleSet(CommandSender sender, String[] args) {
        if (!sender.hasPermission("customcash.admin")) {
            plugin.sendMessage(sender, "no-permission");
            return;
        }
        if (args.length < 3) {
            plugin.sendRaw(sender, "&e사용법: &f/캐시 설정 <유저> <금액>");
            return;
        }
        UUID targetUuid = cashManager.findUuidByName(args[1]);
        if (targetUuid == null) {
            plugin.sendMessage(sender, "player-not-found", "{player}", args[1]);
            return;
        }
        Long amount = parseAmount(args[2]);
        if (amount == null || amount < 0) {
            plugin.sendMessage(sender, "invalid-amount");
            return;
        }
        cashManager.setBalance(targetUuid, amount, "CMD_SET by " + sender.getName());
        String displayName = cashManager.getDisplayName(targetUuid, args[1]);
        plugin.sendMessage(sender, "set-success",
                "{player}", displayName,
                "{amount}", cashManager.formatNumber(amount),
                "{unit}", cashManager.getUnit());

        Player targetOnline = Bukkit.getPlayer(targetUuid);
        if (targetOnline != null && !targetOnline.equals(sender)) {
            plugin.sendMessage(targetOnline, "set-notify",
                    "{amount}", cashManager.formatNumber(amount),
                    "{unit}", cashManager.getUnit());
        }
    }

    private void handleReload(CommandSender sender) {
        if (!sender.hasPermission("customcash.admin")) {
            plugin.sendMessage(sender, "no-permission");
            return;
        }
        plugin.reloadPluginConfig();
        plugin.sendMessage(sender, "reloaded");
    }

    private void sendHelp(CommandSender sender) {
        plugin.sendRaw(sender, "&8&m---------&r &b&l캐시 명령어 &8&m---------");
        plugin.sendRaw(sender, "&f/캐시 &7- 내 보유 캐시 확인");
        if (sender.hasPermission("customcash.check") || sender.hasPermission("customcash.admin")) {
            plugin.sendRaw(sender, "&f/캐시 확인 <유저> &7- 유저 캐시 잔액 확인");
        }
        if (sender.hasPermission("customcash.admin")) {
            plugin.sendRaw(sender, "&f/캐시 지급 <유저> <금액> &7- 캐시 지급");
            plugin.sendRaw(sender, "&f/캐시 차감 <유저> <금액> &7- 캐시 차감");
            plugin.sendRaw(sender, "&f/캐시 설정 <유저> <금액> &7- 캐시 금액 설정");
            plugin.sendRaw(sender, "&f/캐시 리로드 &7- 설정 파일 리로드");
        }
    }

    private Long parseAmount(String input) {
        try {
            return Long.parseLong(input.replace(",", ""));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                @NotNull String alias, @NotNull String[] args) {
        List<String> list = new ArrayList<>();
        if (args.length == 1) {
            List<String> subs = new ArrayList<>();
            if (sender.hasPermission("customcash.check") || sender.hasPermission("customcash.admin")) {
                subs.add("확인");
            }
            if (sender.hasPermission("customcash.admin")) {
                subs.addAll(List.of("지급", "차감", "설정", "리로드"));
            }
            for (String s : subs) {
                if (s.startsWith(args[0].toLowerCase())) {
                    list.add(s);
                }
            }
            return list;
        }
        if (args.length == 2 && List.of("확인", "지급", "차감", "설정", "check", "give", "take", "set").contains(args[0].toLowerCase())) {
            String prefix = args[1].toLowerCase();
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (p.getName().toLowerCase().startsWith(prefix)) {
                    list.add(p.getName());
                }
            }
            return list;
        }
        if (args.length == 3 && List.of("지급", "차감", "설정", "give", "take", "set").contains(args[0].toLowerCase())) {
            return List.of("100", "1000", "10000");
        }
        return list;
    }
}
