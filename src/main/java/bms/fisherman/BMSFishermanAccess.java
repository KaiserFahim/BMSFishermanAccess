package bms.fisherman;
import java.util.*;
import java.lang.reflect.Proxy;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.plugin.java.JavaPlugin;

/** Only intercepts player-entered commands; trusted LivingNPC performCommand opens native menus. */
public final class BMSFishermanAccess extends JavaPlugin implements Listener {
    record Gate(String command,String argument,String permission,String npc){}
    private static final List<Gate> GATES=List.of(
        new Gate("fish","menu","bms.fishing.menu","Fisherman"),
        new Gate("forge",null,"bms.forge.remote","Forge"),
        new Gate("job",null,"bms.jobs.remote","Jobs"),
        new Gate("quest",null,"bms.quests.remote","Quests"));
    @Override public void onEnable(){Bukkit.getPluginManager().registerEvents(this,this);getLogger().info("NPC menu access enabled: fishing, forge, jobs and quests require their remote permissions for player-entered commands.");}
    private Gate gate(String message){
        String[] words=message.substring(1).trim().split("\\s+");
        if(words.length==0)return null;
        Command requested=Bukkit.getCommandMap().getCommand(words[0].toLowerCase(Locale.ROOT));
        if(requested==null)return null;
        for(Gate gate:GATES){
            Command base=Bukkit.getCommandMap().getCommand(gate.command());
            if(base==null||base!=requested)continue;
            if(gate.argument()!=null&&(words.length<2||!words[1].equalsIgnoreCase(gate.argument())))continue;
            return gate;
        }
        return null;
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void onCommand(PlayerCommandPreprocessEvent event){
        Gate gate=gate(event.getMessage());if(gate==null||event.getPlayer().hasPermission(gate.permission()))return;
        event.setCancelled(true);event.getPlayer().sendMessage(ChatColor.RED+"Visit the "+gate.npc()+" NPC at spawn to open this menu.");
    }
    private Player probe(boolean remote){return (Player)Proxy.newProxyInstance(Player.class.getClassLoader(),new Class[]{Player.class},(p,m,args)->{
        if(m.getName().equals("hasPermission"))return remote;
        if(m.getName().equals("getServer"))return Bukkit.getServer();
        if(m.getName().equals("getName"))return "BMSMenuAccessProbe";
        if(m.getName().equals("getUniqueId"))return new UUID(0,37);
        if(m.getName().equals("sendMessage"))return null;
        if(m.getName().equals("isOp"))return false;
        if(m.getName().equals("hashCode"))return 37;
        if(m.getName().equals("equals"))return p==args[0];
        if(m.getName().equals("toString"))return "BMSMenuAccessProbe";
        throw new UnsupportedOperationException(m.getName());
    });}
    private void audit(CommandSender sender) throws Exception{
        int cases=0;Set<String> checked=new HashSet<>();
        for(Gate gate:GATES){
            Command base=Bukkit.getCommandMap().getCommand(gate.command());
            if(base==null)throw new IllegalStateException("Missing native command: "+gate.command());
            for(var entry:Bukkit.getCommandMap().getKnownCommands().entrySet()){
                if(entry.getValue()!=base)continue;
                String message="/"+entry.getKey()+(gate.argument()==null?"":" "+gate.argument());
                if(!checked.add(message))continue;
                for(boolean remote:new boolean[]{false,true}){
                    PlayerCommandPreprocessEvent event=new PlayerCommandPreprocessEvent(probe(remote),message);
                    onCommand(event);
                    if(event.isCancelled()==remote)throw new IllegalStateException("Wrong access: "+message+" remote="+remote);
                    cases++;
                }
            }
            sender.sendMessage("Access gate: /"+gate.command()+" -> "+gate.permission()+"; native="+base.getName());
        }
        for(String alias:List.of("/forge","/forging999:forge","/job","/jobs","/excellentjobs","/quest","/quests","/q","/quests:quests"))if(gate(alias)==null)throw new IllegalStateException("Alias has no access gate: "+alias);
        for(String message:List.of("/QuEsT","/quest help","/quests menu","/quests:quests help","/q help")){
            if(gate(message)==null)throw new IllegalStateException("Quest alias unguarded: "+message);
            for(boolean remote:new boolean[]{false,true}){
                PlayerCommandPreprocessEvent event=new PlayerCommandPreprocessEvent(probe(remote),message);onCommand(event);
                if(event.isCancelled()==remote)throw new IllegalStateException("Quest access mismatch "+message);cases++;
            }
        }
        for(String message:List.of("/fish stats","/fish help","/unknowncommand menu")){
            PlayerCommandPreprocessEvent event=new PlayerCommandPreprocessEvent(probe(false),message);onCommand(event);
            if(event.isCancelled())throw new IllegalStateException("Unrelated command blocked: "+message);cases++;
        }
        Object npcPlugin=Bukkit.getPluginManager().getPlugin("LivingNPC");
        Object manager=npcPlugin.getClass().getMethod("characters").invoke(npcPlugin);
        for(String id:List.of("forge","jobs","quests")){
            Object npc=manager.getClass().getMethod("get",String.class).invoke(manager,id);
            if(npc==null)throw new IllegalStateException("NPC not loaded: "+id);
            Object actions=npc.getClass().getMethod("actions").invoke(npc);
            String nativeCommand=id.equals("jobs")?"job":id.equals("quests")?"quest":"forge";
            if(!actions.toString().contains("player:"+nativeCommand))throw new IllegalStateException("Wrong NPC command: "+id);
            for(String ai:List.of("gossip","outings","roam","sit","hawk"))
                if((Boolean)npc.getClass().getMethod("ai",String.class,boolean.class).invoke(npc,ai,true))throw new IllegalStateException("NPC movement enabled: "+id+"/"+ai);
            sender.sendMessage("NPC verified: "+id+" stationary; "+actions);cases++;
        }
        for(String permission:List.of("forging999.use","excellentjobs.jobs.command.menu")){
            var nativePerm=Bukkit.getPluginManager().getPermission(permission);
            sender.sendMessage("Native permission: "+permission+" default="+(nativePerm==null?"unregistered":nativePerm.getDefault()));
        }
        var questConfig=org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(new java.io.File("plugins/LivingNPC/characters/quests/character.yml"));
        if(!questConfig.getString("world", "").equals("spawn")||Math.abs(questConfig.getDouble("x")-225.675)>0.001||Math.abs(questConfig.getDouble("y")-81.0625)>0.001||Math.abs(questConfig.getDouble("z")-81.723)>0.001)throw new IllegalStateException("Quest NPC location mismatch");
        if(!questConfig.getString("skin.name", "").equals("Gandalf")||questConfig.getString("skin.signature", "").isBlank())throw new IllegalStateException("Quest-giver signed skin missing");
        Command quest=Bukkit.getCommandMap().getCommand("quest");
        sender.sendMessage("Quest native command="+quest.getName()+" aliases="+quest.getAliases()+" permission="+quest.getPermission()+" NPC=spawn,225.675,81.0625,81.723 skin=Gandalf");cases++;
        sender.sendMessage("NPC ACCESS AUDIT PASS: "+cases+" denied/allowed alias, namespaced-command and loaded NPC checks; trusted NPC performCommand path is unchanged.");
    }
    @Override public boolean onCommand(CommandSender sender,Command command,String label,String[] args){
        if(!sender.hasPermission("bms.fishing.admin"))return true;
        if(args.length>0&&args[0].equalsIgnoreCase("audit")){try{audit(sender);}catch(Exception e){sender.sendMessage("NPC ACCESS AUDIT FAILED: "+e);getLogger().log(java.util.logging.Level.SEVERE,"Access audit failed",e);}return true;}
        for(Gate gate:GATES)sender.sendMessage("NPC access: /"+gate.command()+" remotePermission="+gate.permission()+" registered="+(Bukkit.getCommandMap().getCommand(gate.command())!=null));
        return true;
    }
}
