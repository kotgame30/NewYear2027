package lynx.qa;

import java.nio.file.*;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@Mod("lynxsurvey")
public class Survey {
    int t,wait,index;
    Runner bot;
    Traverse camera;
    Cast subjects;
    boolean opened;
    final String mode=System.getProperty("lynx.qa","");
    List<String> shots;
    FrameProbe probe;
    public Survey() throws Exception{
        if(mode.isEmpty()||!Files.isRegularFile(Path.of(".lys-owned")))throw new IllegalStateException("QA mode only");
        shots=Files.readAllLines(Path.of("shots.csv"));
        if(mode.equals("stress")||mode.equals("exposure")){
            var selected=java.util.Set.of("A1","A3a","A5","B2","B3","B5","C1","C2","C5a","D1","D2","D5","D6","E2","Rail");
            shots=shots.stream().filter(s->selected.contains(s.split(",")[0])).toList();
            if(shots.size()!=selected.size())throw new IllegalStateException("Camera list");
            probe=new FrameProbe();
        }
        NeoForge.EVENT_BUS.addListener(this::tick);
        if(mode.equals("cast"))NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGHEST,
            (net.neoforged.neoforge.client.event.RenderLevelStageEvent e)->{
                if(subjects!=null)subjects.hand.sample(subjects,e);
            });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.sound.PlaySoundEvent e)->{
            if(bot!=null)bot.recorder.request(e);
            if(camera!=null)camera.recorder.request(e);
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post e)->{
            if(e.getEntity() instanceof ServerPlayer player){
                var attacker=e.getSource().getEntity();
                System.out.println("LYS IMPACT "+player.level().getGameTime()+" "+e.getSource().getMsgId()+
                        " "+(attacker==null?"world":attacker.getType().toShortString())+" "+e.getOriginalDamage()+
                        " "+e.getNewDamage()+" "+e.getBlockedDamage());
            }
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.living.LivingDeathEvent e)->{
            var who=e.getEntity();
            if(who.level().isClientSide)return;
            var n=who.getPersistentData();
            if(n.contains("spot")||who instanceof fw.lynx.Lynx){
                System.out.println("LYS CASUALTY "+n.getString("spot")+" "+who.getName().getString()+" at "+who.position()
                        +" t="+who.level().getGameTime()+" chief="+n.getBoolean("dlOfficer")+" special="+n.getBoolean("dlAnswered")
                        +" player="+(e.getSource().getEntity() instanceof ServerPlayer));
            }
        });
    }
    static void frame(Minecraft mc,String name){
        try(var im=Screenshot.takeScreenshot(mc.getMainRenderTarget())){
            im.writeToFile(Path.of("shots",name+".png"));
        }catch(Exception e){throw new RuntimeException(e);}
    }
    // Only the disposable isolated QA instance ever loads this mod. Toggle
    // bloom for a pair of captures with the exact same camera and model.
    final boolean lenses=Boolean.getBoolean("lynx.lenses");
    void setGlow(boolean state){
        try{
            var field=Class.forName("fw.north.FrostGlass").getDeclaredField("ready");
            field.setAccessible(true);
            if(field.getBoolean(null)==state)throw new IllegalStateException("unexpected lens state");
            field.setBoolean(null,state);
        }catch(Exception e){throw new RuntimeException(e);}
    }
    void testScreen(net.minecraft.server.level.ServerLevel level){
        for(int x=3851;x<=3853;x++)for(int y=125;y<=127;y++){
            var p=new net.minecraft.core.BlockPos(x,y,-59);
            if(!level.getBlockState(p).isAir())throw new IllegalStateException("occupied lens fixture");
            level.setBlock(p,net.minecraft.world.level.block.Blocks.DEEPSLATE.defaultBlockState(),18);
        }
    }
    void tick(ClientTickEvent.Post e){
        Minecraft mc=Minecraft.getInstance();
        if(!mc.isDemo())return;
        if(Files.exists(Path.of("end.capture"))){
            if(camera!=null)camera.recorder.close();
            if(bot!=null)bot.recorder.close();
            mc.stop();return;
        }
        if(++wait%200==0)System.out.println("LYS SCREEN "+mc.screen);
        if(!opened&&wait>60&&mc.screen instanceof net.minecraft.client.gui.screens.TitleScreen){
            opened=true;mc.createWorldOpenFlows().openWorld(mode.equals("mortal")?"LynxPass":"Demo_World",mc::stop);return;
        }
        if(mc.screen instanceof net.minecraft.client.gui.screens.DemoIntroScreen)mc.setScreen(null);
        var srv=mc.getSingleplayerServer();
        if(srv==null||mc.level==null||mc.player==null||mc.gameMode==null)return;
        if(mode.equals("cast")){
            if(subjects==null)subjects=new Cast();subjects.tick(mc);return;
        }
        if(mode.equals("film")){
            if(camera==null)camera=new Traverse();camera.tick(mc);return;
        }
        if(probe==null&&!mode.equals("shots")){
            if(bot==null)bot=new Runner(mc);
            bot.tick();return;
        }
        if(index>=shots.size()){if(++t==15){System.out.println("LYS DONE");mc.stop();}return;}
        String[] a=shots.get(index).split(",");
        if(++t==1){
            mc.options.hideGui=true;
            System.out.println("LYS FOCUS "+a[0]);
            srv.execute(()->{
                ServerPlayer p=srv.getPlayerList().getPlayers().getFirst();
                p.setGameMode(GameType.SPECTATOR);
                boolean dusk=a[0].startsWith("Rail")||a[0].endsWith("Dusk");
                srv.overworld().setDayTime(dusk?13230:6000);
                if(lenses&&a[0].equals("Occluded"))testScreen(srv.overworld());
                p.teleportTo(srv.overworld(),Double.parseDouble(a[1]),Double.parseDouble(a[2]),Double.parseDouble(a[3]),Float.parseFloat(a[4]),Float.parseFloat(a[5]));
            });
        }
        if(probe!=null){
            int settle=index==0?161:73;
            if(t<settle)return;
            if(mc.screen!=null||!mc.level.hasChunkAt(mc.player.blockPosition())){
                probe.active=false;t=settle-1;return;
            }
            if(mode.equals("exposure")){
                // A/B/B/A and B/A/A/B at adjacent sites. Wait six ticks
                // after the switch, then keep two seconds per sample.
                int round=(t-settle)/47,frame=(t-settle)%47;
                boolean flip=index%2!=0;
                boolean glow=(round==0||round==3)!=flip;
                if(frame==0&&(round==1||round==3||round==0&&flip))setGlow(glow);
                if(frame==6)probe.arm();
                if(frame==46){
                    probe.stop(a[0]+"-"+(glow?"lit":"unlit")+"-"+round);
                    if(round==3){
                        if(flip)setGlow(true);
                        t=0;index++;
                    }
                }
                return;
            }
            if(t==settle)probe.arm();
            if(t==settle+61){
                probe.stop(a[0]);
                frame(mc,"bench-"+a[0]);t=0;index++;
            }
            return;
        }
        int settle=index==0?130:44;
        if(lenses){
            if(t<settle)return;
            if(mc.screen!=null||!mc.level.hasChunkAt(mc.player.blockPosition())){t=settle-1;return;}
            if(t==settle){
                if(a[0].equals("Extinguished")){
                    var board=mc.level.getScoreboard();
                    var key=net.minecraft.world.scores.ScoreHolder.forNameOnly("rear");
                    board.getOrCreatePlayerScore(key,board.getObjective("north")).set(1);
                }
                setGlow(false);
            }
            if(t==settle+3){frame(mc,a[0]+"-off");setGlow(true);}
            if(t<settle+7)return;
        }
        if(t>=settle&&mc.screen==null&&mc.level.hasChunkAt(mc.player.blockPosition())){
            System.out.println("LYS SHOT "+a[0]+" "+mc.player.position()+" fps="+mc.getFps());
            frame(mc,a[0]);t=0;index++;
        }
    }
}
