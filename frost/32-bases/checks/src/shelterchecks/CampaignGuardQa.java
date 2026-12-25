package shelterchecks;

import java.lang.reflect.*;
import java.nio.file.Files;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Read-only bridge check in a real copied campaign and with one actual local
 * player. Never changes the campaign stage, places a base, or grants items. */
@EventBusSubscriber(modid="frostbases_checks")
public final class CampaignGuardQa {
    private static volatile boolean done;
    private static int ticks;
    private static void check(boolean b,String label){if(!b)throw new AssertionError(label);}
    private static Method method(Class<?> c,String n,Class<?>... params)throws Exception{var m=c.getDeclaredMethod(n,params);check(m.trySetAccessible(),"access "+n);return m;}
    private static boolean call(Method m,Object target,Object... args)throws Exception{return (boolean)m.invoke(target,args);}
    @SubscribeEvent public static void tick(ServerTickEvent.Post e){
        if(done||!Boolean.getBoolean("frostbases.campaignQa"))return;
        var server=e.getServer();
        try{
            check(!server.isDedicatedServer()&&!server.isPublished(),"local integrated copy only");
            check(Files.isRegularFile(server.getWorldPath(LevelResource.ROOT).resolve("ALLOW-FROSTBASES-CAMPAIGN-QA")),"explicit disposable world");
            var players=server.getPlayerList().getPlayers();if(players.isEmpty())return;
            check(players.size()==1&&server.isSingleplayerOwner(players.getFirst().getGameProfile()),"actual local owner only");
            if(++ticks<100)return;
            var p=players.getFirst();var w=server.overworld();
            var serviceClass=Class.forName("frostbases.ShelterService");var service=method(serviceClass,"forLevel",Level.class).invoke(null,w);check(service!=null,"live service");
            var field=serviceClass.getDeclaredField("campaign");check(field.trySetAccessible(),"live bridge field");var campaign=field.get(service);var cc=campaign.getClass();
            var integrated=Class.forName("groundwork.Integrated");
            boolean eligible=call(method(cc,"eligible",ServerPlayer.class),campaign,p),rawEligible=call(method(integrated,"questAvailable",ServerPlayer.class),null,p);
            boolean frozen=call(method(cc,"frozen",ServerLevel.class),campaign,w),rawFrozen=call(method(integrated,"freezes",Level.class),null,w);
            check(eligible==rawEligible && frozen==(server.isPaused()||server.tickRateManager().isFrozen()||rawFrozen),"real transfer/pause predicates agree");
            var reserve=method(cc,"reserved",ServerLevel.class,BlockPos.class);BlockPos spawn=w.getSharedSpawnPos();check(call(reserve,campaign,w,spawn),"shared spawn reserved");
            var mayWire=method(serviceClass,"mayWire",ServerPlayer.class,BlockPos.class);check(!call(mayWire,service,p,spawn),"real wiring gate denies protected spawn");
            var common=method(Class.forName("groundwork.Groundwork"),"protects",Level.class,BlockPos.class);
            var zones=new Method[]{method(Class.forName("fw.ll.Zone"),"in",BlockPos.class),method(Class.forName("trace.Trace"),"inside",BlockPos.class),method(Class.forName("fw.theatre.SnowPlay"),"inside",BlockPos.class)};
            // Public entrance coordinates from the official v0.9.13 README, no puzzles or hidden positions.
            var publicSites=new BlockPos[]{new BlockPos(2168,141,-2783),new BlockPos(3856,124,-64),new BlockPos(1662,68,-1597)};
            int reserved=0;BlockPos proven=null;
            for(var at:publicSites)for(int dx:new int[]{-8,0,8})for(int dy:new int[]{-4,0,4})for(int dz:new int[]{-8,0,8}){
                var test=at.offset(dx,dy,dz);boolean expected=call(common,null,w,test);for(var zone:zones)expected|=call(zone,null,test);
                if(expected){check(call(reserve,campaign,w,test),"campaign landmark not protected");reserved++;proven=test;}
            }
            check(reserved>0,"at least one public landmark recognized");
            var base=Class.forName("frostbases.Base");var make=method(base,"create",UUID.class,UUID.class,BlockPos.class,int.class,boolean.class);var fits=method(cc,"fits",ServerLevel.class,base);
            check(!call(fits,campaign,w,make.invoke(null,p.getUUID(),UUID.randomUUID(),spawn,5,false)),"base overlaps protected spawn");
            check(!call(fits,campaign,w,make.invoke(null,p.getUUID(),UUID.randomUUID(),proven,5,false)),"base overlaps protected landmark");
            var outside=new BlockPos((int)Math.floor(w.getWorldBorder().getMaxX())+32,spawn.getY(),spawn.getZ());
            check(!call(fits,campaign,w,make.invoke(null,p.getUUID(),UUID.randomUUID(),outside,5,false)),"base outside actual world border");
            System.out.printf("FROSTBASES OK real campaign predicates eligible=%s frozen=%s; %d public protected samples; protected spawn, landmark and border reject base geometry%n",eligible,frozen,reserved);
            System.out.println("FROSTBASES PASS campaignGuard");done=true;
        }catch(Throwable failure){done=true;System.out.println("FROSTBASES FAIL campaignGuard");failure.printStackTrace();}
    }

    @EventBusSubscriber(modid="frostbases_checks",value=net.neoforged.api.distmarker.Dist.CLIENT)
    public static final class ClientShutdown {
        @SubscribeEvent public static void tick(net.neoforged.neoforge.client.event.ClientTickEvent.Post e){
            if(Boolean.getBoolean("frostbases.campaignQa")&&done)net.minecraft.client.Minecraft.getInstance().stop();
        }
    }
}