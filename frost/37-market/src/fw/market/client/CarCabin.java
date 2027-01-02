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
    private static Gelik aboard;
    // Keep armour, the current skin and the normal renderer's equipment layers.
    // The vanilla sitting model is wider than the seat with an item in hand.
    // Fit its pelvis to the cushion instead of scaling about world ground.
    private static final java.util.Map<com.mojang.blaze3d.vertex.PoseStack.Pose,com.mojang.blaze3d.vertex.PoseStack.Pose>
        fitted=new java.util.WeakHashMap<>();
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void passenger(RenderPlayerEvent.Pre event){
        var passenger=event.getEntity();
        if(!(passenger.getVehicle() instanceof Gelik car))return;
        int i=car.seat(passenger);var f=car.foma();
        if(i<0||f==null||passenger.isSpectator())return;
        float a=event.getPartialTick();
        var seat=f.rendered(a).add(new net.minecraft.world.phys.Vec3(
            (i%2==0?-.361:.361),i<2?.297:.322,i<2?-.268:.678)
            .yRot(f.heading(a)*net.minecraft.util.Mth.DEG_TO_RAD));
        var delta=seat.subtract(passenger.getPosition(a));
        if(delta.lengthSqr()>3)return;
        var stack=event.getPoseStack();
        var root=stack.last();
        fitted.put(root,root.copy());
        stack.translate(delta.x,delta.y,delta.z);
        stack.scale(.782f,.782f,.782f);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void afterPassenger(RenderPlayerEvent.Post event){
        if(fitted.isEmpty())return;
        var root=event.getPoseStack().last();
        var before=fitted.remove(root);
        if(before!=null){root.pose().set(before.pose());root.normal().set(before.normal());}
    }
    // A nameplate at arm's length spans the windscreen. Only hide it for
    // occupants looking through their own eyes inside this particular cabin.
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void cabinName(RenderNameTagEvent event){
        if(!(event.getEntity() instanceof net.minecraft.world.entity.player.Player other)||
            !(other.getVehicle() instanceof Gelik car))return;
        var mc=Minecraft.getInstance();
        if(mc.options.getCameraType().isFirstPerson()&&mc.getCameraEntity()==mc.player&&
            seated(mc)==car&&car.seat(other)>=0)
            event.setCanRender(net.neoforged.neoforge.common.util.TriState.FALSE);
    }

    private static Gelik prompted;
    private static boolean lastCall;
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
            ice,f.whiteout()||f.level().getSkyDarken()>4,hover>=0&&hover<4&&car.occupiedSeat(hover)?8+hover:car.lockedHandle(),new GelikArt.Suspension(f.bodyPitch(partial),f.bank(partial),contact,travel));
    }

    private static Gelik seated(Minecraft mc){
        return mc.player!=null&&mc.player.getVehicle() instanceof Gelik g&&g.seat(mc.player)>=0?g:null;
    }
    // A held atlas or gun can cover the parcel and the clerk's face.
    // Stow the held item below the dash, without changing either inventory slot.
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void reading(net.neoforged.neoforge.client.event.RenderHandEvent event){
        var mc=Minecraft.getInstance();
        if(mc.screen instanceof MarketScreen market&&market.book()
            ||mc.getCameraEntity()==mc.player&&seated(mc)!=null&&!mc.player.isUsingItem())event.setCanceled(true);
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
        if(f==null){prompted=aboard=null;lastCall=false;return;}
        boolean calling=f.emergency()||f.departing()||f.changingSeats();
        if(f.inTransit()){prompted=aboard=car;lastCall=false;return;}
        int seat=car.seat(mc.player);
        if(aboard==car&&!f.travelling()&&!f.ridingAlong(seat)&&seat>0&&f.fromStop()>=0&&mc.getOverlay()==null&&
            mc.getCameraEntity()==mc.player&&(mc.screen==null||mc.screen instanceof Console)){
            var dash=mc.screen instanceof Console existing?existing:new Console(car);
            dash.arrived=true;
            prompted=car;aboard=null;
            if(mc.screen==null)mc.setScreen(dash);
            return;
        }
        if(!calling)lastCall=false;
        if(seat<=0||f.ridingAlong(seat)||prompted==car&&(!calling||lastCall))return;
        if(mc.getCameraEntity()!=mc.player||mc.getOverlay()!=null||mc.screen!=null&&!(mc.screen instanceof Console))return;
        prompted=car;lastCall=calling;
        if(mc.screen==null)mc.setScreen(new Console(car));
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
            case CarInput.HORN->"Гудок";
            case CarInput.RADIO->"Радио";
            case CarInput.HEAD->"Фары";
            case CarInput.CEILING->"Свет";
            case CarInput.DOOR->"Дверь";
            case CarInput.LEAVE->"Выйти";
            default->"Панель";
        };
    }
    /** Low, transparent instrument panel. All functions are available without memorising a key. */
    private static final class Console extends Screen {
        private final Gelik car;
        private final boolean openedOnRoad;
        private int x,y,seat,down,lastStation;
        private int tunedAt=-1000;
        Console(Gelik car){
            super(Component.literal("Салон Гелика"));
            this.car=car;lastStation=car.radio();openedOnRoad=car.foma()!=null&&car.foma().inTransit();
        }
        @Override public boolean isPauseScreen(){return false;}
        @Override protected void init(){
            // Leave the survival gauges visible under the destination roller.
            x=width/2-150;y=Math.max(2,height-184);
            seat=car.seat(minecraft.player);
        }
        @Override public void tick(){
            var f=car.foma();
            if(seated(minecraft)!=car||f==null||!openedOnRoad&&f.inTransit())onClose();
        }
        private boolean allowed(int key){
            var f=car.foma();
            if(f==null||seat<0)return false;
            if(key==CarInput.LEAVE)return true;
            if(f.inTransit())return key==CarInput.CEILING||seat==1&&key==CarInput.RADIO;
            if(key==CarInput.RIDE)return seat>0&&f.rideOffered()&&!f.ridingAlong(seat);
            if(f.emergency())return seat>0&&(key==CarInput.DOOR||key==CarInput.CEILING);
            if(f.departing()&&(!f.rideOffered()||seat==0))return false;
            return key>=1&&key<=6&&(seat==0||key!=CarInput.HEAD&&key!=CarInput.HORN);
        }
        private static final int PREV=101,NEXT=102;
        private int selected=-1,from=-1;
        private boolean arrived;
        private boolean choosing(Foma f){
            return f!=null&&seat>0&&f.fromStop()>=0&&allowed(CarInput.RIDE);
        }
        private int target(Foma f){
            if(f.rideTo(seat)>=0)return f.rideTo(seat);
            // Another rider may lock the opposite direction. Keep this
            // selection visible and require an explicit change on the drum.
            if(from!=f.fromStop()||selected<0){
                from=f.fromStop();selected=f.nextStop();
            }
            return selected;
        }
        private int candidate(Foma f,int step){
            int start=target(f);
            for(int i=1;i<Foma.stopCount();i++){
                int n=Math.floorMod(start+step*i,Foma.stopCount());
                if(f.canChoose(n))return n;
            }
            return start;
        }
        private void change(int step){
            var f=car.foma();
            if(!choosing(f))return;
            int n=candidate(f,step);
            if(n!=selected)minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                net.minecraft.sounds.SoundEvents.LEVER_CLICK,step>0?1.26f:1.04f,.22f));
            selected=n;
        }
        @Override public boolean mouseScrolled(double mx,double my,double dx,double dy){
            if(choosing(car.foma())&&dy!=0){change(dy<0?1:-1);return true;}
            return super.mouseScrolled(mx,my,dx,dy);
        }
        private int at(double mx,double my){
            if(mx>=x+10&&mx<x+291&&my>=y+108&&my<y+136&&seat>0&&choosing(car.foma()))
                return mx<x+150?PREV:NEXT;
            if(mx>=x+10&&mx<x+291&&my>=y+79&&my<y+107&&seat>0)return CarInput.RIDE;
            if(mx<x+21||mx>=x+279||my<y+32||my>=y+62)return 0;
            return 1+(int)((mx-x-21)/43);
        }
        private void press(int key){
            if(!allowed(key)||seated(minecraft)!=car)return;
            var f=car.foma();
            if(key==CarInput.RIDE&&choosing(f)){
                if(selected>=0&&(from!=f.fromStop()||!f.canChoose(selected)))return;
                key=CarInput.booking(f.fromStop(),target(f));
                arrived=false;
            }
            CarInput.send(car,key);
            if(key==CarInput.LEAVE)onClose();
        }
        @Override public boolean mouseClicked(double mx,double my,int button){
            int key=at(mx,my);
            if(button==0&&(key==PREV||key==NEXT)){change(key==NEXT?1:-1);return true;}
            if(button==0&&key!=0){press(key);return true;}
            onClose();
            return true;
        }
        @Override public boolean keyPressed(int code,int scan,int mods){
            if((code==262||code==263)&&choosing(car.foma())){change(code==262?1:-1);return true;}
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
            int cx=x+102,top=y+10;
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
            // Windshield demister. Only the closed, running cabin lights it.
            int vent=car.heated()?0xffffbd62:0xff5e5044;
            int left=x+14,bottom=top+12;
            g.fill(left-1,bottom,left+8,bottom+1,vent);
            for(int i=0;i<=6;i+=3){
                int dx=left+i;
                g.fill(dx,bottom-3,dx+1,bottom-1,vent);
                g.fill(dx+1,bottom-5,dx+2,bottom-3,vent);
                g.fill(dx,bottom-7,dx+1,bottom-5,vent);
            }
            if(f!=null&&f.hazards()&&f.level().getGameTime()%17<8){
                g.fill(cx-10,top,cx-7,top+2,0xffffa339);
                g.fill(cx+7,top,cx+10,top+2,0xffffa339);
            }
        }
        private static final net.minecraft.resources.ResourceLocation DASH=MarketScreen.art("cabin");
        private void plate(GuiGraphics g,int left,int top,int u,int v,int w,int h){
            g.blit(DASH,x+left,y+top,w,h,u*2f,v*2f,w*2,h*2,600,400);
        }
        private void title(GuiGraphics g,String value,int centre,int row,int span,int tint){
            if(font.width(value)>span)value=font.plainSubstrByWidth(value,span-font.width("…"))+"…";
            g.drawString(font,value,x+centre-font.width(value)/2,y+row,tint,false);
        }
        private void receiver(GuiGraphics g,VoicePlayer.Reception signal,float partial){
            int dial=car.radio();
            if(lastStation!=dial){tunedAt=car.tickCount;lastStation=dial;}
            float age=car.tickCount-tunedAt+partial;
            boolean searching=signal==VoicePlayer.Reception.STATIC&&age>=0&&age<11;
            String station=dial==1?"96,5":dial==2?"98,2":"";
            int colour=dial==2?0xff83e7cc:0xffffbb67;
            String name=switch(signal){
                case OFF->"РАДИО    ВЫКЛ";
                case MUTED->station+"   ·   БЕЗ ЗВУКА";
                case STATIC->station+(searching?"   ·   ПОИСК":"   ·   НЕТ СИГНАЛА");
                case PLAYING->"FM    "+station+"    СТЕРЕО";
            };
            title(g,name,188,14,124,dial==0?0xffc19c72:colour);
            if(dial!=0){
                // Moving needle only after the server confirms the change.
                int target=dial==1?32:85;
                int p=searching?(int)Math.round(target+21*Math.sin(age*.9)*(1-age/11)):target;
                for(int i=0;i<116;i+=4){
                    int h=(i%20==0?2:1);
                    g.fill(x+132+i,y+25-h,x+133+i,y+25,0xff815b38);
                }
                g.fill(x+131+p,y+22,x+134+p,y+25,signal==VoicePlayer.Reception.MUTED?0xff906852:colour);
            }
            int dx=dial==1?0:dial==2?3:-3;
            g.fill(x+266+dx,y+12,x+268+dx,y+15,dial==0?0xffbdb8ae:colour);
        }
        private String line(Foma f,int hot,VoicePlayer.Reception signal){
            if(f==null)return "";
            if(seat>0&&f.changingSeats()&&!f.ridingAlong(seat))
                return "Освободи место или пристегнись · "+f.leavesIn()+" с";
            if(arrived&&!f.ridingAlong(seat))
                return (f.returnedToStop()?"Вернулись":"Здесь")+" · "+Foma.stopName(f.fromStop())+" · 6 Выйти";
            if(choosing(f)&&!f.canChoose(target(f)))return "Рейс изменился. Выбери остановку заново";
            if(seat>0&&!f.ridingAlong(seat)&&f.leavesIn()>0)
                return (f.emergency()?"Опасно. ":"")+"Пристегнись, если едешь · "+f.leavesIn()+" с";
            if(hot==PREV||hot==NEXT){
                if(candidate(f,1)==target(f))return f.ridingAlong(seat)?"Билет принят":"В эту сторону одна остановка";
                return f.fixedDirection()?"Можно выбрать выход по пути":"Листай остановки колёсиком или стрелками";
            }
            if(hot==CarInput.RIDE&&!allowed(hot))hot=0;
            if(hot==CarInput.RIDE&&choosing(f))return "Пристегнуться до «"+Foma.stopName(target(f))+"»";
            if(hot!=0&&!allowed(hot)){
                if(f.inTransit())return hot==CarInput.DOOR?"Двери заблокированы на ходу":
                    hot==CarInput.RADIO?"Приёмник у переднего пассажира":"Только с водительского места";
                if(f.emergency())return "Фома эвакуирует пассажиров";
                if(hot==CarInput.RADIO)return "Приёмник у переднего пассажира";
                return "Только с водительского места";
            }
            return switch(hot){
                case CarInput.HEAD->"Переключить ближний свет";
                case CarInput.HORN->"Короткий сигнал";
                case CarInput.RADIO->switch(signal){
                    case MUTED->"Радио выключено в настройках звука";
                    case STATIC->"Помехи. Проверить другую частоту";
                    default->"Настроить приёмник";
                };
                case CarInput.CEILING->"Плафон над зеркалом";
                case CarInput.DOOR->car.doorOpen(seat)?"Закрыть дверь":"Открыть дверь";
                case CarInput.LEAVE->f.ridingAlong(seat)&&!f.inTransit()?"Отменить поездку и выйти":"Выйти из машины";
                case CarInput.RIDE->"Пристегнуться и ехать до остановки";
                default->{
                    if(f.waitingForTerrain())yield "Ждём загрузки мира · 6 Выйти";
                    if(f.waitingOnRoad())yield "Путь занят. Можно выйти на обочину";
                    if(f.roadside()){
                        if(f.waitingForTrade()&&f.ridingAlong(seat))yield "Ждём покупателя у окна";
                        yield (f.ridingAlong(seat)?"Подбираем попутчиков":"Пристегнись, если едешь")+"   ·   "+f.leavesIn()+" с";
                    }
                    if(f.travelling())yield f.backing()?"Сдаём назад":"В пути";
                    if(seat==0)yield "Водительское место Фомы";
                    if(f.ridingAlong(seat)){
                        if(f.waitingForTrade())yield "Фома заканчивает сделку";
                        if(f.emergency())yield "Опасность. Уезжаем";
                        if(f.leavesIn()>0)yield "До закрытия дверей   "+f.leavesIn()+" с";
                        yield f.departing()?"Фома садится за руль":"Фома готовится к выезду";
                    }
                    if(!f.rideOffered())yield f.departing()?"Посадка окончена":
                        car.heated()?"Печка греет. Рейса пока нет":"Стоянка. Рейса пока нет";
                    if(f.emergency())yield "Опасно. Пристегнись, чтобы уехать";
                    if(f.leavesIn()>0)yield "Посадка заканчивается через "+f.leavesIn()+" с";
                    if(f.whiteout()){
                        if(car.heated())yield "Печка греет. Esc   ·   Переждать метель";
                        if(car.doorOpen(seat))yield "Для тепла закрой дверь";
                        if(f.waitingForTrade())yield "Фома заканчивает сделку";
                        yield f.engine()?"Метель. Двери ещё открыты":"Метель. Двигатель заглушён";
                    }
                    if(choosing(f)){
                        if(f.fixedDirection())yield f.answeringCall()?"Фома на вызове. Можно по пути":"Попутчики уже выбрали направление";
                        yield "Выбери остановку внизу и пристегнись";
                    }
                    yield "Esc   ·   Остаться в салоне без поездки";
                }
            };
        }
        private void rocker(GuiGraphics g,int left,int step,boolean hover){
            int mid=x+left,cy=y+121,c=hover?0xffffda8a:0xff9ec6c7;
            if(hover){
                g.fill(mid-7,cy-7,mid+7,cy+6,0x904c3827);
                g.fill(mid-8,cy-7,mid+9,cy-6,0xffffcf76);
            }
            for(int i=-4;i<=4;i++){
                int px=mid+step*(2-Math.abs(i));
                g.fill(px-1,cy+i-1,px+1,cy+i,c);
            }
        }
        private static final net.minecraft.resources.ResourceLocation STOPS=MarketScreen.art("stops");
        private void stops(GuiGraphics g,Foma f,int hot){
            if(f==null||seat<=0||f.fromStop()<0)return;
            int to=target(f);
            boolean trip=f.ridingAlong(seat);
            boolean choose=choosing(f),many=choose&&candidate(f,1)!=to;
            if(to<0||!trip&&!choose&&!arrived)return;
            g.blit(STOPS,x,y+108,300,28,0f,0f,600,56,600,56);
            // Five lamps under the roller mirror the public sign in the shelter.
            for(int i=0;i<Foma.stopCount();i++){
                int lamp=x+126+i*12;
                int tint=i==to?trip?0xff8cdfad:f.canChoose(to)?0xffffb359:0xffee7651:
                    i==f.fromStop()?0xffccd7d3:0xff6d5845;
                g.fill(lamp-2,y+127,lamp+2,y+129,tint);
            }
            if(many){
                rocker(g,27,-1,hot==PREV);
                rocker(g,272,1,hot==NEXT);
            }else{
                for(int cx:new int[]{27,272}){
                    g.fill(x+cx-5,y+115,x+cx+5,y+126,0xff242423);
                    g.fill(x+cx-3,y+117,x+cx+3,y+124,trip?0xff8cdfad:0xffffb359);
                    g.fill(x+cx-2,y+117,x+cx+2,y+119,0xffe6efcc);
                }
            }
            String name=Foma.stopName(to);
            String message=trip?"Ваш выход  ·  "+name:
                many?"Куда  ·  "+name:(f.answeringCall()?"По вызову  ·  ":"До остановки  ·  ")+name;
            if(f.backing())message="Дорога занята  ·  назад к "+Foma.stopName(f.fromStop());
            boolean invalid=choose&&!f.canChoose(to);
            if(invalid)message="Не по пути · "+name;
            title(g,message,149,116,209,invalid?0xffff9173:trip?0xffabeacf:0xfffed598);
        }
        private void belt(GuiGraphics g,Foma f,int hot,float partial){
            if(f==null||seat<=0)return;
            boolean road=f.inTransit(),going=f.ridingAlong(seat)||road;
            if(!going&&!allowed(CarInput.RIDE))return;
            plate(g,0,79,0,79,300,28);
            int accent=going?0xffa4ebcf:hot==CarInput.RIDE?0xffffffff:0xffffce89;
            // Preserve distance and speed for arbitrary relocated stops.
            if(!going&&choosing(f)){
                if(!f.canChoose(target(f))){
                    title(g,"Листай остановки стрелками",140,88,199,0xffffad82);
                    return;
                }
                title(g,"7",28,88,22,accent);
                title(g,arrived?"Ехать дальше":"Пристегнуться и ехать",140,88,199,accent);
                g.fill(x+265,y+90,x+279,y+94,0xfffc8662);
                return;
            }
            String left=road?"":going?"Далее · ":"Ехать · ";
            String right="  "+f.metres()+" м"+(road?"  ·  "+Math.round(f.driveSpeed(partial)*72)+" км/ч":"");
            String place=f.destination();
            int available=198-font.width(left+right);
            if(font.width(place)>available)place=font.plainSubstrByWidth(place,Math.max(0,available-font.width("…")))+"…";
            title(g,left+place+right,140,88,199,accent);
            if(!going)title(g,"7",28,88,22,accent);
            else{
                // Stitched webbing travels into the buckle when the server accepts the seat.
                int i=x+26,j=y+90;
                for(int a=-3;a<=3;a++){
                    int b=a<=-1?3+a:-a;
                    g.fill(i+a,j+b,i+a+2,j+b+2,accent);
                }
            }
            int u=x+(going?251:hot==CarInput.RIDE?245:241);
            g.fill(u-1,y+87,u+9,y+97,0xff484b51);
            g.fill(u,y+88,u+8,y+96,0xffbdc1bb);
            g.fill(u+2,y+90,u+6,y+94,0xff31343a);
            g.fill(x+264,y+90,x+280,y+94,going?0xff7ddcad:0xffe98a67);
        }
        @Override public void render(GuiGraphics g,int mx,int my,float partial){
            if(seat<0)return;
            int hot=at(mx,my);
            var f=car.foma();
            boolean alert=f!=null&&f.emergency();
            plate(g,0,0,0,0,300,79);
            seats(g,f,partial);
            title(g,alert?"ТРЕВОГА":seat==0?"ЗА РУЛЁМ":seat==1?"ШТУРМАН":"ЗАДНИЙ РЯД",57,14,64,
                alert?0xffffa768:0xffe9e9dc);
            var signal=VoicePlayer.reception(f,car.radio());
            receiver(g,signal,partial);
            for(int key=1;key<=6;key++){
                int left=21+43*(key-1);
                boolean on=switch(key){
                    case CarInput.HORN->car.press(partial)>0;
                    case CarInput.RADIO->car.radio()!=0;
                    case CarInput.HEAD->car.lamps();
                    case CarInput.CEILING->car.dome();
                    case CarInput.DOOR->car.doorOpen(seat);
                    default->false;
                };
                boolean active=allowed(key);
                int ink=!active?0xff949a9e:hot==key?0xffffde9e:0xffecf2f5;
                int state=!active?0:hot==key?2:1;
                plate(g,left,32,43*(key-1),108+state*30,43,30);
                g.drawString(font,Integer.toString(key),x+left+5,y+37,ink,false);
                if(on)g.fill(x+left+32,y+41,x+left+37,y+42,0xffffac58);
                title(g,label(key),left+21,48,38,ink);
            }
            title(g,line(f,hot,signal),150,68,228,f!=null&&f.changingSeats()&&!f.ridingAlong(seat)?0xffffb576:0xffbcced4);
            belt(g,f,hot,partial);
            stops(g,f,hot);
        }
    }
}
