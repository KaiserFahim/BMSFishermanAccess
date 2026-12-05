from pathlib import Path
import yaml,json,uuid,zipfile,subprocess
r=Path('quest_npc_20261129')
src=Path('forge_npc_titan_20261127/BMSFishermanAccess.java').read_text()
src=src.replace('new Gate("job",null,"bms.jobs.remote","Jobs"));','new Gate("job",null,"bms.jobs.remote","Jobs"),\n        new Gate("quest",null,"bms.quests.remote","Quests"));')
src=src.replace('fishing, forge and jobs require','fishing, forge, jobs and quests require')
src=src.replace('"/excellentjobs"))','"/excellentjobs","/quest","/quests","/q","/quests:quests"))')
src=src.replace('List.of("forge","jobs")','List.of("forge","jobs","quests")')
src=src.replace('String nativeCommand=id.equals("jobs")?"job":"forge";','String nativeCommand=id.equals("jobs")?"job":id.equals("quests")?"quest":"forge";')
needle='        for(String message:List.of("/fish stats","/fish help","/unknowncommand menu")){'
extra='''        for(String message:List.of("/QuEsT","/quest help","/quests menu","/quests:quests help","/q help")){
            if(gate(message)==null)throw new IllegalStateException("Quest alias unguarded: "+message);
            for(boolean remote:new boolean[]{false,true}){
                PlayerCommandPreprocessEvent event=new PlayerCommandPreprocessEvent(probe(remote),message);onCommand(event);
                if(event.isCancelled()==remote)throw new IllegalStateException("Quest access mismatch "+message);cases++;
            }
        }
'''
assert needle in src;src=src.replace(needle,extra+needle)
needle='        sender.sendMessage("NPC ACCESS AUDIT PASS:'
extra='''        var questConfig=org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(new java.io.File("plugins/LivingNPC/characters/quests/character.yml"));
        if(!questConfig.getString("world", "").equals("spawn")||Math.abs(questConfig.getDouble("x")-225.675)>0.001||Math.abs(questConfig.getDouble("y")-81.0625)>0.001||Math.abs(questConfig.getDouble("z")-81.723)>0.001)throw new IllegalStateException("Quest NPC location mismatch");
        if(!questConfig.getString("skin.name", "").equals("Gandalf")||questConfig.getString("skin.signature", "").isBlank())throw new IllegalStateException("Quest-giver signed skin missing");
        Command quest=Bukkit.getCommandMap().getCommand("quest");
        sender.sendMessage("Quest native command="+quest.getName()+" aliases="+quest.getAliases()+" permission="+quest.getPermission()+" NPC=spawn,225.675,81.0625,81.723 skin=Gandalf");cases++;
'''
assert needle in src;src=src.replace(needle,extra+needle)
(r/'BMSFishermanAccess.java').write_text(src)
with zipfile.ZipFile(r/'before/BMSFishermanAccess.jar') as z:plugin=yaml.safe_load(z.read('plugin.yml'))
plugin['version']='1.2.0';plugin['permissions']['bms.quests.remote']={'description':'Open the existing Quests menu remotely using player commands.','default':'op'}
plugin['softdepend']=list(dict.fromkeys(plugin.get('softdepend',[])+['ExcellentQuests','Quests']))
plugin['commands']['bmsfishermanaccess']['description']='Inspect NPC menu access and run integration checks.'
(r/'plugin.yml').write_text(yaml.safe_dump(plugin,sort_keys=False))
cp=';'.join(str(p.resolve()) for p in Path('fishing_minigame_20261126/test-server').rglob('*.jar'))
args=['-encoding','UTF-8','-cp',cp,'-d',str((r/'classes').resolve()),str((r/'BMSFishermanAccess.java').resolve())]
(r/'compile.args').write_text('\n'.join('"'+v.replace('\\','/')+'"' for v in args))
subprocess.run(['C:/Program Files/Java/jdk-25.0.2/bin/javac.exe','@'+str(r/'compile.args')],check=True)
with zipfile.ZipFile(r/'BMSFishermanAccess-1.2.0.jar','w',zipfile.ZIP_DEFLATED) as z:
 for p in (r/'classes').rglob('*.class'):z.write(p,p.relative_to(r/'classes').as_posix())
 z.writestr('plugin.yml',yaml.safe_dump(plugin,sort_keys=False))
npc=yaml.safe_load((r/'before/jobs.yml').read_text());npc.update(uuid=str(uuid.uuid4()),name='quests',display='<gradient:#FFE28A:#E9B85B><b>Quests</b></gradient>',world='spawn',x=225.675,y=81.0625,z=81.723,yaw=168.8,pitch=0.0)
npc['skin']=json.loads((r/'skins/Gandalf.json').read_text())
npc['tag']=[npc['display'],'<#8C7440>▸ <#D6BE8A>Click to open']
npc['actions']=['sound:block.note_block.pling:0.7:1.4','player:quest']
npc['ai']={key:False for key in ['gossip','outings','roam','sit','hawk']}
npc['barker']={'home':{key:npc[key] for key in ['x','y','z','yaw','pitch']}}
(r/'character.yml').write_text(yaml.safe_dump(npc,allow_unicode=True,sort_keys=False),encoding='utf8')
print('Built access v1.2.0 with quest alias checks and stationary quest-giver NPC.')
