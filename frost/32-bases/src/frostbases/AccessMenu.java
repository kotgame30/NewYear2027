package frostbases;

import java.util.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import static frostbases.AccessMenu.Page.*;
import static frostbases.AccessMenu.Dial.*;

/** A short-lived, local view. The wire contains display rows and button ids, never an address,
 * pass token, correct code, solution or a client-supplied subject. */
public final class AccessMenu extends AbstractContainerMenu {
    public enum Page { MANAGE, KEYPAD, PROGRAM, REPEAT, REMOTE, RELAY }
    public enum Dial { PAGE, LIT, LABEL, PROGRAMMED, SELECTED, REMAIN, NOTE, DIGITS, RETRY_IN, BLOCKED,
        TURNS, TRACE, TIME, OPEN, SHORT_TIME, LONG_TIME, STYLE, TARGET, COOLDOWN, GENERAL, STAMP, RHYTHM, TRACK, HINGE }
    public static final int PREV=10, NEXT=11, SHORT=12, LONG=13, ALWAYS=14, REVOKE=15,
        NAME=16, ISSUE=17, REKEY=18, SET=19, CLEAR=20, BACK=21, ERASE=22, APPLY=23,
        FACADE=24, START=25, RELEASE=26, KNOCK=27, REVERSE=28, LINK_FRAME=29, TURN=32;
    private static final String LETTERS="ABCDEFGHJKLMNPQRSTUVWXYZ";
    static final int STAMPS=LETTERS.length()*LETTERS.length()*10;
    public static String mark(int stamp) {
        if (stamp<1 || stamp>STAMPS) return "";
        int n=(stamp-1)/10;
        return ""+LETTERS.charAt(n/LETTERS.length())+LETTERS.charAt(n%LETTERS.length())+"-"+(stamp-1)%10;
    }

    final DoorControl control;
    private final Player viewer;
    public final PowerType type;
    public final EquipmentSeries series;
    private final List<DoorControl.Guest> guests;
    private final List<DoorControl> remotes;
    public final List<String> names;
    private final int[] data=new int[TRACK.ordinal()+12];
    private int index,revision,entry,length,initial=-1,note;
    private long last=Long.MIN_VALUE,until,feedback,refresh;
    private Page page;
    private Relay puzzle;
    private Vec3 start;
    private boolean done, interrupted;
    private int targetSlot;

