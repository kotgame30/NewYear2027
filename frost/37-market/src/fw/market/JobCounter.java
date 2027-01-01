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
            form.addProperty("phase",phase);form.addProperty("steps",steps);form.addProperty("points",points(PATROL));
            if(phase==0||phase==2)u.primary(79,158,242,28,phase==0?"Пойти в обход":"Передать журнал",()->{
                if(!Market.near(p,actor)||ShopRole.identify(actor)==null)return;
                try{
                    LINK.choose.invoke(null,p,LINK.packet.newInstance(MINER,actor.getId(),PATROL,phase==0?0:1));
                    show(p,actor,tab);
                }catch(ReflectiveOperationException e){unavailable(p,actor,tab);}
            });
            else if(phase==3)u.primary(79,158,242,28,"Новые поручения",()->letters(p,actor,tab));
            u.button(29,201,168,24,"К Бобру",()->Shops.browse(p,actor,ShopRole.identify(actor),tab,0,"",false));
            u.button(202,201,168,24,"Три штольни",()->Seam.map(p,actor,tab));
            u.show(p);
        }catch(ReflectiveOperationException e){unavailable(p,actor,tab);}
    }
    // Each slip enters a real native session at this NPC. No progress, cost,
    // rewards or quest ownership live in FrostMarket, only the presentation.
    private static final String[] STATIONS={"grinch","yeti","crow","walrus","beaver","sable"};
    private static final int[][] QUESTS={{0,1},{2,10,12},{3,4},{5,6},{7,11,13},{8,9}};
    static final int COUNT=14;
    // Read the native R13 definition at runtime; fallback strings only for the old 10-task pack.
    private static Object definition(int q){try{
        var c=Class.forName("northatlas.QuestDef");var f=c.getDeclaredField("ALL");f.setAccessible(true);
        Object[] all=(Object[])f.get(null);return q>=0&&q<all.length?all[q]:null;
    }catch(ReflectiveOperationException|LinkageError|RuntimeException e){return null;}}
    private static Object descriptor(int q,String name){Object d=definition(q);if(d==null)return null;try{var m=d.getClass().getDeclaredMethod(name);m.setAccessible(true);return m.invoke(d);}catch(ReflectiveOperationException|RuntimeException e){return null;}}
    static String reward(int q){Object x=descriptor(q,"reward");return x instanceof String s?s:"";}
    static int points(int q){Object x=descriptor(q,"points");return x instanceof Integer i?i:0;}
    static String prerequisite(int q){Object x=descriptor(q,"requires");if(x instanceof Integer i&&i>=0){Object n=descriptor(i,"name");return n instanceof String s?s:"";}return "";}
    static boolean supported(ServerPlayer p,int q){return stage(p,q)>=0;}
    private static final String[] PAPERS={"Чужая почта","На две персоны","Первый пар","На просвет","Три блеска",
        "В полоску","Усатая перепись","Обходчик","Выдержит?","По швам","Хвойный пар","Свет в штольне","Чай для путника","Подпорки"};
    private static final String[] START={"Искать посылки","Накрыть на двоих","Подкинуть дров","Проверить цену","Собрать коллекцию",
        "Занять лунку","Спорим на три вида?","Пойти в обход","Проверить строчку","Выбрать вылазку","За саженцем","Подвесить свет","Собрать чай","Для подпорок"};
    private static final String[] FINISH={"Сверить находки","Подать рыбу с хлебом","Отчитаться за пар","Забрать трубу","Отдать три блеска",
        "Забрать удочку","Назвать три вида","Передать журнал","Показать слабое место","Предъявить рюкзак","Отдать саженец и снежок","Передать фонарь и цепь","Отдать ягоды и бутылку","Передать забор и медь"};
    private static final Method MARKS=quest();
    private static Method quest(){
        try{
            var m=Class.forName("northatlas.QuestSystem").getDeclaredMethod("marks",ServerPlayer.class,int.class);
            m.setAccessible(true);return m;
        }catch(ReflectiveOperationException|LinkageError|RuntimeException absent){return null;}
    }
    static int marks(ServerPlayer p,int q){
        if(MARKS!=null)try{return ((Integer)MARKS.invoke(null,p,q));}
        catch(ReflectiveOperationException|RuntimeException ignored){}
        return -1;
    }
    static int steps(ServerPlayer p,int q){
        if(LINK!=null)try{return LINK.number(p,q,LINK.steps);}catch(ReflectiveOperationException ignored){}
        return -1;
    }
    static String sender(int q){
        for(int i=0;i<QUESTS.length;i++)for(int id:QUESTS[i])if(q==id)return STATIONS[i];
        throw new IllegalArgumentException();
    }
    static String title(int q){return PAPERS[q];}
    static int outing(ServerPlayer p){
        if(LINK!=null)try{return route(p);}catch(ReflectiveOperationException ignored){}
        return -1;
    }
    static int stage(ServerPlayer p,int q){
        if(LINK!=null)try{return LINK.number(p,q,LINK.state);}catch(ReflectiveOperationException ignored){}
        return -1;
    }
    static boolean lighting(ServerPlayer p){int phase=stage(p,2);return phase==1||phase<0;}
    static void letters(ServerPlayer p,Entity actor,int tab){
        var role=ShopRole.identify(actor);
        if(role==null||!Market.near(p,actor))return;
        if(actor.getUUID().equals(SitePlan.COUNTER)){
            var keeper=p.serverLevel().getEntity(role.uuid);
            if(keeper!=null&&ShopRole.identify(keeper)==role&&Market.near(p,keeper))letters(p,keeper,tab);
            else RavenPress.open(p,actor,tab,"Коллекцию принимает сам Ворон.");
            return;
        }
        int n=java.util.List.of(STATIONS).indexOf(role.face);
        if(n<0)return;
        if(!SiteBook.visible(role.face)||LINK==null||!Resident.session(p,actor,role)){
            Shops.browse(p,actor,role,tab,0,"Подойди ближе. Отпусти приседание.",true);return;
        }
        int q=QUESTS[n][0];
        for(int id:QUESTS[n])if(supported(p,id)&&stage(p,id)!=3&&stage(p,id)!=4){q=id;break;}
        for(int id:QUESTS[n])if(stage(p,id)==2){q=id;break;}
        slip(p,actor,role,n,tab,q,"");
    }
    private static int route(ServerPlayer p)throws ReflectiveOperationException{
        var state=((Map<?,?>)LINK.sent.get(null)).get(p);
        if(state==null)return -1;
        var method=state.getClass().getDeclaredMethod("haulRoute");
        method.setAccessible(true);return (int)method.invoke(state);
    }
    private static void hands(ServerPlayer p,Entity actor,ShopRole role,int tab,int q,int marks,String message)
        throws ReflectiveOperationException{
        boolean seam=q==8;
        int choice=seam?0:route(p);
        if(choice<0||choice>3)throw new ReflectiveOperationException();
        var u=new Page("sable",seam?"Проверка на разрыв":"По швам",message);
        u.skin("fitter");var form=u.form();form.addProperty("mode",seam?"seam":"route");
        form.addProperty("choice",choice);form.addProperty("step",marks);
        var pack=Outfit.worn(p);
        if(pack.isEmpty()&&Cash.backpack(p.getMainHandItem()))pack=p.getMainHandItem();
        var dye=pack.get(net.minecraft.core.component.DataComponents.DYED_COLOR);
        form.addProperty("old",dye==null?-1:dye.rgb()&0xffffff);
        String[] parts=seam?new String[]{"Дно","Карман","Крепление лямки"}:new String[]{"Спуск в шахту","Рыбный день","Лаки-блоки"};
        // Auxiliary choices are not quests. The native action has a 1..3 argument.
        if(choice==0)for(int i=1;i<=3;i++){
            int n=i;
            u.button(233,54+(3-i)*42,146,29,parts[i-1],()->{
                if(ShopRole.identify(actor)!=role||!Resident.session(p,actor,role)){Page.close(p);return;}
                try{
                    if(stage(p,q)==1&&(seam||route(p)==0)){
                        LINK.choose.invoke(null,p,LINK.packet.newInstance(5,actor.getId(),n,seam?6:7));
                    }
                    boolean wrong=seam&&stage(p,q)==1;
                    MarketEvents.cue(p,"sable",wrong?"doubt":"accept");
                    String label=!wrong?"":n==1?"Дно держит двойная кожа.":"В кармане только иголки.";
                    slip(p,actor,role,5,tab,q,label);
                }catch(ReflectiveOperationException unavailable){Page.close(p);}
            });
        }
        u.button(20,201,158,24,"К прилавку",()->Shops.browse(p,actor,role,tab,0,"",false));
        u.button(194,201,185,24,seam?"Проверить в дороге":"Испытать шов",()->slip(p,actor,role,5,tab,seam?9:8,""));
        u.show(p);
    }
    private static void slip(ServerPlayer p,Entity actor,ShopRole role,int n,int tab,int q,String error){
        if(!Market.near(p,actor)||ShopRole.identify(actor)!=role||!SiteBook.visible(role.face))return;
        try{
            int phase=LINK.number(p,q,LINK.state),marks=LINK.number(p,q,LINK.steps);
            if(phase<0||phase>4||marks<0)throw new ReflectiveOperationException();
            if(n==5&&phase==1){hands(p,actor,role,tab,q,marks,error);return;}
            var u=new Page(role.face,PAPERS[q],error);u.skin("stationery");
            PocketLetters.describe(p,q,marks,phase,u.form());
            if(phase==0||phase==2)u.primary(171,152,196,26,phase==0?START[q]:FINISH[q],()->{
                if(ShopRole.identify(actor)!=role||!Resident.session(p,actor,role)){Page.close(p);return;}
                try{
                    int now=stage(p,q);
                    if(now==phase)LINK.choose.invoke(null,p,LINK.packet.newInstance(n,actor.getId(),q,phase==0?0:1));
                    boolean changed=stage(p,q)!=phase;
                    MarketEvents.cue(p,role.face,!changed?"denied":phase==0?"accept":"completed");
                    slip(p,actor,role,n,tab,q,changed?"":phase==2?"Нужны место и припасы":"Пока не вышло");
                }catch(ReflectiveOperationException e){Page.close(p);}
            });
            else if(phase==1||phase==4||q==9){
                String label=switch(n){
                    case 0->"К свёрткам";
                    case 1->"К печке";
                    case 2->"К столу Ворона";
                    case 3->"На пристань";
                    case 5->"К портному";
                    default->"К подъёмнику";
                };
                u.button(171,152,196,26,label,()->{
                    if(n==0)Ribbon.counter(p,actor,tab,"");else Resident.service(p,actor,role,tab);
                });
            }
            int[] options=java.util.Arrays.stream(QUESTS[n]).filter(id->supported(p,id)).toArray();
            if(options.length>1){
                int at=0;for(int i=0;i<options.length;i++)if(options[i]==q){at=i;break;}
                int other=options[(at+1)%options.length];
                u.button(26,202,157,24,"Письмо · "+PAPERS[other],()->slip(p,actor,role,n,tab,other,""));
            }
            u.button(209,202,164,24,"К прилавку",()->Shops.browse(p,actor,role,tab,0,"",false));
            u.show(p);
        }catch(ReflectiveOperationException e){
            Shops.browse(p,actor,role,tab,0,"Хозяин занят. Загляни позже.",true);
        }
    }
}
