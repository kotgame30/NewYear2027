package northatlas;

import java.util.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

final class QuestLedger extends SavedData{
    private static final String KEY="frostwar_quests_v1";
    private static final Factory<QuestLedger> FACTORY=new Factory<>(QuestLedger::new,QuestLedger::load);
    private final Map<UUID,Page> pages=new HashMap<>();
    static final class Page {
        final int[] phase=new int[QuestDef.ALL.length], marks=new int[QuestDef.ALL.length];
        final int[][] history=new int[Sites.values().length][0];
        int haulRoute, haulBaseline;
        boolean remember(int npc,int code){
            if(!validMessage(npc,code))return false;
            int[] before=history[npc];
            for(int old:before)if(old==code)return false;
            if(before.length>=32)return false;
            int[] after=Arrays.copyOf(before,before.length+1);after[before.length]=code;history[npc]=after;
            return true;
        }
        private static boolean validMessage(int npc,int code){
            if(npc<0||npc>=Sites.values().length)return false;
            if(code==1+npc||code==64+npc||(npc==5&&(code==70||code==71||code>=75&&code<=77)))return true;
            int q=(code-16-(code>=80?16:0))/4;
            return code>=16&&q<QuestDef.ALL.length&&QuestDef.ALL[q].npc()==npc;
        }
    }
    static QuestLedger of(ServerPlayer p){return p.serverLevel().getServer().overworld().getDataStorage().computeIfAbsent(FACTORY,KEY);}
    Page page(ServerPlayer p){return pages.computeIfAbsent(p.getUUID(),ignored->new Page());}
    static QuestLedger load(CompoundTag root,HolderLookup.Provider lookups){
        var db=new QuestLedger();
        for(Tag item:root.getList("players",Tag.TAG_COMPOUND)){
            var tag=(CompoundTag)item;if(!tag.hasUUID("id"))continue;
            var p=new Page();
            for(var key:List.of("phase","marks")){
                var input=tag.getIntArray(key);var target=key.equals("phase")?p.phase:p.marks;
                for(int i=0;i<Math.min(input.length,target.length);i++)target[i]=Math.clamp(input[i],0,key.equals("phase")?2:15);
            }
            for(int npc=0;npc<Sites.values().length;npc++)for(int code:tag.getIntArray("history"+npc))p.remember(npc,code);
            p.haulRoute=Math.clamp(tag.getInt("haulRoute"),0,3);p.haulBaseline=Math.max(0,tag.getInt("haulBaseline"));
            db.pages.put(tag.getUUID("id"),p);
        }
        return db;
    }
    @Override public CompoundTag save(CompoundTag root,HolderLookup.Provider lookups){
        var list=new ListTag();
        pages.forEach((key,p)->{
            var row=new CompoundTag();row.putUUID("id",key);row.putIntArray("phase",p.phase.clone());row.putIntArray("marks",p.marks.clone());
            for(int npc=0;npc<Sites.values().length;npc++)row.putIntArray("history"+npc,p.history[npc]);
            row.putInt("haulRoute",p.haulRoute);row.putInt("haulBaseline",p.haulBaseline);
            list.add(row);
        });
        root.put("players",list);return root;
    }
}
