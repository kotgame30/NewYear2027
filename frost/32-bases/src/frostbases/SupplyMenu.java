package frostbases;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.*;
import net.minecraft.core.component.DataComponents;
import static frostbases.PowerType.*;

/** Magazine service. Nothing can be taken from an armed trap or through a
 * delegated delivery permit. The bottom tray is the player's real inventory. */
public final class SupplyMenu extends AbstractContainerMenu {
    public static final int PANEL=1,FEED=2,FEED_ALL=3,UNLOAD=4,PURGE=5,CONFIRM=6,VALVE=7,SAFE=8,PICK=16;
    public final PowerType type;
    public final EquipmentSeries series;
    private static final int TRAY=16;
    private final SimpleContainerData dial=new SimpleContainerData(TRAY+36);
    private final Inventory inv;
    private final Station post;
    private final ItemStack[] proof=new ItemStack[36];
    private long purgeUntil;
    private int reserved,partial,reservedKind;

    static boolean open(Station f,ServerPlayer p){
        if(!f.owner(p) || f.guard==null && f.still==null || !p.containerMenu.getCarried().isEmpty())return false;
        p.openMenu(new SimpleMenuProvider((id,inv,user)->new SupplyMenu(id,inv,f,f.type,f.n.series()),
            f.n.kit(false).getHoverName()),b->{b.writeEnum(f.type);b.writeEnum(f.n.series());});
        return true;
    }
    public SupplyMenu(int id,Inventory owner,RegistryFriendlyByteBuf b){this(id,owner,null,b.readEnum(PowerType.class),b.readEnum(EquipmentSeries.class));}
    private SupplyMenu(int id,Inventory owner,Station f,PowerType kind,EquipmentSeries finish){
        super(FrostBases.SUPPLY.get(),id);
        inv=owner;post=f;type=kind;series=finish;
        for(int row=0;row<4;row++)for(int x=0;x<9;x++){
            int slot=row==3?x:9+row*9+x;
            addSlot(new Slot(owner,slot,41+18*x,121+18*row+(row==3?4:0)));
        }
        dial.set(0,-1);sync();addDataSlots(dial);
    }
    public boolean lab(){return type==DIFFUSER;}
    public int selected(){return dial.get(0);}
    public int count(){return dial.get(1);}
    public int capacity(){return dial.get(2);}
    public int packed(){return dial.get(3);}
    public int mix(){return dial.get(4);}
    public int liquid(){return dial.get(5);}
    public boolean armed(){return dial.get(6)!=0;}
    public boolean pipe(){return dial.get(7)!=0;}
    public boolean busy(){return dial.get(8)!=0;}
    public int output(){return dial.get(9);}
    public boolean confirm(){return dial.get(10)!=0;}
    public int content(int slot){return slot<0 || slot>=36?0:dial.get(TRAY+slot);}
    public String label(int kind){return lab()?Still.name(kind):type==SENTRY?"Снежки":"Петли";}
    public String use(int kind){return lab()?Plume.character(kind):type==SENTRY?"Снежок сбивает цель с шага.":"Нить удерживает у самой пластины.";}
    public ItemStack example(int kind){
        if(!lab())return new ItemStack(type==SENTRY?Items.SNOWBALL:Items.STRING);
        if(kind==Still.FRAIL){
            ItemStack potion=new ItemStack(Items.POTION);
            potion.set(DataComponents.POTION_CONTENTS,new PotionContents(Potions.WEAKNESS));
            return potion;
        }
        return FrostBases.packet(kind);
    }
    public ItemStack stack(){return selected()<0?ItemStack.EMPTY:inv.getItem(selected());}
    public boolean manual(){return lab() && !FrostBases.portion(stack());}
    public int amount(boolean bulk){
        if(selected()<0 || content(selected())==0)return 0;
        if(manual())return output();
        return bulk || !lab()?Math.min(stack().getCount(),capacity()-count()):1;
    }
    public boolean same(int id){return !lab() || mix()==0 || mix()==id;}
    public boolean loadable(){return !busy() && liquid()==0 && amount(false)>0 && same(content(selected())) && count()+amount(false)<=capacity();}
    public boolean stopped(){return !armed() && !pipe() && !busy();}
    public boolean discard(){return lab() && stopped() && (liquid()>0 || count()>packed());}
    public String hint(){
        if(confirm())return "Пропадут жидкость и готовый раствор";
        if(busy())return "Сначала останови выпуск";
        if(liquid()>0)return mix()==0?"Старый остаток · закрой вход и слей":"Долей тот же состав или закрой вход и слей";
        boolean changing=lab() && selected()>=0 && !same(content(selected()));
        if(lab() && (changing || count()==capacity())){
            if(armed())return "Для замены нажми «Снять взвод»";
            if(pipe())return "Для смены смеси закрой впуск";
            if(packed()>0)return "Извлеки остаток в рюкзак";
            return "Для замены слей старый раствор";
        }
        if(count()==capacity())return armed()?"Полный магазин · сними со взвода":"Магазин заполнен";
        if(selected()<0)return lab()?count()>0 && !armed()?"Смесь готова · «Назад» → «Взвести»":"Выбери смесь или зелье в рюкзаке":
            type==SENTRY?"Выбери снежки в рюкзаке":"Выбери нить в рюкзаке";
        if(!loadable())return "Освободи мест для зелья · "+output();
        return label(content(selected()))+"   +"+amount(false)+(manual()?"  ·  250 мБ":"")+(armed()?"  ·  на взводе":"");
    }
    private int resolve(ItemStack s){
        if(s.isEmpty())return 0;
        if(lab())return Still.ingredient(s);
        return s.is(type==SENTRY?Items.SNOWBALL:Items.STRING) && s.getComponentsPatch().isEmpty()?1:0;
    }
    private void sync(){
        if(post==null)return;
        var still=post.still;
        dial.set(1,post.charge);
        dial.set(2,lab()?Rules.MIST_CAP.get():post.guard.capacity());
        dial.set(3,lab()?still.recoverable():post.charge);
        dial.set(4,lab()?still.mix():1);
        dial.set(5,lab()?still.partial():0);
        dial.set(6,post.enabled?1:0);
        dial.set(7,lab() && still.connected()?1:0);
        dial.set(8,lab() && still.busy() || post.started>=0?1:0);
        int amount=Rules.MIST_DOSE.get();
        if(lab() && selected()>=0 && manual() && post.charge+amount<capacity() &&
            FieldTraining.points(FieldTraining.Task.BREW,(ServerPlayer)inv.player,post.at)>=3)amount++;
        dial.set(9,amount);
        for(int i=0;i<36;i++){
            var stack=inv.getItem(i);
            if(proof[i]!=null && ItemStack.matches(proof[i],stack))continue;
            if(selected()==i)dial.set(0,-1);
            proof[i]=stack.copy();dial.set(TRAY+i,resolve(stack));
        }
        if(!discard() || reserved!=count()-packed() || partial!=liquid() || reservedKind!=mix())purgeUntil=0;
        dial.set(10,purgeUntil>post.clock()?1:0);
    }
    @Override public boolean stillValid(Player p){
        return p==inv.player && (post==null || p instanceof ServerPlayer sp && post.owner(sp) && post.n.station==post);
    }
    @Override public void broadcastChanges(){sync();super.broadcastChanges();}
    @Override public ItemStack quickMoveStack(Player p,int index){return ItemStack.EMPTY;}
    @Override public void clicked(int id,int key,ClickType k,Player p){}
    @Override public boolean clickMenuButton(Player actor,int key){
        if(!(actor instanceof ServerPlayer p) || post==null || p.containerMenu!=this || !stillValid(p) || !getCarried().isEmpty())return false;
        if(key==PANEL){StationMenu.open(post,p);return true;}
        if(key!=CONFIRM)purgeUntil=0;
        sync();
        if(key>=PICK && key<PICK+36){
            if(content(key-PICK)==0)return false;
            dial.set(0,key-PICK);
        }else switch(key){
            case FEED,FEED_ALL->{
                if(!loadable() || resolve(stack())!=content(selected()))return false;
                int before=post.charge;
                if(lab()){
                    if(!post.still.serve(p,selected(),0,key==FEED_ALL))return false;
                }else if(!post.guard.refill(p,stack()))return false;
                if(post.charge<=before)return false;
                inv.setChanged();
            }
            case UNLOAD->{
                if(!stopped() || packed()<=0)return false;
                if(!(lab()?post.still.unload(p):post.guard.unload(p)))return false;
            }
            case VALVE->{if(!lab())return false;post.still.togglePort();}
            case SAFE->{if(!post.enabled || !post.switchBy(p))return false;}
            case PURGE->{
                if(!discard())return false;
                reserved=count()-packed();partial=liquid();reservedKind=mix();purgeUntil=post.clock()+120;
            }
            case CONFIRM->{
                if(!confirm() || !discard() || !post.still.purge(p))return false;
                purgeUntil=0;
            }
            default->{return false;}
        }
        broadcastChanges();return true;
    }
}
