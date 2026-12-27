package fw.theatre;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import static fw.theatre.SnowPlay.at;
import static fw.theatre.Pilot.*;

/** Only for a throwaway copy. The room victories are fixtures. The timing, views,
 * server actions, chunk updates and saved positions of the shutters are real. */
final class Cues {
    private static final BlockPos UP=at(79,38,74),LOW=at(78,32,37);
    private static Bot second;
    private static void test(boolean ok,String name){if(!ok)throw new IllegalStateException(name+" t="+t);log("verified "+name);}
    private static void go(Bot player,BlockPos v){player.teleportTo(v.getX()+.5,v.getY(),v.getZ()+.5);player.setDeltaMovement(0,0,0);player.fallDistance=0;}
    private static String clip(boolean top){
        var prop=(SnowDecor.Prop)w.getBlockEntity(top?at(81,37,74):at(81,31,37));
        return prop.motion==null?"rest":prop.motion.name();
    }
    private static int figures()throws Exception{
        var field=SnowDecor.Prop.class.getDeclaredField("shutters");
        return field.getInt(w.getBlockEntity(at(81,36,54)));
    }
    private static boolean white(BlockPos p){return w.getBlockState(p.above()).is(Blocks.SEA_LANTERN);}
    private static boolean grey(BlockPos p){return w.getBlockState(p.above()).is(Blocks.GRAY_CONCRETE);}
    private static boolean click(Bot player,BlockPos v){
        Bot a=p;
        try{p=player;return use(v);}finally{p=a;}
    }
    static void step()throws Exception{
        if(second!=null){second.doTick();w.getChunkSource().move(second);}
        if(run.startsWith("cueagain")){
            if(t==45){
                test(SnowPlay.done("light2")&&!SnowPlay.done("light1")&&!SnowPlay.done("lights"),"only latched light saved");
                test(white(LOW)&&grey(UP)&&clip(false).equals("power_on")&&clip(true).equals("rest")&&figures()==2,"partial restart cleared flash");
                go(p,UP.south(2).below());
            }
            if(t==60)test(click(p,UP),"restart first reel");
            if(t==99){
                test(white(UP)&&click(p,UP)&&SnowPlay.done("lights")&&figures()==3,"complete both silhouettes and gate");
                test(w.getBlockState(at(36,31,34)).isAir(),"open west gate");
                exit(true,"cues replayed");
            }
            return;
        }
        if(t==45){
            for(String key:new String[]{"jump","cast.light1","cast.light2"})SnowPlay.complete(key);
            RoomFights.recast(w,1);
            go(p,UP.south(2).below());second=spawn(1,LOW.south(2).below());
            test(grey(UP)&&grey(LOW)&&figures()==0,"start with empty screen");
        }
        if(t==60)test(click(p,UP)&&click(second,LOW),"concurrent cue");
        if(t==98){
            test(white(UP)&&white(LOW)&&clip(true).equals("power_on")&&clip(false).equals("power_on"),"simultaneous white");
            test(click(second,LOW)&&SnowPlay.done("light2")&&white(UP)&&figures()==2,"lower lock preserves upper white");
            go(p,at(0,68,0));
        }
        if(t==103){
            test(clip(true).equals("power_off")&&grey(UP)&&white(LOW)&&figures()==2,"reverse partially opened iris");
            var top=(SnowDecor.Prop)w.getBlockEntity(at(81,37,74));
            test(top.age(0)>10,"shutter does not jump to full power");
        }
        if(t==120)go(p,UP.south(2).below());
        if(t==131)test(click(p,UP),"retry upper light");
        if(t==171){
            test(white(UP)&&!SnowPlay.done("light1")&&white(LOW),"save during upper flash");
            w.getServer().tickRateManager().setFrozen(true);
            exit(true,"cue pause");
        }
    }
}
