package fw.forestproof;

import java.nio.file.*;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

// Not compiled into either archive. Runs only in the throw-away built-in demo.
@Mod("forestproof")
public final class ForestProof {
    public interface Driver {
        void serverStep()throws Exception;
        void clientStep(Minecraft minecraft);
    }
    static volatile Driver driver;
    static final String MODE=System.getProperty("forest.proof","");
    static volatile boolean opened,ready,done,atlasDone;
    static int ui,after,clock,camera,elapsed,action,wait,rendered;
    static ServerLevel l;
    static ServerPlayer p;
    static volatile String frame="";
    static volatile int angle=70;
    static List<String> views;
    public ForestProof(){
        if(!MODE.isEmpty()){
            NeoForge.EVENT_BUS.addListener(ForestProof::client);
            NeoForge.EVENT_BUS.addListener(ForestProof::screen);
            NeoForge.EVENT_BUS.addListener(ForestProof::server);
        }
    }
    static void log(String t){System.out.println("FOREST PROOF "+t);}
    static void exit(String t){log("END "+t);done=true;}
    static void fly(Vec3 v,Vec3 at){
        var d=at.subtract(v);
        p.teleportTo(l,v.x,v.y-p.getEyeHeight(),v.z,(float)Math.toDegrees(Math.atan2(-d.x,d.z)),(float)-Math.toDegrees(Math.atan2(d.y,d.horizontalDistance())));
        p.setDeltaMovement(Vec3.ZERO);p.fallDistance=0;
    }
    static void shot(Minecraft m,String file)throws Exception{
        try(var shot=Screenshot.takeScreenshot(m.getMainRenderTarget())){shot.writeToFile(Path.of("shots",file+".png"));}
        log("PHOTO "+file+" fps="+m.getFps());
    }
    static void nextShot()throws Exception{
        if(!frame.isEmpty())return;
        if(camera>=views.size()){exit("shots="+views.size());return;}
        var s=views.get(camera).split(" ");
        if(elapsed==0){
            angle=Integer.parseInt(s[7]);Vec3 eye=new Vec3(Double.parseDouble(s[1]),Double.parseDouble(s[2]),Double.parseDouble(s[3]));
            Vec3 aim=new Vec3(Double.parseDouble(s[4]),Double.parseDouble(s[5]),Double.parseDouble(s[6]));
            fly(eye,aim);log("VIEW "+s[0]+" "+eye);
        }
        if(++elapsed>=Integer.parseInt(s[8])+(camera==0?38:0)){
            int mobs=0;for(var e:l.getAllEntities())if(e.getTags().contains("whiteforest"))mobs++;
            log("SCENE "+s[0]+" actors="+mobs+" time="+l.getGameTime());
            frame=s[0];elapsed=0;camera++;
        }
    }
    static void openBook(){
        var book=BuiltInRegistries.ITEM.get(ResourceLocation.parse("frostwar:northern_atlas"));
        int i=-1;
        for(int j=0;j<p.getInventory().getContainerSize();j++)if(p.getInventory().getItem(j).is(book)){i=j;break;}
        log("ATLAS issued slot="+i);
        if(i<0){exit("atlas missing");return;}
        if(i>=9){p.getInventory().pickSlot(i);}else p.getInventory().selected=i;
        p.getMainHandItem().use(l,p,InteractionHand.MAIN_HAND);
    }
    static List<String> marked(){dieGuard();
        List<String> marks=new ArrayList<>();
        for(String k:List.of("threshold","memory","cascade","hart","apprentice","vigil","mistress")){
            var a=p.getServer().getAdvancements().get(ResourceLocation.parse("snowroot:forest/"+k));
            if(a==null){throw new IllegalStateException("missing "+k);}
            if(p.getAdvancements().getOrStartProgress(a).isDone())marks.add(k);
        }
        return marks;
    }
    static void dieGuard(){if(!p.isAlive())log("not alive during progress poll");}
    static void progress(){log("PERSONAL "+marked());}
    public static void server(ServerTickEvent.Post e){
        if(!opened||done||e.getServer().isDedicatedServer()||e.getServer().getPlayerList().getPlayers().isEmpty())return;
        try{
            p=e.getServer().getPlayerList().getPlayers().getFirst();l=p.serverLevel();
            if(p.tickCount<25)return;
            if(!ready){
                log("ENTRY "+p.position()+" mode="+p.gameMode.getGameModeForPlayer()+" spawn="+l.getLevelData().getSpawnPos());
                views=Files.readAllLines(Path.of("views.txt"));
                if(!MODE.equals("atlasSeed")&&!MODE.equals("atlasReturn"))progress();ready=true;return;
            }
            if(++clock<20)return;
            if(clock%20==0&&Files.exists(Path.of("stop.txt"))){exit("stop requested");return;}
            if(MODE.startsWith("march")){
                if(driver==null)driver=(Driver)Class.forName("fw.forestproof.March").getConstructor().newInstance();
                driver.serverStep();return;
            }
            if(MODE.equals("hits")){Hits.tick(e);if(Hits.done)exit("hits");return;}
            if(MODE.equals("camp")){Camp.tick();return;}
            if(MODE.equals("use")||MODE.equals("credit")||MODE.equals("reload")){Checks.tick();return;}
            if(MODE.equals("walk")){Walk.tick();return;}
            if(clock==142&&MODE.startsWith("atlas"))openBook();
            if(clock>=35 && (!MODE.startsWith("atlas")||atlasDone)){
                if(MODE.equals("atlasOnly")||MODE.equals("atlasGrid")||MODE.equals("atlasSeed")||MODE.equals("atlasReturn")){exit("atlas");return;}
                if(!p.isSpectator()){p.setGameMode(GameType.SPECTATOR);p.getAbilities().flying=true;p.onUpdateAbilities();}
                if(l.getDayTime()%24000L>11000)l.setDayTime(3500);
                nextShot();
            }
            if(clock>12000)exit("timeout");
        }catch(Throwable ex){ex.printStackTrace();exit("server error");}
    }
    static Object inspect(Object value,String key)throws Exception{
        var field=value.getClass().getDeclaredField(key);field.setAccessible(true);return field.get(value);
    }
    static void cursor(Minecraft m,double x,double y)throws Exception{
        // Internal UI coordinates only. The operating system mouse isn't moved.
        for(String key:List.of("xpos","ypos")){
            var f=MouseHandler.class.getDeclaredField(key);f.setAccessible(true);
            double coord=key.equals("xpos")?x*m.getWindow().getScreenWidth()/m.screen.width:y*m.getWindow().getScreenHeight()/m.screen.height;
            f.setDouble(m.mouseHandler,coord);
        }
    }
    // On slow machines a backlog can consume several ticks without one rendered frame.
    static void screen(net.neoforged.neoforge.client.event.ScreenEvent.Render.Post e){
        if(!atlasDone && MODE.startsWith("atlas") && Minecraft.getInstance().isDemo()
                && (e.getScreen().getClass().getName().equals("northatlas.AtlasScreen") ||
                e.getScreen() instanceof net.minecraft.client.gui.screens.advancements.AdvancementsScreen))rendered++;
    }
    static void checkFocus(Screen v,int i)throws Exception{
        int[] site=((int[][])inspect(v,"entrances"))[i];
        double expectedX=(site[0]+.5+1070)/20-7,expectedZ=(site[2]+.5+4326)/20-7;
        if(!inspect(v,"tab").equals(0)||!inspect(v,"zoom").equals(4)
                ||Math.abs((double)inspect(v,"ux")-expectedX)>.01||Math.abs((double)inspect(v,"uz")-expectedZ)>.01)
            throw new IllegalStateException("Focus "+i+" failed for "+Arrays.toString(site));
        log("SIDE OR ICON "+i+" "+expectedX+" "+expectedZ);
    }
    static void grid(Minecraft m,Screen v,int x,int y,int w,int h,int right,int dw,int b)throws Exception{
        int n=(action-1)/2;
        if(action>=18&&action<=24){
            int offset=action-18, content=h-64;
            cursor(m,v.width/2,y+53+content*(2*offset+1)/14);
        }
        else cursor(m,1,1);
        if(++wait<13||rendered<5)return;
        wait=0;rendered=0;
        if(action==0)v.mouseClicked(right+17,b-10,0);
        else if(action<=16){
            int i=n%4;
            if((action&1)!=0){
                if(n==0)shot(m,"world");
                if(n<4)v.mouseClicked(right+(i%2)*(dw+3)+dw/2,b-(i>=2?63:46),0);
                else{
                    int[] pos=((int[][])inspect(v,"badges"))[i];
                    if(pos[0]<0||pos[1]<0)throw new IllegalStateException("Badge offscreen "+i);
                    v.mouseClicked(pos[0],pos[1],0);
                }
            }else{
                checkFocus(v,i);
                if(n==7)shot(m,"zoom");
                v.mouseClicked(right+17,b-10,0);
            }
        }else if(action==17)v.mouseClicked(x+w+10,y+33+2*Math.min(29,(h-40)/5),0);
        else if(action<=24)shot(m,"goal-"+(action-18));
        else if(action==25)v.mouseClicked(x+35,y+h-29,0);
        else{
            checkFocus(v,3);v.onClose();log("GRID OK");atlasDone=true;
        }
        action++;
    }
    static void book(Minecraft m)throws Exception{
        var v=m.screen;
        if(v instanceof net.minecraft.client.gui.screens.advancements.AdvancementsScreen){
            cursor(m,1,1);
            if(++wait==8){
                rendered=0;
                var data=m.getConnection().getAdvancements();
                var root=data.get(ResourceLocation.parse("snowroot:forest/threshold"));
                if(root==null)throw new IllegalStateException("Advancement missing");
                data.setSelectedTab(root,true);
            }
            if(wait>26&&rendered>=5){shot(m,"native-advancements");v.onClose();atlasDone=true;}
            return;
        }
        if(v==null||!v.getClass().getName().equals("northatlas.AtlasScreen"))return;
        int w=Math.min(440,v.width-45),h=Math.min(306,v.height-15),x=(v.width-w-26)/2,y=(v.height-h)/2;
        int ms=Math.min(w*62/100,h-59), right=x+27+ms,b=y+42+ms,dw=(x+w-15-right)/2;
        if(MODE.equals("atlasGrid")){grid(m,v,x,y,w,h,right,dw,b);return;}
        boolean old=MODE.equals("atlasSeed")||MODE.equals("atlasReturn");
        if(old)cursor(m,1,1);
        else if(action==2)cursor(m,right+dw+9,b-64);
        else if(action==6)cursor(m,x+w-49,y+h-25);
        else cursor(m,1,1);
        if(++wait<15||rendered<5)return;
        wait=0;rendered=0;
        if(old){
            switch(action++){
                case 0->v.mouseClicked(right+17,b-10,0);
                case 1->{
                    if(MODE.equals("atlasSeed"))v.mouseClicked(x+13+ms*.72,y+42+ms*.3,1);
                }
                case 2->{if(MODE.equals("atlasSeed")){
                    for(char c:"Лагерь на перевале".toCharArray())v.charTyped(c,0);
                    v.keyPressed(257,0,0);
                }}
                case 3->{shot(m,"heritage");log("PINS "+inspect(v,"marks"));}
                case 4->{v.onClose();atlasDone=true;}
            }
            return;
        }
        switch(action++){
            case 0->v.mouseClicked(right+17,b-10,0);
            case 1->shot(m,"atlas-all");
            case 2->{shot(m,"atlas-marker");log("PINS "+inspect(v,"marks"));v.mouseClicked(right+dw+9,b-64,0);}
            case 3->{shot(m,"atlas-forest");log("FOCUS "+inspect(v,"zoom")+" "+inspect(v,"ux")+" "+inspect(v,"uz"));}
            case 4->v.mouseClicked(x+w+10,y+33+2*Math.min(29,(h-40)/5),0);
            case 5->shot(m,"achievements");
            case 6->{shot(m,"achievement-last");v.mouseClicked(x+35,y+h-29,0);}
            case 7->{shot(m,"achievement-link");log("LINK "+inspect(v,"tab")+" "+inspect(v,"zoom")+" "+inspect(v,"ux")+" "+inspect(v,"uz"));}
            case 8->{
                var a=m.getConnection().getAdvancements();
                v.onClose();
                if(a.get(ResourceLocation.parse("snowroot:forest/threshold"))!=null)
                    m.setScreen(new net.minecraft.client.gui.screens.advancements.AdvancementsScreen(a));
                else atlasDone=true;
            }
        }
    }
    public static void client(ClientTickEvent.Post e){
        Minecraft m=Minecraft.getInstance();
        if(!m.isDemo())return;
        try{
            m.options.pauseOnLostFocus=false;m.options.hideGui=atlasDone||!MODE.startsWith("atlas");
            if(++ui>55&&m.screen instanceof TitleScreen&&!opened){
                if(!Files.exists(Path.of("saves","Demo_World","level.dat")))throw new IllegalStateException("profile");
                opened=true;log("OPEN "+MODE);m.createWorldOpenFlows().openWorld("Demo_World",m::stop);
            }
            if(m.screen instanceof DemoIntroScreen)m.setScreen(null);
            if(m.level!=null&&m.player!=null&&ready){
                if(!atlasDone&&MODE.startsWith("atlas"))book(m);
                if(MODE.equals("camp")&&m.screen instanceof DeathScreen&&++wait>=27){
                    wait=0;m.player.respawn();m.setScreen(null);
                }
                if(m.options.fov().get()!=angle)m.options.fov().set(angle);
                if(driver!=null)driver.clientStep(m);
                if(MODE.equals("hits"))Hits.client(m);
                if(!frame.isEmpty()){shot(m,frame);frame="";}
            }
            if(m.screen!=null&&ui%110==0)log("ui "+m.screen.getClass().getName());
            if(done&&++after>12)m.stop();
            if(ui>(MODE.startsWith("march")?66000:14000))m.stop();
        }catch(Throwable ex){ex.printStackTrace();m.stop();}
    }
}
