package frostbases;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import static frostbases.PowerType.*;
import static frostbases.StationMenu.*;

/** Owned by a single open container. A lease is a short per-level work limit,
 * never permission to see an image. Membership is checked again for each frame. */
final class WatchFeed {
    private UUID selected,assisted;
    private final UUID[] cards=new UUID[4];
    private boolean incoming;
    private long heard=-1;
    private static final long CALL_TICKS=200;
    // A private, temporary switch on this monitor session. A denied or dark
    // source never displaces a good feed. The channel key takes back control.
    private void follow(Station desk,List<Station> rows,long time){
        Station nextLens=null;
        for(var lens:rows){
            if(lens.calledAt<=heard || lens.calledAt>time || time-lens.calledAt>=CALL_TICKS)continue;
            if(nextLens!=null && nextLens.calledAt>=lens.calledAt)continue;
            if(lensReady(desk,lens))nextLens=lens;
        }
        if(nextLens!=null){selected=nextLens.serial;heard=nextLens.calledAt;}
    }
    private Station previous;
    private int quality=1;
    private long next;
    private int seq;
    private boolean continuous;
    boolean continuous(){return continuous;}
    private long madeUntil;
    private UUID tuning;
    private long tuneUntil;
    private void tune(Station desk,Station lens){
        if(lens.serial.equals(selected))return;
        tuning=lens.serial;
        tuneUntil=desk.level().getGameTime()+Math.max(14,interval()+5);
        desk.n.sound(EquipmentSeries.Signal.TUNER);
    }

    boolean tray(Station desk,ServerPlayer p,int key){
        if(desk.tray==null || !desk.owner(p))return false;
        if(key==EJECT)return desk.tray.eject(p);
        if(key!=EXPOSE || previous==null || previous!=choose(sources(desk)) ||
            desk.level().getGameTime()>next || !ready(desk,previous,p))return false;
        return desk.tray.arm(p,previous);
    }

