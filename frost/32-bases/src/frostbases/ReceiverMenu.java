package frostbases;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import static frostbases.Marks.*;

/** The dial and the beacon clip share the same actual inventory. Menus
 * never hold escrow or accept a stack from the client. A scan is tied to
 * the particular items checked, not to their slots for the rest of play. */
public final class ReceiverMenu extends AbstractContainerMenu {
    public static final int AIR=1,BAG=2,PARTS=3,LISTEN=4,SCAN=5,REMOVE=6,FIT=7,ANTENNA=8,ALERTS=9,
        RELEASE=10,CONFIRM=11,POWER=12,TRANSFER=13,QUERY=14,NEXT_POST=15,BAND=16,REFIT=24,SELECT=32,SLOTS=41;
    static final int FOUND=20,TAGS=23,CELL=TAGS+8,MAX=CELL+2,LOAD=MAX+2,FULL=LOAD+2;
    private static final int COST=8, MODE=9, PICK=10, NOTICE=11, LIMIT=12, SIGNAL=13;
    private static final int ATTACHED=FULL+2,FREE=ATTACHED+1,RETIRED=FREE+1;
    private final SimpleContainerData dial=new SimpleContainerData(RETIRED+1);
    private final Inventory inv;
    private final ItemStack primary;
    private final ItemStack[] proof=new ItemStack[SLOTS];
    private final int held;
    private ItemStack chosen=ItemStack.EMPTY;
    private long releaseUntil,nextQuery,received;
    private CompoundTag reply;
    void accept(CompoundTag data){
        received=inv.player.level().getGameTime();
        reply=data;
    }
    public boolean post(){return receiver && page()==AIR && band()==1;}
    public boolean measured(){return reply!=null;}
    public boolean noisy(){return measured() && reply.getBoolean("blocked");}
    public long age(){return measured()?Math.max(0,inv.player.level().getGameTime()-received):0;}
    public int pages(){return measured()?Math.clamp(reply.getInt("dispatch"),0,6):0;}
    public CompoundTag row(int index){return index>=0 && index<pages()?reply.getCompound("desk"+index):new CompoundTag();}
    private Slot holder(Inventory bag,int i,int x,int y){
        return new Slot(bag,i,x,y){
            @Override public boolean isActive(){return !ReceiverMenu.this.post();}
        };
    }
    public final boolean receiver;
    static void open(ServerPlayer p,ItemStack held){
        var s=ShelterService.forLevel(p.level());
        if(s==null || !s.player(p) || p.containerMenu!=p.inventoryMenu || p.getMainHandItem()!=held ||
            held.getCount()!=1 || !p.containerMenu.getCarried().isEmpty())return;
        boolean radio=held.getItem() instanceof Finder;
        if(!radio && !Part.PACK.is(held) && !newKit(held) && !loose(held))return;
        p.openMenu(new SimpleMenuProvider((id,inv,user)->new ReceiverMenu(id,inv,radio),
            held.getHoverName()),b->b.writeBoolean(radio));
    }
    public ReceiverMenu(int id,Inventory owner,RegistryFriendlyByteBuf b){this(id,owner,b.readBoolean());}
    private ReceiverMenu(int id,Inventory owner,boolean radio){
        super(FrostBases.RECEIVER.get(),id);
        inv=owner;held=owner.selected;primary=inv.getItem(held);receiver=radio;
        for(int row=0;row<4;row++)for(int x=0;x<9;x++){
            int slot=row==3?x:9+row*9+x;
            addSlot(holder(owner,slot,41+18*x,121+18*row+(row==3?4:0)));
        }
        for(int i=0;i<4;i++)addSlot(holder(owner,39-i,12,121+18*i));
        addSlot(holder(owner,40,216,179));
        dial.set(MODE,radio?AIR:Part.PACK.is(primary)?POWER:BAG);dial.set(PICK,-1);
        if(!radio && loose(primary))select(held);
        sync();addDataSlots(dial);
    }
    public ItemStack example(){return new ItemStack(FrostBases.FINDER.get());}
    public ItemStack tagExample(){return new ItemStack(FrostBases.MARK.get());}
    public int page(){return dial.get(MODE);}
    public int pick(){return dial.get(PICK);}
    private void sendInt(int key,int v){dial.set(key,v&65535);dial.set(key+1,v>>>16);}
    private int number(int key){return dial.get(key+1)<<16 | dial.get(key)&65535;}
    public int charge(){return page()==POWER?number(CELL):dial.get(0);}
    public int capacity(){return number(MAX);}
    public int tool(){return number(LOAD);}
    public int full(){return number(FULL);}
    public int room(){return Math.min(charge(),Math.max(0,full()-tool()));}
    public boolean antenna(){return dial.get(1)!=0;}
    public boolean alert(){return dial.get(2)!=0;}
    public int band(){return dial.get(3);}
    public int range(){return dial.get(4);}
    public int reach(){return dial.get(5);}
    public int cost(){return dial.get(COST);}
    public int scanCost(){return dial.get(6);}
    public int total(){return dial.get(LIMIT);}
    public int marked(){return dial.get(7);}
    public int attached(){return dial.get(ATTACHED);}
    public int looseLive(){return dial.get(FREE);}
    public boolean spent(){return state()==DEAD;}
    public boolean droppedClip(){return dial.get(NOTICE)==14;}
    public boolean justCut(){return dial.get(NOTICE)==3 || droppedClip();}
    public boolean retired(){return dial.get(RETIRED)!=0;}
    public int minutes(){return dial.get(14);}
    public int price(){return dial.get(15);}
    public int state(){return dial.get(SIGNAL);}
    public boolean hasKit(){return dial.get(16)>0;}
    public boolean cutters(){return dial.get(17)>0;}
    public boolean spare(){return dial.get(18)>0;}
    public boolean confirm(){return dial.get(19)>0;}
    public boolean found(int slot){return slot>=0 && slot<SLOTS && (dial.get(FOUND+slot/15)&1<<(slot%15))!=0;}
    public boolean used(int band){return band<2 || band<total()+2 && dial.get(TAGS+(band-2)*2)!=0;}
    public int seconds(){return band()<2?0:dial.get(TAGS+(band()-2)*2+1);}
    public String target(int band){
        if(band<2 || band>=total()+2 || !used(band))return "";
        return Item.byId(dial.get(TAGS+(band-2)*2)&65535).getDescription().getString();
    }
    public boolean accepts(int slot){
        if(post() || slot<0 || slot>=SLOTS || slot==held && receiver)return false;
        var item=inv.getItem(slot);
        if(page()==POWER)return Part.chargeable(item) && !Part.PACK.is(item);
        if(bait())return slot==held || !retired() && candidate(item) && !loose(item);
        return candidate(item) || receiver && (Part.AERIAL.clean(item) || newKit(item));
    }
    public ItemStack selection(){return pick()<0?ItemStack.EMPTY:inv.getItem(pick());}
    public boolean looseTag(){return loose(selection());}
    public boolean looseAt(int slot){return found(slot) && loose(inv.getItem(slot));}
    public boolean bait(){return !receiver && loose(primary);}
    public boolean redirects(){return bait() && !retired() && pick()>=0 && pick()!=held && candidate(selection()) && !looseTag();}
    public boolean mount(){return !bait() && pick()>=0 && hasKit() && candidate(selection()) && !found(pick()) && !looseTag();}
    public boolean detach(){return looseTag() || pick()>=0 && cutters() && found(pick());}
    public String message(){
        return switch(dial.get(NOTICE)){
            case 1->marked()==0?"Проверено. Меток нет.":"На вещах · "+attached()+
                "   Снято · "+looseLive()+"   Погасло · "+(marked()-attached()-looseLive());
            case 2->"Маячок на месте. Нажми «Слушать»";
            case 3->looseLive()>0?"Нажми на маячок с жёлтой полосой.":"В сумке нет работающих приманок.";
            case 4->"Маячок погашен";
            case 5->"Частота освобождена";
            case 6->"Нужны диэлектрические кусачки";
            case 7->"В «Связи» освободи волну метки";
            case 8->"Крепление занято или не подходит";
            case 9->"Недостаточно заряда";
            case 10->"Предмет сменился · выбери заново";
            case 11->"Положи новый маячок в рюкзак";
            case 12->"Теперь выбери вещь для маячка";
            case 13->"Заряд передан";
            case 14->"Подбери маячок или оставь как приманку.";
            case 15->"Старая метка удалена";
            default->"";
        };
    }
    private int find(java.util.function.Predicate<ItemStack> what){
        if(!receiver && what.test(primary))return held;
        for(int i=0;i<SLOTS;i++)if(i!=held && what.test(inv.getItem(i)))return i;
        return -1;
    }
    private void select(int item){
        dial.set(PICK,item);
        chosen=item<0?ItemStack.EMPTY:inv.getItem(item).copy();
    }
    private void sync(){
        if(!(inv.player instanceof ServerPlayer p))return;
        if(pick()>=0 && !ItemStack.matches(selection(),chosen)){select(-1);dial.set(NOTICE,10);}
        if(page()==POWER){
            var cell=new Part.Charge(primary);
            var tool=new Part.Charge(selection());
            sendInt(CELL,cell.getEnergyStored());sendInt(MAX,cell.getMaxEnergyStored());
            sendInt(LOAD,tool.getEnergyStored());sendInt(FULL,tool.getMaxEnergyStored());
            return;
        }
        long time=p.level().getGameTime();
        dial.set(LIMIT,Rules.TAG_LIMIT.get());dial.set(14,Rules.TAG_TIME.get());
        boolean kit=false,pliers=false,aerial=false;
        boolean expired=bait() && Marks.scan(p,primary)==DEAD;
        dial.set(RETIRED,expired?1:0);
        if(expired && pick()!=held)select(held);
        dial.set(19,releaseUntil>time?1:0);
        if(receiver){
            boolean mast=Finder.antenna(primary);
            dial.set(0,Finder.stored(primary));dial.set(1,mast?1:0);dial.set(2,Finder.watch(primary)?1:0);
            dial.set(3,Finder.tuning(primary));
            dial.set(4,Radio.range(band(),mast,false));dial.set(5,Radio.range(1,mast,true));
            dial.set(6,Rules.SCAN_COST.get()*3);dial.set(COST,Finder.price(p,primary));
            dial.set(15,Radio.range(2,!mast,false));
            Marks.channels(p,dial,TAGS);
        }
        int count=0,attached=0,looseLive=0;
        for(int i=0;i<3;i++)dial.set(FOUND+i,0);
        dial.set(SIGNAL,EMPTY);
        for(int i=0;i<SLOTS;i++){
            ItemStack item=inv.getItem(i);
            if(proof[i]!=null && !ItemStack.matches(item,proof[i]))proof[i]=null;
            if(item.isEmpty())continue;
            if(i!=held || !receiver){
                if(!kit && newKit(item))kit=true;
                if(!pliers && Part.CUTTERS.is(item))pliers=true;
                if(!aerial && Part.AERIAL.clean(item))aerial=true;
            }
            // An unexamined piece of gear must not reveal a hidden clip.
            if(proof[i]==null && !loose(item))continue;
            int s=Marks.scan(p,item);
            if(s==LIVE || s==LOOSE || s==DEAD){
                int j=FOUND+i/15;dial.set(j,dial.get(j)|1<<(i%15));count++;
            }
            if(s==LIVE)attached++;
            if(s==LOOSE)looseLive++;
            if(i==pick())dial.set(SIGNAL,s);
        }
        dial.set(16,kit?1:0);dial.set(17,pliers?1:0);dial.set(18,aerial?1:0);
        dial.set(7,count);dial.set(ATTACHED,attached);dial.set(FREE,looseLive);
    }
    @Override public void broadcastChanges(){sync();super.broadcastChanges();}
    @Override public boolean stillValid(Player p){
        if(p!=inv.player || !p.isAlive())return false;
        if(!(p instanceof ServerPlayer sp))return true;
        var system=ShelterService.forLevel(sp.level());
        return sp.getInventory().selected==held && sp.getMainHandItem()==primary && primary.getCount()==1 &&
            system!=null && system.player(sp);
    }
    @Override public void clicked(int id,int key,ClickType k,Player p){}
    @Override public ItemStack quickMoveStack(Player p,int index){return ItemStack.EMPTY;}

