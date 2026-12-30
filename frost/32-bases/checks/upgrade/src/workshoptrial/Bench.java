package workshoptrial;

import frostbases.*;
import java.util.*;
import net.minecraft.core.Direction;
import net.minecraft.world.item.*;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.energy.IEnergyStorage;
import static workshoptrial.Upgrade.*;

/** External subscriber, using only public contracts. Compare actual debits for equal output. */
final class Bench {
    static int batch, turns, test, total, requests;
    static final Set<UUID> jobs=new HashSet<>();
    static PlantMenu form;
    static IEnergyStorage port;
    static void listen(){
        NeoForge.EVENT_BUS.addListener(Bench::completed);
        NeoForge.EVENT_BUS.addListener(Bench::query);
    }
    static void completed(WorkshopEvents.Batch e){
        check(e.station.equals(BENCH) && e.jig==Pattern.LOGIC && e.count==3
            && e.owner.equals(p.getUUID()) && e.product.equals(Part.BOARD.item().builtInRegistryHolder().key().location())
            && e.portsOpen==(test==3) && jobs.add(e.operation),"batch event "+test);
        batch++;
    }
    static void query(WorkshopEvents.Tuning e){
        check(e.player==p && e.jig==Pattern.LOGIC && e.station.equals(BENCH) && e.percent()==0,"tuning request");
        requests++;
        if(test!=0){
            e.savePercent(Integer.MAX_VALUE);
            e.savePercent(-20);
            e.savePercent(10);
            check(e.percent()==15,"tuning clamp and non-stacking");
        }
    }
    static PlantMenu menu(){
        position(BENCH);hand(ItemStack.EMPTY);use(BENCH);
        check(p.containerMenu instanceof PlantMenu,"workshop menu "+p.containerMenu);
        return (PlantMenu)p.containerMenu;
    }
    static IEnergyStorage input(){
        var fe=w.getCapability(Capabilities.EnergyStorage.BLOCK,BENCH,Direction.DOWN);
        check(fe!=null && fe.canReceive() && !fe.canExtract(),"one-way bench");
        return fe;
    }
    static void restored(){
        var m=menu();
        check(m.getSlot(3).getItem().is(Part.BOARD.item()) && m.getSlot(3).getItem().getCount()==12,
            "saved boards "+m.getSlot(3).getItem());
        for(int i=0;i<3;i++)check(m.getSlot(i).getItem().isEmpty(),"old input "+i);
        check(input().getEnergyStored()==0,"unexpected balance "+input().getEnergyStored());
        System.out.println("BASECOPY restart 12 boards, zero spare input, zero FE");
    }
    static boolean run(){
        if(turns++==0){
            form=menu();port=input();
            var view=WorkshopEvents.inspect(p).orElseThrow(()->new AssertionError("no diagnostic reading"));
            check(view.device()==PowerType.FABRICATOR,"diagnostic face");
            if(test==3)check(form.clickMenuButton(p,PlantMenu.PORTS),"open ports");
            for(int i=0;i<3;i++)p.getInventory().setItem(i+9,new ItemStack(Pattern.LOGIC.ingredient(i)));
            check(form.clickMenuButton(p,PlantMenu.request(Pattern.LOGIC,false)),"load "+test);
            check(requests==Math.min(test+1,3),"no query with open ports "+requests);
            if(test==2){
                position(CORE);
                check(WorkshopEvents.inspect(p).isEmpty(),"no stale or remote reading");
            }
            total=port.getEnergyStored();
            return false;
        }
        if(turns<=9 && test==0){
            check(batch==0 && port.getEnergyStored()==0 && form.current()==0,"no progress without power");
            return false;
        }
        if(batch>test){
            int spent=total-port.getEnergyStored();
            check(spent==(test==1?816:960),"unexpected FE "+test+" "+spent);
            check(batch==test+1,"duplicate batch");
            form=menu();
            check(form.getSlot(3).getItem().getCount()==3*batch,"wrong output");
            for(int i=0;i<3;i++)check(form.getSlot(i).getItem().isEmpty(),"input "+i);
            System.out.println("BASECOPY bench "+test+" paid "+spent+" FE total boards "+(3*batch));
            test++;turns=0;
            if(test==4){restored();return true;}
            return false;
        }
        check(turns<95,"stalled test "+test+" after "+turns+" supplied "+total);
        // Meter only the required budget. Topping up to 32 after the last discounted
        // stroke would intentionally leave the unused part in the input buffer.
        int room=Math.min(32-port.getEnergyStored(),(test==1?816:960)-total);
        if(room>0)total+=port.receiveEnergy(room,false);
        return false;
    }
}
