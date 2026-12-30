package fw.aware;

import northatlas.*;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.minecraft.world.*;
import net.minecraft.world.level.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import java.io.*;
import static fw.aware.Chapters.*;

@EventBusSubscriber(modid="frosteye",value=net.neoforged.api.distmarker.Dist.CLIENT)
public final class SeasonView {
    static boolean started; static volatile boolean stop,failed;
    static int st,clock,draws,stage,beat,index,sub,seen,readShots;
    static long changed;
    static boolean sample="sample".equals(System.getProperty("fw.stage"));
    static boolean field=sample||"field".equals(System.getProperty("fw.stage"));
    static volatile int handTask;
    static boolean sealed="sealed".equals(System.getProperty("fw.stage"));
    static volatile boolean trialStarted,hand;
    static boolean all="all".equals(System.getProperty("fw.stage"));
    static final File out=new File(System.getProperty("fw.view"));
    @SubscribeEvent public static void frame(RenderFrameEvent.Post e){
        if(Minecraft.getInstance().screen instanceof LabScreen)draws++;
    }
    static void log(String s){System.out.println("SEASON VIEW "+s);}
    static void check(boolean b,String s){if(!b)throw new AssertionError(s);log("OK "+s);}
    static void snap(Minecraft m,String name){Screenshot.grab(out,name+".png",m.getMainRenderTarget(),c->{});}
    @SubscribeEvent public static void server(ServerTickEvent.Post e){
        var srv=e.getServer();if(srv.getPlayerCount()==0||srv.isDedicatedServer()||stop||failed)return;
        if(field&&handTask>0){
            var p=srv.getPlayerList().getPlayers().getFirst();
            try{
                if(handTask==1){
                    int number=hunternif.mc.impl.atlas.AntiqueAtlas.getAtlasIdData(p.level()).getNextAtlasId();
                    p.getInventory().setItem(40,privateatlas.FolioService.fresh(p,number));
                    p.inventoryMenu.broadcastChanges();p.containerMenu.broadcastChanges();
                }
                if(handTask==2){privateatlas.FolioService.open(p,InteractionHand.OFF_HAND);}
                if(handTask==3){
                    var dest=Season.SITES[5];int x=dest.x(),z=dest.z(),y=dest.y();
                    for(int i=-2;i<=2;i++)for(int j=-2;j<=2;j++){
                        p.level().setBlockAndUpdate(new net.minecraft.core.BlockPos(x+i,y-1,z+j),net.minecraft.world.level.block.Blocks.SNOW_BLOCK.defaultBlockState());
                        for(int k=0;k<4;k++)p.level().setBlockAndUpdate(new net.minecraft.core.BlockPos(x+i,y+k,z+j),net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                    }
                    p.teleportTo(x+.5,y+.05,z+.5);
                }
                if(handTask==4)Alchemy.open(p,null);
                handTask=0;
            }catch(Throwable bad){failed=true;bad.printStackTrace();}
        }
        if(hand&&stage==20){
            var p=srv.getPlayerList().getPlayers().getFirst();
            if(p.containerMenu!=p.inventoryMenu)return;
            hand=false;
            try{
                p.getInventory().selected=SeasonScroll.item(p,true);
                var result=SeasonScroll.GREAT.get().use(p.level(),p,InteractionHand.MAIN_HAND);
                check(result.getResult().consumesAction()&&p.containerMenu instanceof LabMenu,"great scroll right-click from inventory");
            }catch(Throwable bad){failed=true;bad.printStackTrace();}
            return;
        }
        if(++st!=60)return;
        try{
            var p=srv.getPlayerList().getPlayers().getFirst();
            p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            p.getTags().clear();p.getInventory().clearContent();
            if(sample){
                var pos=p.serverLevel().getSharedSpawnPos();
                log("Shared world spawn "+pos);
                p.connection.teleport(pos.getX()+.5,pos.getY()+.1,pos.getZ()+.5,180f,5f);
            }
            SeasonFixture.blank(p);p.getPersistentData().remove(Alchemy.KEY);
            SeasonProgress.prepare(p);SeasonFixture.discover(p,31);
            for(int i=0;i<8;i++)SeasonFixture.record(p,i);
            var n=Season.data(p);n.putInt("sites",sample?0:27);n.putInt("first",7);n.putInt("second",1);
            n.putInt("honors",14);n.putInt("combat",3);n.putInt("kills",61);n.putInt("craft",4);n.putInt("lucky",12);
            for(int i:new int[]{0,0,1,1,1,2})SurvivalSkills.learn(p,i,Codex.rank(p,i));
            for(int i:new int[]{1,2,2,10,3})Alchemy.learn(p,i);
            Alchemy.state(p).putBoolean("tome",true);
            Transmute.learnRank(p);Transmute.learnRank(p);
            for(int i:new int[]{40,41})Codex.learn(p,i);
            Loadout.edit(p,41,-1,0);
            p.getInventory().add(new ItemStack(SeasonScroll.SMALL.get()));
            p.getInventory().add(new ItemStack(SeasonScroll.GREAT.get()));
            log("Atlas fixture "+java.util.Arrays.toString(Season.snapshot(p)));
            Alchemy.open(p,null);
        }catch(Throwable bad){bad.printStackTrace();failed=true;}
    }
    static Object read(Object o,String name)throws Exception{
        var f=o.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(o);
    }
    static void click(SkillBook v,int x,int y){
        var s=v.s;var a=v.origin()+x*v.scale();var b=v.top()+y*v.scale();
        if(!s.mouseClicked(a,b,0))throw new AssertionError("click "+x+" / "+y);
        s.mouseReleased(a,b,0);
    }
    static void next(int k){stage=k;beat=draws=0;changed=System.nanoTime();}
    static long age(){return (System.nanoTime()-changed)/1000000;}
    @SubscribeEvent public static void client(ClientTickEvent.Post e){
        var m=Minecraft.getInstance();if(stop)return;m.options.pauseOnLostFocus=false;
        try{
            if(!started&&m.screen instanceof TitleScreen&&m.getOverlay()==null){
                started=true;org.lwjgl.glfw.GLFW.glfwHideWindow(m.getWindow().getWindow());
                m.createWorldOpenFlows().openWorld("Armory"+System.getProperty("fw.pass"),()->m.stop());return;
            }
            if(!started)return;
            if(failed||++clock>7400)throw new IllegalStateException("Timeout "+st+" / "+stage);
            if(m.level!=null&&m.screen!=null&&m.screen.isPauseScreen()&&!(m.screen instanceof LabScreen))m.setScreen(null);
            if(field&&stage>=30&&stage<=50){
                if(age()>32000)throw new IllegalStateException("field screen timeout "+stage+" "+m.screen);
                if(handTask!=0||age()<900)return;
                m.gui.getChat().clearMessages(false);m.getToasts().clear();m.setWindowActive(true);
                if(stage==30||stage==31||stage==32||stage==33||stage==39||stage==40||stage==41){
                    if(!(m.screen instanceof LabScreen screen)||!screen.tree())return;
                    var v=screen.book;var sp=v.season;
                    if(stage==30||stage==40){
                        click(v,sp.rowX(0)+103,sp.rowY(2)+29);next(stage==30?31:41);return;
                    }
                    if(sample&&stage==31){handTask=1;next(33);return;}
                if(stage==31){
                        snap(m,"21-sites");check(sp.section==4,"world goals");
                        click(v,1540,sp.siteTop(0)+18);check(FieldCompass.selected()==-1,"completed site ignored");
                        click(v,1540,sp.siteTop(2)+18);check(FieldCompass.selected()==2,"pick while no book held");
                        next(32);return;
                    }
                    if(stage==32){
                        snap(m,"22-chosen");click(v,1600,sp.siteTop(2)+18);check(FieldCompass.selected()==-1,"toggle bearing off");
                        handTask=1;next(33);return;
                    }
                    if(stage==33){
                        if(!FieldCompass.held())return;
                        click(v,1550,sp.siteTop(5)+18);check(FieldCompass.selected()==5,"select with physical book");
                        next(34);return;
                    }
                    if(stage==39){click(v,1031,122);next(40);return;}
                    if(stage==41){
                        check((sp.a[Season.SITES_MASK]&32)!=0&&sp.a[16]==5,"surface confirmed and awarded once");
                        snap(m,"29-found");log("COMPLETE failures=0");stop=true;m.stop();return;
                    }
                }
                if(stage==36){
                    if(m.screen!=null)return;
                    snap(m,"25-hand");handTask=2;next(37);return;
                }
                if(stage==38){
                    if(FieldCompass.selected()!=-1)return;
                    check(m.screen!=null,"book open on arrival");snap(m,"28-arrived");
                    m.screen.onClose();handTask=4;next(39);return;
                }
                if(m.screen==null||!m.screen.getClass().getName().equals("privateatlas.FolioScreen"))return;
                var screen=m.screen;
                var view=read(screen,"client");
                var pins=(java.util.Map<?,?>)read(read(read(view,"page"),"content"),"pins");
                check(pins.isEmpty(),"survey is not a journal pin");
                if(stage==34){
                    if(sample){
                        m.options.hideGui=true;check(FieldCompass.choose(0),"sample 0");
                        log("sample pos "+m.player.position());
                        sub=0;next(44);return;
                    }
                    snap(m,"23-compass");log("Book and parchment "+screen.width+"x"+screen.height);
                    check(FieldCompass.selected()==5,"active bearing");
                    check(FieldCompass.fallback(java.util.UUID.randomUUID())==null&&FieldCompass.busy(),"existing journal course has priority");
                    check(FieldCompass.fallback(new java.util.UUID(0,0))!=null&&!FieldCompass.busy(),"resume personal goal after journal");
                    check(FieldCompass.selected()==5,"course switch retains selection");
                    for(int j=0;j<14;j++)screen.mouseScrolled(screen.width/2.,screen.height/2.,0,-1);
                    next(35);return;
                }
                if(stage==44){
                    if(sub==0&&age()<2700)return;
                    check(FieldCompass.selected()==sub,"field bearing "+sub);
                    var destination=Season.SITES[sub];
                    log("distance "+sub+" "+FieldCompass.heading(destination));
                    snap(m,"field-"+sub);sub++;
                    if(sub==8){next(45);return;}
                    check(FieldCompass.choose(sub),"sample "+sub);next(44);return;
                }
                if(stage==45){m.options.hideGui=false;log("COMPLETE failures=0");stop=true;m.stop();return;}
                if(stage==35){snap(m,"24-far");screen.onClose();next(36);return;}
                if(stage==37){
                    snap(m,"26-reopened");
                    Object key=null;
                    for(var hit:(java.util.List<?>)read(screen,"hits"))if(read(hit,"id").equals("stopHere"))key=hit;
                    check(key!=null,"real stop button");
                    int a=(Integer)read(key,"x")+3,b=(Integer)read(key,"y")+5;
                    screen.mouseClicked(a,b,0);screen.mouseReleased(a,b,0);
                    check(FieldCompass.selected()==-1,"stop on field atlas");
                    check(FieldCompass.choose(5),"guide again");
                    handTask=3;next(38);return;
                }
                return;
            }
            if(stage>=21&&stage<=26){
                if(age()<550)return;
                if(stage==21||stage==24){
                    var ct=Class.forName("northatlas.QuestDialog").getDeclaredConstructor(int.class,int.class);
                    ct.setAccessible(true);m.setScreen((Screen)ct.newInstance(stage==21?1:4,0));
                }else{
                    snap(m,"quest-"+stage);
                    if(stage==26){log("COMPLETE failures=0");stop=true;m.stop();return;}
                }
                if(stage==23||stage==26){next(stage+1);return;}
                Screen d=m.screen;int w=Math.min(430,d.width-26),h=Math.min(232,d.height-18),x=(d.width-w)/2,y=(d.height-h)/2;
                int a=x+Math.min(126,w/3),r=x+w-11,choice=(stage==21||stage==24)?1:2;
                check(d.mouseClicked(a+(r-a)*(2*choice+1)/6,y+49,0),"side quest tab "+stage);
                next(stage+1);return;
            }
            if(!(m.screen instanceof LabScreen screen)||!screen.tree())return;
            m.gui.getChat().clearMessages(false);m.getToasts().clear();m.setWindowActive(true);
            var v=screen.book;
            if(draws<2)return;draws=0;beat++;

            if(beat<3||age()<355)return;
            var sp=v.season;int h=v.extra();
            if(stage==0){
                log("slot "+java.util.Arrays.toString(sp.a));
                snap(m,"00-atlas");click(v,1031,122);next(81);return;
            }
            if(stage==81){
                if(field){snap(m,"20-earn");next(30);return;}
                click(v,459,858+h);next(82);return;
            }
            if(stage==82){
                check(sp.section==12,"branch prices");
                snap(m,"00-budget");click(v,1404,852+h);next(1);return;
            }
            if(stage>=1&&stage<=12){
                check(sp.shown()&&sp.section==stage-1,"points tab "+stage);
                snap(m,String.format("%02d-points",stage));
                if(stage<12)click(v,sp.rowX(stage%2)+122,sp.rowY(stage/2)+27);
                else click(v,900,863+h);
                next(stage+1);return;
            }
            if(stage==13){
                check(sp.mode==2,"reset list");
                snap(m,"13-scrolls");
                int j=sp.groups.indexOf(6);check(j>=0,"alchemy available");
                click(v,sp.rowX(j%2)+155,sp.scopeY(j/2)+30);
                next(14);return;
            }
            if(stage==14){
                if(sp.a[Season.NONCE]==0)return;
                snap(m,"14-preview");log("preview "+java.util.Arrays.toString(sp.a));
                check(sp.a[Season.ALLOWED]==0,"no blockers");
                click(v,1400,875+h);next(15);return;
            }
            if(stage==15){
                if(sp.a[Season.COOL]==0)return;
                check(v.rank(91)==0&&v.rank(143)==0&&v.rank(41)>0&&SkillBook.known.contains(143)&&sp.a[Season.MINOR]==0,"reset single branch and retain book");
                snap(m,"15-reset");
                click(v,188,340);next(16);return;
            }
            if(stage==16){
                check(sp.a[Season.ALLOWED]==3,"shared cooldown");
                snap(m,"16-locked");check(v.escape(),"escape closes ledger");next(17);return;
            }
            if(stage==17){
                check(!sp.shown(),"back to atlas");v.select(143);next(18);return;
            }
            if(stage==18){
                snap(m,"17-book");v.go(3,0);next(19);return;
            }
            if(stage==19){
                snap(m,"18-ice");m.player.closeContainer();next(20);hand=true;return;
            }
            if(stage==20&&!hand&&sp.mode==2&&sp.a[Season.NONCE]!=0){
                check(sp.selected==999&&sp.a[Season.ALLOWED]==3,"right-click auto preview and lock");
                snap(m,"19-hand");m.player.closeContainer();next(21);return;
            }
        }catch(Throwable bad){log("FAIL "+bad);bad.printStackTrace();stop=true;m.stop();}
    }
}