    boolean print(Station desk,ServerPlayer p,CompoundTag shown){
        long now=desk.level().getGameTime();
        if(shown==null || !shown.getBoolean("paper") || !shown.contains("rgb") ||
            now<madeUntil || now>next || shown.getInt("seq")!=seq || !desk.owner(p) ||
            previous==null || choose(sources(desk))!=previous || !ready(desk,previous,p))return false;
        if(!Impressions.expose(desk,p,shown))return false;
        madeUntil=now+60;
        return true;
    }
    static List<Station> sources(Station viewer) {
        if(viewer.group==null)return List.of();
        var rows=new ArrayList<Station>();
        for(var f:viewer.group.lenses) {
            if(viewer.linked(f))rows.add(f);
            if(rows.size()==12)break;
        }
        return rows;
    }
    private Station choose(List<Station> cameras){
        if(cameras.isEmpty())return null;
        if(selected==null) selected=cameras.getFirst().serial;
        for(var f:cameras)if(f.serial.equals(selected))return f;
        return null;
    }
    private boolean powered(Station desk){
        return desk.live && !desk.jam && desk.n.livePort() && desk.n.grid.current() &&
            !desk.service().reserved(desk.at);
    }
    private boolean lensReady(Station desk,Station source){
        return source!=null && desk.linked(source) && source.live && !source.jam && source.n.livePort() &&
            source.n.owner().equals(desk.n.owner()) && source.n.grid==desk.n.grid && !desk.service().reserved(source.at);
    }
    private boolean ready(Station desk,Station source,ServerPlayer p){
        return source!=null && desk.canRead(p) && powered(desk) && lensReady(desk,source);
    }
    boolean action(Station desk,ServerPlayer player,int id){
        if(!desk.canRead(player))return false;
        // Button presses cannot force extra renders between frame slots.
        if(id==QUALITY){quality=(quality+1)%3;return true;}
        if(id==ON_CALL){
            if(!desk.owner(player))return false;
            incoming=!incoming;heard=-1;return true;
        }
        var rows=sources(desk);
        if(id==AIM_TRAY){
            // A navigation click can never arm the tray. Revalidate the
            // offered camera on this desk even if the topology just changed.
            if(!desk.owner(player) || assisted==null || desk.tray==null ||
                    !desk.tray.empty() || previous==null || previous!=choose(rows) ||
                    desk.level().getGameTime()>next)return false;
            for(var lens:rows)if(lens.serial.equals(assisted) && lensReady(desk,lens) && desk.tray.ready(lens)){
                tune(desk,lens);
                incoming=false;heard=-1;selected=lens.serial;assisted=null;
                return true;
            }
            return false;
        }
        if(id>=CARD && id<CARD+cards.length){
            UUID lastShown=cards[id-CARD];
            for(var lens:rows)if(lens.serial.equals(lastShown) && ready(desk,lens,player)){
                tune(desk,lens);
                incoming=false;heard=-1;selected=lens.serial;return true;
            }
            return false;
        }
        Station camera=choose(rows);
        if(id==NEXT && !rows.isEmpty()){
            incoming=false;heard=-1;
            var lens=rows.get((rows.indexOf(camera)+1)%rows.size());
            if(ready(desk,lens,player))tune(desk,lens);
            else tuning=null;
            selected=lens.serial;
            return true;
        }
        if(incoming || previous!=camera || !desk.owner(player) || !ready(desk,camera,player) || camera.type!=PERISCOPE)return false;
        switch(id) {
            case LEFT,RIGHT -> camera.turn(id==RIGHT?1:-1);
            case TILT -> camera.tilt();
            case DRIVE -> camera.drive();
            case ZOOM -> camera.mode(camera.mode+1);
            default -> {return false;}
        }
        return true;
    }
    int interval(){return Rules.CAMERA_PERIOD.get()*(quality==0?2:1);}
    // Called only during the current authorized broadcast. Recheck
    // power, interference and wiring even between image slots. On
    // the slot itself read() checks them before sampling the room.
    boolean due(Station desk,long time){
        if(time>=next)return true;
        if(previous==null || powered(desk) && lensReady(desk,previous))return false;
        previous=null;next=0;return true;
    }
    private void blank(CompoundTag t,String reason){
        previous=null;
        t.putString("video",reason);
    }
    void read(Station f,ServerPlayer p,CompoundTag tag,Station.Access access){
        continuous=false;
        assisted=null;
        boolean owner=access==Station.Access.OWNER;
        Arrays.fill(cards,null);
        if(owner && f.tray!=null)f.tray.read(tag);
        long time=f.level().getGameTime();
        next=time+interval();
        tag.putInt("interval",interval());
        tag.putInt("quality",quality);
        if(!owner){incoming=false;heard=-1;}
        tag.putBoolean("incoming",incoming);
        // One complete access and reach check for this report, regardless
        // of the number of keys on this monitor. No decision outlives it.
        if(access==Station.Access.NONE || !powered(f)){
            blank(tag,!f.enabled?"Экран выключен":!f.live?"Нет питания":f.jam?"Местная помеха":"Сигнал недоступен");
            return;
        }
        var rows=sources(f);
        tag.putInt("cameras",rows.size());
        if(incoming)follow(f,rows,time);
        Station cam=choose(rows);
        // Four physical keys per bank. Never accept a client-supplied serial or
        // dereference a remembered position. Guests have the same read-only rows.
        if(cam==null || cam.type!=PERISCOPE || !owner || incoming){
            int offset=Math.max(0,rows.indexOf(cam))/4*4;
            int count=Math.min(cards.length,rows.size()-offset);
            tag.putInt("keys",count);
            for(int i=0;i<count;i++){
                var lens=rows.get(offset+i);
                if(!lensReady(f,lens))continue;
                cards[i]=lens.serial;
                tag.putString("card"+i,lens.zone());
                if(lens==cam)tag.putInt("pressed",i+1);
            }
        }
        if(cam==null){blank(tag,rows.isEmpty()?"Нет подключённых камер":"Связь потеряна · смените канал");return;}
        if(!lensReady(f,cam)){blank(tag,cam.jam?"Помеха на объективе":"Сигнал недоступен");return;}
        if(!f.n.grid.allowFrame(p,time,this)){
            // Break a lockstep collision. Two viewers opened on the same
            // tick should not keep losing the same slot to a heavy frame.
            if(f.n.grid.frameBusy(time))next=time+1;
            blank(tag,"Линия занята");
            return;
        }
        int width=Math.min(Rules.CAMERA_WIDTH.get(),64+32*quality)/16*16;
        if(owner && cam.calledAt>=0 && cam.calledAt<=time && time-cam.calledAt<CALL_TICKS)
            tag.putInt("callAge",(int)((time-cam.calledAt)/20));
        tag.putInt("source",rows.indexOf(cam)+1);
        tag.putString("name",cam.zone());
        tag.putBoolean("pivot",cam.type==PERISCOPE);
        if(cam.type==PERISCOPE)tag.putInt("drive",cam.drive);
        tag.putString("lens",cam.choices()[cam.mode]);
        tag.putInt("angle",(int)Optics.yaw(cam));
        tag.putInt("tilt",(int)Optics.tilt(cam));
        long began=System.nanoTime();
        var view=new Optics(cam);
        byte[] image=view.expose(width);
        f.n.grid.measured(System.nanoTime()-began);
        var status=view.state();
        if(view.covered()){
            // Keep the advertised swivel controls usable while pointed at a
            // nearby obstruction. A dark/unlinked camera cannot use this path.
            blank(tag,status);previous=cam;return;
        }
        tag.putString("video",status);
        tag.putByteArray("rgb",image);
        if(tuning!=null){
            // The lock is private to the operator and follows only an
            // actual tuning click and the first unobstructed frame.
            if(cam.serial.equals(tuning) && time<=tuneUntil)
                DeviceSound.local(f.n,p,EquipmentSeries.Signal.RADIO_LOCK,.47f);
            tuning=null;
        }
        tag.putInt("width",width);
        tag.putInt("seq",++seq);
        if(owner){
            // A periscope and a fixed camera often share the same
            // monitor. Offer an actual reachable camera, not an instruction
            // to rewire a line that already has a working detector.
            if(rows.size()>1 && f.tray!=null && f.tray.empty() &&
                    f.group!=null && !f.group.detectors.isEmpty() && !f.tray.ready(cam)){
                for(int i=0;i<rows.size();i++){
                    var other=rows.get(i);
                    if(other==cam || !f.tray.ready(other))continue;
                    assisted=other.serial;
                    tag.putInt("autoChannel",i+1);
                    tag.putString("autoLabel",other.zone());
                    break;
                }
            }
            tag.putInt("printLife",Rules.PRINT_MINUTES.get());
            if(time<madeUntil)tag.putString("sheet","Кадр готов");
            else{
                var offer=Impressions.status(p,f.clock());
                if(!offer.label().isEmpty())tag.putString("sheet",offer.label());
                tag.putBoolean("paper",offer.ready());
            }
        }
        continuous=previous==cam;
        previous=cam;
        cam.testUntil=time+interval()+2;
        f.testUntil=time+interval()+2;
    }
    void close(Station desk) {
        previous=null;tuning=null;assisted=null;incoming=false;heard=-1;Arrays.fill(cards,null);
        if(desk.n.grid!=null)desk.n.grid.release(this);
    }
}
