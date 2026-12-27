package frostbases;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import static frostbases.PowerType.*;

/** Select an actual part from the bag. No encoded second-hand gestures. */
public final class FittingMenu extends AbstractContainerMenu {
    public static final int SETTINGS=1,REMOVE_WALL=2,REMOVE_PACK=3,REMOVE_ANTENNA=4,REMOVE_RADIO=5,PAIR=6,INSERT=16;
    public final PowerType type;
    public final EquipmentSeries series;
    private final PowerNode unit;
    private final Inventory inv;
    private final SimpleContainerData dial=new SimpleContainerData(15);
    static void open(PowerNode n,ServerPlayer p){
        if(!n.permitted(p) || !p.containerMenu.getCarried().isEmpty() || n.fittings==null){
            ShelterService.hint(p,"Отсек закрыт");return;
        }
        p.openMenu(new SimpleMenuProvider((id,inv,user)->new FittingMenu(id,inv,n,n.type(),n.series()),
            n.kit(false).getHoverName()),b->{b.writeEnum(n.type());b.writeEnum(n.series());});
    }
    public FittingMenu(int id,Inventory owner,RegistryFriendlyByteBuf b){this(id,owner,null,b.readEnum(PowerType.class),b.readEnum(EquipmentSeries.class));}
    private FittingMenu(int id,Inventory owner,PowerNode n,PowerType kind,EquipmentSeries finish){
        super(FrostBases.FITTINGS.get(),id);
        unit=n;inv=owner;type=kind;series=finish;
        for(int row=0;row<4;row++)for(int x=0;x<9;x++){
            int slot=row==3?x:9+row*9+x;
            addSlot(new Slot(owner,slot,41+18*x,121+18*row+(row==3?4:0)));
        }
        sync();addDataSlots(dial);
    }
    private void sync(){
        if(unit==null)return;
        var fit=unit.fittings;
        dial.set(0,unit.lined()?Item.getId(unit.lining.getBlock().asItem()):0);
        dial.set(1,fit.pack.isEmpty()?0:fit.backup?2:1);
        dial.set(2,fit.stored()&65535);dial.set(3,fit.stored()>>>16);
        dial.set(4,unit.station==null?0:unit.station.cost());
        dial.set(5,fit.aerial?1:0);
        dial.set(6,fit.wallPaid?1:0);
        if(type.portable()){
            var f=unit.station;
            dial.set(7,f.radio.status());dial.set(8,f.radio.distance());
            dial.set(9,f.channel+1);dial.set(10,Rules.LOCAL_RANGE.get());
            dial.set(11,Rules.LOCAL_BOOST.get());dial.set(12,f.radio.plate());
        }else if(type==DISPATCH){
            dial.set(9,unit.station.channel+1);
            dial.set(12,LocalRadio.plate(unit.station.serial));dial.set(13,unit.station.subscribers);
            dial.set(14,Rules.LOCAL_PORTS.get());
        }
    }
    public ItemStack wall(){return lined()?new ItemStack(Item.byId(dial.get(0))):ItemStack.EMPTY;}
    public boolean lined(){return dial.get(0)>0;}
    public String cableProtection(){
        var value=Conduit.protection(lined()?Conduit.material(wall()):null);
        return "Стойкость "+(value.hardness()==(int)value.hardness()?Integer.toString((int)value.hardness()):Float.toString(value.hardness()).replace('.',','));
    }
    public boolean battery(){return dial.get(1)>0;}
    public boolean using(){return dial.get(1)==2;}
    public int charge(){return (dial.get(2)&65535)|(dial.get(3)<<16);}
    public int load(){return dial.get(4);}
    public boolean aerial(){return dial.get(5)!=0;}
    public boolean paid(){return dial.get(6)!=0;}
    public boolean radio(){return dial.get(7)>0;}
    public boolean reception(){return dial.get(7)==LocalRadio.ACTIVE;}
    public int radius(){return dial.get(10);}
    public int boosted(){return dial.get(10)+dial.get(11);}
    public String air(){
        return switch(dial.get(7)){
            case LocalRadio.UNBOUND->"Нет пары";
            case LocalRadio.MISSING->"Нет узла";
            case LocalRadio.NO_POWER->"Нет тока";
            case LocalRadio.NO_CARRIER->"Помехи";
            case LocalRadio.ACTIVE->"В эфире · "+dial.get(8)+" м";
            case LocalRadio.AT_LIMIT->"Узел занят";
            default->"Радиомодуль";
        };
    }
    public boolean selected(){return dial.get(12)>0;}
    public String plate(){return selected()?"№"+dial.get(12)+" · линия "+channel():"Линия "+channel();}
    public String ports(){return "Приборы "+dial.get(13)+"/"+dial.get(14);}
    public int channel(){return dial.get(9);}
    public boolean choice(int i){
        if(i<0 || i>=36)return false;
        var s=inv.getItem(i);
        return (type.portable() && (Part.PACK.is(s) || !radio() && Part.RADIO.clean(s))) || (type==DISPATCH && !aerial() && Part.AERIAL.clean(s)) ||
            type.embedded() && !lined() && Conduit.material(s)!=null;
    }
    @Override public void broadcastChanges(){sync();super.broadcastChanges();}
    @Override public boolean stillValid(Player p){
        return p==inv.player && p.isAlive() && (unit==null || p instanceof ServerPlayer sp &&
            unit.permitted(sp) && !ShelterService.forLevel(sp.level()).reserved(unit.getBlockPos()));
    }
    @Override public void clicked(int id,int key,ClickType k,Player p){}
    @Override public ItemStack quickMoveStack(Player p,int index){return ItemStack.EMPTY;}
    @Override public boolean clickMenuButton(Player actor,int key){
        if(!(actor instanceof ServerPlayer p) || unit==null || p.containerMenu!=this || !stillValid(p) || !getCarried().isEmpty())return false;
        if(key==SETTINGS && type!=CABLE){
            if(unit.station!=null)StationMenu.open(unit.station,p);else unit.open(p);
            return true;
        }
        if(key==PAIR && type.portable()){
            if(!unit.station.radio.tune()){
                ShelterService.hint(p,"Нужен свой передатчик на линии "+(unit.station.channel+1));return false;
            }
            unit.sound(EquipmentSeries.Signal.RADIO_LOCK);
        }else if(key==REMOVE_RADIO){
            if(!unit.fittings.removeRadio(p))return false;
        }else if(key==REMOVE_WALL){
            if(!unit.lined() || !Conduit.fit(unit,p,ItemStack.EMPTY))return false;
        }else if(key==REMOVE_PACK || key==REMOVE_ANTENNA){
            if(!unit.fittings.remove(p,key==REMOVE_ANTENNA))return false;
        }else if(key>=INSERT && choice(key-INSERT)){
            var stack=p.getInventory().getItem(key-INSERT);
            if(!unit.fittings.install(p,key-INSERT) && (unit.lined() || !Conduit.fit(unit,p,stack)))return false;
        }else return false;
        broadcastChanges();return true;
    }
}
