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
            if(!Cash.wallet(p.getItemInHand(hand))){
                Page.message(p,"Необычный кошелёк. Деньги оставлены на месте.");
                return InteractionResultHolder.fail(player.getItemInHand(hand));
            }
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
        if(!Cash.wallet(s)){lines.add(Component.literal("Содержимое защищено · проверь форму").withColor(0xe4b65d));return;}
        lines.add(Component.literal("Монеты удачи · "+Cash.inside(s)+" / "+Cash.CAP).withColor(0xe4b65d));
        lines.add(Component.translatable("tooltip.frostmarket.wallet").withColor(0x84b9bf));
    }
    private static void open(ServerPlayer p,int slot,String note){open(p,slot,note,0);}
    private static void open(ServerPlayer p,int slot,String note,int moved){
        var bag=Bag.of(p);ItemStack wallet=bag.get(slot);
        int n=Cash.inside(wallet),free=Math.min(Cash.CAP-n,bag.loose());
        int others=bag.balance()-bag.loose()-n;
        var u=new Page("wallet","Кошелёк удачи",TradeOffer.slot(slot)+bag.holdText());
        u.skin("coin_fold");
        var form=u.form();
        form.addProperty("total",bag.balance());
        form.addProperty("loose",bag.loose());form.addProperty("other",others);
        form.addProperty("held",bag.held());form.addProperty("slot",TradeOffer.slot(slot));
        form.addProperty("n",n);form.addProperty("limit",Cash.CAP);
        form.addProperty("delta",moved);form.addProperty("note",note);
        u.input(195,60,86,24,"count","1","Сумма",3);
        u.adjust(162,60,30,24,"count","−1",-1,Cash.CAP);
        u.adjust(284,60,30,24,"count","+1",1,Cash.CAP);
        int[] quick={1,5,10,32};
        for(int i=0;i<quick.length;i++)u.preset(162+i*39,88,35,20,"count",""+quick[i],quick[i]);
        u.primary(162,118,74,22,"Положить","Переложить россыпь в этот кошелёк",free==0?null:()->move(p,slot,wallet,u.value("count"),true));
        u.primary(240,118,74,22,"Снять","Достать из этого кошелька в инвентарь",n==0?null:()->move(p,slot,wallet,u.value("count"),false));
        u.button(162,141,74,18,"Положить все · "+free,"Сколько поместится",free==0?null:()->move(p,slot,wallet,""+free,true));
        u.button(240,141,74,18,"Снять все · "+n,"Всё из этого кошелька",n==0?null:()->move(p,slot,wallet,""+n,false));
        PocketLetters.pocket(p,u,"",()->open(p,slot,""));
        u.hint(note);u.show(p);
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
        if(err==null)CoinSounds.queue(p,deposit?CoinSounds.Cue.STOW:CoinSounds.Cue.DRAW,amount);
        open(p,slot,err==null?(deposit?"Положено · ":"Снято · ")+amount+" мон.":err,err!=null?0:deposit?amount:-amount);
    }
}
