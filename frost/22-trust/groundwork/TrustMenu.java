package groundwork;

import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.*;

/** Only the local seat is ever copied to the network. The three previews are inert. */
public final class TrustMenu extends AbstractContainerMenu {
    private static final DeferredRegister<MenuType<?>> TYPES=DeferredRegister.create(Registries.MENU,"luckygroundwork");
    public static final DeferredHolder<MenuType<?>,MenuType<TrustMenu>> TYPE=TYPES.register("trust",
        ()->IMenuTypeExtension.create((id,inv,buf)->new TrustMenu(id,null,null)));
    public static void register(IEventBus bus){TYPES.register(bus);}

    final TrustCampaign game;
    final ServerPlayer player;
    private final SimpleContainer options=new SimpleContainer(3);
    private final ContainerData view=new SimpleContainerData(6);
    private int preview;
    private long previewAt;

    TrustMenu(int id,TrustCampaign game,ServerPlayer player){
        super(TYPE.get(),id);
        this.game=game;
        this.player=player;
        addDataSlots(view);
        for(int i=0;i<3;i++)addSlot(new Slot(options,i,0,0){
            @Override public boolean mayPlace(ItemStack stack){return false;}
            @Override public boolean mayPickup(Player p){return false;}
            @Override public boolean isActive(){return false;}
        });
        if(player!=null)refresh();
    }
    public int phase(){return view.get(0);}
    public int choice(){return view.get(1);}
    public int outcome(){return view.get(2);}
    public int seconds(){return view.get(3);}
    public boolean paused(){return view.get(4)!=0;}
    public int reward(){return view.get(5);}
    public ItemStack option(int i){return options.getItem(i);}
    public String label(int i){
        var stack=option(i);
        return switch(stack.getDescriptionId()){
            case "item.minecraft.bread"->"Хлеб";
            case "block.minecraft.torch"->"Факелы";
            case "item.minecraft.iron_ingot"->"Железо";
            case "item.minecraft.leather"->"Кожа";
            case "block.minecraft.oak_log"->"Дуб";
            case "item.minecraft.baked_potato"->"Картофель";
            case "item.minecraft.string"->"Нить";
            case "item.minecraft.coal"->"Уголь";
            case "item.minecraft.copper_ingot"->"Медь";
            default->stack.getHoverName().getString();
        };
    }

    private void refresh(){
        var v=game.view(player);
        if(v==null)return;
        if(v.result()!=outcome())for(int i=0;i<3;i++)options.setItem(i,game.option(v.result(),i));
        view.set(0,v.phase());
        view.set(1,v.seal()==0?preview:v.seal());
        view.set(2,v.result());
        view.set(3,v.left());
        view.set(4,v.paused()?1:0);
        view.set(5,v.reward());
    }
    @Override public boolean stillValid(Player p){
        return player==null||p==player&&game.inRoom(player);
    }
    @Override public void broadcastChanges(){
        if(player!=null)refresh();
        super.broadcastChanges();
    }
    @Override public ItemStack quickMoveStack(Player p,int index){return ItemStack.EMPTY;}
    @Override public void clicked(int slot,int button,ClickType type,Player p){}
    @Override public boolean clickMenuButton(Player p,int id){
        if(player==null||p!=player||player.containerMenu!=this||!stillValid(p)||!getCarried().isEmpty())return false;
        int previous=phase();
        refresh();
        if(paused()||previous!=phase())return false;
        if(phase()==0&&(id==1||id==2)){
            preview=id;
            previewAt=player.tickCount;
        }else if(phase()==0&&player.tickCount-previewAt>=6&&TrustRules.confirm(preview,id)){
            game.seal(player,preview);
        }else if(phase()==2&&TrustRules.accept(outcome(),id)){
            game.claim(player,id-20);
        }else return false;
        refresh();
        broadcastFullState();
        return true;
    }
}
