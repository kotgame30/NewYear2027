package fw.market;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Short mono Foley. Only physical drops are broadcast by the server.
 * Payments are private and carry no price, inventory or balance over the wire. */
public final class CoinSounds {
    private CoinSounds(){}

    public enum Cue {
        PICKUP(7,.46f), TOSS(3,.31f), WOOD(4,.45f), HARD(4,.47f), SOFT(3,.33f),
        PAY(8,.50f), EARN(8,.50f), STOW(8,.52f), DRAW(8,.49f);

        private final SoundEvent[] sounds;
        private final float gain;

        Cue(int count,float gain) {
            this.gain=gain;
            sounds=new SoundEvent[count];
            for(int i=0;i<count;i++){
                var id=ResourceLocation.fromNamespaceAndPath("frostmarket","coin."+name().toLowerCase(Locale.ROOT)+"."+i);
                sounds[i]=SoundEvent.createFixedRangeEvent(id,10f);
            }
        }
        public SoundEvent sound(int n){
            int i=switch(sounds.length){
                case 3 -> n==1?0:n<8?1:2;
                case 4 -> n==1?0:n<=3?1:n<16?2:3;
                default -> n<=3?n-1:n<8?3:n<32?4:n<64?5:n<256?6:7;
            };
            return sounds[Math.clamp(i,0,sounds.length-1)];
        }
        public float volume(int n){return gain*(1+.016f*Math.min(6,31-Integer.numberOfLeadingZeros(Math.max(1,n))));}
    }

    static void register(IEventBus bus){
        var registry=DeferredRegister.create(Registries.SOUND_EVENT,"frostmarket");
        for(var cue:Cue.values())for(var event:cue.sounds)
            registry.register(event.getLocation().getPath(),()->event);
        registry.register(bus);
    }

    public static float pitch(){return .964f+ThreadLocalRandom.current().nextFloat()*.072f;}

    // Coalesce bursts of rewards. If one contract really moves money both ways,
    // the debit and credit remain audible in order, never as two simultaneous stacks.
    private static final class Receipt {
        final EnumMap<Cue,Integer> sums=new EnumMap<>(Cue.class);
        int wait;
    }
    private static final IdentityHashMap<ServerPlayer,Receipt> mail=new IdentityHashMap<>();
    static void queue(ServerPlayer p,Cue cue,int count){
        if(count>0)mail.computeIfAbsent(p,key->new Receipt()).sums.merge(cue,count,Integer::sum);
    }
    private static void receipts(){
        var it=mail.entrySet().iterator();
        while(it.hasNext()){
            var pair=it.next();
            var player=pair.getKey();
            var receipt=pair.getValue();
            if(player.isRemoved()||player.hasDisconnected()){it.remove();continue;}
            if(receipt.wait-- > 0)continue;
            var cue=receipt.sums.keySet().iterator().next();
            int n=receipt.sums.remove(cue);
            player.playNotifySound(cue.sound(n),SoundSource.PLAYERS,cue.volume(n),pitch());
            if(receipt.sums.isEmpty())it.remove();
            else receipt.wait=n<=3?5:n<32?7:10;
        }
    }

    // Only track items that a player actually tossed. No persistent tags, no world scans.
    private static final class Fall {
        final ItemEntity item;
        final int amount;
        int age;
        Fall(ItemEntity item){this.item=item;amount=item.getItem().getCount();}
    }
    private static final ArrayList<Fall> falls=new ArrayList<>();
    static void tossed(ItemEntity entity){
        if(entity.level() instanceof ServerLevel&&Cash.isCoin(entity.getItem()))falls.add(new Fall(entity));
    }

    private static Cue surface(ItemEntity item){
        var level=item.level();
        var pos=item.getOnPos();
        var state=level.getBlockState(pos);
        var type=state.getSoundType(level,pos,item);
        // A single snow layer has no collision shape. Its support can still be bare stone.
        if(level.getBlockState(item.blockPosition()).is(BlockTags.SNOW)||state.is(BlockTags.WOOL)||state.is(BlockTags.WOOL_CARPETS)||state.is(BlockTags.SNOW)
            ||state.is(BlockTags.DIRT)||state.is(BlockTags.SAND)||state.is(BlockTags.LEAVES)
            ||type==SoundType.GRASS||type==SoundType.MOSS||type==SoundType.POWDER_SNOW)return Cue.SOFT;
        if(state.is(BlockTags.PLANKS)||state.is(BlockTags.LOGS)||type==SoundType.WOOD
            ||type==SoundType.NETHER_WOOD||type==SoundType.CHERRY_WOOD||type==SoundType.BAMBOO_WOOD)return Cue.WOOD;
        return Cue.HARD;
    }
    private static final class Hit {
        final ServerLevel level;
        final Cue cue;
        final Vec3 at;
        int amount;
        Hit(ServerLevel level,Cue cue,Vec3 at,int n){this.level=level;this.cue=cue;this.at=at;amount=n;}
    }
    private static final ArrayList<Hit> hits=new ArrayList<>();
    private static void hit(ItemEntity entity,Cue cue,int count){
        Vec3 at=entity.position();
        for(var h:hits)if(h.cue==cue&&entity.level()==h.level&&h.at.distanceToSqr(at)<2.25){
            h.amount+=count;return;
        }
        hits.add(new Hit((ServerLevel)entity.level(),cue,at,count));
    }
    public static void partial(ItemEntity entity,int taken){
        if(taken>0 && entity.level() instanceof ServerLevel)hit(entity,Cue.PICKUP,taken);
    }
    static void tick(){
        if(!mail.isEmpty())receipts();
        if(falls.isEmpty()&&hits.isEmpty())return;
        for(int i=falls.size()-1;i>=0;i--){
            var fall=falls.get(i);
            var item=fall.item;
            if(item.isRemoved()||!item.isAddedToLevel()||!Cash.isCoin(item.getItem())||fall.age>=140){
                falls.remove(i);continue;
            }
            int amount=Math.min(fall.amount,item.getItem().getCount());
            if(fall.age++==0)hit(item,Cue.TOSS,amount);
            // The liquid already has its own splash. Never ring again on the bottom.
            if(item.isInWater()||item.isInLava()){falls.remove(i);continue;}
            if(item.onGround()||item.isInPowderSnow){
                hit(item,item.isInPowderSnow?Cue.SOFT:surface(item),amount);
                falls.remove(i);
            }
        }
        for(var h:hits)h.level.playSound(null,h.at.x,h.at.y,h.at.z,h.cue.sound(h.amount),
            SoundSource.PLAYERS,h.cue.volume(h.amount),pitch());
        hits.clear();
    }
    static void clear(){falls.clear();hits.clear();mail.clear();}
}
