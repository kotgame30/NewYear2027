package fw.market;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;

final class Wallet extends Item {
    Wallet(){super(new Item.Properties().stacksTo(1));}
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
        if(player instanceof ServerPlayer p&&Market.ready(p)&&!Page.busy(p)){
            int slot=hand==InteractionHand.OFF_HAND?36:p.getInventory().selected;
            Page.open(p,()->(slot==36||p.getInventory().selected==slot)&&Cash.wallet(p.getItemInHand(hand)),
                false,()->open(p,slot,""));
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand),level.isClientSide);
    }
    @Override public boolean isBarVisible(ItemStack s){return Cash.inside(s)>0;}
    @Override public int getBarWidth(ItemStack s){return Math.max(1,Math.round(13f*Cash.inside(s)/Cash.CAP));}
    @Override public int getBarColor(ItemStack s){return 0xf1ba58;}
    @Override public void appendHoverText(ItemStack s,TooltipContext c,List<Component> lines,TooltipFlag f){
        lines.add(Component.literal("Монеты удачи · "+Cash.inside(s)+" / "+Cash.CAP).withColor(0xe4b65d));
        lines.add(Component.translatable("tooltip.frostmarket.wallet").withColor(0x84b9bf));
    }
    private static void open(ServerPlayer p,int slot,String note){
        var bag=Bag.of(p);ItemStack wallet=bag.get(slot);
        int n=Cash.inside(wallet),free=Math.min(Cash.CAP-n,bag.loose());
        var u=new Page("wallet","Кошелёк удачи",bag.funds());
        u.panel(16,45,177,49);u.icon(26,60,"frostmarket:wallet","Только этот кошелёк");
        u.text(51,55,138,"В кошельке",0x195545);u.text(51,71,138,n+" из "+Cash.CAP+" монет");
        u.panel(201,45,183,49);u.icon(211,60,"frostmarket:coin","Включая вторую руку");
        u.text(237,55,141,"Россыпью",0x195545);u.text(237,71,141,bag.loose()+" мон.");
        u.text(18,107,93,"Сколько монет");
        u.input(115,100,75,22,"count","1","Число",4);
        u.primary(201,100,89,22,"Положить",free==0?null:()->move(p,slot,wallet,u.value("count"),true));
        u.primary(295,100,89,22,"Снять",n==0?null:()->move(p,slot,wallet,u.value("count"),false));
        u.button(16,130,177,21,"Положить всё · "+free,free==0?null:()->move(p,slot,wallet,""+free,true));
        u.button(201,130,183,21,"Снять всё · "+n,n==0?null:()->move(p,slot,wallet,""+n,false));
        u.panel(16,161,368,51);
        u.wrap(23,168,354,4,"При оплате первыми идут монеты из инвентаря, затем из второй руки и кошельков. Заработок сначала попадает в кошельки. Снятые деньги занимают обычные ячейки.");
        u.hint(note.isEmpty()?"Кошелёк можно сшить из кожи и нити.":note);u.show(p);
    }
    private static void move(ServerPlayer p,int slot,ItemStack seen,String count,boolean deposit){
        int n;
        try{n=Integer.parseInt(count.trim());}catch(NumberFormatException e){n=0;}
        final int amount=n;
        if(n<1||n>Cash.CAP){open(p,slot,"Введи число от 1 до "+Cash.CAP);return;}
        String err=Ledger.commit(p,(root,b)->{
            var s=b.get(slot);
            if(!ItemStack.matches(seen,s))return "Кошелёк изменился. Проверь сумму.";
            int inside=Cash.inside(s);
            if(deposit){
                if(amount+inside>Cash.CAP)return "Не помещается в кошелёк.";
                if(b.removeLoose(amount)!=0)return "Не хватает монет россыпью.";
                Cash.put(s,inside+amount);
            }else{
                if(inside<amount)return "В кошельке меньше монет.";
                if(!b.coins(amount))return "Освободи место в инвентаре.";
                Cash.put(s,inside-amount);
            }
            return null;
        });
        if(err==null)Page.chime(p);
        open(p,slot,err==null?(deposit?"Положено · ":"Снято · ")+amount+" мон.":err);
    }
}