    static void show(DoorControl door,ServerPlayer p,Page page) {
        if (!door.present(p) || (page!=KEYPAD && !door.owner(p))) return;
        var guests=page==MANAGE?door.roster(p):List.<DoorControl.Guest>of();
        var remotes=page==REMOTE?door.remotes():List.<DoorControl>of();
        List<String> rows=page==REMOTE?remotes.stream().map(d->d.node.type().id()).toList():
            guests.stream().map(DoorControl.Guest::name).toList();
        p.openMenu(new SimpleMenuProvider((id,inv,user)->new AccessMenu(id,inv,door,door.node.type(),door.node.series(),
                page,guests,remotes,rows),door.node.kit(false).getHoverName()),buf->{
            buf.writeEnum(door.node.type()); buf.writeEnum(door.node.series()); buf.writeEnum(page);
            buf.writeVarInt(rows.size());
            for (String row : rows) buf.writeUtf(row,64);
        });
    }
    private static List<String> rows(RegistryFriendlyByteBuf buf) {
        int n=buf.readVarInt();
        if (n<0 || n>1024) throw new IllegalStateException("Invalid door rows");
        var result=new ArrayList<String>(n);
        for (int i=0;i<n;i++) result.add(buf.readUtf(64));
        return List.copyOf(result);
    }
    public AccessMenu(int id,Inventory inv,RegistryFriendlyByteBuf buf) {
        this(id,inv,null,buf.readEnum(PowerType.class),buf.readEnum(EquipmentSeries.class),buf.readEnum(Page.class),
            List.of(),List.of(),rows(buf));
    }
    private AccessMenu(int id,Inventory inv,DoorControl control,PowerType type,EquipmentSeries series,Page page,
                       List<DoorControl.Guest> guests,List<DoorControl> remotes,List<String> names) {
        super(FrostBases.ACCESS.get(),id);
        viewer=inv.player; this.control=control; this.type=type; this.series=series; this.page=page;
        this.guests=guests; this.remotes=remotes; this.names=names;
        write(PAGE,page.ordinal());
        if (control!=null) {
            revision=control.revision();
            sync();
        }
        for (int i=0;i<data.length;i++) addDataSlot(DataSlot.shared(data,i));
    }
    private void write(Dial key,int value) { data[key.ordinal()]=value; }
    public int read(Dial key) { return data[key.ordinal()]; }
    public Page page() { return Page.values()[Math.clamp(read(PAGE),0,Page.values().length-1)]; }
    public int track(int n) { return data[TRACK.ordinal()+n]; }
    public static ItemStack jumper(){return new ItemStack(FrostBases.TUNER.get());}
    private static int seconds(long ticks) { return (int)Math.clamp((ticks+19)/20,0,32767); }
    private void sync() {
        refresh=control.now();
        write(PAGE,page.ordinal()); write(LIT,control.live()?1:0);
        write(NOTE,refresh<feedback?note:0);
        write(SELECTED,index); write(DIGITS,length); write(BLOCKED,seconds(control.blocked()));
        write(RETRY_IN,seconds(control.retry()));
        write(PROGRAMMED,control.acceptsCode()?1:0);
        if (page==MANAGE) {
            write(LABEL,control.label); write(STAMP,control.stamp);
            write(SHORT_TIME,Rules.SHORT.get()); write(LONG_TIME,Rules.LONG.get());
            write(STYLE,control.node.getBlockState().getValue(GateBlock.SKIN));
            write(HINGE,control.mirrored?1:0);
            write(OPEN,control.isOpen()?1:0);
            if (control.knock!=null) write(RHYTHM,control.pull!=null?7:control.knock.index());
            if (!guests.isEmpty()) {
                var current=control.guest(guests.get(index).id());
                write(REMAIN,current==null?0:current.until()==Long.MAX_VALUE?-1:seconds(current.until()-refresh));
            }
        }
        if (page==REMOTE && !remotes.isEmpty()) {
            var target=remotes.get(index);
            write(TARGET,control.remote(target)?1:0);
            write(LABEL,target.label); write(STAMP,target.stamp);
            write(OPEN,target.isOpen()?1:0);
        }
        if (puzzle!=null) {
            write(TURNS,puzzle.moves); write(TRACE,puzzle.lit); write(TIME,seconds(until-refresh));
            System.arraycopy(puzzle.cells,0,data,TRACK.ordinal(),12);
        }
    }
    @Override public void broadcastChanges() {
        if (control!=null && control.now()-refresh>=4) sync();
        super.broadcastChanges();
    }
    @Override public ItemStack quickMoveStack(Player p,int id) { return ItemStack.EMPTY; }
    @Override public void clicked(int id,int button,ClickType type,Player p) {}
    @Override public boolean stillValid(Player p) {
        if (control==null) return viewer==p;
        if (p!=viewer || done || !(p instanceof ServerPlayer sp) || !control.present(sp) ||
                revision!=control.revision()) return false;
        return switch(page) {
            case MANAGE, PROGRAM, REPEAT -> control.owner(sp);
            case REMOTE -> control.owner(sp) && control.powered();
            case KEYPAD, RELAY -> control.powered() && !control.isOpen() && !control.owner(sp) &&
                (page!=RELAY || !interrupted && sp.getInventory().selected==targetSlot &&
                 p.position().distanceToSqr(start)<1.44 && control.now()<until);
        };
    }
    void interrupt() { if (page==RELAY) interrupted=true; }
    private void info(int id) { note=id; feedback=control.now()+52; }
    private void page(Page next) { page=next; entry=length=0; note=0; }
    private void finish(ServerPlayer p,String key) {
        done=true;
        p.closeContainer();
        DoorControl.hint(p,key);
    }
    private boolean manage(ServerPlayer p,int id) {
        if (id>=SHORT && id<=REVOKE && !guests.isEmpty()) {
            boolean ok=control.grant(p,guests.get(index),id);
            info(ok?(id==REVOKE?2:1):3);
        } else if (id==NAME) control.name();
        else if (id==ISSUE) info(control.issue(p)?4:5);
        else if (id==REKEY) { control.rotate(); info(6); }
        else if(id==REVERSE){if(!control.reverseDoor(p))return false;}
        else if(id==LINK_FRAME && type==PowerType.SECRET && control.live() && !control.isOpen() && control.node.grid!=null){
            done=true;p.closeContainer();control.node.grid.pulls.arm(control,p);
        }
        else if (id==KNOCK && type==PowerType.SECRET && !control.isOpen()) control.changeKnock();
        else if (id==FACADE && type.door() && !control.isOpen()) control.facade();
        else if (id==SET && type.electric() && control.live()) page(PROGRAM);
        else if (id==CLEAR && type.electric() && control.live()) { control.changeCode(-1); info(7); }
        else return false;
        revision=control.revision();
        return true;
    }
    private boolean keypad(ServerPlayer p,int id) {
        if (id==BACK && page!=KEYPAD) { page(MANAGE); initial=-1; return true; }
        if (!control.live()) return false;
        if (id==START && page==KEYPAD) {
            if (control.retry()>0) { info(8); return true; }
            var item=p.getMainHandItem();
            if (!item.is(FrostBases.TUNER.get())) { info(9); return true; }
            int bonus=FieldTraining.points(FieldTraining.Task.RELAY,p,control.node.getBlockPos());
            if (!stillValid(p) || !control.live() || p.getMainHandItem()!=item || item.isEmpty()) return false;
            item.consume(1,p);
            p.getInventory().setChanged();
            p.inventoryMenu.broadcastChanges();
            start=p.position();
            targetSlot=p.getInventory().selected;
            control.reserveRelay();
            puzzle=new Relay(new Random(p.getRandom().nextLong()),type==PowerType.SHUTTER,bonus);
            until=control.now()+Rules.PUZZLE.get()*20L;
            control.node.sound(EquipmentSeries.Signal.LINK);
            page(RELAY);
            return true;
        }
        if (page==KEYPAD && (!control.acceptsCode() || control.blocked()>0)) return false;
        if (id>=0 && id<=9 && length<4) { entry=entry*10+id; length++; return true; }
        if (id==ERASE) { entry=entry/10; length=Math.max(0,length-1); return true; }
        if (id!=APPLY || length!=4) return false;
        if (page==PROGRAM) { initial=entry; page(REPEAT); }
        else if (page==REPEAT) {
            if (initial!=entry) { page(PROGRAM); info(10); }
            else { control.changeCode(entry); revision=control.revision(); page(MANAGE); info(11); }
            initial=-1;
        } else if (control.tryCode(entry,p)) finish(p,"accepted");
        else { entry=length=0; info(12); }
        return true;
    }
    @Override public boolean clickMenuButton(Player player,int id) {
        if (control==null || !(player instanceof ServerPlayer p) || p.containerMenu!=this ||
                !getCarried().isEmpty() || !stillValid(p)) return false;
        if (last==control.now()) return false;
        if ((id==PREV || id==NEXT) && !names.isEmpty() && (page==MANAGE || page==REMOTE)) {
            index=Math.floorMod(index+(id==PREV?-1:1),names.size());
            note=0;
        } else if (page==MANAGE) {
            if (!manage(p,id)) return false;
        } else if (page==REMOTE) {
            if (id!=RELEASE || remotes.isEmpty()) return false;
            var target=remotes.get(index);
            if (!control.remote(target) || !target.setBy(!target.isOpen(),false,p)) info(13);
            else { control.node.threwSwitch(); info(14); }
        } else if (page==RELAY) {
            if (id<TURN || id>=TURN+12 || puzzle.moves<=0 || !control.live()) return false;
            if (puzzle.turn(id-TURN)) {
                if (control.setBy(true,false,p)) finish(p,"relay_open"); else finish(p,"lost");
            } else if (puzzle.moves==0) finish(p,"spent");
            else if (puzzle.turns%4==0) control.node.sound(EquipmentSeries.Signal.LINK);
        } else if (!keypad(p,id)) return false;
        last=control.now();
        if (!done) { sync(); broadcastChanges(); }
        return true;
    }
}
