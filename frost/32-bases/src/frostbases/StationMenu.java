package frostbases;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import static frostbases.PowerType.*;

/** Local faceplate. The client can select a displayed action, never an address, UUID or item. */
public final class StationMenu extends AbstractContainerMenu {
    public final PowerType type;
    public final EquipmentSeries series;
    private final Station post;
    private final Player viewer;
    public CompoundTag panel=new CompoundTag();
    private CompoundTag last;
    private UUID candidate;
    private final WatchFeed feed=new WatchFeed();
    private final LastSeal.Draft draft;
    private final NoticeBoard.Browse slips;
    public static final int PERIOD=18,CATEGORY=19,SIGN=20,PIN=21,REMOVE=22;
    public static final int CENSUS=15,ACCEPT=16,ABORT=17;
    public static final int NEXT=8,LEFT=9,RIGHT=10,TILT=11,QUALITY=12,ZOOM=13,PIPE=14;
    private long next, nextAction;
    public static final int SWITCH=1,MODE=2,CHANNEL=3,TEST=4,RESET=5,PERMIT=6,DELAY=7;
    static void open(Station f,ServerPlayer p) {
        if(!f.canRead(p))return;
        p.openMenu(new SimpleMenuProvider((id,inv,user)->new StationMenu(id,inv,f,f.type,f.n.series()),
            f.n.kit(false).getHoverName()),buf->{buf.writeEnum(f.type);buf.writeEnum(f.n.series());});
    }
    public StationMenu(int id,Inventory inv,RegistryFriendlyByteBuf buf) {
        this(id,inv,null,buf.readEnum(PowerType.class),buf.readEnum(EquipmentSeries.class));
    }
    private StationMenu(int id,Inventory inv,Station f,PowerType kind,EquipmentSeries skin) {
        super(FrostBases.STATION.get(),id);
        viewer=inv.player;post=f;type=kind;series=skin;
        slips=f!=null && f.board!=null?f.board.new Browse():null;
        draft=f!=null && type==LAST_SEAL?new LastSeal.Draft():null;
    }
    @Override public ItemStack quickMoveStack(Player p,int slot){return ItemStack.EMPTY;}
    @Override public void clicked(int id,int button,ClickType type,Player p){}
    @Override public boolean stillValid(Player p) {
        return viewer==p && (post==null || p instanceof ServerPlayer sp && post.canRead(sp));
    }
    record Report(int window,CompoundTag state) implements CustomPacketPayload {
        static final Type<Report> TYPE=new Type<>(FrostBases.key("indicators"));
        static final StreamCodec<io.netty.buffer.ByteBuf,Report> CODEC=StreamCodec.composite(
            ByteBufCodecs.VAR_INT,Report::window,ByteBufCodecs.COMPOUND_TAG,Report::state,Report::new);
        @Override public Type<Report> type(){return TYPE;}
    }
    static void register(RegisterPayloadHandlersEvent e){
        e.registrar("1").playToClient(Report.TYPE,Report.CODEC,(r,ctx)->{
            if(ctx.player().containerMenu instanceof StationMenu m && m.containerId==r.window)m.panel=r.state;
        });
    }
    private ServerPlayer nearest(ServerPlayer p) {
        return post.level().players().stream().filter(q->q!=p && q.distanceToSqr(p)<25 &&
            post.service().player(q) && p.hasLineOfSight(q)).min(Comparator.comparingDouble(p::distanceToSqr)).orElse(null);
    }
    private CompoundTag read(ServerPlayer p) {
        var f=post;
        CompoundTag tag=new CompoundTag();
        if(slips!=null){slips.read(tag,p);return tag;}
        tag.putString("zone",f.line());
        tag.putString("status",f.status());
        tag.putBoolean("live",f.live);
        tag.putBoolean("on",f.enabled);
        tag.putBoolean("warn",f.fault());
        tag.putInt("signal",f.severity);
        tag.putInt("cost",f.cost());
        tag.putInt("charge",f.charge);
        if(draft!=null){
            tag.putBoolean("owner",f.owner(p));
            draft.read(tag,f,p);return tag;
        }
        if(f.escape!=null){tag.putString("stock",f.escape.display());tag.putString("cut",Escape.CUT[f.delay]);}
        if(f.still!=null){tag.putString("stock",f.still.stock());tag.putBoolean("pipe",f.still.connected());}
        if(f.guard!=null)tag.putString("stock",f.guard.stock());
        tag.putString("mode",f.choices()[f.mode]);
        tag.putInt("range",f.delay);
        tag.putInt("function",f.mode);
        if(f.logic!=null){
            tag.putInt("threshold",Rules.RESERVE.get());
        }
        tag.putBoolean("owner",f.owner(p));
        if(f.owner(p)){
            var q=nearest(p);
            candidate=q==null?null:q.getUUID();
            if(q!=null)tag.putString("near",q.getGameProfile().getName());
            if(f.guest!=null && f.guestEnd>f.clock())tag.putInt("guest",(int)((f.guestEnd-f.clock()+19)/20));
        }
        if(type==VIEWER)feed.read(f,p,tag);
        f.trim();
        int i=0;
        for(var e:f.journal){
            long seconds=Math.max(0,(f.clock()-e.time())/20);
            tag.putString("row"+i++,(seconds<60?seconds+" с":seconds/60+" мин")+"   "+e.text());
            if(i==5)break;
        }
        tag.putInt("nodes",SignalLine.count(f,true));
        tag.putInt("total",Math.max(f.expected,SignalLine.count(f,false)));
        return tag;
    }
    @Override public void broadcastChanges(){
        super.broadcastChanges();
        if(!(viewer instanceof ServerPlayer p) || post==null || p.containerMenu!=this || !stillValid(p))return;
        long now=p.level().getGameTime();
        if(type==VIEWER?feed.due(post,p,now):now>=next) {
            next=now+5;
            var state=read(p);
            if(!state.equals(last)){
                last=state;
                PacketDistributor.sendToPlayer(p,new Report(containerId,state));
            }
        }
    }
    @Override public void removed(Player p){
        if(post!=null && type==VIEWER)feed.close(post);
        super.removed(p);
    }
    @Override public boolean clickMenuButton(Player player,int id){
        if(!(player instanceof ServerPlayer p) || post==null || p.containerMenu!=this || !stillValid(p) ||
            !getCarried().isEmpty() || p.level().getGameTime()<nextAction)return false;
        nextAction=p.level().getGameTime()+2;
        Station f=post;
        if(type==VIEWER && id>=NEXT && id<=ZOOM){
            if(!feed.action(post,p,id))return false;
            next=0;return true;
        }
        if(slips!=null){
            boolean ok=slips.button(p,id);next=0;broadcastChanges();return ok;
        }
        if(!post.owner(p))return false;
        if(draft!=null){
            boolean accepted=draft.click(f,p,id);next=0;broadcastChanges();return accepted;
        }
        switch(id) {
            case PIPE -> {if(f.still==null)return false;f.still.togglePort();}
            case DELAY -> {
                if(f.escape!=null){f.escape.next();break;}
                if(f.logic==null)return false;
                f.delay=switch(f.delay){case 1->2;case 2->3;case 3->5;case 5->8;case 8->15;default->1;};
                f.n.sound(EquipmentSeries.Signal.CONTACT);
            }
            case TILT -> {if(!type.camera())return false;f.tilt();}
            case LEFT,RIGHT -> {if(type!=PERISCOPE)return false;f.turn(id==LEFT?-1:1);}
            case SWITCH -> {if(!f.switchBy(p))return false;}
            case MODE -> f.mode(f.mode+1);
            case CHANNEL -> f.changeChannel((f.channel+1)%8);
            case TEST -> {
                if(f.still!=null)f.still.survey(p);
                else if(f.guard!=null)f.guard.survey(p);
                else if(type.detector())Sensors.survey(f,p);
                else if(type==PATROL && f.live && f.clock()>=f.lastStatus) {
                    f.lastStatus=f.clock()+100;
                    f.log("Учебный сигнал");
                    f.testUntil=f.level().getGameTime()+40;
                    f.n.sound(EquipmentSeries.Signal.INSTALL);
                } else return false;
            }
            case RESET -> {
                if(f.logic!=null){f.logic.reset();return true;}
                if(type!=PATROL)return false;
                f.expected=SignalLine.count(f,false);f.reset();f.log("Линия принята");
            }
            case PERMIT -> {
                if(f.guest!=null && f.guestEnd>f.clock())f.guest=null;
                else {
                    var q=nearest(p);
                    if(q==null || !q.getUUID().equals(candidate))return false;
                    f.guest=q.getUUID();f.guestEnd=f.service().store.until(Rules.SHORT.get()*1200L);
                }
                f.n.sound(EquipmentSeries.Signal.LINK);
            }
            default -> {return false;}
        }
        f.n.persist();next=0;
        broadcastChanges();
        return true;
    }
}
