package magpieqa;

import net.minecraft.client.*;
import net.minecraft.server.level.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.*;
import net.minecraft.core.BlockPos;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.world.level.block.Blocks;
import java.lang.reflect.*;
import java.util.*;
import java.nio.file.*;

/** Rehearsal cameras on a built-in demo copy only. Scenes are staged, the render,
 * animation, lighting, damage and telegraphs are the running game.
 * Use Live for the complete unscripted boss encounter and HUD. */
final class Film {
    private static final String run=Gallery.run;
    private static final Path folder=Path.of("shots",run);
    private record Camera(String name,int ticks,double x,double y,double d,float yaw,float pitch,
                          double dx,double dy,double dd,float turn,float tilt,boolean play){}
    private static Camera live(String name,int ticks,double x,double y,double d,float yaw,float pitch){
        return new Camera(name,ticks,x,y,d,yaw,pitch,0,0,0,0,0,true);
    }
    private static Camera shot(String name,int ticks,double x,double y,double d,float yaw,float pitch,
                               double dx,double dy,double dd,float turn,float tilt){
        return new Camera(name,ticks,x,y,d,yaw,pitch,dx,dy,dd,turn,tilt,false);
    }
    private static final Camera[] script={
        shot("entrance",79,1.8,73.75,-19,171,10,-2.16,-4.75,10,12,-14),
        shot("prologue",41,0,47.02,47.64,180,-6,.43,.09,3.8,7,-4),
        shot("bench",45,29.88,47.12,66.98,-145,-13,2.1,0,1.58,-21,5),
        live("thread",56,35.42,47,72.40,-92,18),
        live("rag",49,12.41,47,68.18,-22,19),
        live("jumper",58,54.48,47,66.84,165,3),
        shot("panorama",103,61,10.38,-26.751,-174,2,7.23,7.11,6.34,-5,1),
        shot("ice",62,111,37.09,67.48,-123,-7,.42,0,5.46,46,-2),
        shot("lamp",103,82.08,37.21,69.66,163,-6,.84,.17,1.074,-12,-3),
        live("voice",53,62.12,31,34.07,-116,0),
        shot("silhouette",61,79.48,35,48.67,-155,-8,2.26,.17,1.17,-32,-4),
        shot("azure",60,60.4,31.25,8.46,-86,5,8.41,-.94,.39,-8,-7),
        shot("wardrobe",47,14.62,16,34.95,182,-4,-1.34,.3,4.29,-34,-5),
        shot("hem",46,55.55,16.18,38.16,102,-7,-1.1,.118,1.95,-15,2),
        shot("score",47,54.6,16.13,52.92,-168,-9,-.94,0,2.5,4,8),
        live("velvet",53,74.18,3,33,-124,-7),
        shot("pressure",60,93.08,3.535,74.18,163,-12,-1.89,.61,.296,30,-5),
        shot("sconce",53,31.077,3.57,7.324,117,-2,3.42,1.15,.016,24,-2),
        shot("rope",71,28.6,3.54,7,-90,-10,8.27,1.68,0,0,9),
        shot("tallow",49,42.38,7.72,8.898,111,-8,-.25,.126,-.877,25,2),
        shot("dial",100,36.18,6.41,7.12,-92,-27,.671,.051,-.213,2.7f,8),
        shot("regie",114,62.88,12.41,-35.341,178,-7,.255,-.38,4.55,3,11),
        shot("windlass",71,54.16,9.26,-3,-132,-3,11.06,2.36,1.7,-23,-18),
        live("warden",60,42,-18,34,-144,-3),
        shot("tiers",53,112,-23,41,143,5,-2.4,-1.7,4.7,8,-7),
        shot("curtain",103,103,-28,48.6,180,-6,0,-2.16,9,0,-10)
    };
    private Recorder recorder;
    private int index,step=-1,total;
    private volatile Throwable error;
    private volatile boolean parked;
    private static BlockPos at(int x,int y,int d){return new BlockPos(-429+x,y,-3308-d);}
    private static Method method(Class<?> cls,String name,Class<?>... params)throws Exception{
        var v=cls.getDeclaredMethod(name,params);v.setAccessible(true);return v;
    }
    private static void pose(ServerPlayer p,Camera v,double k){
        double x=v.x+k*v.dx,y=v.y+k*v.dy,d=v.d+k*v.dd;
        p.teleportTo(p.serverLevel(),-428.5+x,y,-3307.5-d,v.yaw+(float)k*v.turn,v.pitch+(float)k*v.tilt);
        p.setDeltaMovement(Vec3.ZERO);p.fallDistance=0;
    }
    private static void prepare(ServerPlayer p,Camera v)throws Exception{
        p.stopUsingItem();p.setGameMode(GameType.SPECTATOR);
        if(!p.isAlive())throw new IllegalStateException("Stage player died before "+v.name);
        pose(p,v,0);
        if(!p.serverLevel().getServer().isSingleplayer()||!Files.isRegularFile(Path.of("gallery.qa")))throw new IllegalStateException();
        if(v.name.equals("entrance")){
            p.serverLevel().setDayTime(13150);
            p.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.DIAMOND_HELMET));
            p.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.DIAMOND_CHESTPLATE));
            p.setItemSlot(EquipmentSlot.LEGS,new ItemStack(Items.DIAMOND_LEGGINGS));
            p.setItemSlot(EquipmentSlot.FEET,new ItemStack(Items.DIAMOND_BOOTS));
            p.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.DIAMOND_SWORD));
            p.setItemSlot(EquipmentSlot.OFFHAND,new ItemStack(Items.SHIELD));
        }
        // Only for the rehearsed shots. The dedicated playthrough starts with no flags.
        String unlock=switch(v.name){
            case "panorama"->"jump";
            case "wardrobe"->"lights";
            case "velvet"->"masks";
            case "curtain"->"guard";
            default->"";
        };
        if(!unlock.isEmpty())method(Class.forName("fw.theatre.SnowPlay"),"complete",String.class).invoke(null,unlock);
    }
    private static void direct(ServerPlayer p,Camera v,int t)throws Exception{
        var w=p.serverLevel();
        if(!v.play){
            double progress=(t+.5)/v.ticks;
            pose(p,v,.15*progress+.85*progress*progress*(3.-2.*progress));
            if(v.name.equals("lamp")){
                var pos=at(81,37,74);
                if(t==0||t==12||t==24||t==36||t==58||t==84){
                    var light=switch(t){
                        case 0->Blocks.RED_TERRACOTTA;
                        case 12->Blocks.ORANGE_TERRACOTTA;
                        case 24->Blocks.OCHRE_FROGLIGHT;
                        case 36,84->Blocks.SEA_LANTERN;
                        default->Blocks.GRAY_CONCRETE;
                    };
                    w.setBlock(at(79,39,74),light.defaultBlockState(),18);
                    if(t>24)method(Class.forName("fw.theatre.SnowDecor"),"project",ServerLevel.class,BlockPos.class,boolean.class,boolean.class)
                        .invoke(null,w,pos,t!=58,true);
                }
            }
            if(v.name.equals("pressure")&&t==14){
                var field=Class.forName("fw.theatre.SnowPlay").getDeclaredField("brake");
                field.setAccessible(true);
                var controller=field.get(null);
                method(controller.getClass(),"request",ServerPlayer.class).invoke(controller,p);
            }
            if(v.name.equals("dial")&&(t==13||t==36||t==58)){
                int peg=t==13?4:t==36?2:3;
                method(Class.forName("fw.theatre.FlyRail"),"sync",ServerLevel.class,int.class,boolean.class).invoke(null,w,peg,true);
            }
            if(v.name.equals("regie")&&(t==4||t==55||t==100))
                Gallery.poseLever(w,t==4?1:t==55?2:0);
            if(v.name.equals("silhouette")&&t==1){
                var play=Class.forName("fw.theatre.SnowPlay");
                for(String id:List.of("light1","light2"))method(play,"complete",String.class).invoke(null,id);
                method(play,"syncLights",ServerLevel.class,int.class).invoke(null,w,0);
                method(Class.forName("fw.theatre.SnowDecor"),"play",ServerLevel.class,BlockPos.class,String.class)
                    .invoke(null,w,at(81,36,54),"unfurl");
            }
            if(v.name.equals("curtain")&&t==10)
                method(Class.forName("fw.theatre.SnowDecor"),"play",ServerLevel.class,BlockPos.class,String.class)
                    .invoke(null,w,at(103,-31,74),"part");
            return;
        }
        if(t==0){p.setHealth(p.getMaxHealth());p.setGameMode(GameType.SURVIVAL);}
        if(!p.isAlive())throw new IllegalStateException("Player fell at "+v.name+" +"+t);
        if(t%2==0){
            String kind=switch(v.name){
                case "rag"->"Ragling";
                case "thread"->"Threader";
                case "jumper","warden"->"Performer";
                default->"StageMob";
            };
            var target=w.getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(12,4,12),
                a->a.getClass().getSimpleName().equals(kind)&&a.isAlive()&&p.hasLineOfSight(a)).stream()
                .min(Comparator.comparingDouble(a->a.distanceToSqr(p)));
            if(target.isPresent()){
                var actor=target.get();
                p.lookAt(EntityAnchorArgument.Anchor.EYES,actor.getBoundingBox().getCenter());
                if(t%12==0)System.out.println("FILM actor="+v.name+" "+actor.getType().toShortString()+" range="+actor.distanceTo(p));
            }
        }
    }
    void tick(Minecraft client)throws Exception {
        if(error!=null)throw new IllegalStateException(error);
        var server=client.getSingleplayerServer();
        if(index==script.length){
            recorder.close();index++;
            System.out.println("GALLERY DONE");client.stop();return;
        }
        if(index>script.length)return;
        var v=script[index];
        if(step<0){
            parked=false;
            client.options.fov().set(switch(v.name){
                case "panorama"->82;
                case "sconce","tallow"->71;
                case "thread"->55;
                case "rag","voice"->62;
                case "jumper","warden","velvet"->66;
                default->78;
            });
            server.execute(()->{
                try{prepare(server.getPlayerList().getPlayers().getFirst(),v);parked=true;}catch(Throwable ex){error=ex;}
            });
            step=0;
            return;
        }
        if(!parked)return;
        int hold=index==0?106:v.name.equals("panorama")?72:32;
        int t=step++-hold;
        if(t<0)return;
        if(t==0)System.out.println("FILM scene="+v.name+" start="+total+" tick="+client.level.getGameTime());
        server.execute(()->{
            try{direct(server.getPlayerList().getPlayers().getFirst(),v,t);}catch(Throwable ex){error=ex;}
        });
        client.options.hideGui=true;
        if(recorder==null)recorder=new Recorder(client,folder);
        int keep=v.name.equals("lamp")?(t==14?1:t==53?2:t==79?3:0):
            v.name.equals("dial")?(t==10?1:t==53?2:t==84?3:0):
            t==v.ticks/3?1:t==v.ticks*2/3?2:t==v.ticks-3?3:0;
        recorder.frame(client,keep==0?null:folder.resolve(v.name+keep+".png"));
        total++;
        if(t==v.ticks-1){
            System.out.println("FILM end="+total+" tick="+client.level.getGameTime()+" fps="+client.getFps());
            index++;step=-1;
        }
    }
}
