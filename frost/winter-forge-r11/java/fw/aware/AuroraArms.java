package fw.aware;

import net.minecraft.client.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.*;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import java.util.*;
import static fw.aware.NorthArms.*;
import static fw.aware.Signatures.*;

@EventBusSubscriber(modid="frosteye",value=Dist.CLIENT)
public final class AuroraArms {
    static final KeyMapping key=new KeyMapping("key.frosteye.signature",44,"key.categories.winterforge");
    static final String[] DISH={"","Кровь","Порыв","Жар","Сила"};
    static final int[] MAX={0,3,0,1,0,3,100,2,3,3,3,6,1,3,2,0,3,3,3,3,5,40};
    static long ticks;
    record Run(ForgeWire.Display value,long since){}
    record Cue(ForgeWire.Scene fx,long since){}
    static final Map<Long,Run> states=new HashMap<>();
    static final List<Cue> cues=new ArrayList<>();
    static Object world;
    static String label(){
        String s=key.saveString();
        if(s.equals("key.keyboard.comma"))return "Б / ,";
        if(s.equals("key.keyboard.left.alt"))return "L-Alt";
        return s.startsWith("key.keyboard.")&&s.length()==14?s.substring(13).toUpperCase(Locale.ROOT):key.getTranslatedKeyMessage().getString();
    }
    static String bind(String s){return s.replace("G","["+label()+"]");}
    static long tag(int actor,int i){return (long)actor<<8|primary(i);}
    static void scene(ForgeWire.Scene m){
        if(m.weapon()<1||m.weapon()>21||m.ticks()<0||m.ticks()>1200)return;
        if(m.act()==END&&m.weapon()==15)cues.removeIf(c->c.fx.actor()==m.actor()&&c.fx.weapon()==15&&c.fx.act()==FIELD_FX&&c.fx.variant()==m.variant());
        if(m.act()==END&&m.weapon()==17)cues.removeIf(c->c.fx.actor()==m.actor()&&c.fx.weapon()==17&&c.fx.act()==CAST);
        if(m.weapon()==21&&(m.act()==END||m.act()==FIELD_FX))cues.removeIf(c->c.fx.actor()==m.actor()&&c.fx.weapon()==21&&c.fx.act()==FIELD_FX);
        if(m.weapon()==21&&(m.act()==TRAIL||m.act()==TRACE))cues.removeIf(c->c.fx.actor()==m.actor()&&c.fx.weapon()==21&&c.fx.act()==TRAIL);
        if(cues.size()>=180)cues.removeFirst();cues.add(new Cue(m,ticks));
    }
    static void display(ForgeWire.Display m){
        if(m.weapon()<1||m.weapon()>21)return;
        var prev=states.put(tag(m.actor(),m.weapon()),new Run(m,ticks));
        if(m.weapon()==16&&(prev!=null?prev.value.value():0)!=m.value()){
            var l=Minecraft.getInstance().level;
            if(l!=null&&l.getEntity(m.actor()) instanceof net.minecraft.world.entity.player.Player p){
                scene(new ForgeWire.Scene(m.actor(),-1,16,ALTER,m.value(),16,p.position(),p.getEyePosition()));
            }
        }
    }
    static ForgeWire.Display status(int id,int i){
        var run=states.get(tag(id,i));return run!=null?run.value:null;
    }
    static float gesture(int id,int i){
        for(int k=cues.size()-1;k>=0;k--){
            var c=cues.get(k);var f=c.fx;
            if(f.actor()!=id||f.weapon()!=i||f.act()==FIELD_FX||i==21&&f.act()==TRAIL||f.act()<3)continue;
            double v=(ticks-c.since+Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false))/Math.min(f.ticks(),16.);
            if(v>=0&&v<1)return (float)Math.sin(v*Math.PI)*(f.act()==IMPACT?.38f:1f);
        }return 0;
    }
    static float kick(ItemStack stack){
        var self=Minecraft.getInstance().player;
        if(self==null||id(stack)!=2||SteelShot.mode(stack)!=3)return 1;
        var d=status(self.getId(),2);return d!=null&&d.value()>0?.63f:1f;
    }
    @SubscribeEvent public static void register(RegisterKeyMappingsEvent event){event.register(key);}
    @SubscribeEvent public static void exit(ClientPlayerNetworkEvent.LoggingOut event){world=null;states.clear();cues.clear();}
    static int choose(Minecraft mc){
        var p=mc.player;
        if(p==null)return 0;
        if(p.isUsingItem()&&gate(p.getUseItem()))return 5;
        int i=id(p.getMainHandItem());
        return i==0&&gate(p.getOffhandItem())?5:primary(i);
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post e){
        Minecraft mc=Minecraft.getInstance();
        if(world!=mc.level){world=mc.level;states.clear();cues.clear();ticks=0;}
        if(!mc.isPaused())ticks++;
        cues.removeIf(c->ticks-c.since>=c.fx.ticks());
        if(ticks%30==0)states.values().removeIf(x->ticks-x.since>110);
        while(key.consumeClick())if(mc.screen==null&&mc.player!=null&&mc.player.isAlive()&&!mc.player.isSpectator()){
            int i=choose(mc);if(i>0)ForgeWire.Request.send(5,i,0);
        }
    }
    static boolean active(int i,int n,int v,boolean awake){
        return switch(i){
            case 1->n>=3;case 2,14->true;case 3->n>0&&awake;case 4->(v&15)==2||v>>4==2;
            case 5,9,13,19->n>=3;case 6->n>=100;case 7,8->n>0&&awake;case 10->v>0&&awake;
            case 12,18->n>0;case 15->true;case 16->n!=0&&v>0;case 17->n>=3||v>0;
            default->false;
        };
    }
    static String hint(int i,int n,int v,int cd,int left,boolean plus){
        return switch(i){
            case 1->n>=3?"Переливание":"Колба";
            case 2->v==3&&n>0?"Компенсация":setting(v);
            case 3->n>0?"Тишина":"Прерви чары";
            case 4->v==0?"Выпей зелье":DISH[Math.clamp(v&15,0,4)]+(v>15?" + "+DISH[Math.clamp(v>>4,0,4)]:"");
            case 5->n>=3?"Таран":"Блок";
            case 6->n==100?"Разлом":"Ярость";
            case 7->n>0?"Погоня":"Взять след";
            case 8->"Огонь";
            case 9->"Искры";
            case 10->left>0?"Перегрев":(n>=3?"Волна":"Жар")+" "+v+"%";
            case 11->v==1?"Полдень":"Полночь";
            case 12->n>0?"Подмена":"Маскировка";
            case 13->n<3?"Письмена":switch(Integer.bitCount(v&7)){case 0->"Прокол";case 1->"Три реза";case 2->"Взрыв";default->"Волна";};
            case 14->"Оправа";
            case 15->n>0?"Расколоть":"Пики";
            case 16->switch(n){case 1->"Волк";case 2->"Ворон";case 3->"Медведь";default->"Призови духа";};
            case 17->v>0?"Взрыв":"Солнце";
            case 18->"Души";
            case 19->"Перья";
            case 20->n==5?"Залп готов":"Звёзды";
            case 21->v>0?"Осколок":n>=40?"Цель взята":"Отметина";
            default->"";
        };
    }
    @SubscribeEvent public static void hud(RenderGuiEvent.Post event){
        var mc=Minecraft.getInstance();int i=choose(mc);
        if(i==0||mc.screen!=null||mc.options.hideGui||mc.player.isSpectator()||!mc.player.isAlive())return;
        var g=event.getGuiGraphics();var p=mc.player;var run=states.get(tag(p.getId(),i));if(run==null)return;
        var data=run.value;int n=data.value(),v=data.extra(),max=MAX[i],time=(int)(ticks-run.since);
        boolean plus=(data.flags()&1)!=0;
        int cd=Math.max(0,data.waitTicks()-time),left=Math.max(0,data.side()-time);
        if((i==15&&n>0||i==17&&v>0))cd=0;
        if(i==14){
            var info=info(p.getMainHandItem());n=(info.getInt("stone0")>0?1:0)+(info.getInt("stone1")>0?1:0);
            v=info.getInt("stone0")+16*info.getInt("stone1");
        }
        String text=hint(i,n,v,cd,left,plus);
        if(i==16)n=v;
        var color=plan(i).color();
        boolean ready=active(i,data.value(),v,plus)&&cd<=0;
        if(i==16&&left>0){ready=false;cd=left;}
        if(ready)text="["+label()+"] "+text;
        if(cd>0)text+="  "+(cd+19)/20+"с";
        else if(left>0&&i!=9&&i!=11)text+="  "+(left+19)/20+"с";
        int w=Math.max(64,mc.font.width(text)+12),h=max<=0?14:21;
        int x=7,y=g.guiHeight()-h-8;
        if(g.guiWidth()/2-100<x+w)y=g.guiHeight()-h-69;
        int hi=0xff000000|color;
        g.fill(x,y,x+w,y+h,0xc80a101e);
        g.fill(x,y,x+2,y+h,plus?0xffffd383:hi);
        g.drawString(mc.font,text,x+6,y+3,ready?hi:0xffe6eef7,false);
        if(max<=0)return;
        if(max>10){
            g.fill(x+6,y+14,x+w-5,y+17,0xff3d4c61);
            if(n>0)g.fill(x+6,y+14,x+6+(w-11)*n/max,y+17,hi);
        }else for(int j=0;j<max;j++){
            int u=x+6+(w-10)*j/max;
            int k=i==13?((v>>j&1)==1?0xff72baff:0xffffdeb6):i==14?0xff000000|IronDance.stoneTint((v>>(4*j))&15):hi;
            g.fill(u,y+14,x+6+(w-10)*(j+1)/max-1,y+17,j<n?k:0xff3d4c61);
        }
    }
}
