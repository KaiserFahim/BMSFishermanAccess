/*
 * Decompiled with CFR 0.152.
 */
package bms.fisherman;

import java.io.File;
import java.lang.invoke.CallSite;
import java.lang.reflect.Proxy;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.permissions.Permission;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

public final class BMSFishermanAccess
extends JavaPlugin
implements Listener {
    private static final List<Gate> GATES = List.of(new Gate("fish", "menu", "bms.fishing.menu", "Fisherman"), new Gate("forge", null, "bms.forge.remote", "Forge"), new Gate("job", null, "bms.jobs.remote", "Jobs"), new Gate("quest", null, "bms.quests.remote", "Quests"));

    public void onEnable() {
        Bukkit.getPluginManager().registerEvents((Listener)this, (Plugin)this);
        this.getLogger().info("NPC menu access enabled: fishing, forge, jobs and quests require their remote permissions for player-entered commands.");
    }

    private Gate gate(String string) {
        String[] stringArray = string.substring(1).trim().split("\\s+");
        if (stringArray.length == 0) {
            return null;
        }
        Command command = Bukkit.getCommandMap().getCommand(stringArray[0].toLowerCase(Locale.ROOT));
        if (command == null) {
            return null;
        }
        for (Gate gate : GATES) {
            Command command2 = Bukkit.getCommandMap().getCommand(gate.command());
            if (command2 == null || command2 != command || gate.argument() != null && (stringArray.length < 2 || !stringArray[1].equalsIgnoreCase(gate.argument()))) continue;
            return gate;
        }
        return null;
    }

    @EventHandler(priority=EventPriority.HIGHEST, ignoreCancelled=true)
    public void onCommand(PlayerCommandPreprocessEvent playerCommandPreprocessEvent) {
        Gate gate = this.gate(playerCommandPreprocessEvent.getMessage());
        if (gate == null || playerCommandPreprocessEvent.getPlayer().hasPermission(gate.permission())) {
            return;
        }
        playerCommandPreprocessEvent.setCancelled(true);
        playerCommandPreprocessEvent.getPlayer().sendMessage(String.valueOf(ChatColor.RED) + "Visit the " + gate.npc() + " NPC at spawn to open this menu.");
    }

    private Player probe(boolean bl) {
        return (Player)Proxy.newProxyInstance(Player.class.getClassLoader(), new Class[]{Player.class}, (object, method, objectArray) -> {
            if (method.getName().equals("hasPermission")) {
                return bl;
            }
            if (method.getName().equals("getServer")) {
                return Bukkit.getServer();
            }
            if (method.getName().equals("getName")) {
                return "BMSMenuAccessProbe";
            }
            if (method.getName().equals("getUniqueId")) {
                return new UUID(0L, 37L);
            }
            if (method.getName().equals("sendMessage")) {
                return null;
            }
            if (method.getName().equals("isOp")) {
                return false;
            }
            if (method.getName().equals("hashCode")) {
                return 37;
            }
            if (method.getName().equals("equals")) {
                return object == objectArray[0];
            }
            if (method.getName().equals("toString")) {
                return "BMSMenuAccessProbe";
            }
            throw new UnsupportedOperationException(method.getName());
        });
    }

    private void audit(CommandSender commandSender) throws Exception {
        Object object;
        int n = 0;
        HashSet<CallSite> hashSet = new HashSet<CallSite>();
        for (Gate object32 : GATES) {
            object = Bukkit.getCommandMap().getCommand(object32.command());
            if (object == null) {
                throw new IllegalStateException("Missing native command: " + object32.command());
            }
            for (Map.Entry entry : Bukkit.getCommandMap().getKnownCommands().entrySet()) {
                String string;
                if (entry.getValue() != object || !hashSet.add((CallSite)((Object)(string = "/" + (String)entry.getKey() + (String)(object32.argument() == null ? "" : " " + object32.argument()))))) continue;
                for (boolean bl : new boolean[]{false, true}) {
                    PlayerCommandPreprocessEvent playerCommandPreprocessEvent = new PlayerCommandPreprocessEvent(this.probe(bl), string);
                    this.onCommand(playerCommandPreprocessEvent);
                    if (playerCommandPreprocessEvent.isCancelled() == bl) {
                        throw new IllegalStateException("Wrong access: " + string + " remote=" + bl);
                    }
                    ++n;
                }
            }
            commandSender.sendMessage("Access gate: /" + object32.command() + " -> " + object32.permission() + "; native=" + object.getName());
        }
        for (String string : List.of("/forge", "/forging999:forge", "/job", "/jobs", "/excellentjobs", "/quest", "/quests", "/q", "/quests:quests")) {
            if (this.gate(string) != null) continue;
            throw new IllegalStateException("Alias has no access gate: " + string);
        }
        for (String string : List.of("/QuEsT", "/quest help", "/quests menu", "/quests:quests help", "/q help")) {
            if (this.gate(string) == null) {
                throw new IllegalStateException("Quest alias unguarded: " + string);
            }
            for (Command command : (Object)new boolean[]{false, true}) {
                PlayerCommandPreprocessEvent playerCommandPreprocessEvent = new PlayerCommandPreprocessEvent(this.probe((boolean)command), string);
                this.onCommand(playerCommandPreprocessEvent);
                if (playerCommandPreprocessEvent.isCancelled() == command) {
                    throw new IllegalStateException("Quest access mismatch " + string);
                }
                ++n;
            }
        }
        for (String string : List.of("/fish stats", "/fish help", "/unknowncommand menu")) {
            object = new PlayerCommandPreprocessEvent(this.probe(false), string);
            this.onCommand((PlayerCommandPreprocessEvent)object);
            if (object.isCancelled()) {
                throw new IllegalStateException("Unrelated command blocked: " + string);
            }
            ++n;
        }
        Iterator<Object> iterator = Bukkit.getPluginManager().getPlugin("LivingNPC");
        Object object2 = iterator.getClass().getMethod("characters", new Class[0]).invoke(iterator, new Object[0]);
        for (String string : List.of("forge", "jobs", "quests")) {
            String string2;
            Object object3 = object2.getClass().getMethod("get", String.class).invoke(object2, string);
            if (object3 == null) {
                throw new IllegalStateException("NPC not loaded: " + string);
            }
            Object object4 = object3.getClass().getMethod("actions", new Class[0]).invoke(object3, new Object[0]);
            String string3 = string.equals("jobs") ? "job" : (string2 = string.equals("quests") ? "quest" : "forge");
            if (!object4.toString().contains("player:" + string2)) {
                throw new IllegalStateException("Wrong NPC command: " + string);
            }
            for (String string4 : List.of("gossip", "outings", "roam", "sit", "hawk")) {
                if (!((Boolean)object3.getClass().getMethod("ai", String.class, Boolean.TYPE).invoke(object3, string4, true)).booleanValue()) continue;
                throw new IllegalStateException("NPC movement enabled: " + string + "/" + string4);
            }
            commandSender.sendMessage("NPC verified: " + string + " stationary; " + String.valueOf(object4));
            ++n;
        }
        for (String string : List.of("forging999.use", "excellentjobs.jobs.command.menu")) {
            Permission permission = Bukkit.getPluginManager().getPermission(string);
            commandSender.sendMessage("Native permission: " + string + " default=" + String.valueOf(permission == null ? "unregistered" : permission.getDefault()));
        }
        object = YamlConfiguration.loadConfiguration((File)new File("plugins/LivingNPC/characters/quests/character.yml"));
        if (!object.getString("world", "").equals("spawn") || Math.abs(object.getDouble("x") - 225.675) > 0.001 || Math.abs(object.getDouble("y") - 81.0625) > 0.001 || Math.abs(object.getDouble("z") - 81.723) > 0.001) {
            throw new IllegalStateException("Quest NPC location mismatch");
        }
        if (!object.getString("skin.name", "").equals("Gandalf") || object.getString("skin.signature", "").isBlank()) {
            throw new IllegalStateException("Quest-giver signed skin missing");
        }
        Command command = Bukkit.getCommandMap().getCommand("quest");
        commandSender.sendMessage("Quest native command=" + command.getName() + " aliases=" + String.valueOf(command.getAliases()) + " permission=" + command.getPermission() + " NPC=spawn,225.675,81.0625,81.723 skin=Gandalf");
        commandSender.sendMessage("NPC ACCESS AUDIT PASS: " + ++n + " denied/allowed alias, namespaced-command and loaded NPC checks; trusted NPC performCommand path is unchanged.");
    }

    public boolean onCommand(CommandSender commandSender, Command command, String string, String[] stringArray) {
        if (!commandSender.hasPermission("bms.fishing.admin")) {
            return true;
        }
        if (stringArray.length > 0 && stringArray[0].equalsIgnoreCase("audit")) {
            try {
                this.audit(commandSender);
            }
            catch (Exception exception) {
                commandSender.sendMessage("NPC ACCESS AUDIT FAILED: " + String.valueOf(exception));
                this.getLogger().log(Level.SEVERE, "Access audit failed", exception);
            }
            return true;
        }
        for (Gate gate : GATES) {
            commandSender.sendMessage("NPC access: /" + gate.command() + " remotePermission=" + gate.permission() + " registered=" + (Bukkit.getCommandMap().getCommand(gate.command()) != null));
        }
        return true;
    }

    record Gate(String command, String argument, String permission, String npc) {
    }
}

