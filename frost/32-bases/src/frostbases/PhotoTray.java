package frostbases;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import static frostbases.EquipmentSeries.Signal.*;

/** One sheet in a physical monitor. A blank is reserved on the server,
 * exposed on a new local sensor edge, then redeemed in exactly one place.
 * There is no client image, album or queue of missed calls. */
final class PhotoTray {
    private final Station desk;
    private boolean blank;
    private long lastPrint=Long.MIN_VALUE;
    // The operator of this one-slot roller is the only witness. Never
    // broadcast that a scene was recorded or that someone has paper.
    void issued(ServerPlayer p,boolean last,boolean automatic){
        long now=desk.level().getGameTime();
        boolean recent=lastPrint!=Long.MIN_VALUE && now-lastPrint<=2400;
        lastPrint=now;
        if(desk.n.series()==EquipmentSeries.PHINEAS){
            if(!recent || last)WorkshopBeat.tell(desk.n,p,recent?WorkshopBeat.Moment.SHEET:WorkshopBeat.Moment.PAPER);
        }else if(!automatic && recent)
            WorkshopBeat.tell(desk.n,p,WorkshopBeat.Moment.AGAIN);
    }
    private UUID lens,print;
    private long armedAt=-1,until;
    private UUID pulling;
    private Vec3 stance;
    private long began,last;
    private String notice="";
    private long noticeEnd;
    PhotoTray(Station desk){this.desk=desk;}

