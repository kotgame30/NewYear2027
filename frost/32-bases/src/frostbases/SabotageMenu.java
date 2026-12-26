package frostbases;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Timing-based contact bypass. Only server time and server-observed position decide
 * the result; no client-supplied target, timestamps, coordinates or settings. */
public final class SabotageMenu extends AbstractContainerMenu {
    public final EquipmentSeries series;
    private static final int CURSOR=0,TARGET=1,WIDTH=2,STAGE=3,ERRORS=4,TIME=5,WAIT=6;
    private final int[] data=new int[7];
    private final Player viewer;
    private final Station post;
    private final Vec3 start;
    private final int slot;
    private final long end;
    private int stage,errors,centre,width,offset;
    private long onset,last=Long.MIN_VALUE;
    private boolean done,interrupted;

    public static boolean tool(ItemStack stack){return stack.is(FrostBases.TUNER.get());}
    static void open(Station f,ServerPlayer p){
        if(!f.sabotagePresent(p))return;
        p.openMenu(new SimpleMenuProvider((id,inv,user)->new SabotageMenu(id,inv,f,f.n.series()),
            Component.literal("Обход контура")),buf->buf.writeEnum(f.n.series()));
    }
    public SabotageMenu(int id,Inventory inv,RegistryFriendlyByteBuf buf){
        this(id,inv,null,buf.readEnum(EquipmentSeries.class));
    }
    private SabotageMenu(int id,Inventory inv,Station f,EquipmentSeries style){
        super(FrostBases.SABOTAGE.get(),id);
        viewer=inv.player;post=f;series=style;start=viewer.position();slot=inv.selected;
        end=f==null?0:f.n.getLevel().getGameTime()+360;
        if(f!=null){next();sync();}
        for(int i=0;i<data.length;i++)addDataSlot(DataSlot.shared(data,i));
    }
    private long now(){return post.n.getLevel().getGameTime();}
    private void next(){
        centre=23+viewer.getRandom().nextInt(55);
        width=9-stage*2;
        offset=viewer.getRandom().nextInt(100);
        onset=now()+14;
    }
    private int cursor(long time){
        int n=(int)Math.floorMod((time-onset)*2L+offset,200);
        return n<=100?n:200-n;
    }
    private void sync(){
        long time=now();
        data[CURSOR]=cursor(Math.max(time,onset));data[TARGET]=centre;data[WIDTH]=width;
        data[STAGE]=stage;data[ERRORS]=errors;data[TIME]=(int)Math.max(0,(end-time+19)/20);
        data[WAIT]=(int)Math.max(0,onset-time);
    }
    public int cursor(){return data[CURSOR];}
    public int target(){return data[TARGET];}
    public int width(){return data[WIDTH];}
    public int stage(){return data[STAGE];}
    public int errors(){return data[ERRORS];}
    public int seconds(){return data[TIME];}
    public int waitTicks(){return data[WAIT];}
    public int key(){return 10+stage()+4*errors();}
    @Override public void broadcastChanges(){
        if(post!=null){
            if(!done && now()>=end){done=true;post.failedSabotage((ServerPlayer)viewer);}
            sync();
        }
        super.broadcastChanges();
    }
    @Override public boolean stillValid(Player p){
        if(post==null)return viewer==p;
        return viewer==p && p instanceof ServerPlayer sp && !done && !interrupted &&
            now()<end && slot==p.getInventory().selected && p.position().distanceToSqr(start)<1.44 &&
            post.sabotagePresent(sp);
    }
    void interrupt(){
        if(!done){interrupted=true;done=true;post.failedSabotage((ServerPlayer)viewer);}
    }
    @Override public boolean clickMenuButton(Player p,int id){
        if(post==null || !(p instanceof ServerPlayer sp) || p.containerMenu!=this ||
            !stillValid(p) || id!=10+stage+4*errors || !getCarried().isEmpty())return false;
        long time=now();
        if(time<onset || last!=Long.MIN_VALUE && time-last<8)return false;
        last=time;
        // A small server-side grace for display/network latency, not a client assertion.
        boolean ok=false;
        for(long t=Math.max(onset,time-3);t<=time;t++)
            if(Math.abs(cursor(t)-centre)<=width){ok=true;break;}
        if(ok){
            stage++;
            if(stage==3){done=true;post.completeSabotage(sp);sp.closeContainer();return true;}
            post.n.sound(EquipmentSeries.Signal.CONTACT);
        } else {
            errors++;
            if(errors>=2){done=true;post.failedSabotage(sp);sp.closeContainer();return true;}
            post.n.sound(EquipmentSeries.Signal.LINE_FAULT);
        }
        next();sync();broadcastChanges();return true;
    }
    @Override public void removed(Player p){
        // A spent tuner and the already-reserved retry delay survive ESC or moving away.
        done=true;super.removed(p);
    }
    @Override public ItemStack quickMoveStack(Player p,int i){return ItemStack.EMPTY;}
    @Override public void clicked(int i,int button,ClickType type,Player p){}
}