    private boolean done(int notice){
        dial.set(NOTICE,notice);broadcastChanges();return true;
    }
    @Override public boolean clickMenuButton(Player actor,int key){
        if(!(actor instanceof ServerPlayer p) || p.containerMenu!=this || !stillValid(p) || !getCarried().isEmpty())return false;
        long time=p.level().getGameTime();
        if(page()==POWER){
            if(!Part.PACK.is(primary))return false;
            if(key>=SELECT && key<SELECT+SLOTS && accepts(key-SELECT)){
                select(key-SELECT);return done(0);
            }
            if(key!=TRANSFER || pick()<0 || !accepts(pick()))return false;
            if(!ItemStack.matches(selection(),chosen)){select(-1);return done(10);}
            var cell=new Part.Charge(primary);
            var tool=new Part.Charge(selection());
            int request=tool.receiveEnergy(cell.getEnergyStored(),true);
            if(request<=0)return false;
            int sent=cell.extractEnergy(request,false);
            int taken=tool.receiveEnergy(sent,false);
            if(taken<sent)cell.receiveEnergy(sent-taken,false);
            select(pick());inv.setChanged();
            if(taken>0)p.playNotifySound(DeviceSound.event(EquipmentSeries.STANDARD,EquipmentSeries.Signal.LINK),
                net.minecraft.sounds.SoundSource.PLAYERS,.33f,1f);
            return done(13);
        }
        if(key!=CONFIRM && key!=RELEASE)releaseUntil=0;
        if(receiver && key>=AIR && key<=PARTS){
            dial.set(MODE,key);return done(0);
        }
        if(key>=SELECT && key<SELECT+SLOTS && accepts(key-SELECT)){
            int index=key-SELECT;
            var target=inv.getItem(index);
            if(Part.AERIAL.clean(target) && receiver){dial.set(MODE,PARTS);return done(0);}
            dial.set(MODE,BAG);
            if(newKit(target)){select(-1);return done(12);}
            select(index);return done(0);
        }
        if(receiver && page()==AIR){
            if(key>=BAND && key<BAND+2+Rules.TAG_LIMIT.get()){
                if(Finder.tuning(primary)!=key-BAND){
                    Finder.setBand(primary,key-BAND);
                    inv.setChanged();
                    p.playNotifySound(DeviceSound.event(EquipmentSeries.STANDARD,EquipmentSeries.Signal.TUNER),
                        net.minecraft.sounds.SoundSource.PLAYERS,.36f,1f);
                }
                return done(0);
            }
            if(key==LISTEN && used(band())){
                if(!Finder.start(p,primary))return done(9);
                return true;
            }
            if(key==QUERY && post()){
                if(time<nextQuery)return false;
                if(!Finder.spend(primary,Finder.price(p,primary)))return done(9);
                nextQuery=time+16;
                inv.setChanged();
                accept(Radio.bulletin(p,antenna()));
                PacketDistributor.sendToPlayer(p,new StationMenu.Report(containerId,reply));
                return done(0);
            }
            if(key==ALERTS && band()==1){
                Finder.configure(primary,antenna(),!alert());inv.setChanged();return done(0);
            }
            if(key==RELEASE && band()>=2 && used(band())){
                releaseUntil=time+100;return done(0);
            }
            if(key==CONFIRM && band()>=2 && releaseUntil>time){
                releaseUntil=0;
                if(!Marks.release(p,band()-2))return false;
                return done(5);
            }
            return false;
        }
        if(receiver && page()==PARTS && key==ANTENNA){
            if(!Finder.antenna(primary)){
                int slot=find(Part.AERIAL::clean);
                if(slot<0)return false;
                var part=inv.getItem(slot);part.shrink(1);
                Finder.configure(primary,true,Finder.watch(primary));
            }else{
                Finder.configure(primary,false,Finder.watch(primary));
                Fittings.give(p,Part.AERIAL.stack());
            }
            inv.setChanged();return done(0);
        }
        if(page()!=BAG)return false;
        if(key==SCAN && receiver){
            if(!Finder.spend(primary,Rules.SCAN_COST.get()*3))return done(9);
            // A loose decoy near the front of the hotbar must never
            // mask an active tracker hidden on a later slot. Retain
            // evidence only for positive results that require a cut.
            int first=-1,priority=0;
            for(int i=0;i<SLOTS;i++){
                ItemStack item=inv.getItem(i);
                int signal=Marks.scan(p,item);
                proof[i]=null;
                if(signal<=CLEAR)continue;
                boolean detached=loose(item);
                if(!detached)proof[i]=item.copy();
                int rank=signal==LIVE?4:!detached?3:signal==LOOSE?2:1;
                if(rank>priority){priority=rank;first=i;}
            }
            if(first>=0)select(first);
            inv.setChanged();
            p.playNotifySound(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_PLING.value(),net.minecraft.sounds.SoundSource.PLAYERS,.4f,1.3f);
            return done(1);
        }
        if(pick()<0 || !accepts(pick()) || !ItemStack.matches(selection(),chosen)){
            select(-1);return done(10);
        }
        ItemStack cargo=selection();
        if(key==REFIT){
            if(!redirects())return false;
            if(!Marks.refit(p,pick(),primary,cargo))return done(8);
            p.closeContainer();
            ShelterService.hint(p,"Метка переставлена · прежняя волна и срок");
            return true;
        }
        if(key==FIT){
            if(bait())return false;
            int slot=find(Marks::newKit);
            if(slot<0)return done(11);
            if(!suitable(cargo))return done(8);
            int index=Marks.attach(p,cargo,inv.getItem(slot));
            if(index<0)return done(7);
            if(!receiver){
                p.closeContainer();ShelterService.hint(p,"Закреплено · метка "+(index+1));return true;
            }
            Finder.setBand(primary,index+2);
            // Show the actual tuned channel and its Listen key immediately.
            // No scan or background listening without a separate action.
            dial.set(MODE,AIR);inv.setChanged();
            proof[pick()]=cargo.copy();select(pick());return done(2);
        }
        if(key==REMOVE){
            boolean loose=loose(cargo);
            if(!loose && (!receiver || proof[pick()]==null || !ItemStack.matches(proof[pick()],cargo)))return false;
            int tool=find(Part.CUTTERS::is);
            if(!loose && tool<0)return done(6);
            var result=Marks.remove(p,cargo,tool<0?ItemStack.EMPTY:inv.getItem(tool));
            if(result==Removal.REJECTED)return false;
            if(cargo==primary){
                p.closeContainer();
                ShelterService.hint(p,result==Removal.SPENT?"Старая метка удалена":"Маячок погашен");
                return true;
            }
            // Deliberately clear the selection. A double click on Remove
            // must not extinguish the newly salvaged lure.
            proof[pick()]=null;select(-1);
            return done(switch(result){
                case BAG->3;
                case GROUND->14;
                case SPENT->15;
                default->4;
            });
        }
        return false;
    }
}
