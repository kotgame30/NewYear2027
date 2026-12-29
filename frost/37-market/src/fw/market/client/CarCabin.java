package fw.market.client;

import fw.market.*;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;

/** Use is intercepted only over a usable, unoccluded car part or in this car's seat. */
@EventBusSubscriber(modid="frostmarket",value=Dist.CLIENT)
public final class CarCabin {
    private static boolean held;
    private static Gelik prompted;
    // Consumed synchronously by the single world renderer. The portrait does not draw a car.
    private static final double[] doors=new double[4],contact=new double[4],travel=new double[4];
    private static Gelik hoverCar;
    private static long hoverTick;
    private static int handle=-1;
    static void draw(Mesh m,Foma f,double rear,int mask,double time,float partial,net.minecraft.world.phys.Vec3 centre){
        var car=Gelik.cabin(f);
        if(car==null){GelikArt.draw(m,rear,true,mask,time);return;}
        for(int i=0;i<4;i++){
            doors[i]=car.opening(i,partial);
            contact[i]=f.contact(i,partial);
            travel[i]=f.wheel(i,partial);
        }
        var mc=Minecraft.getInstance();
        if(mc.options.getCameraType().isFirstPerson()&&mc.getCameraEntity()==mc.player&&seated(mc)==car)
            m.seat(car.seat(mc.player));
        int hover=-1;
        if(mc.screen==null&&!mc.options.hideGui&&mc.player!=null&&mc.getCameraEntity()==mc.player&&!mc.player.isPassenger()){
            // Only the highlight is sampled at tick rate. The actual click always raycasts again.
            if(hoverCar!=car||hoverTick!=f.level().getGameTime()){
                hoverCar=car;hoverTick=f.level().getGameTime();handle=car.handle(mc.player);
            }
            hover=handle;
        }
        var under=net.minecraft.core.BlockPos.containing(centre).below();
        boolean ice=f.level().getBlockState(under).is(net.minecraft.world.level.block.Blocks.ICE);
        GelikArt.drawCabin(m,rear,car.lamps(),mask,time,doors,car.radio(),car.dome(),car.press(partial),
            f.wheel(partial),f.steering(partial),f.driveSpeed(partial),f.brakes(),f.hazards(),f.backing(),f.lid(partial),hover,
            ice,f.level().getSkyDarken()>4,car.lockedHandle(),new GelikArt.Suspension(f.bodyPitch(partial),f.bank(partial),contact,travel));
    }