    int dial(){return print==null?0:1<<22;}
    void save(CompoundTag t){
        if(print!=null)t.putUUID("trayPhoto",print);
        else if(blank)t.putBoolean("trayPaper",true);
    }
    void load(CompoundTag t){
        print=t.hasUUID("trayPhoto")?t.getUUID("trayPhoto"):null;
        blank=print==null && t.getBoolean("trayPaper");
        lens=pulling=null;
        armedAt=-1;until=noticeEnd=0;
        // A restart never manufactures a click or replays a pending call.
        // An unexposed physical sheet can be recovered by the owner.
    }
    void read(CompoundTag t){
        t.putBoolean("trayFull",blank || print!=null);
        // Leave the caption free for normal print, paper and
        // live-view guidance when nothing is happening in the tray.
        if(!blank && print==null && noticeEnd<=desk.clock())return;
        t.putString("trayHint",print!=null?"В лотке снимок · забери лист":
            lens!=null?"Жду тревогу · осталось "+((until-desk.clock()+19)/20)+" с":
            noticeEnd>desk.clock()?notice:"Чистый лист в лотке · забери его");
    }
    private void note(String reason){
        notice=reason;
        noticeEnd=desk.clock()+160;
    }
    void stop(){
        pulling=null;
        if(lens!=null){
            lens=null;
            if(desk.n.getLevel()!=null && desk.service()!=null)note("Связь прервалась · верни чистый лист");
        }
    }
    boolean empty(){return !blank && print==null;}
    boolean ready(Station camera){
        if(camera==null || desk.n.grid==null || !desk.n.grid.current() || !desk.n.active || !desk.live ||
            desk.jam || !desk.n.livePort() || desk.group==null || !camera.type.camera() || !camera.n.active ||
            camera.n.grid!=desk.n.grid || !camera.live || camera.jam || !camera.n.livePort() ||
            !desk.linked(camera) || desk.service().reserved(camera.at) || desk.service().reserved(desk.at))return false;
        for(var detector:desk.group.detectors)
            if(detector.live && !detector.jam && !detector.fault() && SignalLine.paired(detector,camera))return true;
        return false;
    }
    private boolean notReady(ServerPlayer p,String text){
        // The action bar can sit behind the monitor. Mirror the
        // refusal briefly on its private faceplate.
        note(text);desk.hint(p,text);return false;
    }
    boolean arm(ServerPlayer p,Station camera){
        if(blank || print!=null || !desk.owner(p) || !p.containerMenu.getCarried().isEmpty())return false;
        if(p.isCreative())return notReady(p,"В этом режиме автокадр недоступен");
        if(!ready(camera)){
            return notReady(p,"Датчику и камере нужны общая линия и имя");
        }
        int slot=InventoryPaper.find(p.getInventory());
        if(slot<0)return notReady(p,"Положи чистый лист в рюкзак для автокадра");
        var space=Impressions.room(desk.level(),p.getUUID(),desk.clock());
        if(!space.ready())return notReady(p,space.label());
        p.getInventory().getItem(slot).shrink(1);
        p.getInventory().setChanged();
        blank=true;noticeEnd=0;
        lens=camera.serial;
        armedAt=desk.level().getGameTime();
        until=desk.service().store.until(Rules.SHORT.get()*1200L);
        desk.n.persist();desk.n.sound(CONTACT);
        WorkshopBeat.tell(desk.n,p,WorkshopBeat.Moment.LOADED);
        desk.hint(p,"Лист в лотке · один новый вызов выбранной камеры");
        return true;
    }
    private void cancel(String reason){
        lens=null;
        note(reason);
        desk.n.sound(CONTACT);
    }
    private void expose(Station camera,ServerPlayer master,long time){
        var grid=desk.n.grid;
        var lease=new WatchFeed();
        if(!grid.allowFrame(master,time,lease)){cancel("Линия занята · чистый лист в лотке");return;}
        long start=System.nanoTime();
        try{
            var optics=new Optics(camera);
            byte[] flat=optics.expose(Impressions.WIDTH);
            if(optics.covered() || !blank || lens==null || !lens.equals(camera.serial) ||
                camera.calledAt!=time || !ready(camera)){
                cancel("Обзор прервался · чистый лист в лотке");return;
            }
            UUID id=Impressions.exposeTray(desk,flat);
            if(id==null){cancel("Кассета занята · чистый лист в лотке");return;}
            print=id;
            lens=null;blank=false;
            camera.testUntil=time+18;desk.testUntil=time+18;
            desk.n.persist();desk.n.sound(PAPER_PRINT);
            issued(master,true,true);
            SignalLine.report(desk,"Автокадр · лист в лотке");
        }finally{
            grid.measured(System.nanoTime()-start);
            grid.release(lease);
        }
    }
    void step(long time){
        if(print!=null){
            if(!Impressions.at(desk.level()).present(desk,print)){
                print=pulling=null;desk.n.persist();note("Отпечаток выцвел");return;
            }
            if(pulling!=null){
                var p=desk.level().getServer().getPlayerList().getPlayer(pulling);
                if(time-last>8 || !holds(p))pulling=null;
            }
        }
        if(!blank || lens==null)return;
        if(desk.clock()>=until || desk.group==null || desk.n.owner()==null){
            cancel("Дежурство окончено · верни чистый лист");return;
        }
        var master=desk.level().getServer().getPlayerList().getPlayer(desk.n.owner());
        Station camera=null;
        for(var peer:desk.group.lenses)if(peer.serial.equals(lens)){camera=peer;break;}
        var home=desk.service().store.at(desk.at);
        boolean online=home==null?master!=null && desk.service().player(master):
            !home.detached() && home.owner().equals(desk.n.owner()) && desk.service().online(home);
        if(master==null || !online || !ready(camera)){
            cancel("Связь прервалась · верни чистый лист");return;
        }
        // No historical image or delayed shot after a break. One new edge.
        if(time>armedAt && camera.calledAt==time)expose(camera,master,time);
    }

