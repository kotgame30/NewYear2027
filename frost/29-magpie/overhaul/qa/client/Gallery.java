package magpieqa;
import java.nio.file.*;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.server.level.*;
import net.minecraft.world.level.GameType;
import net.minecraft.core.BlockPos;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@Mod("magpieqa")
public class Gallery {
    record Angle(String id,double x,double y,double d,float yaw,float pitch){}
    static final Angle[] panorama={
        new Angle("forest",0,72.4,-17,180,7),new Angle("porch",-1.82,72,-14,-172,-3),
        new Angle("box",0,68,-7,180,-5),new Angle("check",12,47,47,-147,0),
        new Angle("dolls",31,47,47,-146,0),new Angle("bench",30,47,67,-130,-13),
        new Angle("jump",55,47,66.84,180,-5),new Angle("light",83.32,37.28,69.34,151,-6),
        new Angle("boxes",111,37,71,-90,-6),new Angle("balcony",96,37,66,8,7),
        new Angle("ropebridge",64,32,44,-155,3),new Angle("crossing",70,31,34,-108,-2),
        new Angle("lower",84,31,31,144,0),new Angle("screen",79,35,48,-146,1),
        new Angle("velvet",11.87,16.31,38,-166,-8),new Angle("seam",10,16,70,-149,-8),
        new Angle("poster",36,16,52,150,-7),new Angle("mirror",33,16,71,180,0),
        new Angle("masks",54,16,53,-161,0),new Angle("train",74,3,56,94,-5),
        new Angle("loft",66,6,75,-140,0),new Angle("brake",96,3,72,148,-3),
        new Angle("lift",27.5,3,54.4,146,-7),new Angle("pit",30,-18,34,144,0),
        new Angle("guard",40,-18,34,-139,-10),new Angle("rest",65,-18,32,180,-3),
        new Angle("audience",103,-18,35.81,180,10),new Angle("stage",103,-30,49,180,-9),
        new Angle("wings",93,-31,59,-141,-10),new Angle("curtain",103,-31,66,180,-9),
        new Angle("chasm",56,17,9,-160,4),new Angle("shaft",24,-8,57,177,-13),
        new Angle("bridge",85,3,57,103,4),new Angle("house",103,-29,66,0,-18),
        new Angle("climb",17,19,25,-106,-17),new Angle("rim",82,16,28,-80,15),
        new Angle("drop",44,31,20,-102,-2),new Angle("cave",30,3.8,58.8,68,6),
        new Angle("azure",60,31,9,-91,4),new Angle("returnway",111,35,9,83,4),
        new Angle("cables",28,3,7,-90,-9),new Angle("balustrade",53,3,7,90,-10),
        new Angle("frozen",36.03,6.51,7,-90,-8),new Angle("weight",51.66,4.27,7.19,-65,-9),
        new Angle("arcade",81,29.4,9,170,24),new Angle("crown",61,31,9,-90,26),
        new Angle("shuttle",48,9,-6,-137,-8),new Angle("wedge",26,9,-4,-123,-8),
        new Angle("attic",87,23,-4,145,13),new Angle("loftdoor",60,31,19,0,-2),
        new Angle("cutaway",62,3.8,-23,180,0),
        new Angle("section",62,3.5,-9,180,-2),new Angle("globe",62,7.44,-42,180,0),
        new Angle("portals",31,23,9,-166,-9),new Angle("playhouse",100,-12,8,-174,11),
        new Angle("rail",37,6,7,-90,-14),new Angle("fitting",12.1,16.2,38.46,153,-11),
        new Angle("mullions",103,-27,54,180,-21),new Angle("forestwide",0,73.94,-19,180,8),
        new Angle("tiers",112,-23,41,143,5),new Angle("counter",105,-29,53,176,-14),
        new Angle("towers",66,15,-26,-174,5),new Angle("pitfall",63,30,9,136,18),
        new Angle("shutters",82.76,37.23,70.63,149,-5),new Angle("brass",39.15,3.1,56,-153,-9),
        new Angle("prologue",0,47,49.059,180,-6),new Angle("needle",31.55,47,71.94,173,-9),
        new Angle("toolboard",34.2,47,71.044,14,-4),new Angle("storeman",49.64,47.02,52.71,0,-6),
        new Angle("silhouette",81,35,50,180,-8),new Angle("keys",68.13,16,76.1,0,-4),
        new Angle("lens",113,35,52,-88,-9),new Angle("pulley",47,3,36,-134,-10),
        new Angle("drapes",15.912,16.3,36,172,-9),new Angle("swag",12,16,59,13,-13),
        new Angle("bellows",44.459,-18,37.18,-21,-8),new Angle("flats",80,-18,22,0,-6),
        new Angle("ropework",57,3,21,19,-7),new Angle("trainhead",76.139,3,57,90,-7),
        new Angle("stagebox",109.13,-28.9,48,154,-9),new Angle("banners",69,16,56,94,-8),
        new Angle("snowline",2.4,71,-13.21,165,1),new Angle("ticket",2,68,-1,116,-7),
        new Angle("glow",29.92,3.737,7.416,125,-1),
        new Angle("sconce",35.014,4.76,7.23,144,0),
        new Angle("saffron",34.63,47,70.54,-42,5),
        new Angle("stairs",104.74,-18,31.25,-32,6),
        new Angle("blue",61.944,31.57,10.81,122,-1),
        new Angle("lanterns",35.1,17.989,49.94,148,-1),
        new Angle("warm",.92,71.962,-14.481,-122,5),
        new Angle("hood",116.078,37.31,70.72,-87,-8),
        new Angle("troupe",94.68,37.07,70.328,-86,-12),
        new Angle("lobby",17.25,47.1,51.25,100,-13),
        new Angle("hem",54.79,16.04,39.12,95,-5),
        new Angle("trellis",41.6,3.25,56.274,-93,-12),
        new Angle("paper",34.93,17.85,53.79,35,0),
        new Angle("print",32.3,17.85,53.2,-51,0),
        new Angle("amber",38.82,6.9,8.02,-134,-16),
        new Angle("tallow",42.10,7.79,8.627,123,-5),
        new Angle("organ",99,9.5,7.29,-117,4),
        new Angle("arcades",105,25.104,4.35,-121,17),
        new Angle("eastend",111.4,35,10.36,-109,53),
        new Angle("towerfoot",53.36,3.54,8.11,-115,-16),
        new Angle("hoist",71.33,30.02,9.56,20,45),
        new Angle("sidegate",26.3,3,13.3,5,-11),
        new Angle("hallway",67,4,-33,178,-2),
        new Angle("pendant",39.17,6.15,7.97,-140,-31),
        new Angle("lanternrow",102.5,-18.05,29.24,180,13),
        new Angle("enamel",1.94,72.113,-10.984,155,-4),
        new Angle("masque",33.55,16.54,73.404,-99,-3),
        new Angle("regalia",112.7,37.14,70.836,-91,-1),
        new Angle("coatrow",12.12,16.53,39.86,148,-9),
        new Angle("sideboxes",109.13,-28.3,59.63,-160,-18),
        new Angle("amphitheatre",102.988,-21.04,40.933,180,4),
        // Fixed world coordinates in both builds. A relative forest/porch angle still follows the box office.
        new Angle("pressure",92,3.59,74.41,180,-14),
        new Angle("oldsite",0,76.8,-14.5,180,19),
        new Angle("clearing",.48,78.5,-15.68,178,24)
    };
    static final String run=System.getProperty("magpie.gallery","");
    static final boolean reading=run.contains("meter");
    static final Set<String> fixedViews=Set.of("forest","lobby","boxes","glow","globe","masks","trellis","stage","house");
    // Extra take on each disposable copy after the 69 ordinary stops.
    // These are paired stage cues. No room flags or inventory are changed.
    static final Angle[] studies={
        new Angle("study_seats",103,-25.92,44.38,180,-2),
        new Angle("study_grand",103,-30,49,180,-9),
        new Angle("study_house",113.7,-23,41.93,149,3),
        new Angle("study_foot",103,-30.68,56.92,180,-12),
        new Angle("study_wing",93,-31,59,-141,-10),
        new Angle("study_pressure",92,3.59,74.41,180,-14),
        new Angle("study_brake",93.84,3.54,74.18,159,-12),
        new Angle("study_idle",82.76,37.23,70.63,149,-5),
        new Angle("study_white",82.76,37.23,70.63,149,-5),
        new Angle("study_beam",84.23,37.81,71.22,121,-2),
        new Angle("study_cold",82.76,37.23,70.63,149,-5)
    };
    static final Angle[] lighting={
        new Angle("box_porch",35.5,5.45,8.18,0,-13),
        new Angle("box_stair",35.44,6,-.2,0,-17),
        new Angle("box_traverse",39.99,12,-18,-42,0),
        new Angle("box_arch",52.96,12,-30.1,-91,-9),
        new Angle("box_crest",63,13.43,-13,0,-1),
        new Angle("box_inside",63,12,-30,0,-8),
        new Angle("box_mural",63,12.721,-31.74,0,-6),
        new Angle("box_wide",63,12,-36.7,180,-6),
        new Angle("box_switch",62,12,-31.22,129,-11),
        new Angle("box_drum",61.95,13.45,-29.793,22,-23),
        new Angle("box_dark",63,12,-30,180,4),
        new Angle("box_amber",63,12,-30,180,4),
        new Angle("box_cold",63,12,-30,180,4),
        new Angle("box_ray",63,12,-35.13,180,-4),
        new Angle("box_rail",61,12,-30,-148,-4),
        new Angle("box_wings",54,13.7,-23,-43,0),
        new Angle("box_morning",63,12,-29,177,7),
        new Angle("box_score",63,12,-31.9,180,2),
        new Angle("box_noir",63,12,-35.13,180,-4),
        new Angle("box_flame",63,12,-35.13,180,-4),
        new Angle("box_stars",63,12,-35.13,180,-4)
    };
    static final Angle[] passages={
        new Angle("run_descent",.26,67,6.12,177,25),
        new Angle("run_below",0,47,27.12,180,-6),
        new Angle("run_entrance",-.44,47,39.2,-4,-11),
        new Angle("run_beak",.39,47.55,30.23,177,-18),
        new Angle("run_join",69,47,77.18,180,-4),
        new Angle("run_amber",72,47,87.84,-88,-6),
        new Angle("run_rime",84,43,88,-90,26),
        new Angle("run_ice",90.35,37,88,-90,-6),
        new Angle("run_ballet",91.19,37,87.46,-136,-23),
        new Angle("run_bells",97.43,37.48,88.25,-44,-13),
        new Angle("run_frost",105.8,37,87.61,124,-9),
        new Angle("run_turn",114.46,37,87.7,2,-7),
        new Angle("run_cross",64,32,49.93,180,-9),
        new Angle("run_swags",33.32,31,25,90,17),
        new Angle("run_braid",15,16,24.73,88,-5),
        new Angle("run_seams",7.21,16.75,24.65,88,-18),
        new Angle("run_wings",20.1,16,39,-90,-9),
        new Angle("run_sewing",68,16,50.95,0,-13),
        new Angle("run_fly",79.93,16,28.18,-89,9),
        new Angle("run_lathe",111,3,28.79,180,-6),
        new Angle("run_motor",110.53,3.54,33,185,-16),
        new Angle("run_loom",93.66,3,47.99,-2,-9),
        new Angle("run_forge",54.4,6,78.19,91,-8),
        new Angle("run_swell",16,1,69.83,180,25),
        new Angle("run_pipes",26.92,-18,90.23,0,-7),
        new Angle("run_resonator",27.5,-17.67,85,5,-12),
        new Angle("run_bow",82.53,-18,30.94,-90,-6),
        new Angle("run_mask",88.84,-17.7,31.15,-90,-14)
    };
    static final Angle[] plates={
        new Angle("plate_top",29.06,3,56.84,89,-10),
        new Angle("plate_gear",24.1,3.54,57.16,84,-68),
        new Angle("plate_well",25.04,-.73,57.31,90,68),
        new Angle("plate_scale",25.68,3,57.96,-160,-18),
        new Angle("plate_apex",28.82,3,55.88,33,-39),
        new Angle("plate_descent",28.82,3,55.88,33,-39),
        new Angle("plate_half",28.82,3,55.88,33,-39),
        new Angle("plate_below",28.82,3,55.88,33,-39),
        new Angle("plate_low",29.06,-18,56.84,89,-10),
        new Angle("plate_ceiling",24.13,-17.77,57.03,20,-68),
        new Angle("plate_tapes",24.43,-12.56,57.09,-42,-72),
        new Angle("plate_landing",27.36,-18,57.36,5,-36),
        new Angle("plate_forks",26.93,-18,58.74,-67,-24),
        new Angle("plate_tune",45.46,-18,56.6,-95,-22),
        new Angle("plate_lyre",28.12,-18,37.83,88,-22),
        new Angle("plate_collar",12.19,16,39.46,-89,-21),
        new Angle("plate_cloth",79.62,-18,19.5,-173,-12),
        new Angle("plate_dress",65.48,-18,37.24,-97,-16),
        new Angle("plate_vice",34,47,38.94,1,-19),
        new Angle("plate_glass",50.23,32,72.24,3,-27),
        new Angle("plate_desk",94.52,3,57.71,177,-29),
        new Angle("plate_horn",63.44,32,71.96,-175,-28),
        new Angle("plate_jaws",34.43,47,89.76,75,-23)
    };
    static final Angle[] frames=select();
    static Angle[] select(){
        if(run.startsWith("regieclose")){
            var extra=Set.of("plate_top","plate_apex","plate_gear","plate_lyre","plate_tune","plate_cloth","plate_vice",
                    "run_ice","run_ballet","run_braid","run_lathe","run_pipes","run_mask","run_below",
                    "stage","towers","tallow","paper","glow");
            return java.util.stream.Stream.of(lighting,plates,passages,panorama).flatMap(Arrays::stream)
                    .filter(a->a.id.startsWith("box_")||extra.contains(a.id)).toArray(Angle[]::new);
        }
        if(run.contains("plates"))return plates;
        if(run.contains("passage"))return passages;
        if(run.contains("regie"))return lighting;
        if(run.contains("rooms")){
            if(!Files.isRegularFile(Path.of("gallery.qa")))throw new IllegalStateException("Missing gallery marker");
            try{
                var seats=Files.readAllLines(Path.of("seats.txt"));
                if(seats.size()!=69)throw new IllegalStateException("Seating plan");
                var rooms=seats.stream().map(line->{
                    var r=line.split(" ");
                    if(r.length!=6||!r[0].matches("room_[a-z0-9]+"))throw new IllegalArgumentException(line);
                    return new Angle(r[0],Double.parseDouble(r[1]),Double.parseDouble(r[2]),Double.parseDouble(r[3]),
                        Float.parseFloat(r[4]),Float.parseFloat(r[5]));
                });
                return java.util.stream.Stream.concat(rooms,Arrays.stream(studies)).toArray(Angle[]::new);
            }catch(java.io.IOException ex){throw new java.io.UncheckedIOException(ex);}
        }
        var series=Arrays.stream(panorama).filter(a->{
            if(run.contains("sites"))return a.id.equals("oldsite")||a.id.equals("clearing");
            if(run.startsWith("cartograph"))return a.id.equals("forest");
            if(reading)return fixedViews.contains(a.id);
            if(run.startsWith("dim")||run.startsWith("wick"))return Set.of("forest","porch","glow","sconce","saffron","stairs",
                "blue","lanterns","warm","hood","trainhead","stage","cables","troupe","lobby","hem","trellis","azure","paper","print","amber","tallow","pendant","lanternrow","enamel").contains(a.id);
            return true;
        });
        // Extra optical pairs begin only after all nine performance windows have closed.
        if(run.startsWith("meter"))series=java.util.stream.Stream.concat(series,
            Arrays.stream(panorama).filter(a->!fixedViews.contains(a.id)&&LightStudy.subjects.contains(a.id)));
        return series.toArray(Angle[]::new);
    }
    final Meter meter=new Meter();
    final Crossover cross=new Crossover(this);
    final DrawGate bracket=new DrawGate(this);
    static int lens(String id){
        // A subset run must use the same projection as the corresponding full gallery.
        if(id.startsWith("plate_"))return switch(id){
            case "plate_gear","plate_top","plate_low","plate_well","plate_ceiling","plate_tapes"->84;
            default->64;
        };
        if(id.startsWith("run_"))return 75;
        if(id.startsWith("room_"))return 80;
        if(id.startsWith("box_"))return switch(id){
            case "box_wide","box_inside","box_morning","box_ray","box_noir","box_flame","box_stars","box_arch"->81;
            case "box_dark","box_amber","box_cold","box_score"->74;
            default->72;
        };
        if(id.equals("study_grand"))return lens("stage");
        if(id.equals("study_white")||id.equals("study_idle")||id.equals("study_cold"))return lens("shutters");
        if(id.startsWith("study_"))return 76;
        int fov=74;
        for(var a:panorama){
            fov=switch(a.id){
                case "cutaway"->84;
                case "azure","portals"->82;
                case "section"->98;
                case "globe"->76;
                default->fov;
            };
            if(a.id.equals(id))return fov;
        }
        throw new IllegalArgumentException(id);
    }
    final LightStudy pairs=new LightStudy(this);
    final Film film=new Film();
    final Live live=new Live();
    final Journey journey=new Journey();
    final AtlasCheck atlas=new AtlasCheck();
    boolean opened;
    volatile boolean ready;
    volatile Throwable error;
    int wait,tick,index;
    void init(ServerPlayer p)throws Exception{
        var w=p.serverLevel();
        if(!w.getServer().isSingleplayer()||!Files.exists(Path.of("gallery.qa")))throw new IllegalStateException();
        p.setGameMode(GameType.SPECTATOR);
        Class<?> theatre=Class.forName("fw.theatre.Theatre");
        var field=theatre.getDeclaredField("world");field.setAccessible(true);field.set(null,w);
        var open=Class.forName("fw.theatre.SnowPlay").getDeclaredMethod("open",ServerLevel.class);
        open.setAccessible(true);open.invoke(null,w);
        ready=true;
    }
    /** Spectator plates only. Journey operates the levers by an actual pick ray. */
    static void poseLever(ServerLevel w,int n){
        if(!w.getServer().isSingleplayer()||!Files.exists(Path.of("gallery.qa"))||
                !(run.startsWith("regie")||run.startsWith("film")))throw new IllegalStateException();
        for(int i=1;i<=2;i++){
            var b=new BlockPos(-429+(i==1?60:66),13,-3308+30);
            var state=w.getBlockState(b);
            if(!state.is(net.minecraft.world.level.block.Blocks.LEVER))throw new IllegalStateException("Absent desk "+b+" "+state);
            var lit=state.setValue(net.minecraft.world.level.block.LeverBlock.POWERED,n==i);
            if(lit!=state)w.setBlock(b,lit,2|16|32);
        }
        System.out.println("GALLERY rehearsal setting="+n+" tick="+w.getGameTime());
    }
    void capture(Minecraft m,String id)throws Exception{
        Path file=Path.of("shots",run,id+".png");Files.createDirectories(file.getParent());
        try(var im=Screenshot.takeScreenshot(m.getMainRenderTarget())){im.writeToFile(file);}
        pairs.request(id);
        var cam=m.gameRenderer.getMainCamera();
        System.out.printf(Locale.ROOT,"OPTIC %s yaw=%.4f pitch=%.4f fov=%d eye=%s%n",
            id,cam.getYRot(),cam.getXRot(),m.options.fov().get(),cam.getPosition());
        System.out.println("GALLERY "+id+" camera="+m.player.position()+" fps="+m.getFps());
    }
    void step(ClientTickEvent.Post event){
        Minecraft m=Minecraft.getInstance();
        if(run.isEmpty()||!m.isDemo())return;
        if(Files.exists(Path.of("end.capture"))){m.stop();return;}
        if(++wait>55&&!opened&&m.screen instanceof net.minecraft.client.gui.screens.TitleScreen){
            opened=true;m.createWorldOpenFlows().openWorld(run.startsWith("before")?"Demo_World":"Grove_World",m::stop);return;
        }
        if(m.screen instanceof net.minecraft.client.gui.screens.DemoIntroScreen)m.setScreen(null);
        var s=m.getSingleplayerServer();
        if(m.player==null||s==null||m.level==null||index>=frames.length&&!AtlasCheck.wanted())return;
        if(error!=null){error.printStackTrace();m.stop();return;}
        m.options.hideGui=true;
        if(tick==0){s.execute(()->{try{init(s.getPlayerList().getPlayers().getFirst());}catch(Throwable e){error=e;}});tick++;return;}
        if(!ready||pairs.busy())return;
        try{SoundCheck.check(m);bracket.arm();}catch(Throwable ex){error=ex;return;}
        if(index==frames.length){
            try{atlas.tick(this,m);}catch(Throwable ex){error=ex;}
            return;
        }
        if(Journey.wanted()){
            try{journey.tick(m);}catch(Throwable ex){error=ex;}
            return;
        }
        if(run.startsWith("take")){
            try{live.tick(m);}catch(Throwable ex){error=ex;}
            return;
        }
        if(run.startsWith("film")){
            try{film.tick(m);}catch(Throwable ex){error=ex;}
            return;
        }
        var a=frames[index];
        if(tick==1)s.execute(()->{
            var p=s.getPlayerList().getPlayers().getFirst();
            boolean old=a.id.equals("oldsite")||!a.id.equals("clearing")&&run.startsWith("before");
            p.teleportTo(p.serverLevel(),(old?1662.5:-428.5)+a.x,a.y,(old?-1596.5:-3307.5)-a.d,a.yaw,a.pitch);
        });
        if(tick==1)m.options.fov().set(lens(a.id));
        boolean cue=a.id.equals("room_stage")||a.id.equals("study_white")||a.id.equals("study_cold");
        if(tick==5&&run.startsWith("plates")&&a.id.equals("plate_descent"))s.execute(()->{
            try{Landing.call(s.getPlayerList().getPlayers().getFirst());}catch(Throwable ex){error=ex;}
        });
        if(tick==10&&run.startsWith("regie")&&a.id.startsWith("box_"))s.execute(()->{
            try{poseLever(s.overworld(),switch(a.id){
                case "box_amber","box_wings","box_rail","box_morning","box_flame"->1;
                case "box_cold","box_ray","box_score","box_stars"->2;
                default->0;
            });}catch(Throwable failure){error=failure;}
        });
        if(tick==10&&cue)s.execute(()->{
            try{
                var old=run.startsWith("before");
                boolean curtain=a.id.equals("room_stage");
                var pin=new BlockPos(old?1662:-429,0,old?-1597:-3308);
                var pos=curtain?pin.offset(103,-31,-74):pin.offset(81,37,-74);
                var name=curtain?"part":a.id.equals("study_white")?"power_on":"power_off";
                var level=s.overworld();
                if(!fw.theatre.SnowDecor.play(level,pos,name))throw new IllegalStateException("Stage cue "+pos);
                System.out.println("GALLERY cue="+name+" pose="+a.id+" tick="+level.getGameTime());
            }catch(Throwable failure){error=failure;}
        });
        if(reading&&fixedViews.contains(a.id)){
            int settle=index==0?141:53;
            if(++tick<settle)return;
            if(Crossover.wanted()){
                try{if(!cross.window(a.id,index,tick-settle))return;}
                catch(Throwable ex){error=ex;return;}
            }else{
                if(tick==settle)meter.start(a.id);
                if(tick<settle+70)return;
                meter.end();
            }
        }else if(++tick<(cue?72:a.id.equals("oldsite")||a.id.equals("clearing")?191:index==0||a.id.equals("cutaway")?135:run.startsWith("regie")&&a.id.startsWith("box_")?58:a.id.equals("plate_below")?90:33))return;
        try{
            if(run.startsWith("plates"))Landing.check(a.id);
            capture(m,a.id);
        }catch(Throwable e){error=e;return;}
        tick=1;
        if(++index==frames.length&&!AtlasCheck.wanted()){System.out.println("GALLERY DONE");m.stop();}
    }
    public Gallery(){SoundCheck.arm();NeoForge.EVENT_BUS.addListener(this::step);}
}
