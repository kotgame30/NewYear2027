package qa.skills;

import java.util.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import com.tiviacz.travelersbackpack.inventory.BackpackWrapper;
import static qa.skills.Probe.*;
import static qa.skills.Trial.*;

/** W11 produces and consumes its own folios. Exercise the physical handoff, not a boss fight.
 * No unique IDs, names of discoveries or coordinates are exported.
 */
@SuppressWarnings("unchecked")
final class Books {
    static final String SPOILS="fw.trials.Spoils";
    static final InteractionHand MAIN=InteractionHand.MAIN_HAND;
    static final Class<?>[] ID={UUID.class};
    final Trial t;
    final Object ledger;
    final Trial.Guest donor,reader,third;
    final Item folio=BuiltInRegistries.ITEM.get(ResourceLocation.parse("frosttrials:sealed_folio"));

    Books(Trial t,int base)throws Exception{
        this.t=t;
        ledger=field(call("fw.trials.Returns","current",NONE),"data");
        donor=t.new Guest(base);
        reader=t.new Guest(base+1);
        third=t.new Guest(base+2);
        donor.setPos(t.a.position());reader.setPos(t.b.position());third.setPos(t.c.position());
    }
    static void ensure(boolean ok,String label) {
        if(!ok)throw new IllegalStateException(label);
    }
    Object member(Object history,ServerPlayer p)throws Exception{
        return call(history,"member",ID,p.getUUID());
    }
    ItemStack issue(Object site,Object page,Trial.Guest p)throws Exception {
        // With the third-clear fixture W11 performs the guaranteed draw.
        Handover.set(page,"clears",3);
        ensure(field(page,"edition")==null,"Use a fresh reader for the issuance fixture");
        call(SPOILS,"reserve",new Class[]{ServerLevel.class,ledger.getClass(),site.getClass(),
            UUID.class,page.getClass(),boolean.class},t.w,ledger,site,p.getUUID(),page,false);
        call(SPOILS,"deliver",new Class[]{ServerPlayer.class,ledger.getClass()},p,ledger);
        ensure((int)call(ledger,"waiting",ID,p.getUUID())==0,"Mail was not delivered");
        var inv=p.getInventory();
        ensure(inv.countItem(folio)==1,"Unexpected stock");
        for(int i=0;i<inv.items.size();i++)if(inv.getItem(i).is(folio))return inv.removeItemNoUpdate(i);
        throw new IllegalStateException("Missing book");
    }
    int draw(Object page)throws Exception{
        return (int)call(SPOILS,"draw",new Class[]{page.getClass(),boolean.class},page,false);
    }
    ItemStack pack(ItemStack book) {
        var bag=new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("travelersbackpack:standard")));
        BackpackWrapper.initializeSize(bag);
        var slots=BackpackWrapper.fromStack(bag).getStorage();
        ensure(slots.insertItem(0,book,false).isEmpty(),"Backpack declined the book");
        var restored=ItemStack.parseOptional(t.w.registryAccess(),(CompoundTag)bag.save(t.w.registryAccess()));
        var bin=BackpackWrapper.fromStack(restored).getStorage();
        var out=bin.extractItem(0,1,false);
        ensure(ItemStack.isSameItemSameComponents(out,book)&&bin.extractItem(0,1,false).isEmpty(),
            "Backpack round trip");
        return out;
    }
    String use(ServerPlayer p,ItemStack book,boolean study) {
        p.setShiftKeyDown(study);
        p.setItemInHand(MAIN,book);
        var result=book.use(t.w,p,MAIN);
        p.setItemInHand(MAIN,ItemStack.EMPTY);
        p.setShiftKeyDown(false);
        return result.getResult().name();
    }
    static boolean learned(Object page)throws Exception{return (boolean)field(page,"learned");}
    boolean noFreeRanks()throws Exception{
        for(var p:List.of(donor,reader,third))
            if(Handover.balance(t,p)!=0||Arrays.stream(t.ranks(p)).sum()!=0)return false;
        return true;
    }
    void run(boolean restart)throws Exception {
        var sites=(Map<?,?>)field(ledger,"entries");
        ensure(sites.size()==3&&folio!=Items.AIR,"Need the W11 test build");
        ensure(noFreeRanks(),"Unexpected initial tree balance");
        int index=0;
        for(var entry:sites.entrySet()){
            var history=entry.getValue();
            Object a=member(history,donor), b=member(history,reader), c=member(history,third);
            if(restart){
                var old=(ItemStack)call("fw.trials.Relics","folio",ID,field(a,"edition"));
                row("readback","site",index++,"known",List.of(learned(a),learned(b),learned(c)),
                    "spent",List.of(field(a,"spent"),field(c,"spent")),"supply",List.of(draw(a),draw(b),draw(c)),
                    "usedSeal",use(third,old,true),"noFreeRanks",noFreeRanks());
                continue;
            }
            ensure(!learned(a)&&!learned(b)&&!learned(c),"Not a clean book ledger");
            var delivered=issue(entry.getKey(),a,donor);
            var held=pack(delivered);
            var payload=held.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
            boolean privateSeal=payload.getAllKeys().equals(Set.of("edition"))
                    &&Objects.equals(payload.getUUID("edition"),field(a,"edition"));
            var prior=held.copy();
            String preview=use(reader,held,false);
            boolean inspected=held.getCount()==1&&!learned(b)&&!(boolean)field(a,"spent");
            var state=field("groundwork.Integrated","current");
            var arena=field(state,"arena");
            ensure(!(boolean)field(arena,"paused"),"Expected unpaused test world");
            String blocked;
            Handover.set(arena,"paused",true);
            try{blocked=use(reader,held,true);}
            finally{Handover.set(arena,"paused",false);}
            boolean preserved=held.getCount()==1&&!learned(b)&&!(boolean)field(a,"spent");
            String study=use(reader,held,true);
            boolean personal=held.isEmpty()&&learned(b)&&!learned(a)&&!learned(c)&&(boolean)field(a,"spent");
            String duplicate=use(third,prior,true);
            boolean single=prior.getCount()==1&&!learned(c);
            var spare=issue(entry.getKey(),c,third);
            use(reader,spare,true);
            boolean canPass=spare.getCount()==1&&!(boolean)field(c,"spent");
            String pass=use(donor,spare,true);
            boolean swapped=spare.isEmpty()&&learned(a)&&!learned(c)&&(boolean)field(c,"spent");
            row("folio","site",index++,"privateSeal",privateSeal,"inspected",inspected,
                "paused",preserved,"personal",personal,"single",single,"canPass",canPass,
                "swapped",swapped,"noFreeRanks",noFreeRanks(),"supply",List.of(draw(a),draw(b),draw(c)),
                "actions",List.of(preview,blocked,study,duplicate,pass));
        }
    }
}
