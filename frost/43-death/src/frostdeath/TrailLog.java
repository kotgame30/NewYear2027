package frostdeath;

import java.util.*;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** Local QA only. No chat, inventory contents, physical positions or private notes. */
final class TrailLog {
    private static boolean enabled(){return Boolean.getBoolean("frost.death.range.play")||Boolean.getBoolean("local.trace");}
    static void event(MinecraftServer s,String reason){
        if(enabled())System.out.println("[Белый след] tick="+s.getTickCount()+" "+reason);
    }
    static void death(ServerPlayer p,Lot lot,Incident hit){
        if(!enabled())return;
        event(p.server,"death="+lot.id+" owner="+p.getUUID()+" cause="+hit.reason()+" victor="+hit.victor()+" stacks="+lot.stacks());
    }
    static void committed(Ledger store,Lot old,Lot next,ServerPlayer recipient){
        if(!enabled())return;
        String reason;
        var events=next.policy.getList("route",Tag.TAG_COMPOUND);
        int n=old==null?0:old.policy.getList("route",Tag.TAG_COMPOUND).size();
        if(events.size()>n)reason=events.getCompound(events.size()-1).getString("event");
        else if(old==null)reason="created";
        else if(next.empty())reason=next.policy.contains("training_owner")?"training_owner_collected":"owner_last";
        else if(!next.place.equals(old.place))reason="relocated";
        else if(recipient!=null)reason="partial";
        else reason="metadata";
        String lamp=old!=null&&store.shows(old)&&!store.shows(next)?"retired":
            store.shows(next)?old==null||!store.shows(old)?"lit":"kept":"off";
        event(store.server,"lot="+next.id+" v="+next.revision+" owner="+next.owner+
            " holder="+(next.policy.hasUUID("holder")?next.policy.getUUID("holder"):"-")+
            " stage="+Dispatch.phase(next)+" lamp="+lamp+" expires="+Dispatch.until(next)+
            " stacks="+next.stacks()+" reason="+reason+" retired="+next.empty());
    }
}
