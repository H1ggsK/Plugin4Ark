package com.h1ggsk.plugin4Ark;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.bukkit.GameMode;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerLoginEvent;
import org.bukkit.event.player.PlayerLoginEvent.Result;
import org.bukkit.plugin.java.JavaPlugin;

public final class Plugin4Ark extends JavaPlugin implements Listener, CommandExecutor {

    // whether the server is currently locked for recording
    private boolean recordingActive = false;

    // store previous gamemodes for ops that were switched to spectator so we can restore on cut
    private final Map<UUID, GameMode> savedGameModes = new HashMap<>();

    @Override
    public void onEnable() {
        // register command and events
        this.getCommand("recording").setExecutor(this);
        getServer().getPluginManager().registerEvents(this, this);
        getLogger().info("Plugin4Ark enabled.");
    }

    @Override
    public void onDisable() {
        // restore gamemodes for any stored players (if they're still online)
        restoreAndClearAllSavedModes();
        getLogger().info("Plugin4Ark disabled.");
    }

    /* ----------------------------
       Command handling: /recording
       Usage:
         /recording action  -> enable locked recording state
         /recording cut     -> disable locked recording state
       Only ops or senders with permission plugin4ark.recording can execute.
       ---------------------------- */
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.isOp() && !sender.hasPermission("plugin4ark.recording")) {
            sender.sendMessage("§cYou don't have permission to use that command.");
            return true;
        }

        if (args.length == 0) {
            sender.sendMessage("§eUsage: /recording <action|cut>");
            return true;
        }

        String sub = args[0].toLowerCase();
        switch (sub) {
            case "action":
                if (recordingActive) {
                    sender.sendMessage("§eRecording lock is already active.");
                } else {
                    recordingActive = true;
                    sender.sendMessage("§aRecording lock enabled. Non-ops will be prevented from joining.");
                    getLogger().info(sender.getName() + " enabled recording lock.");
                }
                break;

            case "cut":
                if (!recordingActive) {
                    sender.sendMessage("§eRecording lock is not active.");
                } else {
                    recordingActive = false;
                    restoreAndClearAllSavedModes();
                    sender.sendMessage("§aRecording lock disabled. Restored gamemodes where applicable.");
                    getLogger().info(sender.getName() + " disabled recording lock.");
                }
                break;

            default:
                sender.sendMessage("§eUnknown subcommand. Usage: /recording <action|cut>");
                break;
        }
        return true;
    }

    /* ----------------------------
       Prevent non-ops from joining while recordingActive.
       Use PlayerLoginEvent to disallow login.
       ---------------------------- */
    @EventHandler
    public void onPlayerLogin(PlayerLoginEvent event) {
        if (!recordingActive) return;

        // if recording active and player is not op, disallow login
        Player player = event.getPlayer();
        if (player == null) return;

        if (!player.isOp()) {
            event.disallow(Result.KICK_OTHER, "Server is currently locked for recording.");
        }
        // if player is op, allow to continue to join
    }

    /* ----------------------------
       When an op joins during recordingActive:
        - hide the join message
        - put them into spectator mode instantly (saving previous gamemode)
       ---------------------------- */
    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        if (!recordingActive) return;

        Player player = event.getPlayer();
        if (player == null) return;

        if (player.isOp()) {
            // hide join message
            event.joinMessage(null);

            // save previous gamemode if we haven't already
            UUID id = player.getUniqueId();
            if (!savedGameModes.containsKey(id)) {
                savedGameModes.put(id, player.getGameMode());
            }

            // set to spectator
            player.setGameMode(GameMode.SPECTATOR);
        }
    }

    /* ----------------------------
       Helper to restore saved gamemodes for online players then clear storage
       ---------------------------- */
    private void restoreAndClearAllSavedModes() {
        for (Map.Entry<UUID, GameMode> e : savedGameModes.entrySet()) {
            UUID id = e.getKey();
            GameMode mode = e.getValue();
            Player p = getServer().getPlayer(id);
            if (p != null && p.isOnline()) {
                try {
                    p.setGameMode(mode);
                } catch (Exception ex) {
                    getLogger().warning("Failed to restore gamemode for " + p.getName() + ": " + ex.getMessage());
                }
            }
        }
        savedGameModes.clear();
    }
}
