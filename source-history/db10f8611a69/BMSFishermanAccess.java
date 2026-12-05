package bms.fisherman;

import java.util.Locale;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.plugin.java.JavaPlugin;

/** Gates player-typed commands; LivingNPC's trusted performCommand path remains available. */
public final class BMSFishermanAccess extends JavaPlugin implements Listener {
    public static final String REMOTE = "bms.fishing.menu";

    @Override public void onEnable() {
        Bukkit.getPluginManager().registerEvents(this, this);
        getLogger().info("Fisherman access enabled: remote /fish menu requires " + REMOTE);
    }

    @EventHandler(priority=EventPriority.HIGHEST, ignoreCancelled=true)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        String[] words=event.getMessage().substring(1).trim().split("\\s+");
        if (words.length<2 || !words[1].equalsIgnoreCase("menu")) return;
        Command fish=Bukkit.getCommandMap().getCommand("fish");
        Command requested=Bukkit.getCommandMap().getCommand(words[0].toLowerCase(Locale.ROOT));
        if (fish==null || fish!=requested || event.getPlayer().hasPermission(REMOTE)) return;
        event.setCancelled(true);
        event.getPlayer().sendMessage(ChatColor.RED+"Visit the Fisherman at spawn to open the fishing menu.");
    }

    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("bms.fishing.admin")) return true;
        Command fish=Bukkit.getCommandMap().getCommand("fish");
        sender.sendMessage("BMS Fisherman Access: enabled; remotePermission="+REMOTE
            +"; fishRegistered="+(fish!=null)+"; NPC performCommand remains available.");
        return true;
    }
}
