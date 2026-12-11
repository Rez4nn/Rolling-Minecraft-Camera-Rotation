package dev.cameraroll;

import dev.cameraroll.api.Easing;
import dev.cameraroll.api.ResourcePackInfo;
import dev.cameraroll.api.RollViewMode;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

final class CameraRollCommand implements CommandExecutor, TabCompleter {
    private final Plugin plugin;
    private final CameraRollService service;

    CameraRollCommand(Plugin plugin, CameraRollService service) {
        this.plugin = plugin;
        this.service = service;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            help(sender);
            return true;
        }
        try {
            switch (args[0].toLowerCase()) {
                case "set" -> set(sender, args);
                case "reset" -> reset(sender, args);
                case "demo" -> demo(sender, args);
                case "posteffect" -> postEffect(sender, args);
                case "pack", "resourcepack" -> pack(sender, args);
                default -> help(sender);
            }
        } catch (IllegalArgumentException exception) {
            sender.sendMessage("§c" + exception.getMessage());
        }
        return true;
    }

    private void set(CommandSender sender, String[] args) {
        String usage = "set [player] <degrees> [duration] [crop|wide]";
        Target target = resolveTarget(sender, args, 1, usage);
        if (args.length <= target.valueIndex()) throw usage(usage);
        double degrees = parseDouble(args[target.valueIndex()], "degrees");
        int next = target.valueIndex() + 1;
        Duration duration = Duration.ZERO;
        RollViewMode viewMode = RollViewMode.CROP;
        if (args.length > next) {
            if (isViewMode(args[next])) {
                viewMode = parseViewMode(args[next++]);
            } else {
                duration = parseDuration(args[next++]);
                if (args.length > next) viewMode = parseViewMode(args[next++]);
            }
        }
        rejectExtra(args, next, usage);

        service.setRoll(target.player(), degrees, duration, viewMode);
        sender.sendMessage("§aCamera roll target for " + target.player().getName() + ": "
            + degrees + "° " + timing(duration) + " ("
            + viewMode.name().toLowerCase() + ")");
        warnIfWideUnavailable(sender, viewMode);
    }

    private void reset(CommandSender sender, String[] args) {
        String usage = "reset [player] [duration]";
        Target target = resolveOptionalTarget(sender, args, 1, usage);
        Duration duration = args.length > target.valueIndex()
            ? parseDuration(args[target.valueIndex()])
            : Duration.ZERO;
        rejectExtra(args, target.valueIndex() + 1, usage);
        if (duration.isZero()) {
            service.reset(target.player());
        } else {
            service.reset(target.player(), duration);
        }
        sender.sendMessage("§aCamera roll reset for " + target.player().getName()
            + " " + timing(duration) + ".");
    }

    private void postEffect(CommandSender sender, String[] args) {
        String usage = "posteffect [player] <apply|remove|refresh|reset|status>";
        ActionTarget target = resolveActionTarget(sender, args, usage);
        rejectExtra(args, target.nextIndex(), usage);

        switch (target.action()) {
            case "apply" -> service.applyPostEffect(target.player());
            case "remove" -> service.removePostEffect(target.player());
            case "refresh" -> service.refreshPostEffect(target.player());
            case "reset" -> service.resetPostEffects(target.player());
            case "status" -> {
                String status = service.hasPostEffect(target.player()) ? "active" : "inactive";
                sender.sendMessage("§eCameraRoll post effect for " + target.player().getName() + ": " + status);
                return;
            }
            default -> throw usage(usage);
        }
        sender.sendMessage("§aCameraRoll post effect updated for " + target.player().getName() + ".");
    }

    private void pack(CommandSender sender, String[] args) {
        String usage = "pack [player] [link|send|status]";
        Player player;
        int next = 1;
        if (args.length > next && !isPackAction(args[next])) {
            player = resolvePlayer(sender, args[next++], usage);
        } else if (sender instanceof Player senderPlayer) {
            player = senderPlayer;
        } else {
            throw new IllegalArgumentException("Console usage: /cameraroll " + usage);
        }
        String action = args.length > next ? args[next++].toLowerCase() : "link";
        rejectExtra(args, next, usage);

        ResourcePackInfo info = service.getResourcePackInfo();
        switch (action) {
            case "link" -> {
                if (!service.sendResourcePackLink(player)) {
                    sender.sendMessage("§cNo download URL is available yet. Provider: " + info.provider());
                } else if (!sender.equals(player)) {
                    sender.sendMessage("§aSent the resource-pack link to " + player.getName() + ".");
                }
            }
            case "send" -> {
                if (service.sendResourcePack(player)) {
                    sender.sendMessage("§aSent the resource pack to " + player.getName() + " via "
                        + info.provider() + ".");
                } else {
                    sender.sendMessage("§cNo resource-pack provider or configured URL is available.");
                }
            }
            case "status" -> sendPackStatus(sender, info);
            default -> throw usage(usage);
        }
    }

    private static void sendPackStatus(CommandSender sender, ResourcePackInfo info) {
        sender.sendMessage("§eResource-pack provider: " + info.provider());
        sender.sendMessage("§eDownload URL: " + info.downloadUrl().orElse("not available yet"));
        String plugins = info.detectedPlugins().isEmpty()
            ? "none"
            : String.join(", ", info.detectedPlugins());
        sender.sendMessage("§eDetected related plugins: " + plugins);
    }

    private void demo(CommandSender sender, String[] args) {
        String usage = "demo [player] [duration] [crop|wide]";
        Player player;
        int next = 1;
        if (args.length > next && !isViewMode(args[next]) && !isDuration(args[next])) {
            player = resolvePlayer(sender, args[next++], usage);
        } else if (sender instanceof Player senderPlayer) {
            player = senderPlayer;
        } else {
            throw new IllegalArgumentException("Console usage: /cameraroll " + usage);
        }
        Duration duration = Duration.ofSeconds(4);
        if (args.length > next && !isViewMode(args[next])) {
            duration = parseDuration(args[next++]);
        }
        RollViewMode viewMode = args.length > next ? parseViewMode(args[next++]) : RollViewMode.WIDE;
        rejectExtra(args, next, usage);

        Target target = new Target(player, next);
        double start = service.getRoll(target.player());
        service.animateRoll(
            target.player(),
            start + 360.0,
            duration,
            Easing.EASE_IN_OUT_CUBIC,
            viewMode
        );
        long resetDelay = Math.max(1L, (duration.toMillis() + 49L) / 50L + 5L);
        plugin.getServer().getScheduler().runTaskLater(
            plugin,
            () -> service.setRoll(target.player(), 0.0, viewMode),
            resetDelay
        );
        sender.sendMessage("§aRunning a " + formatDuration(duration) + " " + viewMode.name().toLowerCase()
            + " camera loop for " + target.player().getName() + ".");
        warnIfWideUnavailable(sender, viewMode);
    }

    private static Target resolveTarget(CommandSender sender, String[] args, int index, String usage) {
        if (args.length <= index) throw usage(usage);
        if (isFiniteNumber(args[index])) {
            if (!(sender instanceof Player player)) {
                throw new IllegalArgumentException("Console usage: /cameraroll " + usage);
            }
            return new Target(player, index);
        }
        return new Target(resolvePlayer(sender, args[index], usage), index + 1);
    }

    private static Target resolveOptionalTarget(CommandSender sender, String[] args, int index, String usage) {
        if (args.length > index && !isDuration(args[index])) {
            return new Target(resolvePlayer(sender, args[index], usage), index + 1);
        }
        if (sender instanceof Player player) return new Target(player, index);
        throw new IllegalArgumentException("Console usage: /cameraroll " + usage);
    }

    private static ActionTarget resolveActionTarget(CommandSender sender, String[] args, String usage) {
        if (args.length <= 1) throw usage(usage);
        if (isPostEffectAction(args[1])) {
            if (!(sender instanceof Player player)) {
                throw new IllegalArgumentException("Console usage: /cameraroll " + usage);
            }
            return new ActionTarget(player, args[1].toLowerCase(), 2);
        }
        if (args.length <= 2) throw usage(usage);
        return new ActionTarget(resolvePlayer(sender, args[1], usage), args[2].toLowerCase(), 3);
    }

    private static Player resolvePlayer(CommandSender sender, String value, String usage) {
        if (value.equalsIgnoreCase("self")) {
            if (sender instanceof Player player) {
                return player;
            }
            throw new IllegalArgumentException("Console usage: /cameraroll " + usage);
        }
        return requireOnlinePlayer(value);
    }

    private static Player requireOnlinePlayer(String name) {
        Player player = Bukkit.getPlayerExact(name);
        if (player == null) throw new IllegalArgumentException("player must be online: " + name);
        return player;
    }

    private static void rejectExtra(String[] args, int expectedLength, String usage) {
        if (args.length > expectedLength) throw usage(usage);
    }

    private static boolean isFiniteNumber(String value) {
        try {
            return Double.isFinite(Double.parseDouble(value));
        } catch (NumberFormatException exception) {
            return false;
        }
    }

    private static double parseDouble(String value, String name) {
        try {
            double result = Double.parseDouble(value);
            if (!Double.isFinite(result)) throw new NumberFormatException();
            return result;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException(name + " must be a finite number");
        }
    }

    private static Duration parseDuration(String value) {
        String normalized = value.toLowerCase();
        double multiplier;
        String number;
        if (normalized.endsWith("ms")) {
            multiplier = 1.0;
            number = normalized.substring(0, normalized.length() - 2);
        } else if (normalized.endsWith("s")) {
            multiplier = 1000.0;
            number = normalized.substring(0, normalized.length() - 1);
        } else if (normalized.endsWith("t")) {
            multiplier = 50.0;
            number = normalized.substring(0, normalized.length() - 1);
        } else {
            multiplier = 50.0;
            number = normalized;
        }
        try {
            double amount = Double.parseDouble(number);
            double milliseconds = amount * multiplier;
            if (!Double.isFinite(milliseconds) || milliseconds < 0.0 || milliseconds > 3_600_000.0) {
                throw new NumberFormatException();
            }
            return Duration.ofMillis(Math.round(milliseconds));
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("duration must use ms, s, or t and be at most one hour");
        }
    }

    private static boolean isDuration(String value) {
        try {
            parseDuration(value);
            return true;
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    private static String formatDuration(Duration duration) {
        long milliseconds = duration.toMillis();
        if (milliseconds == 0L) return "0t";
        if (milliseconds % 1000L == 0L) return (milliseconds / 1000L) + "s";
        if (milliseconds % 50L == 0L) return (milliseconds / 50L) + "t";
        return milliseconds + "ms";
    }

    private static String timing(Duration duration) {
        return duration.isZero() ? "instantly" : "over " + formatDuration(duration);
    }

    private static boolean isViewMode(String value) {
        return value.equalsIgnoreCase("crop")
            || value.equalsIgnoreCase("wide")
            || value.equalsIgnoreCase("wide_blur");
    }

    private static RollViewMode parseViewMode(String value) {
        return switch (value.toLowerCase()) {
            case "crop" -> RollViewMode.CROP;
            case "wide" -> RollViewMode.WIDE;
            case "wide_blur" -> RollViewMode.WIDE_BLUR;
            default -> throw new IllegalArgumentException("view mode must be crop or wide");
        };
    }

    private static boolean isPostEffectAction(String value) {
        return switch (value.toLowerCase()) {
            case "apply", "remove", "refresh", "reset", "status" -> true;
            default -> false;
        };
    }

    private static boolean isPackAction(String value) {
        return switch (value.toLowerCase()) {
            case "link", "send", "status" -> true;
            default -> false;
        };
    }

    private static IllegalArgumentException usage(String usage) {
        return new IllegalArgumentException("Usage: /cameraroll " + usage);
    }

    private void warnIfWideUnavailable(CommandSender sender, RollViewMode viewMode) {
        if (viewMode != RollViewMode.CROP && !service.isWideFovAvailable()) {
            sender.sendMessage("§cReal wide-angle capture is unavailable; wide will fall back to crop.");
        }
    }

    private static void help(CommandSender sender) {
        sender.sendMessage("§e/cameraroll set [player] <degrees> [duration] [crop|wide]");
        sender.sendMessage("§e/cameraroll reset [player] [duration]");
        sender.sendMessage("§e/cameraroll demo [player] [duration] [crop|wide]");
        sender.sendMessage("§7Durations: 500ms, 1s, 20t; bare numbers remain ticks.");
        sender.sendMessage("§e/cameraroll posteffect [player] <apply|remove|refresh|reset|status>");
        sender.sendMessage("§e/cameraroll pack [player] [link|send|status]");
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> values = switch (args.length == 0 ? "" : args[0].toLowerCase()) {
            case "set" -> completeSet(sender, args);
            case "reset" -> completeReset(sender, args);
            case "demo" -> completeDemo(sender, args);
            case "posteffect" -> completeTargetAction(sender, args, POST_EFFECT_ACTIONS);
            case "pack", "resourcepack" -> completeTargetAction(sender, args, PACK_ACTIONS);
            default -> args.length == 1 ? SUBCOMMANDS : List.of();
        };
        return filter(values, args.length == 0 ? "" : args[args.length - 1]);
    }

    private static List<String> completeSet(CommandSender sender, String[] args) {
        if (args.length == 2) {
            List<String> values = playerTargets(sender);
            if (sender instanceof Player) values.addAll(ANGLES);
            return values;
        }
        boolean targeted = args.length > 1 && !isFiniteNumber(args[1]);
        int angleIndex = targeted ? 2 : 1;
        int current = args.length - 1;
        if (current == angleIndex) return ANGLES;
        if (current == angleIndex + 1) {
            List<String> values = new ArrayList<>(DURATIONS);
            values.addAll(VIEW_MODES);
            return values;
        }
        if (current == angleIndex + 2 && isDuration(args[angleIndex + 1])) return VIEW_MODES;
        return List.of();
    }

    private static List<String> completeReset(CommandSender sender, String[] args) {
        if (args.length == 2) {
            List<String> values = playerTargets(sender);
            if (sender instanceof Player) values.addAll(DURATIONS);
            return values;
        }
        boolean targeted = args.length > 1 && !isDuration(args[1]);
        int durationIndex = targeted ? 2 : 1;
        return args.length - 1 == durationIndex ? DURATIONS : List.of();
    }

    private static List<String> completeDemo(CommandSender sender, String[] args) {
        if (args.length == 2) {
            List<String> values = playerTargets(sender);
            if (sender instanceof Player) {
                values.addAll(DURATIONS);
                values.addAll(VIEW_MODES);
            }
            return values;
        }
        boolean targeted = args.length > 1 && !isDuration(args[1]) && !isViewMode(args[1]);
        int optionIndex = targeted ? 2 : 1;
        int current = args.length - 1;
        if (current == optionIndex) {
            List<String> values = new ArrayList<>(DURATIONS);
            values.addAll(VIEW_MODES);
            return values;
        }
        if (current == optionIndex + 1 && isDuration(args[optionIndex])) return VIEW_MODES;
        return List.of();
    }

    private static List<String> completeTargetAction(
        CommandSender sender,
        String[] args,
        List<String> actions
    ) {
        if (args.length == 2) {
            List<String> values = playerTargets(sender);
            if (sender instanceof Player) values.addAll(actions);
            return values;
        }
        return args.length == 3 && !actions.contains(args[1].toLowerCase()) ? actions : List.of();
    }

    private static List<String> playerTargets(CommandSender sender) {
        List<String> values = new ArrayList<>();
        Bukkit.getOnlinePlayers().stream().map(Player::getName).sorted().forEach(values::add);
        if (sender instanceof Player) values.add("self");
        return values;
    }

    private static List<String> filter(List<String> values, String prefix) {
        String lowerPrefix = prefix.toLowerCase();
        return values.stream()
            .filter(value -> value.toLowerCase().startsWith(lowerPrefix))
            .distinct()
            .toList();
    }

    private static final List<String> SUBCOMMANDS = List.of("set", "reset", "demo", "posteffect", "pack");
    private static final List<String> ANGLES = List.of("0", "45", "90", "180", "-90", "270", "360");
    private static final List<String> DURATIONS = List.of("0t", "5t", "10t", "20t", "1s", "2s", "4s");
    private static final List<String> VIEW_MODES = List.of("crop", "wide");
    private static final List<String> POST_EFFECT_ACTIONS = List.of("apply", "remove", "refresh", "reset", "status");
    private static final List<String> PACK_ACTIONS = List.of("link", "send", "status");

    private record Target(Player player, int valueIndex) {}

    private record ActionTarget(Player player, String action, int nextIndex) {}
}
