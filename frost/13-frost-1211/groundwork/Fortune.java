package groundwork;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

final class Fortune {
    private static final DeferredRegister.Blocks BLOCKS=DeferredRegister.createBlocks("luckygroundwork");
    private static final DeferredRegister.Items ITEMS=DeferredRegister.createItems("luckygroundwork");
    private static final java.util.List<DeferredBlock<Block>> TYPES=java.util.List.of(
        create("lucky_block"),create("aurora_block"),create("eclipse_block"));

    private static DeferredBlock<Block> create(String name){
        var type=BLOCKS.registerSimpleBlock(name,BlockBehaviour.Properties.of().strength(0.55f,8f)
            .sound(SoundType.AMETHYST).lightLevel(state->9).pushReaction(PushReaction.BLOCK).noLootTable());
        ITEMS.registerSimpleBlockItem(type);
        return type;
    }

    static void register(IEventBus bus){
        BLOCKS.register(bus);
        ITEMS.register(bus);
    }
    static BlockState state(int index){return TYPES.get(index).get().defaultBlockState();}
    static int tier(BlockState state){
        for(int i=0;i<TYPES.size();i++)if(state.is(TYPES.get(i).get()))return i;
        return -1;
    }
    enum Outcome { CACHE, FEAST, AURORA, SHARE, ECHO, STAR }

    // Both special variants retain the common pool. Eclipse trades safety for higher rare odds.
    static Outcome choose(int tier,int roll){
        if(roll<(tier==2?7:tier==1?4:2))return Outcome.STAR;
        if(roll<(tier==2?42:tier==1?10:17))return Outcome.ECHO;
        if(roll<(tier==2?60:tier==1?34:35))return Outcome.SHARE;
        if(roll<(tier==1?63:70))return Outcome.AURORA;
        return roll<81?Outcome.FEAST:Outcome.CACHE;
    }

    private record Circle(BlockPos pos,Outcome outcome,long deadline){}
    private final List<Circle> circles=new ArrayList<>();

    void open(ServerLevel level,BlockPos pos,int tier,UUID id){
        var outcome=choose(tier,level.random.nextInt(100));
        var opener=level.getServer().getPlayerList().getPlayer(id);
        level.playSound(null,pos,SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.BLOCKS,1.3f,1.35f);
        switch(outcome){
            case CACHE -> {
                Item[] resources={Items.IRON_INGOT,Items.GOLD_INGOT,Items.LAPIS_LAZULI,Items.AMETHYST_SHARD};
                drop(level,pos,resources[level.random.nextInt(resources.length)],3+level.random.nextInt(4));
            }
            case FEAST -> drop(level,pos,Items.GOLDEN_CARROT,4);
            case STAR -> {
                drop(level,pos,Items.TOTEM_OF_UNDYING,1);
                level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING,pos.getX()+.5,pos.getY()+1,pos.getZ()+.5,50,.6,.7,.6,.12);
            }
            case AURORA -> {
                drop(level,pos,Items.EXPERIENCE_BOTTLE,3);
                for(var p:near(level,pos,7)){
                    p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,400,0));
                    p.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED,400,0));
                    p.displayClientMessage(Component.literal("Сияние • 20 секунд скорости и спешки"),true);
                }
            }
            case SHARE, ECHO -> {
                boolean share=outcome==Outcome.SHARE;
                drop(level,pos,share?Items.EMERALD:Items.DIAMOND,1);
                circles.add(new Circle(pos,outcome,level.getGameTime()+120));
                String hint=share?"Доля • через 6 с в круге один получит 2 изумруда, двое или больше — по 3."
                    :"Эхо • покинь круг за 6 с, иначе тебя будет видно сквозь стены!";
                for(var p:near(level,pos,12))p.sendSystemMessage(Component.literal(hint));
                if(opener!=null && opener.serverLevel()==level && !pos.closerToCenterThan(opener.position(),12))
                    opener.sendSystemMessage(Component.literal(hint));
            }
        }
        System.out.println("FROST LUCK tier="+tier+" outcome="+outcome);
    }

    private static void drop(ServerLevel level,BlockPos pos,Item item,int count){
        Block.popResource(level,pos,new ItemStack(item,count));
    }

    private static List<ServerPlayer> near(ServerLevel level,BlockPos pos,int radius){
        return level.players().stream().filter(p->p.isAlive() && Integrated.survival(p)
            && pos.closerToCenterThan(p.position(),radius)).toList();
    }

    void clear(){circles.clear();}

    void tick(ServerLevel level){
        if(circles.isEmpty())return;
        long now=level.getGameTime();
        circles.removeIf(circle->{
            long left=circle.deadline-now;
            boolean share=circle.outcome==Outcome.SHARE;
            var pos=circle.pos;
            if(left>0){
                if(left%10==0){
                    for(int i=0;i<32;i++){
                        double a=i*Math.PI/16;
                        level.sendParticles(share?ParticleTypes.HAPPY_VILLAGER:ParticleTypes.WITCH,
                            pos.getX()+.5+5*Math.cos(a),pos.getY()+.8,pos.getZ()+.5+5*Math.sin(a),1,.05,.1,.05,0);
                    }
                    for(var p:near(level,pos,10)){
                        boolean inside=pos.closerToCenterThan(p.position(),5);
                        String state=share?(inside?"Доля • в круге":"Доля • войди в круг")
                            :(inside?"Эхо • выйди из круга!":"Эхо • ты в безопасности");
                        p.displayClientMessage(Component.literal(state+" • "+((left+19)/20)+" с"),true);
                    }
                }
                return false;
            }
            var players=near(level,pos,5);
            for(var p:players){
                if(share){
                    int amount=players.size()>1?3:2;
                    var stack=new ItemStack(Items.EMERALD,amount);
                    if(!p.addItem(stack))p.drop(stack,false);
                    p.sendSystemMessage(Component.literal("Твоя доля • изумрудов: "+amount));
                }else{
                    p.addEffect(new MobEffectInstance(MobEffects.GLOWING,180,0));
                    p.sendSystemMessage(Component.literal("Эхо выдало тебя на 9 секунд."));
                }
                WinterTrail.chime(p);
            }
            System.out.println("FROST CIRCLE "+circle.outcome+" inside="+players.size());
            return true;
        });
    }
}