    private boolean slot(ServerPlayer p,BlockHitResult click){
        var origin=p.getEyePosition();
        var axis=Sensors.front(desk);
        if(origin.subtract(desk.at.getCenter()).dot(axis)<.44)return false;
        var end=origin.add(p.getLookAngle().scale(Math.min(Rules.REACH.get(),p.blockInteractionRange()+.5)));
        var hit=desk.level().clip(new ClipContext(origin,end,ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
        if(hit.getType()!=HitResult.Type.BLOCK || !hit.getBlockPos().equals(desk.at) ||
            hit.getDirection()!=desk.n.front() || click!=null &&
                (!click.getBlockPos().equals(desk.at) || click.getLocation().distanceToSqr(hit.getLocation())>.035))return false;
        var point=hit.getLocation().subtract(desk.at.getCenter());
        return point.y<-.06 && Math.abs(point.dot(CombatRay.right(axis)))<.405;
    }
    private boolean near(ServerPlayer p){
        return p!=null && p.level()==desk.n.getLevel() && desk.service()!=null && desk.service().player(p) &&
            p.containerMenu==p.inventoryMenu && p.containerMenu.getCarried().isEmpty() && p.isShiftKeyDown() &&
            p.getMainHandItem().isEmpty() && p.getOffhandItem().isEmpty() && !p.isPassenger() &&
            !desk.service().reserved(desk.at) && desk.n.livePort() && desk.n.inReach(p);
    }
    private boolean raid(ServerPlayer p){
        var home=desk.service().store.at(desk.at);
        if(home==null || home.detached() || !home.contains(p.blockPosition()) ||
            !home.owner().equals(desk.n.owner()) || !desk.service().online(home) ||
            desk.service().reserved(p.blockPosition()) || !desk.n.maySabotage(p))return false;
        var master=desk.level().getServer().getPlayerList().getPlayer(desk.n.owner());
        return master!=null && !desk.service().protectedPlayer(master);
    }
    private boolean holds(ServerPlayer p){
        return near(p) && p.position().distanceToSqr(stance)<.035 && raid(p) && slot(p,null);
    }
    boolean take(ServerPlayer p,ItemStack held,BlockHitResult hit){
        if(print==null || !held.isEmpty() || !near(p) || !slot(p,hit))return false;
        if(desk.owner(p))return eject(p);
        if(!raid(p))return true;
        long time=desk.level().getGameTime();
        if(pulling!=null && !pulling.equals(p.getUUID())){desk.hint(p,"Лист уже тянут");return true;}
        if(pulling==null || time-last>8 || p.position().distanceToSqr(stance)>=.035){
            pulling=p.getUUID();stance=p.position();began=time;
            desk.n.sound(CONTACT);
            desk.hint(p,"Не двигайся · удерживай Shift и ПКМ у лотка");
        }
        last=time;
        if(time-began<20 || !holds(p))return true;
        if(give(p)){
            desk.leaveMark(false);
            Combat.tamper(p,desk.at);
            if(desk.live && !desk.jam)SignalLine.report(desk,"Снимок забрали из лотка");
        }
        return true;
    }
    boolean eject(ServerPlayer p){
        return desk.owner(p) && desk.n.livePort() && !desk.service().reserved(desk.at) &&
            p.containerMenu.getCarried().isEmpty() && give(p);
    }
    private boolean give(ServerPlayer p){
        if(!blank && print==null)return false;
        var bag=p.getInventory();
        int free=p.getMainHandItem().isEmpty()?bag.selected:bag.getFreeSlot();
        if(free<0 && blank){
            // Reservation may have taken a sheet from a stack without
            // freeing its slot. Only merge with plain unmarked paper.
            for(int i=0;i<37;i++){
                int slot=i==36?40:i;
                var paper=bag.getItem(slot);
                if(paper.is(Items.PAPER) && paper.getComponentsPatch().isEmpty() &&
                    paper.getCount()<paper.getMaxStackSize()){free=slot;break;}
            }
        }
        if(free<0){desk.hint(p,"Освободи место в рюкзаке");return false;}
        var result=withdraw();
        if(result.isEmpty()){desk.hint(p,"Отпечаток выцвел");return false;}
        if(bag.getItem(free).isEmpty())bag.setItem(free,result);else bag.getItem(free).grow(1);
        bag.setChanged();p.inventoryMenu.broadcastChanges();
        desk.n.sound(CONTACT);
        desk.hint(p,result.is(Items.PAPER)?"Чистый лист возвращён":"Снимок у тебя · ПКМ в воздухе");
        return true;
    }
    // The local training room can be rebuilt with a sheet in the
    // rollers. Use the same single redemption as normal ejection.
    ItemStack withdraw(){
        if(!blank && print==null)return ItemStack.EMPTY;
        var result=blank?new ItemStack(Items.PAPER):Impressions.at(desk.level()).collect(desk,print);
        blank=false;print=lens=pulling=null;noticeEnd=0;
        desk.n.persist();desk.finish();
        return result;
    }
    void release(){
        if(!blank && print==null || desk.service()==null || Dissolve.erasing(desk.level(),desk.at))return;
        var result=withdraw();
        if(!result.isEmpty())Block.popResource(desk.level(),desk.at,result);
    }
}
