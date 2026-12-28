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
    private long fullFrameAt;
    private UUID candidate;
    private boolean choosing,plan;
    private GuestRole assignment=GuestRole.VIEW;
    private SupplyService.Joint joint;
    private int jointIndex;
    public static final int SUPPLY=79, PUFF=80;
    public static final int ASSIGN=32, DELIVERY=33, PRINT=43;
    public static final int EXPOSE=108, EJECT=109, AIM_TRAY=116;
    public static final int ON_WRENCH=110;
    private int confirm(){
        // Two five-way sockets at most. A delayed click on an earlier
        // collar must not issue an order for the next one in the list.
        if(assignment==GuestRole.REPAIR && jointIndex>0)return 110+jointIndex;
        return assignment==GuestRole.VIEW?ISSUE:DELIVERY+assignment.ordinal();
    }
    public static final int CYCLE=23,BACK=24,ISSUE=25,DRIVE=26,ON_CALL=27,CARD=28;
    private final WatchFeed feed;
    private final LastSeal.Draft draft;
    private final NoticeBoard.Browse slips;
    public static final int PERIOD=18,CATEGORY=19,SIGN=20,PIN=21,REMOVE=22;
    public static final int FLOOD=45, HEIGHT=46, ROOM=47, ROUTE=48, LOWER=78;
    // Keep dry setup clicks distinct from an actual change in wet level.
    public static final int RISE=92, FALL=93, TOP_UP=94;
    public static final int CENSUS=15,ACCEPT=16,ABORT=17,BOUNDS=44,CARTRIDGE=49;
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
        feed=f!=null && type==VIEWER?new WatchFeed():null;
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
    /** Single inert line of a physically posted slip. No chat or player
     * addressing, block position, inventory index or client provided author. */
    public record Slip(int window,String text,int category,boolean signed,int version) implements CustomPacketPayload {
        static final Type<Slip> TYPE=new Type<>(FrostBases.key("slip"));
        static final StreamCodec<io.netty.buffer.ByteBuf,Slip> CODEC=StreamCodec.composite(
            ByteBufCodecs.VAR_INT,Slip::window,ByteBufCodecs.stringUtf8(48),Slip::text,
            ByteBufCodecs.VAR_INT,Slip::category,ByteBufCodecs.BOOL,Slip::signed,
            ByteBufCodecs.VAR_INT,Slip::version,Slip::new);
        @Override public Type<Slip> type(){return TYPE;}
    }
    private void postSlip(ServerPlayer p,Slip r){
        if(p.containerMenu!=this || !stillValid(p) || slips==null || !getCarried().isEmpty() ||
                r.window()!=containerId || p.level().getGameTime()<nextAction)return;
        nextAction=p.level().getGameTime()+3;
        slips.publish(p,r.text(),r.category(),r.signed(),r.version());
        next=0;broadcastChanges();
    }
    /** Engrave the plate under the current owner's hand. Neither the name
     * nor a matching camera gives a right to use another player's device. */
    public record Plate(int window,int channel,String was,String text) implements CustomPacketPayload {
        static final Type<Plate> TYPE=new Type<>(FrostBases.key("plate"));
        static final StreamCodec<io.netty.buffer.ByteBuf,Plate> CODEC=StreamCodec.composite(
            ByteBufCodecs.VAR_INT,Plate::window,ByteBufCodecs.VAR_INT,Plate::channel,
            ByteBufCodecs.stringUtf8(18),Plate::was,ByteBufCodecs.stringUtf8(18),Plate::text,Plate::new);
        @Override public Type<Plate> type(){return TYPE;}
    }
    private void engrave(ServerPlayer p,Plate mark){
        if(post==null || viewer!=p || p.containerMenu!=this || !post.owner(p) || !SettingDial.labelable(type) ||
            !getCarried().isEmpty() || choosing || plan || p.level().getGameTime()<nextAction ||
            mark.window()!=containerId || mark.channel()!=post.channel || !mark.was().equals(post.label) ||
            !post.n.livePort() || post.service().reserved(post.at))return;
        String nextName=Station.clean(mark.text(),18);
        if(!nextName.equals(mark.text()) || nextName.equals(post.label))return;
        nextAction=p.level().getGameTime()+3;
        post.rename(nextName);
        next=0;broadcastChanges();
    }
    static void register(RegisterPayloadHandlersEvent e){
        FrameUpdate.register(e);
        e.registrar("b14_10").playToServer(Plate.TYPE,Plate.CODEC,(r,ctx)->{
            if(ctx.player() instanceof ServerPlayer p && p.containerMenu instanceof StationMenu menu)menu.engrave(p,r);
        });
        e.registrar("b14_10").playToServer(Slip.TYPE,Slip.CODEC,(r,ctx)->{
            if(ctx.player() instanceof ServerPlayer p && p.containerMenu instanceof StationMenu menu)menu.postSlip(p,r);
        });
        e.registrar("b14_10").playToClient(Report.TYPE,Report.CODEC,(r,ctx)->{
            var menu=ctx.player().containerMenu;
            if(menu.containerId!=r.window)return;
            if(menu instanceof StationMenu m && !r.state.contains("dispatch"))m.panel=r.state;
            else if(menu instanceof ReceiverMenu rx && r.state.contains("dispatch"))rx.accept(r.state);
        });
    }
    // Never auto-reassign a selected permit when someone walks closer or leaves.
    // The client receives one visible name; no UUID, inventory or remote roster.
    private boolean eligible(ServerPlayer p,ServerPlayer q){
        return q!=null && p!=q && q.distanceToSqr(p)<25 && post.service().player(q) &&
            !q.isInvisibleTo(p) && p.hasLineOfSight(q);
    }
    private ServerPlayer chosen(ServerPlayer p) {
        if(candidate==null)return null;
        var q=p.getServer().getPlayerList().getPlayer(candidate);
        return eligible(p,q)?q:null;
    }
    private void choose(ServerPlayer p) {
        var visible=post.level().players().stream().filter(q->eligible(p,q))
            .sorted(Comparator.comparingDouble((ServerPlayer q)->p.distanceToSqr(q))
                .thenComparing(ServerPlayer::getUUID)).map(ServerPlayer::getUUID).toList();
        if(visible.isEmpty())candidate=null;
        else candidate=visible.get(candidate==null?0:(visible.indexOf(candidate)+1)%visible.size());
    }
    private boolean present(Station f){return f.guest!=null && f.guestEnd>f.clock();}
    private boolean invitation(ServerPlayer p,int id) {
        if(!post.owner(p))return false;
        if(id==CYCLE)choose(p);
        else if(id==BACK){choosing=false;candidate=null;}
        else if(id==ASSIGN && (post.guard!=null || post.still!=null || post.combat!=null || SupplyService.supports(post.type))){
            var another=assignment==GuestRole.REPAIR && joint!=null?post.supply.after(joint):null;
            if(another!=null){joint=another;jointIndex++;}
            else{
                assignment=assignment.next(post);
                joint=assignment==GuestRole.REPAIR?post.supply.find():null;
                jointIndex=0;
            }
        } else if(id==confirm()){
            // A delayed submit for a different load must never grant observation.
            var q=chosen(p);
            if(q==null || present(post) || !assignment.accepts(post) ||
                assignment==GuestRole.REPAIR && !post.supply.valid(joint))return false;
            post.supply.assign(assignment==GuestRole.REPAIR?joint:null);
            post.guest=q.getUUID();
            post.guestRole=assignment;
            post.guestName=Station.clean(q.getGameProfile().getName(),16);
            post.guestEnd=post.service().store.until(Rules.SHORT.get()*1200L);
            if(assignment==GuestRole.PASS)post.combat.grant(q);
            post.n.sound(EquipmentSeries.Signal.LINK);
            post.n.persist();
            if(assignment==GuestRole.PASS || assignment==GuestRole.VIEW){
                String invitation=assignment==GuestRole.VIEW?"Только просмотр · ":"Безопасный проход в секторе · ";
                q.displayClientMessage(net.minecraft.network.chat.Component.literal(invitation)
                    .append(post.n.kit(false).getHoverName()).append(" · "+Rules.SHORT.get()+" мин"),true);
            }else{
                String what=assignment==GuestRole.REPAIR?"Муфта · "+joint.label():
                    assignment==GuestRole.ROUNDS?assignment.label(post)+" · справа с тыла":assignment.label;
                post.supply.indicate();
                post.hint(q,"Зелёные искры · "+what+" · разово "+Rules.SHORT.get()+" мин · без прохода");
            }
            choosing=false;candidate=null;
        } else return false;
        next=0;broadcastChanges();return true;
    }
    private CompoundTag read(ServerPlayer p,Station.Access access) {
        var f=post;
        CompoundTag tag=new CompoundTag();
        if(slips!=null){slips.read(tag,p);return tag;}
        // Ownership includes a real reach ray. Use one result during this
        // read only. Clicks and later updates always recheck access.
        boolean owner=access==Station.Access.OWNER;
        tag.putString("zone",type==DISPATCH && owner?f.line()+" · №"+LocalRadio.plate(f.serial):f.line());
        tag.putString("status",!type.hydraulic() && !f.live && f.enabled && !f.type.mechanical() && owner?f.n.diagnosis():f.status());
        tag.putBoolean("live",f.live);
        tag.putBoolean("on",f.enabled && !f.sabotaged());
        if(type==BELL)tag.putBoolean("cam",f.cam);
        tag.putBoolean("warn",f.fault());
        tag.putInt("signal",f.severity);
        tag.putInt("cost",f.cost());
        if(type.portable() && f.n.fittings.backup){
            int minutes=f.n.fittings.stored()/Math.max(1,f.cost())/1200;
            tag.putString("status",f.status()+" · АКБ "+(minutes<1?"<1":minutes)+" мин");
        }
        tag.putInt("charge",f.charge);
        if(draft!=null){
            tag.putBoolean("owner",owner);
            draft.read(tag,f,p);return tag;
        }
        if(f.sluice!=null)f.sluice.read(tag,owner);
        else if(f.water!=null)f.water.read(tag);
        if(f.air!=null)f.air.read(tag,owner);
        if(f.escape!=null){
            tag.putString("stock",f.escape.display());
            tag.putString("cut",Escape.CUT[f.delay]);
            f.escape.read(tag,owner);
        }
        if(f.still!=null){
            tag.putString("stock",f.still.stock());
            tag.putString("mix",f.still.guidance());
            tag.putBoolean("spray",f.still.busy());
            tag.putBoolean("pipe",f.still.connected());
            tag.putBoolean("lair",f.service().store.at(f.at)!=null);
        }
        if(f.guard!=null)tag.putString("stock",f.guard.stock());
        if(f.combat!=null)f.combat.read(tag,p);
        if(f.trap!=null)f.trap.read(tag);
        tag.putString("mode",type==BELL && f.cam?"Ложные шаги":
            type==BLOWER && tag.getBoolean("shaft") && f.mode==0?"Без смеси":f.choices()[f.mode]);
        if(type==PERISCOPE)tag.putInt("drive",f.drive);
        tag.putInt("range",type==PATROL || type==HORN?f.alarmSeconds():f.delay);
        if(type==PATROL || type==HORN){
            tag.putBoolean("postClock",f.alarmClock()!=f);
            tag.putBoolean("alarmLive",f.lit && f.severity!=5);
            tag.putBoolean("hushed",f.acknowledged);
        }
        tag.putInt("function",f.mode);
        if(f.logic!=null){
            tag.putInt("threshold",Rules.RESERVE.get());
            tag.putInt("pins",f.logic.inputs);
        }
        tag.putBoolean("owner",owner);
        if(owner){
            f.supply.read(tag);
            String mark=f.mark();
            if(!mark.isEmpty())tag.putString("mark",mark);
            if(!choosing && !plan){
                SettingDial.survey(f,tag);
            }
            if(choosing) {
                tag.putBoolean("choose",true);
                tag.putInt("term",Rules.SHORT.get());
                tag.putInt("confirm",confirm());
                if(f.guard!=null || f.still!=null || f.combat!=null || SupplyService.supports(f.type)){
                    tag.putBoolean("assignable",assignment.next(f)!=assignment);
                    tag.putBoolean("unavailable",!assignment.accepts(f) ||
                        assignment==GuestRole.REPAIR && !f.supply.valid(joint));
                    if(assignment==GuestRole.REPAIR && joint!=null)tag.putString("joint",joint.label());
                    if(assignment!=GuestRole.VIEW)tag.putString("order",assignment.label(f));
                    tag.putBoolean("pass",assignment==GuestRole.PASS);
                }
                var q=chosen(p);
                if(q!=null)tag.putString("near",q.getGameProfile().getName());
                return tag;
            }
            if(plan && type==PATROL)PatrolPlan.read(f,tag);
            if(present(f)){
                tag.putInt("guest",(int)((f.guestEnd-f.clock()+19)/20));
                tag.putString("by",f.guestName);
                if(f.guestRole!=GuestRole.VIEW)tag.putString("order",f.guestRole.label(f));
                tag.putBoolean("pass",f.guestRole==GuestRole.PASS);
            }
        }
        if(!tag.getBoolean("owner"))tag.putInt("remaining",(int)Math.max(0,(f.guestEnd-f.clock()+19)/20));
        if(type==VIEWER)feed.read(f,p,tag,access);
        f.trim();
        int i=0;
        for(var e:f.journal){
            long seconds=Math.max(0,(f.clock()-e.time())/20);
            tag.putString("row"+i++,(seconds<60?seconds+" с":seconds/60+" мин")+"   "+e.text());
            if(i==5)break;
        }
        if(f.guard!=null || f.still!=null){
            tag.putInt("capacity",f.guard==null?Rules.MIST_CAP.get():f.guard.capacity());
        } else if(type.camera()){
            int connected=0,live=0;
            if(f.group!=null)for(var d:f.group.posts)if(d.type==VIEWER && f.linked(d)){
                connected++;if(d.live && !d.fault())live++;
            }
            tag.putInt("nodes",live);tag.putInt("total",connected);
        } else {
            var line=SignalLine.reading(f);
            tag.putInt("nodes",line.healthy());
            tag.putInt("total",Math.max(f.expected,line.connected()));
        }
        tag.putInt("output",f.output);
        return tag;
    }
    @Override public void broadcastChanges(){
        super.broadcastChanges();
        if(!(viewer instanceof ServerPlayer p) || post==null || p.containerMenu!=this)return;
        var access=post.reading(p);
        if(access==Station.Access.NONE)return;
        long now=p.level().getGameTime();
        if(type==VIEWER && !choosing?feed.due(post,now):now>=next) {
            next=now+5;
            var state=read(p,access);
            boolean frame=type==VIEWER && state.contains("rgb");
            if(frame || !state.equals(last)){
                CustomPacketPayload packet=null;
                if(frame && feed.continuous() && now<fullFrameAt && p.connection.hasChannel(FrameUpdate.TYPE))
                    packet=FrameUpdate.between(containerId,last,state);
                if(packet==null){
                    packet=new Report(containerId,state);
                    fullFrameAt=frame?now+40:0;
                }
                // The server retains an authoritative, complete picture
                // for printing even when the network needs just a few runs.
                last=state;
                PacketDistributor.sendToPlayer(p,packet);
            }
        }
    }
    @Override public void removed(Player p){
        if(post!=null && type==VIEWER)feed.close(post);
        super.removed(p);
    }
    private static void react(ServerPlayer p,Station f,int was){
        if(f.mode!=was && (f.type==BLOWER || f.type==PATROL) &&
           f.enabled && f.live && !f.jam && (f.type==BLOWER || !f.lit && f.mode!=3))
            WorkshopBeat.tell(f.n,p,WorkshopBeat.Moment.CHANGED);
    }
    @Override public boolean clickMenuButton(Player player,int id){
        if(!(player instanceof ServerPlayer p) || post==null || p.containerMenu!=this || !stillValid(p) ||
            !getCarried().isEmpty() || p.level().getGameTime()<nextAction)return false;
        nextAction=p.level().getGameTime()+2;
        Station f=post;
        if(choosing)return invitation(p,id);
        if(type==VIEWER && id==PRINT)return feed.print(post,p,last);
        if(type==VIEWER && (id==EXPOSE || id==EJECT) && post.owner(p)){
            boolean ok=feed.tray(post,p,id);next=0;broadcastChanges();return ok;
        }
        if(type==VIEWER && (id>=NEXT && id<=ZOOM || id==DRIVE || id==ON_CALL || id==AIM_TRAY || id>=CARD && id<CARD+4)){
            if(!feed.action(post,p,id))return false;
            next=0;return true;
        }
        if(slips!=null){
            boolean ok=slips.button(p,id);next=0;broadcastChanges();return ok;
        }
        if(!post.owner(p))return false;
        if(id==ON_WRENCH)return !plan && LineKey.take(p,f);
        if(f.air!=null && id>=101 && id<=105){
            boolean ok=f.air.action(p,id);next=0;broadcastChanges();return ok;
        }
        if(type==BELL && id==SUPPLY){
            boolean ok=BellCam.eject(f,p);next=0;broadcastChanges();return ok;
        }
        if(f.trap!=null && (id==SUPPLY || id==TEST)){
            if(id==TEST)f.trap.survey(p);
            else if(!f.trap.unload(p))return false;
            next=0;broadcastChanges();return true;
        }
        if(f.combat!=null && (id==TEST || id==RESET || id==TILT || id==LEFT || id==RIGHT || id==SUPPLY || id==DRIVE || id==PUFF)){
            boolean ok=f.combat.button(p,id);next=0;broadcastChanges();return ok;
        }
        if(draft!=null){
            boolean accepted=draft.click(f,p,id);next=0;broadcastChanges();return accepted;
        }
        if(type.extension() && id!=SWITCH && id!=PIPE)return false;
        if(plan && id!=ROUTE && id!=TEST)return false;
        if(f.sluice!=null && f.sluice.busy() && (id==MODE || id==CHANNEL || id==HEIGHT || id==LOWER))return false;
        if(type==BELL && f.cam && (id==MODE || id>=SettingDial.FUNCTION && id<SettingDial.LINE))return false;
        if(id>=SettingDial.FUNCTION && id<SettingDial.END){
            int was=f.mode;
            if(!SettingDial.commit(f,id))return false;
            react(p,f,was);
            f.n.persist();next=0;broadcastChanges();return true;
        }
        switch(id) {
            case ROUTE -> {if(type!=PATROL)return false;plan=!plan;}
            case FLOOD -> {if(f.sluice==null)return false;f.sluice.review(p,true);}
            case HEIGHT,LOWER -> {if(f.sluice==null)return false;f.sluice.height(p,id==HEIGHT?1:-1);}
            case ROOM -> {if(f.sluice==null)return false;f.sluice.review(p,false);}
            case RISE,FALL,TOP_UP -> {
                if(f.sluice==null)return false;
                f.sluice.adjust(p,id==RISE?1:id==FALL?-1:0);
            }
            case SUPPLY -> {return SupplyMenu.open(f,p);}
            case PUFF -> {if(f.still==null || !f.still.press(p))return false;}
            case PIPE -> {
                if(f.water!=null && type!=BOOSTER)f.water.intake(p);
                else if(f.still!=null)f.still.togglePort();
                else return false;
            }
            case DELAY -> {
                if(f.escape!=null){f.escape.next();break;}
                if(f.logic==null || !(f.logic.passage() || f.mode==Logic.HOLD || f.mode==Logic.TIMER))return false;
                if(f.logic.passage())f.logic.clear();
                f.delay=switch(f.delay){case 1->2;case 2->3;case 3->5;case 5->8;case 8->15;default->1;};
                f.n.sound(EquipmentSeries.Signal.CONTACT);
            }
            case DRIVE -> {if(type!=PERISCOPE)return false;f.drive();}
            case TILT -> {if(!type.camera())return false;f.tilt();}
            case LEFT,RIGHT -> {if(type!=PERISCOPE)return false;f.turn(id==LEFT?-1:1);}
            case SWITCH -> {if(!f.switchBy(p))return false;}
            case MODE -> {
                int was=f.mode;
                f.mode(was+1);react(p,f,was);
            }
            case CHANNEL -> {
                if(!f.label.isBlank() || present(f))return false;
                f.changeChannel((f.channel+1)%8);
            }
            case TEST -> {
                if(type==TRIP){boolean ok=BellCam.continuity(f,p);next=0;broadcastChanges();return ok;}
                if(f.still!=null)f.still.survey(p);
                else if(f.guard!=null)f.guard.survey(p);
                else if(type.detector())Sensors.survey(f,p);
                else if(type==PATROL && f.live && f.clock()>=f.lastStatus) {
                    f.lastStatus=f.clock()+100;
                    f.log("Учебный сигнал");
                    f.testUntil=f.level().getGameTime()+40;
                    f.n.sound(EquipmentSeries.Signal.DRILL_CALL);
                } else return false;
            }
            case RESET -> {
                if(f.logic!=null){f.logic.reset();return true;}
                if(type==HORN){
                    if(!f.lit || f.severity==5 || f.acknowledged || f.mode==1)return false;
                    f.hush();
                }else if(type==PATROL){
                    if(f.lit || f.testUntil>f.level().getGameTime())f.hush();
                    else{f.expected=SignalLine.count(f,false);f.reset();f.log("Линия принята");}
                }else return false;
            }
            case PERMIT -> {
                if(!present(f)){
                    if(type==VIEWER)feed.close(f);
                    assignment=GuestRole.VIEW;joint=null;jointIndex=0;choosing=true;candidate=null;choose(p);
                    next=0;broadcastChanges();return true;
                }
                f.supply.withdrawn();
                f.revoke();
                f.n.sound(EquipmentSeries.Signal.OFF);
            }
            default -> {return false;}
        }
        f.n.persist();next=0;
        broadcastChanges();
        return true;
    }
}