    private static Gelik seated(Minecraft mc){
        return mc.player!=null&&mc.player.getVehicle() instanceof Gelik g&&g.seat(mc.player)>=0?g:null;
    }
    // A held atlas or gun can cover the parcel and the clerk's face.
    // Suppress only the first-person hand pass while reading the road book.
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void reading(net.neoforged.neoforge.client.event.RenderHandEvent event){
        if(Minecraft.getInstance().screen instanceof MarketScreen market&&market.book())event.setCanceled(true);
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        Minecraft mc=Minecraft.getInstance();
        if(hoverCar!=null&&(hoverCar.isRemoved()||hoverCar.level()!=mc.level))hoverCar=null;
        if(!mc.options.keyUse.isDown())held=false;
        var car=seated(mc);
        var f=car==null?null:car.foma();
        // Vanilla can tick the passenger before the separate driver entity.
        // Once both have ticked, use the same pair of poses as the renderer.
        // At cruising speed even one old pose puts the eye inside the headrest.
        if(f!=null&&f.travelling()&&!mc.isPaused())car.positionRider(mc.player);
        if(f==null||f.travelling()||!(f.emergency()||f.departing())){prompted=null;return;}
        int seat=car.seat(mc.player);
        if(seat<=0||!f.rideOffered()||f.ridingAlong(seat)||prompted==car)return;
        if(mc.getCameraEntity()!=mc.player||mc.getOverlay()!=null||mc.screen!=null&&!(mc.screen instanceof Console))return;
        prompted=car;
        if(mc.screen==null)mc.setScreen(new Console(car,true));
    }
    private static boolean press(Minecraft mc){
        if(mc.player==null||mc.level==null||mc.screen!=null||mc.getOverlay()!=null||
            mc.getCameraEntity()!=mc.player||mc.player.isSpectator()||!mc.player.isAlive())return false;
        Gelik car=seated(mc);
        if(car==null){
            if(mc.player.isUsingItem())return false;
            car=Gelik.focus(mc.player);
            if(car==null)return false;
            CarInput.touch(car,mc.player);
            return true;
        }
        int button=car.instrument(mc.player);
        if(button!=0)CarInput.send(car,button);
        else mc.setScreen(new Console(car));
        return true;
    }
    // Handle a physical click once, before use can become firearm aim or a repeated
    // held action. Remapped keyboard/controller use takes the second path.
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void mouse(InputEvent.MouseButton.Pre event){
        if(event.getAction()!=1)return;
        var mc=Minecraft.getInstance();
        if(mc.mouseHandler.isMouseGrabbed()&&mc.options.keyUse.isActiveAndMatches(
            InputConstants.Type.MOUSE.getOrCreate(event.getButton()))&&press(mc))event.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void use(InputEvent.InteractionKeyMappingTriggered event){
        if(!event.isUseItem()||event.getHand()!=InteractionHand.MAIN_HAND)return;
        var mc=Minecraft.getInstance();
        if(!held&&!press(mc))return;
        held=mc.options.keyUse.isDown();
        event.setSwingHand(false);
        event.setCanceled(true);
    }
    private static String label(int key){
        return switch(key){
            case CarInput.HORN->"Клаксон";
            case CarInput.RADIO->"Радио";
            case CarInput.HEAD->"Фары";
            case CarInput.CEILING->"Плафон";
            case CarInput.DOOR->"Дверь";
            case CarInput.LEAVE->"Выйти";
            default->"Панель";
        };
    }
    /** Low, transparent instrument panel. All functions are available without memorising a key. */
    private static final class Console extends Screen {
        private final Gelik car;
        private final boolean openedOnRoad;
        private final boolean prompt;
        private int x,y,seat,down;
        Console(Gelik car){this(car,false);}
        Console(Gelik car,boolean prompt){
            super(Component.literal("Салон Гелика"));
            this.prompt=prompt;
            this.car=car;openedOnRoad=car.foma()!=null&&car.foma().travelling();
        }
        @Override public boolean isPauseScreen(){return false;}
        @Override protected void init(){
            x=width/2-141;y=height-118;
            seat=car.seat(minecraft.player);
        }
        @Override public void tick(){
            var f=car.foma();
            if(seated(minecraft)!=car||f==null||!openedOnRoad&&f.travelling()||
                prompt&&(f.ridingAlong(seat)||!f.rideOffered()))onClose();
        }
        private boolean allowed(int key){
            var f=car.foma();
            if(f==null||seat<0)return false;
            if(key==CarInput.LEAVE)return true;
            if(f.travelling())return key==CarInput.CEILING||seat==1&&key==CarInput.RADIO;
            if(key==CarInput.RIDE)return seat>0&&(f.rideOffered()||f.ridingAlong(seat));
            if(f.emergency())return seat>0&&(key==CarInput.DOOR||key==CarInput.CEILING);
            if(f.departing()&&(!f.rideOffered()||seat==0))return false;
            return key>=1&&key<=6&&(seat==0||key!=CarInput.HEAD&&key!=CarInput.HORN);
        }
        private int at(double mx,double my){
            if(allowed(CarInput.RIDE)&&mx>=x&&mx<x+282&&my>=y+82&&my<y+103)return CarInput.RIDE;
            if(mx<x+7||mx>=x+275||my<y+28||my>=y+58)return 0;
            return 1+(int)((mx-x-7)/45);
        }
        private void press(int key){
            if(!allowed(key)||seated(minecraft)!=car)return;
            CarInput.send(car,key);
            if(key==CarInput.LEAVE)onClose();
        }
        @Override public boolean mouseClicked(double mx,double my,int button){
            int key=at(mx,my);
            if(button==0&&key!=0){press(key);return true;}
            onClose();
            return true;
        }
        @Override public boolean keyPressed(int code,int scan,int mods){
            // OS key repeat must not cancel an accepted trip or cycle stations.
            if(code>=49&&code<=55){
                int bit=1<<(code-49);
                if((down&bit)==0){down|=bit;press(code-48);}
                return true;
            }
            if(minecraft.options.keyShift.matches(code,scan)){press(CarInput.LEAVE);return true;}
            return super.keyPressed(code,scan,mods);
        }
        @Override public boolean keyReleased(int code,int scan,int mods){
            if(code>=49&&code<=55){down&=~(1<<(code-49));return true;}
            return super.keyReleased(code,scan,mods);
        }
        // Top view, windscreen up. Gold marks the local seat, pale grey another
        // occupant, green a confirmed seat. Each door reports its actual stroke.
        private void seats(GuiGraphics g,Foma f,float partial){
            int cx=x+89,top=y+5;
            g.fill(cx-9,top,cx+9,top+16,0xff121419);
            g.fill(cx-6,top+1,cx+6,top+3,car.lamps()?0xffffedc6:0xff65727c);
            for(int i=0;i<4;i++){
                int dir=(i&1)==0?-1:1,cy=top+(i<2?6:12);
                int px=cx+dir*4;
                int color=i==seat?0xffffbb56:f!=null&&f.ridingAlong(i)?0xff79d3b5:car.occupiedSeat(i)?0xffc7d1dc:0xff343b46;
                g.fill(px-2,cy-2,px+2,cy+2,color);
                double gap=car.opening(i,partial);
                int edge=cx+dir*(9+(int)Math.round(4*gap));
                g.fill(edge-1,cy-2,edge+1,cy+2,gap>.02?0xffff9550:0xff717987);
            }
            if(f!=null&&f.hazards()&&f.level().getGameTime()%17<8){
                g.fill(cx-10,top,cx-7,top+2,0xffffa339);
                g.fill(cx+7,top,cx+10,top+2,0xffffa339);
            }
        }
        @Override public void render(GuiGraphics g,int mx,int my,float partial){
            if(seat<0)return;
            var options=minecraft.options;
            int hot=at(mx,my);
            g.fill(x+2,y+3,x+284,y+82,0x91090506);
            g.fill(x,y,x+282,y+79,0xff707982);
            g.fill(x+1,y+1,x+281,y+78,0xff17191f);
            g.fill(x+3,y+3,x+279,y+24,0xff483227);
            g.fill(x+7,y+22,x+275,y+23,0xff926749);
            seats(g,car.foma(),partial);
            boolean alert=car.foma()!=null&&car.foma().emergency();
            g.drawString(font,alert?"ТРЕВОГА":seat==0?"ЗА РУЛЁМ":seat==1?"ШТУРМАН":"ЗАДНИЙ РЯД",x+10,y+9,alert?0xffffa768:0xfff0d7b4,false);
            g.fill(x+109,y+6,x+272,y+20,0xff120f0c);
            String tune=switch(car.radio()){
                case 1->"FM  1   ROCK";
                case 2->"FM  2   POP";
                default->"РАДИО ВЫКЛ";
            };
            g.drawString(font,tune,x+114,y+9,0xffffae50,false);
            for(int k=0;k<11;k++){
                int level=car.radio()==0?1:2+(int)(4+3*Math.sin((car.tickCount+partial)*.42+1.67*k));
                g.fill(x+225+4*k,y+17-level,x+227+4*k,y+17,0xffdfa454);
            }
            for(int button=1;button<=6;button++){
                int left=x+7+45*(button-1);
                boolean on=switch(button){
                    case CarInput.HORN->car.press(partial)>0;
                    case CarInput.RADIO->car.radio()!=0;
                    case CarInput.HEAD->car.lamps();
                    case CarInput.CEILING->car.dome();
                    case CarInput.DOOR->car.doorOpen(seat);
                    default->false;
                };
                boolean active=allowed(button);
                int ink=!active?0xff76808a:hot==button?0xffffde9e:0xffe4e6ed;
                g.fill(left,y+28,left+42,y+58,0xff080c10);
                g.fill(left+1,y+29,left+41,y+56,hot==button&&active?0xff52565f:0xff30363f);
                g.fill(left+1,y+29,left+41,y+30,on?0xffffad47:0xff646c77);
                g.drawString(font,Integer.toString(button),left+4,y+32,ink,false);
                g.fill(left+26,y+34,left+37,y+37,on?0xffffab3d:0xff18191d);
                g.drawCenteredString(font,label(button),left+21,y+44,ink);
            }
            var f=car.foma();
            String text=hot!=0&&!allowed(hot)?f!=null&&f.travelling()?"Недоступно на ходу":
                alert?"Недоступно при тревоге":hot==CarInput.HEAD||hot==CarInput.HORN?"Доступно за рулём":"Идёт посадка":switch(hot){
                case CarInput.HEAD,CarInput.HORN->seat==0?
                    hot==CarInput.HEAD?"Переключить ближний свет":"Подать короткий сигнал":"Доступно за рулём";
                case CarInput.RADIO->"Рок   /   поп   /   выключить";
                case CarInput.CEILING->"При открытых дверях свет включается сам";
                case CarInput.DOOR->car.doorOpen(seat)?"Закрыть свою дверь":"Открыть свою дверь";
                case CarInput.LEAVE->"Выйти из машины";
                case CarInput.RIDE->f!=null&&f.ridingAlong(seat)?"Отказаться от поездки":"Подтвердить поездку на эту остановку";
                default->"1–6   ·   Esc — осмотреться   ·   "+options.keyShift.getTranslatedKeyMessage().getString()+" — выйти";
            };
            g.drawCenteredString(font,text,x+141,y+64,0xffc7d1dc);
            if(f!=null&&allowed(CarInput.RIDE)){
                boolean going=car.foma().ridingAlong(seat);
                g.fill(x,y+82,x+282,y+103,going?0xff75b9ae:0xffd49b5c);
                g.fill(x+1,y+83,x+281,y+102,hot==CarInput.RIDE?0xff554434:0xff1d242a);
                String action=going?"7   Отменить":alert?"7   Уехать с Фомой":"7   Поехать";
                g.drawCenteredString(font,action+"   ·   "+f.destination()+"   "+f.metres()+" м",
                    x+141,y+88,going?0xffabefe0:0xffffd6a2);
            }else if(f!=null&&seat>0&&!f.destination().isEmpty()&&(f.travelling()||f.ridingAlong(seat))){
                g.fill(x,y+82,x+282,y+103,0xff75b9ae);
                g.fill(x+1,y+83,x+281,y+102,0xff1d242a);
                g.drawCenteredString(font,f.destination()+"   ·   "+f.metres()+" м   ·   "+
                    (f.roadside()?"Обочина":f.backing()?"Задний ход":Math.round(f.driveSpeed(partial)*72)+" км/ч"),x+141,y+88,0xffabefe0);
            }
        }
    }
}
