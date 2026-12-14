package groundwork;

import java.util.*;
import groundwork.LuckyTable.Effect;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.DustParticleOptions;
import org.joml.Vector3f;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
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
    private record Circle(BlockPos pos,Effect effect,long deadline){}
    private static final DustParticleOptions ICE_EDGE=new DustParticleOptions(new Vector3f(.03f,.5f,1f),1.45f);
    private record SoundTrail(BlockPos pos,Effect effect,long start,int direction){}
    private final List<Circle> circles=new ArrayList<>();
    private final List<SoundTrail> trails=new ArrayList<>();

    void open(ServerLevel level,BlockPos pos,int tier,UUID id,LuckyTable.Row row,int warning){
        if(!row.items().isEmpty()){
            String key=row.items().get(level.random.nextInt(row.items().size()));
            var item=BuiltInRegistries.ITEM.get(ResourceLocation.parse(key));
            int amount=row.min()+level.random.nextInt(row.max()-row.min()+1);
            Block.popResource(level,pos,new ItemStack(item,amount));
        }
        level.playSound(null,pos,SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.BLOCKS,1.3f,1.35f);
        switch(row.effect()){
            case NONE -> {}
            case STAR -> level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING,pos.getX()+.5,pos.getY()+1,
                pos.getZ()+.5,50,.6,.7,.6,.12);
            case AURORA -> {
                for(var p:near(level,pos,7)){
                    p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,400,0));
                    p.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED,400,0));
                    p.displayClientMessage(Component.literal("Сияние • 20 секунд скорости и спешки"),true);
                }
            }
            case STEPS, CHOIR -> trails.add(new SoundTrail(pos,row.effect(),level.getGameTime(),level.random.nextInt(8)));
            case SHARE, ECHO, FROST -> {
                int seconds=row.effect()==Effect.SHARE?6:warning;
                circles.add(new Circle(pos,row.effect(),level.getGameTime()+20L*seconds));
                String hint=switch(row.effect()){
                    case SHARE -> "Доля • через 6 с в круге один получит 2 изумруда, двое или больше — по 3.";
                    case ECHO -> "Эхо • покинь круг за "+seconds+" с, иначе тебя будет видно сквозь стены!";
                    case FROST -> "Стужа • выйди из круга за "+seconds+" с, иначе замедлишься на 6 секунд!";
                    default -> throw new IllegalStateException();
                };
                for(var p:near(level,pos,12))p.sendSystemMessage(Component.literal(hint));
                var opener=level.getServer().getPlayerList().getPlayer(id);
                if(opener!=null && opener.serverLevel()==level && !pos.closerToCenterThan(opener.position(),12))
                    opener.sendSystemMessage(Component.literal(hint));
            }
        }
        System.out.println("FROST LUCK tier="+tier+" outcome="+row.effect()+" row="+row.id());
    }

    private static List<ServerPlayer> near(ServerLevel level,BlockPos pos,int radius){
        return level.players().stream().filter(p->p.isAlive() && Integrated.survival(p)
            && pos.closerToCenterThan(p.position(),radius)).toList();
    }

    void clear(){circles.clear();trails.clear();}

    // Local spatial audio and particles only. Nothing is spawned or written into the terrain.
    private static boolean playTrail(ServerLevel level,SoundTrail trail,long now){
        long age=now-trail.start;
        if(age>54)return true;
        if(age%6!=0)return false;
        int beat=(int)(age/6);
        boolean choir=trail.effect==Effect.CHOIR;
        double angle=(trail.direction+(choir?beat*3:0))*Math.PI/4;
        double radius=choir?3:8-beat;
        var pos=trail.pos.offset((int)Math.round(radius*Math.cos(angle)),0,(int)Math.round(radius*Math.sin(angle)));
        if(choir){
            level.playSound(null,pos,beat==8?SoundEvents.CHICKEN_EGG:SoundEvents.CHICKEN_AMBIENT,
                SoundSource.BLOCKS,1.2f,.65f+beat*.16f);
            level.sendParticles(ParticleTypes.NOTE,pos.getX()+.5,pos.getY()+1.4,pos.getZ()+.5,0,beat/10.0,0,0,1);
        }else{
            level.playSound(null,pos,SoundEvents.GRASS_STEP,SoundSource.BLOCKS,1.15f,.85f+beat%2*.25f);
            level.sendParticles(ParticleTypes.CLOUD,pos.getX()+.5,pos.getY()+.25,pos.getZ()+.5,3,.13,.06,.13,.01);
        }
        if(beat<8)return false;
        String end=choir?"Куриный хор • на бис!":"Чужие шаги • след оборвался у блока…";
        for(var p:near(level,trail.pos,10))p.displayClientMessage(Component.literal(end),true);
        System.out.println("FROST TRAIL "+trail.effect+" complete");
        return true;
    }

    void tick(ServerLevel level){
        if(circles.isEmpty() && trails.isEmpty())return;
        long now=level.getGameTime();
        trails.removeIf(trail->playTrail(level,trail,now));
        circles.removeIf(circle->{
            long left=circle.deadline-now;
            boolean share=circle.effect==Effect.SHARE;
            boolean frost=circle.effect==Effect.FROST;
            var pos=circle.pos;
            if(left>0){
                if(!share && left%20==0)
                    level.playSound(null,pos,SoundEvents.NOTE_BLOCK_PLING.value(),SoundSource.BLOCKS,
                        1.15f,left<=20?1.9f:left<=40?1.5f:1f);
                if(left%10==0){
                    int points=frost?48:32;
                    for(int i=0;i<points;i++){
                        double a=i*2*Math.PI/points;
                        var particle=share?ParticleTypes.HAPPY_VILLAGER:!frost?ParticleTypes.WITCH:
                            i%3==0?ParticleTypes.SNOWFLAKE:ICE_EDGE;
                        level.sendParticles(particle,pos.getX()+.5+5*Math.cos(a),pos.getY()+.8,
                            pos.getZ()+.5+5*Math.sin(a),frost?2:1,.05,.1,.05,0);
                    }
                    for(var p:near(level,pos,10)){
                        boolean inside=pos.closerToCenterThan(p.position(),5);
                        String state=share?(inside?"Доля • в круге":"Доля • войди в круг")
                            :(frost?"Стужа":"Эхо")+(inside?" • выйди из круга!":" • ты в безопасности");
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
                }else if(frost){
                    p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,120,1));
                    p.sendSystemMessage(Component.literal("Стужа замедлила тебя на 6 секунд."));
                }else{
                    p.addEffect(new MobEffectInstance(MobEffects.GLOWING,180,0));
                    p.sendSystemMessage(Component.literal("Эхо выдало тебя на 9 секунд."));
                }
                WinterTrail.chime(p);
            }
            System.out.println("FROST CIRCLE "+circle.effect+" inside="+players.size());
            return true;
        });
    }
}
