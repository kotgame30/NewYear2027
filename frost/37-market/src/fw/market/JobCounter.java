package fw.market;

import java.lang.reflect.*;
import java.util.Map;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/**
 * Counter-side presentation of an existing task. The regular conversation
 * opens the session. Only the original Choose handler can progress it. Even
 * an old character returning mid-task uses the original marks and receipt.
 */
final class JobCounter {
    private static final int PATROL=7,MINER=4;
    private record Session(Constructor<?> packet,Method choose,Field sent,Method state,Method steps){
        static Session link(){
            try{
                var system=Class.forName("northatlas.QuestSystem");
                var action=Class.forName("northatlas.QuestPackets$Choose");
                var state=Class.forName("northatlas.QuestPackets$State");
                var kit=new Session(action.getDeclaredConstructor(int.class,int.class,int.class,int.class),
                    system.getDeclaredMethod("choose",ServerPlayer.class,action),system.getDeclaredField("SENT"),
                    state.getDeclaredMethod("states"),state.getDeclaredMethod("progress"));
                for(AccessibleObject o:new AccessibleObject[]{kit.packet,kit.choose,kit.sent,kit.state,kit.steps})o.setAccessible(true);
                return kit;
            }catch(ReflectiveOperationException|LinkageError|RuntimeException missing){
                System.err.println("[FrostMarket] Conversation API unavailable.");return null;
            }
        }
        int number(ServerPlayer p,int q,Method method)throws ReflectiveOperationException{
            Object last=((Map<?,?>)sent.get(null)).get(p);
            if(last==null)return -1;
            var values=(int[])method.invoke(last);
            return q<values.length?values[q]:-1;
        }
    }
    private static final Session LINK=Session.link();
    private JobCounter(){}
    static void survey(ServerPlayer p,Entity actor,int tab){
        if(!(actor instanceof groundwork.BeaverMiner)||ShopRole.identify(actor)==null||!Market.near(p,actor)||!SiteBook.visible("beaver"))return;
        if(LINK==null||!Resident.session(p,actor,ShopRole.identify(actor))){
            unavailable(p,actor,tab);return;
        }
        show(p,actor,tab);
    }
    private static void unavailable(ServerPlayer p,Entity actor,int tab){
        Shops.browse(p,actor,ShopRole.identify(actor),tab,0,"Отпусти приседание и подойди к Бобру с пустой рукой.",true);
    }
    private static void show(ServerPlayer p,Entity actor,int tab){
        if(!Market.near(p,actor))return;
        try{
            int phase=LINK.number(p,PATROL,LINK.state);
            int steps=LINK.number(p,PATROL,LINK.steps);
            if(phase<0||phase>3||steps<0){unavailable(p,actor,tab);return;}
            var u=new Page("beaver","Обходчик","Знак проходчика");u.skin("winch");
            var form=u.form();form.addProperty("mode","rounds");
            form.addProperty("phase",phase);form.addProperty("steps",steps);
            if(phase==0||phase==2)u.primary(79,158,242,28,phase==0?"Пойти в обход":"Передать журнал",()->{
                if(!Market.near(p,actor)||ShopRole.identify(actor)==null)return;
                try{
                    LINK.choose.invoke(null,p,LINK.packet.newInstance(MINER,actor.getId(),PATROL,phase==0?0:1));
                    show(p,actor,tab);
                }catch(ReflectiveOperationException e){unavailable(p,actor,tab);}
            });
            else if(phase==3)u.primary(79,158,242,28,"Проверить породу",()->Seam.map(p,actor,tab));
            u.button(29,201,168,24,"К Бобру",()->Shops.browse(p,actor,ShopRole.identify(actor),tab,0,"",false));
            u.button(202,201,168,24,"Три штольни",()->Seam.map(p,actor,tab));
            u.show(p);
        }catch(ReflectiveOperationException e){unavailable(p,actor,tab);}
    }
}
