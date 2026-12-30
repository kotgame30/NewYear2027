package shelterchecks;

import java.io.File;
import java.util.HashSet;
import java.util.Set;
import java.util.List;
import java.util.Map;
import frostbases.Panel;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid="frostbases_checks", value=Dist.CLIENT)
public final class ProofClient {
    private static final HashSet<String> saved = new HashSet<>();
    private static Panel last;
    private static int time;
    private static boolean joined;
    private static int aimed;
    private static int privateTicks, raidTicks,bypassFrames,amberFrames;
    private static String raidClue;
    private static String capture;
    private static int captureTicks;
    private static int steady;
    private static String requested;
    private static long filmStart;
    private static boolean capturing;
    private static net.minecraft.client.resources.sounds.SoundInstance shopLoop;
    @SubscribeEvent public static void stream(net.neoforged.neoforge.client.event.sound.PlayStreamingSourceEvent event) {
        if(!Boolean.getBoolean("frostbases.clientCheck") || !FieldTrial.accepts(System.getProperty("frostbases.check","")))return;
        var s=event.getSound();
        if(s!=null && s.getLocation().getNamespace().equals("frostbases"))
            System.out.println("FROSTBASES STREAM "+s.getLocation().getPath()+" "+System.nanoTime());
    }
    // Sample after lookup and decoding, when the client really opened an audio channel.
    @SubscribeEvent public static void bell(net.neoforged.neoforge.client.event.sound.PlaySoundSourceEvent event) {
        if (!Boolean.getBoolean("frostbases.clientCheck")) return;
        var cue=event.getSound();
        if(cue!=null && cue.getLocation().getNamespace().equals("frostbases") &&
                FieldTrial.accepts(System.getProperty("frostbases.check",""))){
            var tag=cue.getLocation().getPath();
            long start=System.nanoTime();
            System.out.println("FROSTBASES CHANNEL "+tag+" "+start+" UI="+cue.isRelative()+
                (tag.endsWith("watch_alarm")?" file="+cue.getSound().getLocation()+" xyz="+cue.getX()+","+cue.getY()+","+cue.getZ()+
                    " gain="+cue.getVolume()+" category="+cue.getSource():""));
            if(!cue.isRelative())switch(tag){
                case "device.despicable.watch_alarm"->{FieldTrial.sirenTime=start;FieldTrial.calls++;}
                case "local_scene.watch","local_scene.salute"->{FieldTrial.replyTime=start;FieldTrial.voices++;}
                default->{}
            }
        }
        if(cue!=null && cue.getLocation().toString().equals("frostbases:device.standard.contact_bell") &&
            Math.abs(cue.getX()-171.5)<.2 && Math.abs(cue.getZ()-56.5)<.2 && !cue.isLooping() && cue.getVolume()>=.99f){
            PowerTrial.yardRings++;
            System.out.println("FROSTBASES CABIN bell "+PowerTrial.yardRings+" gain="+cue.getVolume());
        }
    }
    @SubscribeEvent public static void sound(net.neoforged.neoforge.client.event.sound.PlaySoundEvent event) {
        if (!Boolean.getBoolean("frostbases.clientCheck") || !"photos".equals(System.getProperty("frostbases.check"))) return;
        var cue=event.getSound();
        if (cue==null || !cue.getLocation().getNamespace().equals("frostbases")) return;
        var path=cue.getLocation().getPath();
        if (cue.isLooping() && Math.abs(cue.getX()-67.5)<.2 && Math.abs(cue.getZ()-69.5)<.2) shopLoop=cue;
        System.out.println("FROSTBASES AUDIO "+path+" loop="+cue.isLooping());
    }
    private static void workshop(Minecraft mc) {
        if (mc.level == null || mc.player == null || !mc.hasSingleplayerServer() || capturing) return;
        if ("traps13".equals(System.getProperty("frostbases.check"))) {
            if (AisleTrial.up && mc.player.getZ()<=AisleTrial.stopAt) AisleTrial.up=false;
            if(AisleTrial.up || AisleTrial.back || AisleTrial.pull || AisleTrial.jump)
                System.out.println("FROSTBASES STRIDE "+mc.player.tickCount+" "+mc.player.position()+" "+mc.screen);
            mc.options.keyUp.setDown(AisleTrial.up);
            mc.options.keyDown.setDown(AisleTrial.back);
            mc.options.keyJump.setDown(AisleTrial.jump);
            mc.options.keySprint.setDown(AisleTrial.dash);
            mc.options.keyUse.setDown(AisleTrial.pull);
        }
        if ("sprint".equals(System.getProperty("frostbases.check"))) {
            mc.options.keyUp.setDown(PowerTrial.sprintRun);
            mc.options.keySprint.setDown(PowerTrial.sprintRun);
        }
        if (PowerTrial.revive && mc.player.isDeadOrDying() && mc.screen instanceof net.minecraft.client.gui.screens.DeathScreen) {
            PowerTrial.revive=false;
            mc.player.respawn();
            mc.setScreen(null);
        }
        if ("plume".equals(System.getProperty("frostbases.check"))){
            try{
                var field=frostbases.client.Vapour.class.getDeclaredField("amount");
                field.setAccessible(true);
                PowerTrial.haze=field.getFloat(null);
            }catch(ReflectiveOperationException error){throw new AssertionError(error);}
        }
        if ("radio".equals(System.getProperty("frostbases.check")))try {
            var field=frostbases.client.FieldDial.class.getDeclaredField("sample");
            field.setAccessible(true);
            if(field.get(null) instanceof frostbases.FieldPing ping)PowerTrial.ping=ping;
        }catch(ReflectiveOperationException error){throw new AssertionError(error);}
        if ("wireless".equals(System.getProperty("frostbases.check")) || "bees".equals(System.getProperty("frostbases.check"))){
            mc.options.keyUse.setDown(PowerTrial.useHeld);
            if(PowerTrial.useHeld)try {
                var field=frostbases.client.FieldDial.class.getDeclaredField("sample");
                field.setAccessible(true);
                if(field.get(null) instanceof frostbases.FieldPing ping)PowerTrial.ping=ping;
            } catch(ReflectiveOperationException error){throw new AssertionError(error);}
        }
        if ("tools".equals(System.getProperty("frostbases.check")) || "siege".equals(System.getProperty("frostbases.check")) || "mechanics".equals(System.getProperty("frostbases.check")) || "tour".equals(System.getProperty("frostbases.check")))
            mc.options.keyUse.setDown(PowerTrial.useHeld);
        if ("shift13".equals(System.getProperty("frostbases.check"))) {
            mc.options.keyShift.setDown(KeyTrial.sneak);
            if(KeyTrial.take && mc.screen instanceof AbstractContainerScreen<?> s){
                GuideClient.click(s,s.getGuiLeft()+99,s.getGuiTop()+189);KeyTrial.take=false;
            }
        }
        if (PowerTrial.pointer) {
            mc.options.keyUse.setDown(PowerTrial.useHeld);
            if (PowerTrial.tap) {
                if (mc.screen!=null || mc.hitResult==null) throw new AssertionError("no live crosshair");
                var aim=mc.hitResult;
                System.out.println("FROSTBASES EYE "+mc.player.getEyePosition());
                System.out.println("FROSTBASES INPUT "+aim.getType()+" "+aim.getLocation()+
                    (aim instanceof net.minecraft.world.phys.BlockHitResult h?" "+h.getBlockPos()+" "+h.getDirection():""));
                KeyMapping.click(mc.options.keyUse.getKey());
                PowerTrial.tap=false;
            }
        }
        if (PowerTrial.press && mc.screen instanceof AbstractContainerScreen<?> gui &&
                gui.getMenu() instanceof frostbases.PowerMenu m && m.type==frostbases.PowerType.GENERATOR) {
            int x=gui.getGuiLeft()+198,y=gui.getGuiTop()+69;
            if (!gui.mouseClicked(x,y,0)) throw new AssertionError("ignition click missed");
            gui.mouseReleased(x,y,0);
            PowerTrial.press=false;
            System.out.println("FROSTBASES CLIENT IGNITION");
        }
        if (mc.screen instanceof AbstractContainerScreen<?> s && s.getMenu() instanceof frostbases.StationMenu m)
            PowerTrial.reading=m.panel;
        String id = PowerTrial.shot;
        if (id == null) { steady = 0; requested = null; return; }
        if (!id.equals(requested)) { requested = id; steady = 0; }
        if(id.equals("field-inspect") && mc.screen!=null && steady==0){
            PowerTrial.blocked=mc.screen.getClass().getName();
            return;
        }
        boolean theatre=id.startsWith("show14-");
        boolean bench=id.startsWith("bench15-");
        boolean field=id.startsWith("dir14-") || theatre || bench;
        if(field)try{
            boolean entered=id.startsWith("dir14-tab4") && steady>4 || id.endsWith("-show0") && steady>12;
            boolean reading=id.endsWith("-read1") && steady>12;
            boolean shelf=id.startsWith("dir14-tab2-replies") && steady>8;
            var type=Class.forName(shelf?"frostfield.ReplyShelf":reading?"frostbases.client.ManualScreen":
                theatre || entered?"frostfield.BoothScreen":bench?"frostfield.BenchScreen":"frostfield.FieldScreen");
            if(steady==0)mc.setScreen((net.minecraft.client.gui.screens.Screen)type.getConstructor().newInstance());
            if(!type.isInstance(mc.screen))throw new AssertionError("directory screen");
            if(theatre){
                var keys=id.substring(7).split("-");
                int to=Integer.parseInt(keys[1]);
                boolean filming="film14".equals(System.getProperty("frostbases.check"));
                if(steady==0)filmStart=System.nanoTime();
                int moment=filming?(int)((System.nanoTime()-filmStart)/50_000_000L):steady*to/14;
                if(!(boolean)type.getMethod("hold",String.class,int.class).invoke(mc.screen,keys[0],
                        Math.min(to,moment)))throw new AssertionError("scene "+id);
                if(filming && moment<=to){steady=1;return;}
            } else if(bench){
                if(steady%3==0 && steady>0){
                    var keys=id.substring(8).split("-");
                    int k=steady/3-1;
                    if(k<keys.length-1 && !(boolean)type.getMethod("choose",String.class).invoke(mc.screen,keys[k]))
                        throw new AssertionError("bench key "+keys[k]+" "+id);
                }
            } else if((!entered || id.startsWith("dir14-tab4")) && (steady==4 || steady==8 || steady==12)){
                var keys=id.substring(6).split("-");
                int k=steady/4-1;
                if(k<keys.length && !(boolean)type.getMethod("choose",String.class).invoke(mc.screen,keys[k]))
                    throw new AssertionError("directory key "+keys[k]+" "+id);
            }
        }catch(ReflectiveOperationException e){throw new AssertionError(e);}
        boolean handbook=id.startsWith("book-");
        if(handbook && !GuideClient.action(mc,id,steady))return;
        boolean menu = id.startsWith("ui-");
        boolean manualBook=id.startsWith("journal");
        boolean lesson=id.startsWith("lesson-");
        boolean catalog=id.startsWith("page-");
        if(catalog && steady==0){
            String key=id.substring(5);
            var item=net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("frostbases",key));
            if(!frostbases.client.WorkshopHelp.open(new net.minecraft.world.item.ItemStack(item)) ||
                mc.screen==null || !mc.screen.getClass().getName().startsWith("mezz.jei.")){
                PowerTrial.blocked="no JEI page for "+key+" -> "+mc.screen;return;
            }
        }
        boolean wallet=id.startsWith("wallet15-");
        if(wallet && (mc.screen==null || !mc.screen.getClass().getName().equals("fw.market.client.MarketScreen")))return;
        boolean kit = field || wallet || handbook || catalog || id.equals("inventory") || id.equals("guide") || id.equals("field-roles") || manualBook || lesson;
        if(id.equals("field-roles") && !(mc.screen instanceof net.minecraft.client.gui.screens.inventory.BookViewScreen))return;
        if(lesson && steady==0){
            String key=id.substring(7);
            var item=net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("frostbases",key);
            try{
                var ui=Class.forName("net.createmod.ponder.foundation.ui.PonderUI");
                var visual=(net.minecraft.client.gui.screens.Screen)ui.getMethod("of",item.getClass()).invoke(null,item);
                if(visual==null)throw new AssertionError("missing lesson "+key);
                mc.setScreen(visual);
            }catch(ReflectiveOperationException x){throw new AssertionError(x);}
        }
        if(manualBook && !(mc.screen instanceof net.minecraft.client.gui.screens.inventory.BookViewScreen))return;
        if(id.equals("journal-duty") && steady==0){
            var ticket=mc.player.getMainHandItem().get(net.minecraft.core.component.DataComponents.WRITTEN_BOOK_CONTENT);
            if(ticket==null || ticket.getPages(false).size()!=8)throw new AssertionError("shift instructions");
            var lines=ticket.getPages(false).stream().map(t->mc.font.split(t,114).size()).toList();
            System.out.println("FROSTBASES GUIDE duty "+lines);
            if(lines.stream().anyMatch(x->x>14))throw new AssertionError("duty overflow");
        }
        if(id.equals("journal") && steady==0){
            var book=mc.player.getMainHandItem().get(net.minecraft.core.component.DataComponents.WRITTEN_BOOK_CONTENT);
            if(book==null)throw new AssertionError("recipe handbook missing");
            var lines=book.getPages(false).stream().map(t->mc.font.split(t,114).size()).toList();
            System.out.println("FROSTBASES GUIDE crafted page lengths "+lines);
            if(lines.stream().anyMatch(x->x>14))throw new AssertionError("journal overflow");
        }
        if (id.equals("guide") && !(mc.screen instanceof net.minecraft.client.gui.screens.inventory.BookViewScreen)) return;
        if (id.equals("guide") && steady==0) {
            var book = mc.player.getInventory().getItem(8);
            var content=book.get(net.minecraft.core.component.DataComponents.WRITTEN_BOOK_CONTENT);
            if (content==null) throw new AssertionError("guide missing");
            var texts=content.getPages(false);
            if (texts.size()<16 || texts.size()>100)
                throw new AssertionError("unexpected page count "+texts.size());
            System.out.println("FROSTBASES GUIDE page lines "+texts.stream().map(t->mc.font.split(t,114).size()).toList());
            if (texts.stream().anyMatch(t->mc.font.split(t,114).size()>14)) throw new AssertionError("guide overflow");
            var manual=mc.player.getInventory().getItem(9).get(net.minecraft.core.component.DataComponents.WRITTEN_BOOK_CONTENT);
            if ("handles".equals(System.getProperty("frostbases.check"))) {
                if (manual==null) throw new AssertionError("power handbook missing");
                var tips=manual.getPages(false);
                System.out.println("FROSTBASES GUIDE handbook lines "+tips.stream().map(t->mc.font.split(t,114).size()).toList());
                if (tips.stream().anyMatch(t->mc.font.split(t,114).size()>14 || t.getString().contains("нижнюю планку")))
                    throw new AssertionError("bad power instructions");
            }
        }
        if (id.equals("inventory") && mc.screen == null) mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
        if (menu && (!(mc.screen instanceof AbstractContainerScreen<?> gui) ||
              !(gui.getMenu() instanceof frostbases.PrintMenu || gui.getMenu() instanceof frostbases.PowerMenu || gui.getMenu() instanceof frostbases.PlantMenu ||
                  gui.getMenu() instanceof frostbases.ReceiverMenu || gui.getMenu() instanceof frostbases.SupplyMenu || gui.getMenu() instanceof frostbases.FittingMenu || gui.getMenu() instanceof frostbases.StationMenu || gui.getMenu() instanceof frostbases.AccessMenu || gui.getMenu() instanceof frostbases.SabotageMenu || gui.getMenu() instanceof Panel))) return;
        if (!menu && !kit && mc.screen != null) return;
        if(steady==4 && mc.screen instanceof AbstractContainerScreen<?> sheet && id.startsWith("ui-")){
            if(id.equals("ui-wrench-setting"))GuideClient.click(sheet,sheet.getGuiLeft()+231,sheet.getGuiTop()+151);
            if(id.equals("ui-place-name") || id.equals("ui-copy-zone")){
                for(var point:new int[][]{{176,16},id.equals("ui-place-name")?new int[]{238,65}:new int[]{67,109}}){
                    double x=sheet.getGuiLeft()+point[0],y=sheet.getGuiTop()+point[1];
                    if(!sheet.mouseClicked(x,y,0))throw new AssertionError("plate selector "+x+","+y);
                    sheet.mouseReleased(x,y,0);
                }
                if(id.equals("ui-place-name")){
                    double x=sheet.getGuiLeft()+42,y=sheet.getGuiTop()+65;
                    sheet.mouseClicked(x,y,0);sheet.mouseReleased(x,y,0);
                    for(char letter:"Тропа".toCharArray())sheet.charTyped(letter,0);
                }
            }
            if(id.equals("ui-placed") || id.equals("ui-finished-zone")){
                double x=sheet.getGuiLeft()+162,y=sheet.getGuiTop()+186;
                if(!sheet.mouseClicked(x,y,0))throw new AssertionError("confirm label");
                sheet.mouseReleased(x,y,0);
            }
            if(id.equals("ui-draft")){
                double x=sheet.getGuiLeft()+40,y=sheet.getGuiTop()+183;
                sheet.mouseClicked(x,y,0);sheet.mouseReleased(x,y,0);
                x=sheet.getGuiLeft()+35;y=sheet.getGuiTop()+111;
                sheet.mouseClicked(x,y,0);sheet.mouseReleased(x,y,0);
                for(char letter:"Ищу оптику. Дам две обмотки.".toCharArray())sheet.charTyped(letter,0);
            }
            if(id.equals("ui-bulletin")){
                double x=sheet.getGuiLeft()+65,y=sheet.getGuiTop()+181;
                sheet.mouseClicked(x,y,0);sheet.mouseReleased(x,y,0);
            }
            int[][] path=switch(id){
                case "ui-dial" -> new int[][]{{130,151},{205,145}};
                case "ui-strands" -> new int[][]{{60,191},{226,152},{65,48}};
                case "ui-longer" -> new int[][]{{55,191},{47,175},{198,69},{186,191}};
                default -> null;
            };
            if(path!=null)for(var point:path){
                double x=sheet.getGuiLeft()+point[0],y=sheet.getGuiTop()+point[1];
                if(!sheet.mouseClicked(x,y,0))throw new AssertionError("selector "+id+" · "+x+","+y);
                sheet.mouseReleased(x,y,0);
            }
        }
        if((id.equals("ui-ledger") || id.equals("ui-motor")) && steady==4 && mc.screen instanceof AbstractContainerScreen<?> gui) {
            double x=gui.getGuiLeft()+182,y=gui.getGuiTop()+22;
            if(!gui.mouseClicked(x,y,0))throw new AssertionError("no load chart switch");
            gui.mouseReleased(x,y,0);
        }
        mc.options.hideGui = !menu && !kit && !id.startsWith("field-");
        if (++steady < ((id.equals("book-demo") || id.equals("book-native"))?106:lesson?(id.equals("lesson-crank")?350:id.equals("lesson-fabricator")?425:368):id.equals("room") ? 34 : id.startsWith("snap-") ? 5 : 19)) return;
        if ("night".equals(id) || "ui-reserve".equals(id))
            System.out.println("FROSTBASES LOOP "+id+" running="+(shopLoop!=null && mc.getSoundManager().isActive(shopLoop)));
        if(id.startsWith("field-probe-"))try{
            var renderer=Class.forName("frostbases.client.ProbeRenderer");
            var f=renderer.getDeclaredField("cues");f.setAccessible(true);
            var cues=(Map<?,?>)f.get(null);
            if(id.endsWith("dismissed")){
                if(!cues.isEmpty())throw new AssertionError("probe survived tool switch");
            }else{
                var visible=renderer.getDeclaredField("shown");visible.setAccessible(true);
                var ink=renderer.getDeclaredField("strokes");ink.setAccessible(true);
                if(cues.isEmpty()||((List<?>)visible.get(null)).isEmpty()||((List<?>)ink.get(null)).isEmpty())
                    throw new AssertionError("no received private projection");
                boolean hasGap=false,hasLoad=false;
                for(var cue:cues.values()){
                    var kind=cue.getClass().getDeclaredField("kind");kind.setAccessible(true);
                    var load=cue.getClass().getDeclaredField("load");load.setAccessible(true);
                    hasGap|=kind.getInt(cue)>=2;hasLoad|=load.getInt(cue)>=0;
                }
                if(!hasLoad || id.endsWith("broken")&&!hasGap)throw new AssertionError("probe payload: load="+hasLoad+" gap="+hasGap);
                System.out.println("FROSTBASES PROJECTION "+id+" cells="+cues.size()+" gap="+hasGap+" load="+hasLoad);
            }
        }catch(ReflectiveOperationException ex){throw new AssertionError(ex);}
        capturing = true;
        Screenshot.grab(new File("."), id + ".png", mc.getMainRenderTarget(), msg -> mc.execute(() -> {
            System.out.println("FROSTBASES SCREEN " + id);
            if(id.equals("journal") && mc.screen instanceof net.minecraft.client.gui.screens.inventory.BookViewScreen spread){
                if(!spread.mouseClicked(spread.width/2.0-38,53,0))throw new AssertionError("no content link");
                // The integrated server is paused while this vanilla book is open.
                capturing=false;PowerTrial.shot="journal-entry";return;
            } else if(id.equals("journal-entry") && "journal".equals(System.getProperty("frostbases.check"))){
                capturing=false;PowerTrial.shot="book-paper";return;
            } else if(id.equals("guide") && "guide13".equals(System.getProperty("frostbases.check"))){
                capturing=false;PowerTrial.shot="book-yard";return;
            } else if (id.equals("guide") && "range".equals(System.getProperty("frostbases.check")) &&
                    mc.screen instanceof net.minecraft.client.gui.screens.inventory.BookViewScreen guide) {
                if (!guide.mouseClicked(guide.width/2.0-38,72,0)) throw new AssertionError("guide click");
            } else if (id.equals("field-roles") && mc.screen instanceof net.minecraft.client.gui.screens.inventory.BookViewScreen guide) {
                boolean found=false;
                for(int y=36;y<158;y+=9){
                    int x=guide.width/2-38;
                    var style=guide.getClickedComponentStyleAt(x,y);
                    if(style!=null && style.getClickEvent()!=null && style.getClickEvent().getValue().contains("frostbases_flip")){
                        found=guide.mouseClicked(x,y,0);
                        break;
                    }
                }
                if(!found)throw new AssertionError("role fallback link");
            } else if(wallet){
                    // Drive only the existing client widget. The market's own
                    // payload, validation, inventory transfer and fees apply.
                    if(id.endsWith("done"))mc.screen.onClose();
                    else{
                        var win=mc.screen;
                        double fit=Math.min((win.width-6.0)/400,(win.height-6.0)/246);
                        double z=Math.min(fit,Math.max(1.0,Math.min(win.width/560.0,win.height/350.0)));
                        double px=mc.getWindow().getGuiScale();
                        double whole=Math.min(Math.round(z*px),Math.floor(fit*px+1e-4))/px;
                        double scale=Math.max(.05,whole>z*.90?whole:z);
                        double x=win.width*.5+(id.endsWith("deposit")?-90:90)*scale;
                        double y=win.height*.5+16*scale;
                        if(!win.mouseClicked(x,y,0))throw new AssertionError("market button");
                        win.mouseReleased(x,y,0);
                    }
                } else if(bench){
                    try{
                        var end=id.substring(id.lastIndexOf('-')+1);
                        if(!(boolean)mc.screen.getClass().getMethod("choose",String.class).invoke(mc.screen,end))
                            throw new AssertionError("field action "+id);
                    }catch(ReflectiveOperationException e){throw new AssertionError(e);}
                } else if(field && id.equals("dir14-tab4-still-still")){
                try{
                    if(!(boolean)mc.screen.getClass().getMethod("choose",String.class).invoke(mc.screen,"exhibit"))
                        throw new AssertionError("projection booth to stand");
                }catch(ReflectiveOperationException e){throw new AssertionError(e);}
            } else if(field && (id.equals("dir14-tab0-group0") || id.equals("dir14-tab1-group2"))){
                try{
                    String go=id.startsWith("dir14-tab0")?
                        "arrival14".equals(System.getProperty("frostbases.check"))?"demo1":"look0-1":"row0";
                    if(!(boolean)mc.screen.getClass().getMethod("choose",String.class).invoke(mc.screen,go))
                        throw new AssertionError("directory selection");
                }catch(ReflectiveOperationException e){throw new AssertionError(e);}
            } else if(id.endsWith("-read1")){
                mc.popGuiLayer();
                mc.setScreen(null);
            } else if(handbook) GuideClient.close(mc,id);
            else if (kit) mc.setScreen(null);
            capturing = false;
            PowerTrial.shot = null;
        }));
    }
    private static boolean lab() {
        var mc = Minecraft.getInstance();
        return Boolean.getBoolean("frostbases.clientCheck") && mc.player != null && mc.level != null &&
            mc.getCurrentServer() != null && mc.getCurrentServer().ip.startsWith("127.0.0.1:");
    }

    @SubscribeEvent public static void scene(net.neoforged.neoforge.client.event.ClientChatReceivedEvent.System e) {
        if (!lab() || !"design".equals(System.getProperty("frostbases.capture"))) return;
        String input = e.getMessage().getString();
        if (!input.matches("FB_FRAME [a-z0-9-]{1,42}")) return;
        e.setCanceled(true);
        var mc = Minecraft.getInstance();
        capture = input.substring(9);
        mc.options.hideGui = true;
        if (capture.equals("pack")) mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
        if (capture.equals("hand")) mc.options.hideGui = false;
        captureTicks = 0;
    }
    @SubscribeEvent public static void frame(net.neoforged.neoforge.client.event.RenderFrameEvent.Post event) {
        var measuring=CitySample.active;
        if(measuring!=null)measuring.frame(System.nanoTime());
        if (!lab() || capture == null || captureTicks < 12) return;
        var mc = Minecraft.getInstance();
        final String name = capture;
        if (name.endsWith("-storage")) {
            var inv = mc.player.getInventory();
            if (inv.countItem(net.minecraft.world.item.Items.DIAMOND)!=2 ||
                    !inv.getItem(9).isEmpty() || !inv.getItem(11).isEmpty() ||
                    inv.countItem(net.minecraft.world.item.Items.DIRT) != 0)
                throw new AssertionError("Client inventory after deposit does not match server");
            System.out.println("FROSTBASES OK backpack synchronised " + name);
        }
        Screenshot.grab(new File("."), name + ".png", mc.getMainRenderTarget(),
            msg -> System.out.println("FROSTBASES SCREEN " + name));
        if (name.equals("pack")) mc.setScreen(null);
        capture = null;
    }

    private static final Set<String> observations=new HashSet<>();
    private static int focusTicks,paperTicks;
    private static void watch(Minecraft mc){
        if(mc.screen instanceof AbstractContainerScreen<?> sheet && sheet.getMenu() instanceof frostbases.PrintMenu print){
            if(print.image.length!=64*36*2 || print.seconds<=0 || print.seconds>1800)
                throw new AssertionError("invalid physical frame");
            if(++paperTicks==8 && observations.add("paper-view")){
                System.out.println("FROSTBASES SEEN paper-view "+java.util.Arrays.hashCode(print.image));
                Screenshot.grab(new File("."),"paper-view.png",mc.getMainRenderTarget(),msg->{});
            }
            return;
        }
        paperTicks=0;
        if(mc.player==null || !(mc.screen instanceof AbstractContainerScreen<?> s) ||
            !(s.getMenu() instanceof frostbases.StationMenu m)){
            focusTicks=0;return;
        }
        var state=m.panel;
        if(++focusTicks<5)return;
        String clue=null;
        if(state.getBoolean("choose") && state.getString("near").equals("LuckyLocal3"))
            clue=state.contains("order")?"order-"+m.type.id():"selected-name";
        if(state.getBoolean("paper") && state.getBoolean("owner"))clue="paper-ready";
        if(!state.getBoolean("owner") && state.contains("rgb")){
            int pixels=state.getInt("width");
            if(pixels<64 || pixels>128 || pixels*pixels*9/8!=state.getByteArray("rgb").length)
                throw new AssertionError("invalid guest frame");
            clue="guest-feed";
            for(String key:List.of("by","near","guest","permits","ownerId","uuid","position","x","y","z","coords","serial","permitName","sheet","printLife","paper"))
                if(state.contains(key)){clue="leaked";break;}
        }
        // Keep the first evidence even on slow clients. A settled view of the
        // live screen is more legible once vanilla's login toast has faded.
        if("guest-feed".equals(clue) && mc.player.tickCount>390 && observations.contains(clue))clue="guest-settled";
        if(clue!=null && clue.startsWith("order-") && observations.contains(clue) && focusTicks>18)clue+="-ready";
        if(clue!=null && observations.add(clue)){
            System.out.println("FROSTBASES SEEN "+clue);
            Screenshot.grab(new File("."),clue+".png",mc.getMainRenderTarget(),msg->{});
        }
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        var sample=CitySample.active;
        if(sample!=null && Minecraft.getInstance().getConnection()!=null){
            var link=Minecraft.getInstance().getConnection().getConnection();
            sample.traffic(link.getAverageReceivedPackets(),link.getAverageSentPackets());
        }
        if (!Boolean.getBoolean("frostbases.clientCheck")) return;
        var mc = Minecraft.getInstance();
        if (Scenario.soloMode(System.getProperty("frostbases.check", ""))) {
            if (Scenario.soloDone) { mc.stop(); return; }
            if (PowerTrial.mode(System.getProperty("frostbases.check", ""))) { workshop(mc); return; }
            if (Scenario.takePhoto && mc.level != null && mc.player != null && mc.screen == null) {
                time++;
                mc.options.hideGui = time < 30;
                if (time == 28) Screenshot.grab(new File("."), "workshop.png", mc.getMainRenderTarget(), msg -> {});
                if (time >= 30 && time < 162) {
                    int slot = (time - 30) / 22;
                    mc.player.getInventory().selected = slot;
                    if ((time-30)%22 == 20) Screenshot.grab(new File("."), "hand-"+slot+".png",
                        mc.getMainRenderTarget(), msg -> { if (slot == 5) Scenario.takePhoto = false; });
                }
            }
            return;
        }
        if (mc.screen instanceof DisconnectedScreen && joined) { mc.stop(); return; }
        if (mc.player == null || mc.level == null || mc.getCurrentServer() == null ||
            !mc.getCurrentServer().ip.startsWith("127.0.0.1:")) return;
        joined = true;
        if("radioPair".equals(System.getProperty("frostbases.capture","")))try{
            for(String key:List.of("sample","alert")){
                var field=frostbases.client.FieldDial.class.getDeclaredField(key);field.setAccessible(true);
                if(field.get(null) instanceof frostbases.FieldPing ping && ping.bars()>0){
                    String clue="radio-"+(key.equals("sample")?"bearing":"alarm");
                    if(observations.add(clue))System.out.println("FROSTBASES SEEN "+clue);
                }
            }
        }catch(ReflectiveOperationException ex){throw new AssertionError(ex);}
        if("raidTools".equals(System.getProperty("frostbases.capture",""))){
            String clue=null;
            var held=mc.player.getMainHandItem();
            if(mc.screen instanceof AbstractContainerScreen<?> gui){
                if(gui.getMenu() instanceof frostbases.FittingMenu m && m.lined()&&m.cableProtection().equals("Стойкость 30"))
                    clue="armored-cable";
                if(gui.getMenu() instanceof Panel m && m.view().style()==Panel.Style.BREACH){
                    clue=frostbases.Part.LOCK_PROBE.is(held)?"manual-resonator":
                        net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(held.getItem()).toString().equals("frostbases:drill")?"powered-drill":held.is(net.minecraft.world.item.Items.IRON_PICKAXE)?"pick-refused":null;
                }
            }else if(mc.screen==null&&frostbases.Part.LOCK_PROBE.is(held))clue="resonator-in-hand";
            if(!java.util.Objects.equals(clue,raidClue)){raidClue=clue;raidTicks=0;}
            if(clue!=null&&++raidTicks>=9&&observations.add(clue)){
                System.out.println("FROSTBASES SEEN "+clue);
                Screenshot.grab(new File("."),clue+".png",mc.getMainRenderTarget(),msg->{});
            }
        }
        if("probePair".equals(System.getProperty("frostbases.capture","")))try{
            var renderer=Class.forName("frostbases.client.ProbeRenderer");
            var f=renderer.getDeclaredField("cues");f.setAccessible(true);
            var cues=(Map<?,?>)f.get(null);
            if(cues.isEmpty())privateTicks=0;
            else{
                if(!mc.player.getGameProfile().getName().equals("LuckyLocal1")){
                    System.out.println("FROSTBASES SEEN probe-leaked");throw new AssertionError("foreign scan delivered");
                }
                boolean metered=false;
                for(var cue:cues.values()){
                    var field=cue.getClass().getDeclaredField("load");field.setAccessible(true);
                    metered|=field.getInt(cue)>=0;
                }
                if(++privateTicks>=10){
                    String clue=metered?"probe-owner":"probe-mixed";
                    if(observations.add(clue))System.out.println("FROSTBASES SEEN "+clue);
                }
            }
        }catch(ReflectiveOperationException ex){throw new AssertionError(ex);}
        if(System.getProperty("frostbases.capture","").startsWith("night"))watch(mc);
        if ("frontierPair".equals(System.getProperty("frostbases.capture")) && mc.screen==null &&
                mc.player.getMainHandItem().is(net.minecraft.world.item.Items.CLOCK) &&
                mc.player.position().distanceToSqr(103.39,10,97.42)<.01 &&
                mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult wall &&
                wall.getBlockPos().equals(new net.minecraft.core.BlockPos(103,11,100)) &&
                mc.level.getBlockEntity(wall.getBlockPos().west().below()) instanceof frostbases.PowerNode door &&
                door.type()==frostbases.PowerType.LOCK && frostbases.GateBlock.open(door.getBlockState()) &&
                door.openingTick()>0 && ++aimed==10) {
            System.out.println("FROSTBASES CLIENT PARKED "+wall.getBlockPos()+" "+door.openingTick());
            KeyMapping.click(mc.options.keyUse.getKey());
        }
        if ("physicalPair".equals(System.getProperty("frostbases.capture")) &&
            mc.player.containerMenu instanceof frostbases.SabotageMenu && mc.screen instanceof frostbases.client.SabotageScreen){
            if(++bypassFrames==12 && saved.add("sabotage-ui"))Screenshot.grab(new File("."),"sabotage-ui.png",
                mc.getMainRenderTarget(),msg->System.out.println("FROSTBASES SCREEN sabotage-ui"));
        }else bypassFrames=0;
        if("physicalPair".equals(System.getProperty("frostbases.capture")) &&
            mc.player.hasEffect(net.minecraft.world.effect.MobEffects.DIG_SLOWDOWN) && mc.screen==null){
            if(++amberFrames==6 && saved.add("amber-volume"))Screenshot.grab(new File("."),"amber-volume.png",
                mc.getMainRenderTarget(),msg->System.out.println("FROSTBASES SCREEN amber-volume"));
        }else amberFrames=0;
        if ("design".equals(System.getProperty("frostbases.capture"))) {
            if (capture != null) captureTicks++;
            return;
        }
        if (!(mc.screen instanceof AbstractContainerScreen<?> gui) || !(gui.getMenu() instanceof Panel m)) {
            last = null; return;
        }
        if (last != m) { last = m; time = 0; }
        time++;
        String title = m.view().title() + m.view().style();
        if (time == 8 && saved.add(title)) {
            Screenshot.grab(new File("."), "panel-" + saved.size() + ".png", mc.getMainRenderTarget(),
                msg -> System.out.println("FROSTBASES SCREEN " + title));
        }
        if (time == 14 && m.view().title().equals("Новое убежище")) {
            int index = -1;
            for (int i=0; i<m.view().lines().size(); i++)
                if (m.view().lines().get(i).text().startsWith("Закрепить")) index=i;
            if (index < 0) throw new AssertionError("Registration action missing");
            mc.gameMode.handleInventoryButtonClick(m.containerId, m.code(index));
            System.out.println("FROSTBASES CLIENT CONFIRMED");
        }
    }
}
