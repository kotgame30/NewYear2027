package privateatlas;

import hunternif.mc.impl.atlas.core.AtlasData;
import hunternif.mc.impl.atlas.item.AtlasItem;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.network.PacketDistributor;
import static privateatlas.Folio.*;

/** A single revocable in-memory view. No disk cache and no cross-book lookup by native atlas number. */
@EventBusSubscriber(modid=PrivateAtlas.ID,value=Dist.CLIENT)
public final class FolioClient {
    private static final AtlasData EMPTY=new AtlasData();
    static FolioClient current;
    final UUID id;
    final ResourceLocation dim;
    final boolean sheet,away;
    final long session;
    final Layer page=new Layer();
    final PlanBookmarks bookmarks=new PlanBookmarks();
    BlockPos lastReadAt;
    final List<BlockPos> steps=new ArrayList<>(),faded=new ArrayList<>();
    // Side trips left behind by the return stack are ink, never directions.
    final LinkedHashSet<BlockPos> explored=new LinkedHashSet<>();
    private void rememberSteps(List<BlockPos> removed){
        for(var p:removed)explored.addLast(p);
        while(explored.size()>1536)explored.removeFirst();
    }
    String name,caution="";
    Expedition.Origin origin=Expedition.Origin.START;
    boolean archive,automatic,manual,back,clear,cut,preferSurface;
    long seq,view,preview;
    int slot=-1,missing,step,direction,remaining,version,adviceEnd;
    Route returning;
    Trail.Sign advice;
    Route path(){
        return returning!=null&&returning.id().equals(guide)?returning:page.content.routes.get(guide);
    }
    Trail following(){
        var r=path();
        return r!=null&&r.exact()&&!r.done()&&step>=0&&step<r.course().size()?r.course():null;
    }
    int heading(){return direction<0?-1:1;}
    boolean advising(){return advice!=null&&mc().player!=null&&mc().player.tickCount<adviceEnd;}
    UUID guide=NONE,savedPlan=NONE;
    final Map<UUID,Double> chosenScale=new HashMap<>();
    double atlasScale;
    Survey live;
    Layer proof;
    String proofTitle="";
    static final class Layer {
        final Page content=new Page();
        final AtlasData atlas=new AtlasData();
        final ReliefField heights=new ReliefField();
        int version;
        TerrainMesh view;
        void apply(CompoundTag t){
            var w=atlas.getWorldData(Minecraft.getInstance().level.dimension());
            ((ReliefWorldAccess)w).frostRelief(heights);
            ground(t).forEach((key,cell)->{
                content.land.put(key,cell);
                w.setTile(ChunkPos.getX(key),ChunkPos.getZ(key),cell.tile());
                heights.put(key,cell.height());
                if(view!=null)view.changed(key,cell);
            });
            version++;
        }
    }
    private FolioClient(long session,CompoundTag t){
        this.session=session;id=id(t,"id");dim=ResourceLocation.parse(t.getString("dim"));
        sheet=t.getBoolean("sheet");archive=t.getBoolean("archive");away=t.getBoolean("away");name=t.getString("name");
    }
    private static Minecraft mc(){return Minecraft.getInstance();}
    static boolean same(FolioClient view,ItemStack s){return view!=null&&view.id.equals(PrivateAtlas.key(s));}
    boolean present(){
        var m=mc();var p=m.player;
        if(p==null||m.level==null||!p.isAlive()||p.isSpectator()||!m.level.dimension().location().equals(dim))return false;
        if(same(this,p.getOffhandItem()))return true;
        for(var item:p.getInventory().items)if(same(this,item))return true;
        return false;
    }
    boolean valid(){
        var p=mc().player;
        return current==this&&view!=0&&present()&&(slot==40||slot==p.getInventory().selected)
            &&same(this,p.getInventory().getItem(slot));
    }
    public static boolean renderHeld(ItemStack item){
        return !(mc().screen instanceof FolioScreen)&&same(current,item)&&current.present();
    }
    static boolean held(){
        var p=mc().player;return p!=null&&(same(current,p.getMainHandItem())||same(current,p.getOffhandItem()));
    }
    /** Used only by the installed first-person renderer. */
    public static AtlasData data(int nativeId,Level world){
        var m=mc();var v=current;
        if(v!=null&&!v.sheet&&m.level==world&&v.present()){
            for(var item:List.of(m.player.getMainHandItem(),m.player.getOffhandItem()))
                if(same(v,item)&&AtlasItem.getAtlasID(item)==nativeId)return v.page.atlas;
        }
        return EMPTY;
    }
    Stop goal(){
        var pin=page.content.pins.get(guide);
        if(pin!=null)return new Stop(pin.x(),pin.z(),pin.title());
        var r=path();
        if(r==null||r.done())return null;
        if(r.exact())return following()!=null?r.course().stop(step):null;
        return r.sealed()?r.visible():step<r.total()&&step>=0?r.points().get(step):null;
    }
    /** The camera crosses a band before the landing packet arrives. Use the last
     * observed foothold for a short jump or step, never a remote or broken trail.
     * Only the band is borrowed. Both pointers still follow the player's actual X/Z. */
    BlockPos liveBand(LocalPlayer p){
        var pos=p.blockPosition();var here=Survey.band(pos);
        if(live==null||steps.isEmpty()||p.isInWater()||p.isInLava()||p.isPassenger()
            ||p.getAbilities().flying||p.onClimbable())return here;
        var last=steps.getLast();
        int dy=pos.getY()-last.getY();
        if(dy==0||Math.abs(dy)>2||last.distSqr(pos)>36)return here;
        int level=Survey.floor(last.getY());
        if(level==here.getY()||p.onGround()&&live.cells.containsKey(here)
            ||!live.cells.containsKey(Survey.band(last)))return here;
        return new BlockPos(pos.getX(),level,pos.getZ());
    }
    BlockPos next(){return back&&steps.size()>=2?steps.get(steps.size()-2):null;}
    void send(String op){send(op,new CompoundTag());}
    void send(String op,CompoundTag t){
        if(!valid())return;
        t.putLong("view",view);PacketDistributor.sendToServer(new FolioNet.Request(session,++seq,op,t));
    }
    void close(){
        if(view!=0){send("close");view=0;}proof=null;preview=0;
    }
    private static void forget(){
        var prev=current;current=null;
        if(prev!=null&&mc().screen instanceof FolioScreen ui&&ui.client==prev)mc().setScreen(null);
    }
    @SubscribeEvent public static void colors(net.neoforged.neoforge.client.event.RegisterColorHandlersEvent.Item e){
        e.register((stack,layer)->layer!=1?0xffffffff:switch(PrivateAtlas.wax(stack)){
            case PrivateAtlas.REGION -> 0xff4fedaf;
            case PrivateAtlas.PLAN -> 0xff60c7ff;
            case PrivateAtlas.PATH -> 0xffffc74a;
            case PrivateAtlas.SEAL -> 0xfffa5551;
            case PrivateAtlas.MARK -> 0xffd998ff;
            default -> 0xffde7848;
        },PrivateAtlas.SHEET.get());
    }
    @SubscribeEvent public static void hint(net.neoforged.neoforge.event.entity.player.ItemTooltipEvent e){
        var stack=e.getItemStack();var v=current;
        if(!PrivateAtlas.carrier(stack)&&!PrivateAtlas.blank(stack)){
            if(IntelSheet.isSheet(stack)||RegionSheet.isSheet(stack)||RouteSeals.isSheet(stack))
                e.getToolTip().add(net.minecraft.network.chat.Component.literal("Старый лист · нужна исходная версия мира и измерение").withStyle(net.minecraft.ChatFormatting.GOLD));
            return;
        }
        String label;
        if(PrivateAtlas.blank(stack))label="ПКМ · начать разведку или использовать для копии";
        else if(PrivateAtlas.sheet(stack))label=switch(PrivateAtlas.wax(stack)){
            case PrivateAtlas.SEAL -> "ПКМ · открыть текущую подсказку";
            case PrivateAtlas.PLAN -> "ПКМ · посмотреть ярусы или вклеить";
            case PrivateAtlas.REGION -> "ПКМ · осмотреть район или вклеить";
            case PrivateAtlas.PATH -> "ПКМ · прочитать путь или вклеить";
            default -> "ПКМ · прочитать или вклеить";
        };
        else if(!PrivateAtlas.tagged(stack))label="Старая книга · подготовь перенос страниц перед открытием";
        else if(same(v,stack))label=v.archive?"Архив · разведка приостановлена":"Активный атлас · разведка включена";
        else label="ПКМ · открыть эту книгу";
        e.getToolTip().add(net.minecraft.network.chat.Component.literal(label).withStyle(net.minecraft.ChatFormatting.GRAY));
    }
    @SubscribeEvent public static void out(ClientPlayerNetworkEvent.LoggingOut e){forget();}
    @SubscribeEvent public static void guideSlip(RenderGuiEvent.Post e){GuideSlip.render(e.getGuiGraphics());}
    @SubscribeEvent public static void tick(ClientTickEvent.Post e){
        var v=current;
        if(v==null)return;
        if(!v.present()){
            if(++v.missing>4||v.view!=0)forget();
        }else v.missing=0;
    }
    static void receive(FolioNet.Frame frame){
        var m=mc();var t=frame.data();String op=frame.op();
        if(m.player==null||m.level==null||t==null)return;
        if(op.equals("begin")){
            forget();current=new FolioClient(frame.session(),t);return;
        }
        var v=current;
        if(v==null||v.session!=frame.session())return;
        switch(op){
            case "revoke" -> {forget();return;}
            case "close" -> {
                v.view=0;v.proof=null;
                if(m.screen instanceof FolioScreen) m.setScreen(null);
                return;
            }
            case "open" -> {
                v.view=t.getLong("view");v.slot=t.getInt("slot");v.proof=null;
                if(v.valid()&&m.screen==null)m.setScreen(new FolioScreen(v));
                else v.close();
                return;
            }
            case "index" -> {
                v.page.content.index(t,true);v.name=t.getString("name");v.archive=t.getBoolean("archive");
                v.remaining=Math.max(0,t.getInt("n")-v.page.content.land.size());v.version++;
            }
            case "plan" -> {
                var s=Survey.read(t);v.page.content.plans.put(s.id,s);
                if(v.live!=null&&v.live.id.equals(s.id))v.live=s;
                v.version++;
            }
            case "streets" -> {v.page.content.streets.read(t);return;}
            case "journey" -> {if(!v.sheet)v.page.content.journal.read(t);return;}
            case "routePage" -> {var r=Route.read(t,true);v.page.content.routes.put(r.id(),r);v.version++;return;}
            case "return" -> {v.returning=Route.read(t,true);return;}
            case "advice" -> {
                v.advice=new Trail.Sign(t.getInt("kind"),t.getString("text"));
                v.adviceEnd=m.player.tickCount+105;return;
            }
            case "cover" -> {v.name=t.getString("name");v.archive=t.getBoolean("archive");return;}
            case "pinned" -> {
                var pin=Pin.read(t);v.page.content.pins.put(pin.id(),pin);v.version++;
            }
            case "routed","clue" -> {
                var r=Route.read(t,true);v.page.content.routes.put(r.id(),r);v.version++;
                if(op.equals("clue"))return;
            }
            case "erased" -> {
                var page=v.page.content;var key=id(t,"id");
                switch(t.getString("kind")){
                    case "pin" -> page.pins.remove(key);
                    case "route" -> page.routes.remove(key);
                    case "plan" -> {
                        page.plans.remove(key);v.bookmarks.forget(key);
                        page.pins.replaceAll((k,pin)->pin.plan().equals(key)?pin.identity(k,NONE):pin);
                    }
                }
                v.version++;
            }
            case "land" -> {v.page.apply(t);v.remaining=t.getInt("left");return;}
            case "focus" -> {
                v.guide=id(t,"id");v.step=t.getInt("step");v.direction=t.getInt("dir");
                if(v.returning!=null&&!v.guide.equals(v.returning.id()))v.returning=null;
            }
            case "live" -> {
                var previous=v.live;
                v.automatic=t.getBoolean("auto");v.manual=t.getBoolean("manual");v.back=t.getBoolean("back");
                v.clear=t.getBoolean("clear");v.cut=t.getBoolean("cut");v.caution=t.getString("warn");
                v.origin=Expedition.Origin.read(t.getString("origin"),v.cut);
                v.savedPlan=id(t,"saved");
                if(!v.automatic&&!v.manual)v.preferSurface=false;
                if(t.getBoolean("reset")){v.live=null;v.faded.clear();}
                if(t.contains("faded")){
                    var faded=t.getLongArray("faded");
                    if(faded.length>768){forget();return;}
                    v.faded.clear();for(long pos:faded)v.faded.add(BlockPos.of(pos));
                }
                if(t.contains("map")){
                    var row=t.getCompound("map");
                    if(v.live==null)v.live=Survey.read(row);else v.live.apply(row);
                    if(!v.live.cells.isEmpty()&&v.savedPlan.equals(v.live.id))v.page.content.plans.put(v.live.id,v.live);
                }
                if(t.contains("steps")){
                    int drop=t.getInt("drop"),keep=t.getInt("keep");
                    var tail=t.getLongArray("steps");
                    if(drop<0||drop>v.steps.size()||keep<0||keep>v.steps.size()-drop||keep+tail.length>768){
                        forget();return;
                    }
                    if(drop>0){
                        v.rememberSteps(v.steps.subList(0,drop));
                        v.steps.subList(0,drop).clear();
                    }
                    if(keep>0&&keep<v.steps.size())v.rememberSteps(v.steps.subList(keep,v.steps.size()));
                    v.steps.subList(keep,v.steps.size()).clear();
                    for(long pos:tail)v.steps.add(BlockPos.of(pos));
                }
                boolean replaced=previous!=null&&(v.live==null||!previous.id.equals(v.live.id));
                if(replaced){
                    v.explored.clear();
                }
                if(m.screen instanceof FolioScreen ui&&ui.client==v&&v.valid())ui.surveyUpdated(replaced);
                v.version++;return;
            }
            case "proof" -> {
                if(!v.valid()||!(m.screen instanceof FolioScreen ui)||!ui.preparing||ui.ticket!=t.getLong("request"))return;
                v.proof=new Layer();v.preview=t.getLong("nonce");v.proofTitle=t.getString("name");v.proof.content.index(t,true);return;
            }
            case "proofStreets" -> {if(v.proof!=null)v.proof.content.streets.read(t);return;}
            case "proofLand" -> {if(v.proof!=null)v.proof.apply(t);return;}
            case "proofPlan" -> {if(v.proof!=null){var s=Survey.read(t);v.proof.content.plans.put(s.id,s);}return;}
        }
        if(m.screen instanceof FolioScreen ui&&ui.client==v&&v.valid())ui.response(op,t);
    }
}
