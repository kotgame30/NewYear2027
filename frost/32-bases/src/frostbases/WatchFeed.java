package frostbases;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import static frostbases.PowerType.*;
import static frostbases.StationMenu.*;

/** Owned by a single open container. A lease is a short per-level work limit,
 * never permission to see an image. Membership is checked again for each frame. */
final class WatchFeed {
    private UUID selected;
    private final UUID[] cards=new UUID[4];
    private boolean incoming;
    private long heard=-1;
    private static final long CALL_TICKS=200;
    // A private, temporary switch on this monitor session. A denied or dark
    // source never displaces a good feed. The channel key takes back control.
    private void follow(Station desk,ServerPlayer p,List<Station> rows,long time){
        Station nextLens=null;
        for(var lens:rows){
            if(lens.calledAt<=heard || lens.calledAt>time || time-lens.calledAt>=CALL_TICKS)continue;
            if(nextLens!=null && nextLens.calledAt>=lens.calledAt)continue;
            if(ready(desk,lens,p))nextLens=lens;
        }
        if(nextLens!=null){selected=nextLens.serial;heard=nextLens.calledAt;}
    }
    private Station previous;
    private int quality=1;
    private long next;
    private int seq;
    private long madeUntil;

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
        for(var f:viewer.group.posts) {
            if(f.type.camera() && viewer.linked(f))rows.add(f);
            if(rows.size()==12)break;
        }
        return rows;
    }
    private Station choose(List<Station> cameras){
        if(cameras.isEmpty())return null;
        if(selected==null) selected=cameras.getFirst().serial;
        return cameras.stream().filter(f->f.serial.equals(selected)).findFirst().orElse(null);
    }
    private boolean ready(Station desk,Station source,ServerPlayer p){
        return source!=null && desk.live && !desk.jam && desk.n.livePort() && desk.n.grid.current() &&
            desk.canRead(p) && desk.linked(source) && source.live && !source.jam && source.n.livePort() &&
            source.n.owner().equals(desk.n.owner()) && source.n.grid==desk.n.grid &&
            !desk.service().reserved(source.at) && !desk.service().reserved(desk.at);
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
        if(id>=CARD && id<CARD+cards.length){
            UUID lastShown=cards[id-CARD];
            for(var lens:rows)if(lens.serial.equals(lastShown) && ready(desk,lens,player)){
                incoming=false;heard=-1;selected=lens.serial;return true;
            }
            return false;
        }
        Station camera=choose(rows);
        if(id==NEXT && !rows.isEmpty()){
            incoming=false;heard=-1;
            selected=rows.get((rows.indexOf(camera)+1)%rows.size()).serial;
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
    boolean due(Station desk,ServerPlayer p,long time){
        if(previous!=null && !ready(desk,previous,p)){previous=null;next=0;return true;}
        return time>=next;
    }
    private void blank(CompoundTag t,String reason){
        previous=null;
        t.putString("video",reason);
    }
    void read(Station f,ServerPlayer p,CompoundTag tag){
        Arrays.fill(cards,null);
        long time=f.level().getGameTime();
        next=time+interval();
        tag.putInt("interval",interval());
        tag.putInt("quality",quality);
        if(!f.owner(p)){incoming=false;heard=-1;}
        tag.putBoolean("incoming",incoming);
        if(!f.live || !f.n.livePort()){blank(tag,f.enabled?"Нет питания":"Экран выключен");return;}
        if(f.jam){blank(tag,"Местная помеха");return;}
        var rows=sources(f);
        tag.putInt("cameras",rows.size());
        if(incoming)follow(f,p,rows,time);
        Station cam=choose(rows);
        // Four physical keys per bank. Never accept a client-supplied serial or
        // dereference a remembered position. Guests have the same read-only rows.
        if(cam==null || cam.type!=PERISCOPE || !f.owner(p) || incoming){
            int offset=Math.max(0,rows.indexOf(cam))/4*4;
            int count=Math.min(cards.length,rows.size()-offset);
            tag.putInt("keys",count);
            for(int i=0;i<count;i++){
                var lens=rows.get(offset+i);
                if(!ready(f,lens,p))continue;
                cards[i]=lens.serial;
                tag.putString("card"+i,lens.zone());
                if(lens==cam)tag.putInt("pressed",i+1);
            }
        }
        if(cam==null){blank(tag,rows.isEmpty()?"Нет подключённых камер":"Связь потеряна · смените канал");return;}
        if(!ready(f,cam,p)){blank(tag,cam.jam?"Помеха на объективе":"Сигнал недоступен");return;}
        if(!f.n.grid.allowFrame(p,time,this)){blank(tag,"Линия занята");return;}
        int width=Math.min(Rules.CAMERA_WIDTH.get(),new int[]{64,96,128}[quality])/16*16;
        if(f.owner(p) && cam.calledAt>=0 && cam.calledAt<=time && time-cam.calledAt<CALL_TICKS)
            tag.putInt("callAge",(int)((time-cam.calledAt)/20));
        tag.putInt("source",rows.indexOf(cam)+1);
        tag.putString("name",cam.zone());
        tag.putBoolean("pivot",cam.type==PERISCOPE);
        if(cam.type==PERISCOPE)tag.putInt("drive",cam.drive);
        tag.putString("lens",cam.choices()[cam.mode]);
        tag.putInt("angle",(int)Optics.yaw(cam));
        tag.putInt("tilt",(int)Optics.tilt(cam));
        var view=new Optics(cam);
        long began=System.nanoTime();
        byte[] image=view.expose(width);
        f.n.grid.measured(System.nanoTime()-began);
        var status=view.state();
        if(status.equals("Объектив перекрыт")){
            // Keep the advertised swivel controls usable while pointed at a
            // nearby obstruction. A dark/unlinked camera cannot use this path.
            blank(tag,status);previous=cam;return;
        }
        tag.putString("video",status);
        tag.putByteArray("rgb",image);
        tag.putInt("width",width);
        tag.putInt("seq",++seq);
        if(f.owner(p)){
            tag.putInt("printLife",Rules.PRINT_MINUTES.get());
            if(time<madeUntil)tag.putString("sheet","Кадр готов");
            else{
                var offer=Impressions.status(p,f.clock());
                if(!offer.label().isEmpty())tag.putString("sheet",offer.label());
                tag.putBoolean("paper",offer.ready());
            }
        }
        previous=cam;
        cam.testUntil=time+interval()+2;
        f.testUntil=time+interval()+2;
    }
    void close(Station desk) {
        previous=null;incoming=false;heard=-1;Arrays.fill(cards,null);
        if(desk.n.grid!=null)desk.n.grid.release(this);
    }
}
