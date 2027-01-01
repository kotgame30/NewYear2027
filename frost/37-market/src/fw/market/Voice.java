package fw.market;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** One audible performance per car. No visitor IDs, prices, transcripts or recordings on the wire. */
final class Voice {
    record Sound(int actor,String cue,int ticks) implements CustomPacketPayload {
        static final Type<Sound> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("frostmarket","foma_sound"));
        Sound(FriendlyByteBuf buf){this(buf.readVarInt(),buf.readUtf(32),buf.readVarInt());}
        void write(FriendlyByteBuf buf){buf.writeVarInt(actor);buf.writeUtf(cue,32);buf.writeVarInt(ticks);}
        public Type<Sound> type(){return TYPE;}
    }
    static void register(RegisterPayloadHandlersEvent event){
        event.registrar("1").playToClient(Sound.TYPE,CustomPacketPayload.codec(Sound::write,Sound::new),
            (m,ctx)->VoicePlayer.receive(m.actor,m.cue,m.ticks));
    }
    private static Session s;
    private static int meet,hear,absence,reopen,gap,maximum,rareChance,saleChance,carChance,carLimit,phonePause;
    private record Take(String key,int ticks){}
    private static final Map<String,List<Take>> variants=new HashMap<>();
    private static final String HISTORY="fomaSpeech";

    static void config(Path directory)throws IOException{
        Path file=directory.resolve("foma-audio.properties");
        if(Files.notExists(file))Files.writeString(file,"""
            # Время в секундах активной кампании. Один разговор на всю компанию.
            meetingRadius=6
            hearingRadius=16
            newVisitSeconds=45
            quickReturnSeconds=12
            # Пауза после короткой фразы, с естественным разбросом. После длинной пауза больше.
            voicePauseSeconds=1
            # Число реплик за 45 секунд. Срочное предупреждение имеет приоритет.
            maxLines=8
            # Бытовые комментарии, повторные сделки и повторный осмотр, в процентах.
            rarePercent=32
            tradePercent=80
            carPercent=80
            carStories=2
            phonePauseSeconds=75
            # Дополнительные дубли задаются в foma-variants.properties, например hello__winter=24 тика.
            """,StandardOpenOption.CREATE_NEW);
        var props=new Properties();
        try(var r=Files.newBufferedReader(file)){props.load(r);}
        meet=number(props,"meetingRadius",6,3,10);
        hear=number(props,"hearingRadius",16,12,16);
        absence=number(props,"newVisitSeconds",45,10,600)*20;
        reopen=number(props,"quickReturnSeconds",12,2,30)*20;
        gap=number(props,"voicePauseSeconds",2,1,60)*20;
        maximum=number(props,"maxLines",8,1,16);
        rareChance=number(props,"rarePercent",32,0,100);
        saleChance=number(props,"tradePercent",80,0,100);
        carChance=number(props,"carPercent",80,0,100);
        carLimit=number(props,"carStories",2,0,20);
        phonePause=number(props,"phonePauseSeconds",75,20,900)*20;
        s=new Session();
        VoiceReserve.configure(directory);
        variants.clear();
        // Alternate takes inherit the same situation, anti-repeat group and non-private fallback.
        Path extra=directory.resolve("foma-variants.properties");
        if(!Files.isRegularFile(extra))return;
        var takes=new Properties();
        try(var r=Files.newBufferedReader(extra)){takes.load(r);}
        catch(IOException|IllegalArgumentException ex){
            System.err.println("[Foma] Ignoring unreadable optional variants.");return;
        }
        for(String key:new TreeSet<>(takes.stringPropertyNames())){
            String base=VoiceClip.base(key);
            var original=VoiceClip.ALL.get(base);
            int ticks=number(takes,key,-1,0,121);
            if(original==null||VoiceClip.music(base)||VoiceClip.effect(base)||base.startsWith("apology_")||key.length()>32
                ||!key.matches("[a-z_]+__[a-z0-9]{1,14}")||ticks<4||ticks>120)continue;
            var options=variants.computeIfAbsent(base,k->new ArrayList<>(List.of(new Take(k,original.ticks()))));
            if(options.size()<=16)options.add(new Take(key,ticks));
        }
    }
    private static int number(Properties p,String key,int fallback,int low,int high){
        try{return Math.clamp(Integer.parseInt(p.getProperty(key,"").strip()),low,high);}
        catch(NumberFormatException bad){return fallback;}
    }
    // One foreground performance and at most one reaction which still makes sense.
    // These are intentions, not a playback list. Only start() spends a line.
    private enum Kind {
        IDLE(0,20), GREETING(1,48), PHONE(1,32), FAREWELL(1,22),
        COMMENT(2,56), RETURN(3,60), CAR(3,54), INVITE(3,25), RIDE(3,46), REPAIR(3,55),
        BID(4,54), RESULT(5,68), WARNING(6,38), ALERT(7,12);
        final int priority,ttl;
        Kind(int priority,int ttl){this.priority=priority;this.ttl=ttl;}
    }
    private record Line(Kind kind,UUID who,String key,long at,long expires){}
    private static final class Visit {
        long entered,seen,opened,browsed,sold,lastBid,lastHit,thanks,spoke,cooled,examined;
        int visits,hits,bids,session,nose=-10,story=-10,distracted;
        boolean known,paid,asked,warm,heard,passenger,escorted,inspected,repaired;
        String goods="";
        int offered;
        Parking.Site boardedAt;
        boolean accomplice;
        int gap;
        void enter(long now){
            if(seen==0||now-seen>=absence){
                visits++;known=known||heard||paid;
                entered=now;opened=browsed=sold=lastBid=examined=0;
                bids=distracted=0;gap=0;goods="";
                heard=paid=asked=warm=passenger=escorted=inspected=repaired=false;
            }
            seen=now;
        }
    }
    private static final class Session {
        final Map<UUID,Visit> visitors=new HashMap<>();
        final Set<UUID> customers=new HashSet<>();
        final Map<String,Long> used=new HashMap<>(),again=new HashMap<>();
        final Map<String,Integer> takes=new HashMap<>();
        final Deque<Long> lines=new ArrayDeque<>();
        final Deque<String> recent=new ArrayDeque<>();
        int entity=-1,stories,phoneCount,rideLines,session;
        long shift=Long.MIN_VALUE,firstSeen,lastSeen,speechEnd,nextLine,nextPhone,radioUntil,
            addressingUntil,arrival,nextIdle,followAt,lastTrouble,groupAt,asideAt;
        UUID addressed,followWho;
        boolean active,greeted,crowd,traded,farewell,quiet,radioPlayed,engine;
        String radioKey="",speaking="",follow="";
        Kind kind;
        Line pending;
        Visit visit(ServerPlayer p){return visitors.computeIfAbsent(p.getUUID(),id->new Visit());}
    }
    private static long now(){return Ledger.now();}
    private static boolean chance(Foma f,int percent){return f.getRandom().nextInt(100)<percent;}
    private static int between(Foma f,int a,int b){return a+f.getRandom().nextInt(b-a+1);}
    boolean room(Foma f){
        if(s==null)return false;
        station(f);
        return !s.quiet&&s.customers.isEmpty()&&!speaking()&&s.pending==null&&s.follow.isEmpty()&&
            now()>=s.radioUntil&&calm(f);
    }
    void makeRoom(Foma f){
        station(f);
        s.nextIdle=Math.max(s.nextIdle,now()+110);
    }
    void reserve(Foma f,String key,List<ServerPlayer> viewers){
        makeRoom(f);
        int ticks=VoiceClip.ALL.get(key).ticks();
        s.speaking=key;s.kind=Kind.COMMENT;s.speechEnd=now()+ticks;s.nextLine=s.speechEnd+12;
        for(var p:viewers)PacketDistributor.sendToPlayer(p,new Sound(f.getId(),"!"+key,ticks));
    }
    void release(Foma f,String key,List<UUID> viewers,boolean abort){
        if(s==null||s.entity!=f.getId()||!key.equals(s.speaking))return;
        if(abort){
            for(var id:viewers){
                var p=find(f,id);
                if(p!=null&&p.level()==f.level())PacketDistributor.sendToPlayer(p,new Sound(f.getId(),"_private_off",0));
            }
            s.nextLine=now();
        }
        s.speaking="";s.speechEnd=now();
    }
    boolean speaking(){return s!=null&&now()<s.speechEnd;}
    boolean apologizing(){return speaking()&&s.speaking.startsWith("apology_");}
    boolean regular(ServerPlayer p){
        if(s==null)return false;
        var v=s.visitors.get(p.getUUID());
        return v!=null&&v.known||Ledger.data().getCompound("fomaClients").getCompound(p.getStringUUID()).getInt("visits")>0;
    }
    private static boolean calm(Foma f){return !f.dispute.down&&!f.guard.unsafe();}
    private static boolean aboard(Foma f,ServerPlayer p){
        return p.getVehicle() instanceof Gelik g&&g==Gelik.cabin(f);
    }
    private static boolean visible(Foma f,ServerPlayer p,int radius){
        return p!=null&&p.level()==f.level()&&Market.active(p)&&p.distanceToSqr(f)<radius*radius&&
            !p.isInvisible()&&(aboard(f,p)||p.hasLineOfSight(f));
    }
    private static boolean audience(Foma f){
        for(var e:f.level().players())if(e instanceof ServerPlayer p&&visible(f,p,hear))return true;
        return false;
    }
    private static ServerPlayer find(Foma f,UUID id){
        if(id==null)return null;
        return ((net.minecraft.server.level.ServerLevel)f.level()).getServer().getPlayerList().getPlayer(id);
    }
    private static void look(Foma f,ServerPlayer p,int ticks){
        if(p==null||p.hasDisconnected()||p.level()!=f.level())return;
        s.addressed=p.getUUID();s.addressingUntil=now()+ticks;f.address(p);
        if(!f.travelling()&&!f.guard.danger())f.routine.notice(p);
    }
    private static void send(Foma f,String key,int ticks){
        int dist=key.startsWith("_")?32:VoiceClip.music(key)?15:key.startsWith("beep_twice")?26:
            s.kind==Kind.ALERT||s.kind==Kind.WARNING?Math.max(20,hear):hear;
        var pos=VoiceClip.source(f,key);
        for(var player:f.level().players())if(player instanceof ServerPlayer p&&!p.hasDisconnected()
            &&p.distanceToSqr(pos)<dist*dist)
            PacketDistributor.sendToPlayer(p,new Sound(f.getId(),key,ticks));
    }
    private static void station(Foma f){
        if(s.entity!=f.getId()){
            s.entity=f.getId();s.radioUntil=0;s.radioKey="";s.engine=false;
            s.active=false;s.speechEnd=s.nextLine=0;s.speaking="";s.pending=null;
            s.follow="";s.customers.clear();s.addressed=null;s.arrival=0;s.rideLines=0;s.asideAt=0;
        }
        if(s.shift!=f.shift()){s.shift=f.shift();s.stories=0;s.radioPlayed=false;}
    }
    private static Visit arrive(Foma f,ServerPlayer p){
        station(f);
        if(!s.active||now()-s.lastSeen>=absence){
            s.active=true;s.session++;s.firstSeen=now();s.greeted=s.crowd=s.traded=s.farewell=false;
            s.groupAt=0;s.nextIdle=now()+between(f,300,500);
        }
        var v=s.visit(p);v.enter(now());v.session=s.session;s.lastSeen=now();
        return v;
    }
    private static String family(String key){
        if(key.startsWith("apology_"))return "apology";
        return switch(key){
            case "laugh","nose"->"nose";
            case "no_way","crowd"->"crowd";
            case "horn","horn_full","horn_pair","office"->"horn";
            case "car_comment","japanese"->"car_comment";
            case "take_it","take_two"->"take_it";
            case "warning","warning_loud"->"warning";
            case "sit_down","in_the_car"->"sit_down";
            default->key;
        };
    }
    private static boolean fresh(String id,int ticks){
        return now()-s.used.getOrDefault(family(id),-100000L)>=ticks;
    }
    private static String pick(Foma f,Kind kind,String[] options){
        int start=f.getRandom().nextInt(options.length);
        long best=Long.MAX_VALUE;
        String answer=null;
        for(int i=0;i<options.length;i++){
            String key=options[(i+start)%options.length],id=family(key);
            if(!VoiceClip.ALL.containsKey(key)||VoiceReserve.held(key))continue;
            if(channelNow()==2&&id.equals("horn"))continue;
            if(kind==Kind.IDLE&&(!fresh(key,800)||s.recent.contains(id)))continue;
            if(!fresh(key,kind.priority>=6?42:kind==Kind.RESULT?36:78))continue;
            long score=s.used.getOrDefault(id,-100000L)+(s.recent.contains(id)?200000:0);
            if(score<best){best=score;answer=key;}
        }
        return answer;
    }
    private static boolean valid(Foma f,Line line){
        if(VoiceReserve.held(line.key))return false;
        if(now()>line.expires||s.quiet||f.dispute.down&&line.kind!=Kind.ALERT)return false;
        var p=find(f,line.who);
        if(line.who==null){if(!audience(f))return false;}
        else if(!visible(f,p,line.kind==Kind.FAREWELL?12:line.kind.priority>=6?hear:10))return false;
        if(line.kind.priority<6&&(!calm(f)||p!=null&&f.dispute.banned(p)))return false;
        return switch(line.kind){
            case RETURN,BID->p!=null&&s.customers.contains(line.who);
            case INVITE->p!=null&&canInvite(f,p,s.visit(p).offered);
            case RIDE->p!=null&&aboard(f,p)&&(!line.key.equals("dont_distract")||f.travelling())
                &&(!line.key.equals("friend")&&!line.key.equals("rough_day")||f.travelling()&&Journey.cruising())
                &&(!line.key.equals("escort")||!f.travelling())
                &&(!line.key.equals("belt")||f.ridingAlong(Gelik.cabin(f).seat(p)));
            case PHONE->!f.travelling()&&s.customers.isEmpty()&&!Journey.leaving();
            case IDLE->!f.travelling()&&s.customers.isEmpty();
            case REPAIR->p!=null&&Apology.due(p)&&p.distanceToSqr(f)<49&&f.attitude(p)>=0;
            case GREETING->p!=null&&p.distanceToSqr(f)<64&&!Journey.leaving();
            default->true;
        };
    }
    private static boolean say(Foma f,ServerPlayer p,Kind kind,String... options){
        station(f);
        long t=now();
        if(s.quiet)return false;
        if(MarketDirection.speaking(f)){
            if(kind.priority<3)return false;
            MarketDirection.interrupt("foma");
        }
        while(!s.lines.isEmpty()&&t-s.lines.peekFirst()>900)s.lines.removeFirst();
        if(kind.priority<3&&kind!=Kind.GREETING&&s.lines.size()>=maximum)return false;
        if(kind.priority<6&&(!calm(f)||p!=null&&f.dispute.banned(p)))return false;
        if(s.pending!=null&&s.pending.expires>=t&&s.pending.kind.priority>kind.priority&&valid(f,s.pending))return false;
        var key=pick(f,kind,options);
        if(key==null)return false;
        long delay=kind==Kind.ALERT?0:kind==Kind.WARNING?1:between(f,3,6);
        long at=Math.max(t+delay,s.nextLine);
        if(kind==Kind.ALERT||kind==Kind.WARNING){
            if(t<s.speechEnd&&s.kind==Kind.ALERT&&kind==Kind.WARNING)return false;
            if(t<s.speechEnd&&s.kind==Kind.ALERT&&kind==Kind.ALERT)return false;
            if(t<s.speechEnd&&s.kind==Kind.WARNING&&kind==Kind.WARNING)delay=Math.max(delay,s.speechEnd+7-t);
            at=t+delay;
        }else if(kind.priority>=3||kind==Kind.GREETING){
            // A real answer can follow the same thought. Never clip a final syllable.
            if(s.kind==Kind.IDLE&&s.speechEnd>t+15)at=t+4;
            else if(s.kind==Kind.PHONE&&s.speechEnd>t+kind.ttl-14&&kind.priority>=3)at=t+6;
            else at=Math.max(t+delay,Math.min(s.nextLine,s.speechEnd+(kind==Kind.RESULT?8:14)));
        }
        long expires=t+kind.ttl;
        if(kind==Kind.RESULT&&s.speechEnd>t)expires=Math.max(expires,Math.min(t+116,s.speechEnd+13));
        if(at>expires)return false;
        var line=new Line(kind,p==null?null:p.getUUID(),key,at,expires);
        if(!valid(f,line))return false;
        if(s.pending!=null&&s.pending.kind==kind&&valid(f,s.pending)&&Objects.equals(line.who,s.pending.who)&&kind!=Kind.BID&&
            kind!=Kind.RESULT&&kind!=Kind.ALERT&&kind!=Kind.WARNING)return true;
        if(at<s.speechEnd)stop(f);
        s.pending=line;
        if(p!=null&&(s.speechEnd<=t||s.addressingUntil<=t))look(f,p,30);
        return true;
    }
    private static void stop(Foma f){
        if(s.speechEnd>now())send(f,"_voice_off",0);
        f.emote("",0);s.speechEnd=s.nextLine=now();s.speaking="";
    }
    void interruptCall(Foma f){
        station(f);s.pending=null;s.follow="";s.addressingUntil=0;f.address(null);stop(f);
    }
    private static void start(Foma f,String key,Kind kind,ServerPlayer p){
        long t=now();
        Take take=new Take(key,VoiceClip.ALL.get(key).ticks());
        var pool=variants.get(key);
        if(pool!=null){
            int index=s.takes.getOrDefault(key,f.getRandom().nextInt(pool.size()));
            take=pool.get(index);s.takes.put(key,(index+1)%pool.size());
        }
        String id=family(key);
        s.recent.remove(id);s.recent.addLast(id);
        while(s.recent.size()>8)s.recent.removeFirst();
        s.used.put(id,t);s.lines.addLast(t);
        if(id.equals("apology")){
            if(key.equals("apology_full")||key.equals("apology_scene"))s.used.put("know_half",t+take.ticks());
            if(key.equals("apology_scene"))s.used.put("problem",t+take.ticks());
            if(!key.equals("apology_one"))s.used.put("no",t+take.ticks());
        }
        s.kind=kind;s.speaking=key;s.speechEnd=t+take.ticks();
        int rest=take.ticks()>=60?between(f,42,70):between(f,14,24);
        s.nextLine=s.speechEnd+(gap>40?gap:Math.min(gap,rest));
        if(take.ticks()>=60)s.nextLine=Math.max(s.nextLine,s.speechEnd+rest);
        f.emote(take.key(),take.ticks());
        // Nearby visitors still see him turn and speak, but replies about bargaining,
        // lack of space, orders and sales are audible only to the actual customer.
        if(kind==Kind.BID||kind==Kind.RESULT){
            if(p!=null&&!p.hasDisconnected())
                PacketDistributor.sendToPlayer(p,new Sound(f.getId(),take.key(),take.ticks()));
        }else send(f,take.key(),take.ticks());
        s.follow="";
        if(p!=null){
            var v=s.visit(p);
            look(f,p,Math.min(96,take.ticks()+13));v.spoke=t;
            if(kind.priority<6&&kind!=Kind.PHONE){
                v.heard=true;s.greeted=true;
            }
            switch(key){
                case "nose"->v.nose=v.visits;
                case "gelik"->{v.inspected=true;v.story=v.visits;s.stories++;}
                case "escort"->v.escorted=true;
                case "belt","get_in_easy","lift_home","depart","lets_go","sit_down","in_the_car","lineup"->s.rideLines++;
                case "report"->v.thanks=0;
                case "japanese"->follow(p,"tease",20);
                case "first_name"->follow(p,"nickname",21);
                case "deal_talk","fine"->v.warm=true;
            }
            if(Set.of("pupok","not_loud","bold","nose").contains(key)){
                Apology.remember(p,s.speechEnd+130);v.repaired=false;
            }
            if(kind==Kind.GREETING&&Set.of("guys","leader","who_talk","know_half","peaceful","in_peace").contains(key)){
                s.crowd=true;s.groupAt=t;
                for(var listener:company(f))s.visit(listener).heard=true;
            }
            if(kind==Kind.REPAIR)v.repaired=true;
        }else f.address(null);
        if(key.equals("horn_full"))s.used.put("call_back",t+take.ticks());
        if(kind==Kind.PHONE){
            s.nextPhone=t+phonePause;
            if(!Set.of("horn","office","horn_pair","call_back","phone_glitch","pickup","on_my_way").contains(key)){
                s.phoneCount++;
                follow(null,"call",between(f,25,45));
            }
        }
        if(kind.priority>=6)s.lastTrouble=t;
    }
    private static void follow(ServerPlayer p,String purpose,int delay){
        s.follow=purpose;s.followAt=s.speechEnd+delay;s.followWho=p==null?null:p.getUUID();
    }
    private static int channelNow(){
        return now()>=s.radioUntil?0:s.radioKey.startsWith("radio_rock")||s.radioKey.equals("radio_ending")?1:2;
    }
    int channel(){return s==null?0:channelNow();}
    private static void radio(Foma f,String key){
        int ticks=VoiceClip.ALL.get(key).ticks();
        s.radioKey=key;s.radioUntil=now()+ticks;s.radioPlayed=true;
        send(f,key,ticks);
    }
    void stereo(Foma f,int mode){
        if(mode<0||mode>2)return;
        station(f);s.radioPlayed=true;
        if(mode==0){
            if(!s.radioKey.isEmpty())send(f,"_radio_off",0);
            s.radioKey="";s.radioUntil=0;return;
        }
        if(mode==channelNow())return;
        String id=mode==1?"radio_rock":"radio_pop";
        boolean alternate=s.takes.getOrDefault(id,0)%2!=0;
        s.takes.merge(id,1,Integer::sum);
        radio(f,alternate?id+"_b":id);
    }
    void cue(Foma f,String effect){cue(f,effect,-1);}
    void cue(Foma f,String effect,int slot){
        if(s==null||!VoiceClip.effect(effect))return;
        station(f);
        send(f,slot<0?effect:effect+":"+slot,VoiceClip.ALL.get(effect).ticks());
    }
    private static boolean cooldown(String event,int ticks){
        if(s.again.getOrDefault(event,0L)>now())return false;
        s.again.put(event,now()+ticks);return true;
    }
    private static boolean masked(ServerPlayer p){
        var head=p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD);
        if(head.isEmpty())return false;
        String path=net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(head.getItem()).getPath();
        return Set.of("carved_pumpkin","player_head","zombie_head","creeper_head","piglin_head","dragon_head").contains(path)||
            path.equals("mask")||path.endsWith("_mask")||path.endsWith("balaclava")||
            head.getTags().anyMatch(t->t.location().getPath().endsWith("/masks"));
    }
    private static boolean armed(ServerPlayer p){
        var i=p.getMainHandItem().getItem();
        return i instanceof net.minecraft.world.item.ProjectileWeaponItem||
            i instanceof net.minecraft.world.item.SwordItem||i instanceof net.minecraft.world.item.TridentItem||
            net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(i).getNamespace().equals("tacz")&&
            net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(i).getPath().contains("gun");
    }
    private static List<ServerPlayer> company(Foma f){
        var all=new ArrayList<ServerPlayer>();
        for(var e:f.level().players())if(e instanceof ServerPlayer p&&visible(f,p,meet)&&!f.dispute.banned(p)&&
            !p.isPassenger()&&(!p.isShiftKeyDown()||s.customers.contains(p.getUUID())))all.add(p);
        return all;
    }
    private static boolean greet(Foma f,ServerPlayer p,List<ServerPlayer> near){
        if(s.greeted&&near.size()<2||s.crowd)return false;
        if(near.size()>1){
            long known=near.stream().filter(f.voice::regular).count();
            boolean spoke=known>=2&&say(f,p,Kind.GREETING,"know_half");
            if(!spoke&&near.stream().filter(Voice::armed).count()>=2&&chance(f,55))
                spoke=say(f,p,Kind.GREETING,"peaceful","in_peace");
            if(!spoke)spoke=say(f,p,Kind.GREETING,"guys","leader","who_talk");
            return spoke;
        }
        if(masked(p)&&say(f,p,Kind.GREETING,"mask_question"))return true;
        if(p.getVehicle() instanceof net.minecraft.world.entity.vehicle.Boat||
            p.getVehicle() instanceof net.minecraft.world.entity.vehicle.AbstractMinecart){
            if(say(f,p,Kind.GREETING,"car_comment","japanese"))return true;
        }
        if(f.voice.regular(p)&&chance(f,rareChance)&&say(f,p,Kind.GREETING,"names"))return true;
        return s.customers.isEmpty()?say(f,p,Kind.GREETING,"hello","what_want","go_ahead"):
            say(f,p,Kind.GREETING,"hello","go_ahead","what_want");
    }
    private static boolean interested(Foma f,ServerPlayer p){
        if(s.customers.contains(p.getUUID()))return true;
        var gaze=p.getLookAngle();
        return gaze.dot(f.getEyePosition().subtract(p.getEyePosition()).normalize())>.69||
            gaze.dot(f.local(0,1.15,0).subtract(p.getEyePosition()).normalize())>.76;
    }
    private static boolean driverSide(Foma f,ServerPlayer p){
        var d=f.relative(p.position());
        if(d.x>-.98||d.x< -4.7||Math.abs(d.z+.31)>2.0||p.isPassenger())return false;
        return p.getLookAngle().dot(f.local(-.92,1.25,-.28).subtract(p.getEyePosition()).normalize())>.75;
    }
    void inspect(Foma f,ServerPlayer p){
        var v=arrive(f,p);
        if(v.inspected||s.quiet||!calm(f)||Journey.leaving()||carLimit==0||carChance==0||s.stories>=carLimit)return;
        if(v.visits-v.story<3)return;
        if(v.story>0&&v.examined==0&&!chance(f,carChance)){v.inspected=true;return;}
        say(f,p,Kind.CAR,"gelik");
    }
    private static boolean reconcile(Foma f,ServerPlayer p,boolean hurry,int near){
        if(!Apology.due(p)||f.attitude(p)<0||!calm(f)||f.travelling()||Journey.leaving()||
            s.visit(p).repaired||now()-s.lastTrouble<90)return false;
        boolean full=!hurry&&near>1&&Apology.extended()&&fresh("know_half",500);
        return say(f,p,Kind.REPAIR,hurry?"apology_one":full?"apology_full":"apology_pair");
    }
    void open(Foma f,ServerPlayer p,boolean trunk){
        var v=arrive(f,p);
        boolean first=s.customers.isEmpty();
        s.customers.add(p.getUUID());v.opened=now();
        long ago=now()-v.browsed;
        boolean back=v.browsed>0&&ago>=35&&ago<=Math.max(800,reopen);
        if(ago>=35)v.browsed=0;
        if(!calm(f))return;
        if(!speaking()||f.phone())look(f,p,60);
        if(f.phone()||s.follow.equals("call"))s.follow="";
        if(trunk&&back&&v.visits-v.nose>=3&&say(f,p,Kind.RETURN,"nose"))return;
        if(reconcile(f,p,false,company(f).size()))return;
        if(f.roadside()){
            if(company(f).size()>1&&fresh("window",600))say(f,p,Kind.COMMENT,"window");
            else if(first&&!s.greeted)say(f,p,Kind.COMMENT,"go_ahead","hello");
            return;
        }
        if(!first&&s.customers.size()>1){
            if(!s.crowd)greet(f,p,company(f));
            else if(now()-s.groupAt>30&&fresh("no_all",200))say(f,p,Kind.COMMENT,"no_all","help");
        }else if(!s.greeted)greet(f,p,company(f));
        else if(s.farewell&&now()-v.spoke>40){
            s.farewell=false;say(f,p,Kind.COMMENT,"forgot","another");
        }
    }
    void close(Foma f,ServerPlayer p,boolean attempted){
        if(s==null||!s.customers.remove(p.getUUID()))return;
        var v=s.visit(p);
        if(!attempted&&f.available(p)&&v.opened>0&&now()-v.opened>=8)v.browsed=now();
        else v.browsed=0;
        if(!f.available(p)||!calm(f)||Journey.leaving())return;
        if(v.asked&&v.sold<v.lastBid&&now()-v.lastBid>25){
            v.asked=false;say(f,p,Kind.COMMENT,"understood","clear");
        }else if(Apology.due(p))reconcile(f,p,true,1);
    }
    void bargain(Foma f,ServerPlayer p,String goods,int gap,int base,String event,int left){
        var v=arrive(f,p);
        boolean same=v.goods.equals(goods);
        boolean improved=same&&gap<v.gap&&100L*(v.gap-gap)>=base*8;
        boolean press=!same&&v.warm;
        v.goods=goods;v.gap=gap;v.bids++;v.asked=true;v.lastBid=now();v.browsed=0;
        if(improved&&(event.equals("bid_accept")||event.equals("bid_counter")||gap*100L<=base*40)){
            if(say(f,p,Kind.BID,"deal_talk"))return;
            say(f,p,Kind.BID,"fine","agree");return;
        }
        // A serious negotiated price for a whole crate rates a different reply.
        if(base>=9&&(event.equals("bid_accept")||event.equals("bid_counter"))){
            v.warm=true;
            if(event.equals("bid_accept")&&say(f,p,Kind.BID,"deal_talk"))return;
            if(event.equals("bid_counter")&&say(f,p,Kind.BID,"deal_q"))return;
        }
        if(event.equals("bid_accept")){
            v.warm=true;say(f,p,Kind.BID,"agree","okay","also_works");return;
        }
        if(event.equals("bid_counter")){
            v.warm=true;say(f,p,Kind.BID,"deal_q","another");return;
        }
        if(press&&say(f,p,Kind.BID,"no_flattery","no_letdown"))return;
        if(same&&v.bids>1){
            if(event.equals("bid_rude"))say(f,p,Kind.BID,"business","bold","dont_push");
            else if(left==0)say(f,p,Kind.BID,"no_offense","no_way");
            else say(f,p,Kind.BID,"think","explain");
        }else if(event.equals("bid_rude")){
            if(v.bids>1)say(f,p,Kind.BID,"business","dont_push","bold");
            else say(f,p,Kind.BID,"why_so","mistake");
        }else if(left==0)say(f,p,Kind.BID,"no_offense","no_way","no");
        else if(v.bids==1&&chance(f,22)&&say(f,p,Kind.BID,"so_what","laugh"))return;
        else if(!say(f,p,Kind.BID,"profit","not_good"))say(f,p,Kind.BID,"so_what","no","laugh");
    }
    void full(Foma f,ServerPlayer p){
        if(s.pending!=null&&s.pending.kind==Kind.BID&&p.getUUID().equals(s.pending.who))s.pending=null;
        say(f,p,Kind.RESULT,"too_big");
    }
    void sale(Foma f,ServerPlayer p,String type,int lots){
        var v=arrive(f,p);
        boolean first=!v.paid;
        v.asked=false;v.warm=false;v.paid=true;v.browsed=0;v.sold=now();s.traded=true;
        var before=s.pending;
        if(before!=null&&p.getUUID().equals(before.who)&&before.kind.priority<=Kind.BID.priority)s.pending=null;
        if(!calm(f)||apologizing())return;
        if(before!=null&&before.key.equals("deal_talk")&&p.getUUID().equals(before.who)){
            say(f,p,Kind.RESULT,"deal_talk");return;
        }
        if(s.addressed!=null&&s.addressed.equals(p.getUUID())&&now()<s.speechEnd+22&&
            Set.of("deal_talk","agree","also_works","okay","fine").contains(s.speaking)){
            look(f,p,24);return;
        }
        if(type.equals("parcel")&&fresh("check_only",700)&&say(f,p,Kind.RESULT,"check_only"))return;
        if((type.equals("last")||type.equals("valuable"))&&cooldown("empty_tray",200)){
            look(f,p,38);
            if(type.equals("valuable")&&say(f,p,Kind.RESULT,"fine","solved"))return;
            if(say(f,p,Kind.RESULT,"take_it","agree"))return;
        }
        if(!first&&(!chance(f,saleChance)||!fresh("take_it",85)&&!fresh("agree",85)))return;
        switch(type){
            case "order"->{if(!say(f,p,Kind.RESULT,lots>=3?"take_two":"buy"))say(f,p,Kind.RESULT,"okay","agree");}
            case "swap"->say(f,p,Kind.RESULT,"also_works","agree");
            case "deposit"->say(f,p,Kind.RESULT,"agree","okay");
            case "collect"->say(f,p,Kind.RESULT,"solved","take_it");
            default->{if(!say(f,p,Kind.RESULT,"take_it"))say(f,p,Kind.RESULT,"okay","agree","also_works");}
        }
    }
    void tick(Foma f,List<ServerPlayer> visitors){
        station(f);
        if(s.quiet||visitors.isEmpty()||!calm(f)||Journey.leaving())return;
        if(f.action()==Foma.Act.EAT||f.action()==Foma.Act.DRINK||f.action()==Foma.Act.CLEAN)return;
        long t=now();
        if(t%4!=0)return;
        var near=new ArrayList<ServerPlayer>();
        for(var p:visitors){
            if(!visible(f,p,meet)||p.isShiftKeyDown()&&!s.customers.contains(p.getUUID())||
                p.isPassenger()&&aboard(f,p)||f.dispute.banned(p))continue;
            var old=s.visitors.get(p.getUUID());
            if(!interested(f,p)&&(old==null||t-old.seen>=absence))continue;
            arrive(f,p);near.add(p);
        }
        if(near.isEmpty()){
            if(s.active&&!s.farewell&&s.greeted&&s.customers.isEmpty()&&t-s.lastSeen>=10){
                for(var p:visitors){
                    var v=s.visitors.get(p.getUUID());
                    if(v==null||!v.heard||v.session!=s.session||!visible(f,p,11)||p.isPassenger()||p.isShiftKeyDown())continue;
                    if(v.thanks>t)s.farewell=say(f,p,Kind.FAREWELL,"report");
                    else if(s.crowd&&!s.traded)s.farewell=say(f,p,Kind.FAREWELL,"ignored");
                    else s.farewell=say(f,p,Kind.FAREWELL,s.traded?"bye":"wait");
                    if(s.farewell)break;
                }
            }
            if(t-s.lastSeen>=absence)s.active=false;
            if(visitors.stream().anyMatch(p->visible(f,p,10)&&!p.isShiftKeyDown()&&!p.isPassenger())){
                if(f.idlePhone()&&t>=s.nextPhone)call(f);
                if(f.action()==Foma.Act.SIT&&f.life.cold()&&fresh("no_rush",2400))say(f,null,Kind.IDLE,"no_rush");
            }
            return;
        }
        near.sort(Comparator.comparingDouble(p->p.distanceToSqr(f)));
        if(s.addressed!=null&&s.addressingUntil>t){
            for(var p:near)if(p.getUUID().equals(s.addressed)){f.routine.notice(p);break;}
        }else if(near.size()>1){
            var other=near.stream().filter(p->!p.getUUID().equals(s.addressed))
                .max(Comparator.comparingLong(p->s.visit(p).lastBid)).orElse(near.getFirst());
            look(f,other,44);
        }
        var p=near.getFirst();var v=s.visit(p);
        if(f.phone()||s.follow.equals("call")){
            if(p.distanceToSqr(f)<22||!s.customers.isEmpty()){look(f,p,48);s.follow="";}
            if(f.phone())return;
        }
        if(s.pending!=null||speaking()||t<s.nextLine)return;
        for(var guest:near){
            var guestInfo=s.visit(guest);
            if(guestInfo.hits>0&&t-guestInfo.lastHit>150&&t-guestInfo.lastHit<600&&
                guestInfo.cooled<guestInfo.lastHit&&!armed(guest)){
                if(guestInfo.accomplice){
                    if(!say(f,guest,Kind.COMMENT,"team"))continue;
                    for(var friend:s.visitors.values())if(t-friend.lastHit<600)friend.cooled=t;
                    return;
                }
                if(say(f,guest,Kind.COMMENT,"let_go")){guestInfo.cooled=t;return;}
            }
            if(Apology.due(guest)&&t-guestInfo.entered>24&&interested(f,guest)&&
                (s.customers.contains(guest.getUUID())||guestInfo.paid||guestInfo.seen-guestInfo.entered>100)
                &&reconcile(f,guest,false,near.size()))return;
            if(driverSide(f,guest)&&!guestInfo.inspected&&s.customers.isEmpty()){
                if(guestInfo.examined==0)guestInfo.examined=t;
                if(t-guestInfo.examined>=14)inspect(f,guest);
                if(s.pending!=null||t-guestInfo.examined<14)return;
            }
        }
        if(near.size()>1&&!s.crowd&&t-s.firstSeen>=8){
            if(greet(f,p,near))return;
        }
        if(!s.greeted&&t-s.firstSeen>=14&&interested(f,p)){
            if(greet(f,p,near))return;
        }
        if(t<s.nextIdle||!s.customers.isEmpty())return;
        s.nextIdle=t+between(f,900,1800);
        if(s.lastTrouble>0&&t-s.lastTrouble<400&&v.hits>1){say(f,p,Kind.IDLE,"rough_day");return;}
        if(f.opening()&&near.size()>1){say(f,p,Kind.IDLE,"table");return;}
        if(f.action()==Foma.Act.CHECK||f.action()==Foma.Act.CLEAN){say(f,p,Kind.IDLE,"check_only","as_is");return;}
        if(!s.radioPlayed&&channelNow()==0&&chance(f,rareChance)){
            stereoEvening(f);return;
        }
        if(!v.paid&&s.visit(p).visits==1&&chance(f,rareChance)&&say(f,p,Kind.IDLE,"first_name"))return;
        if(t>=s.nextPhone&&f.action()!=Foma.Act.SIT){call(f);return;}
        if(near.size()==1&&p.distanceToSqr(f)>16)say(f,p,Kind.IDLE,"nobody");
    }
    private static void stereoEvening(Foma f){
        var history=Ledger.data().getCompound(HISTORY);
        if(history.contains("radioShift")&&history.getLong("radioShift")==f.shift()){s.radioPlayed=true;return;}
        String key=history.getString("lastTrack").startsWith("radio_rock")?"radio_pop":"radio_rock";
        history.putLong("radioShift",f.shift());history.putString("lastTrack",key);
        Ledger.data().put(HISTORY,history);
        f.voice.stereo(f,key.equals("radio_rock")?1:2);
    }
    void call(Foma f){
        if(!s.customers.isEmpty()||now()<s.nextPhone||s.pending!=null||speaking()||!calm(f)||Journey.leaving())return;
        if(s.phoneCount==0&&say(f,null,Kind.PHONE,"olegevgen"))return;
        say(f,null,Kind.PHONE,"whats_up","all_good","cover","you_must","olegevgen");
    }
    private static void followUp(Foma f){
        if(s.follow.isEmpty()||now()<s.followAt||s.pending!=null)return;
        String purpose=s.follow;s.follow="";
        if(!calm(f)||now()-s.followAt>20||!s.customers.isEmpty()||Journey.leaving())return;
        if(purpose.equals("call")){
            if(f.idlePhone()||f.action()==Foma.Act.WAIT)
                say(f,null,Kind.PHONE,"office","horn","horn_pair","phone_glitch","call_back");
        }else if(purpose.equals("nickname")){
            var p=find(f,s.followWho);
            if(visible(f,p,meet)&&interested(f,p)&&f.attitude(p)>=0)
                say(f,p,Kind.COMMENT,"pupok");
        }else if(purpose.equals("tease")){
            var p=find(f,s.followWho);
            if(visible(f,p,meet))say(f,p,Kind.COMMENT,"kidding");
        }
    }
    // An unhurried stretch of road can hold one aside. A detour, a stop or a new
    // warning wins immediately. In particular this can never delay setting off.
    private void onRoad(Foma f,long t){
        if(s.asideAt==0||t<s.asideAt||!f.travelling()||t%20!=0)return;
        if(t>s.asideAt+360){s.asideAt=0;return;}
        if(!Journey.cruising()||s.pending!=null||s.quiet||speaking()||s.nextLine>t||
            !s.follow.isEmpty()||!calm(f)||MarketDirection.speaking(f)||channelNow()!=0)return;
        var car=Gelik.cabin(f);
        if(car==null)return;
        int guests=0;
        ServerPlayer to=null;
        for(var who:car.getPassengers())if(who instanceof ServerPlayer p&&
                f.ridingAlong(car.seat(p))&&visible(f,p,7)&&!f.dispute.banned(p)){
            if(to==null||regular(p)&&!regular(to))to=p;
            guests++;
        }
        if(to==null)return;
        s.asideAt=0;
        if(s.lastTrouble>0&&t-s.lastTrouble<800&&fresh("rough_day",3600)){
            say(f,to,Kind.RIDE,"rough_day");return;
        }
        if((guests>1||f.attitude(to)>0&&regular(to))&&fresh("friend",18000)&&
                !VoiceReserve.held("friend")&&f.attitude(to)>=0)say(f,to,Kind.RIDE,"friend");
    }
    void opened(Foma f,ServerPlayer p,String type){
        if(!visible(f,p,6)||!room(f)||MarketDirection.speaking(f)||f.travelling()||f.dispute.banned(p))return;
        boolean prank=type.equals("prank");
        if(!cooldown(prank?"ribbon":"wrapper",prank?520:920))return;
        look(f,p,22);
        if(prank)say(f,p,Kind.COMMENT,"laugh","kidding","no_offense");
        else if(type.equals("drink")&&chance(f,42))say(f,p,Kind.COMMENT,"as_is","clear");
        else if(type.equals("pack")&&chance(f,38))say(f,p,Kind.COMMENT,"no_letdown","okay");
    }
    void update(Foma f){
        station(f);long t=now();
        if(s.quiet)return;
        if(f.engine()!=s.engine){
            s.engine=f.engine();
            if(s.engine&&!f.travelling()&&f.roll()==0)cue(f,"motor_start");
        }
        if(s.addressed!=null&&(s.addressingUntil<=t||t%5==0&&!visible(f,find(f,s.addressed),hear))){s.addressed=null;f.address(null);}
        if(s.pending!=null){
            var line=s.pending;
            if(!valid(f,line))s.pending=null;
            else if(t>=line.at){
                s.pending=null;
                var p=find(f,line.who);
                boolean full=line.key.equals("apology_full");
                if(line.kind==Kind.REPAIR&&full&&company(f).size()<2)return;
                if(line.kind!=Kind.REPAIR||Apology.settle(p,full))start(f,line.key,line.kind,p);
            }else if(t>=line.at-5&&t>=s.speechEnd&&line.who!=null)look(f,find(f,line.who),24);
        }
        followUp(f);
        onRoad(f,t);
        if(f.travelling()&&speaking()&&s.speaking.equals("dont_distract")){
            var p=find(f,s.addressed);
            if(p!=null&&aboard(f,p)&&f.speech(0)<10&&f.speed()<.28)f.lookAside(p);
        }
        if(s.arrival>0&&t-s.arrival>=170&&t-s.arrival<240&&t%5==0&&!f.travelling()){
            var car=Gelik.cabin(f);
            if(car!=null)for(var rider:car.getPassengers())if(rider instanceof ServerPlayer p&&
                s.visit(p).passenger&&!s.visit(p).escorted&&car.clearExit(p)&&
                say(f,p,Kind.RIDE,"escort"))break;
        }
    }
    private static boolean canInvite(Foma f,ServerPlayer p,int slot){
        var car=Gelik.cabin(f);
        return car!=null&&car.freeSeat(slot)&&car.doorOpen(slot)&&!p.isPassenger()&&
            p.distanceToSqr(car)<36&&Journey.accepting()&&f.rideOffered()&&f.canBoard(p);
    }
    void opened(Foma f,ServerPlayer p,int slot){
        if(slot==0){inspect(f,p);return;}
        var v=arrive(f,p);v.offered=slot;
        if(!canInvite(f,p,slot)||s.rideLines>0||v.lastHit>0&&now()-v.lastHit<600)return;
        // A passenger must still be able to accept the invitation when the words start.
        if((f.life.cold()||s.lastTrouble>0&&now()-s.lastTrouble<300)&&
            say(f,p,Kind.INVITE,"sit_down","get_in_easy"))return;
        if(company(f).size()>1&&chance(f,45)&&say(f,p,Kind.INVITE,"lineup"))return;
        if(v.boardedAt!=null&&!v.boardedAt.equals(f.site)&&Journey.course.stops.contains(v.boardedAt)&&
            say(f,p,Kind.INVITE,"lift_home"))return;
        say(f,p,Kind.INVITE,"get_in_easy");
    }
    void joined(Foma f,ServerPlayer p){
        var v=arrive(f,p);v.passenger=true;v.escorted=false;v.distracted=0;
        if(s.rideLines<2&&!speaking())say(f,p,Kind.RIDE,"belt");
    }
    void cancelled(Foma f,ServerPlayer p){say(f,p,Kind.RIDE,"each_alone");}
    void distract(Foma f,ServerPlayer p){
        if(!f.travelling()||f.speed()<.04||!aboard(f,p))return;
        var v=s.visit(p);
        if(++v.distracted>=2&&fresh("dont_distract",600))say(f,p,Kind.RIDE,"dont_distract");
    }
    void depart(Foma f){
        s.arrival=0;s.asideAt=now()+between(f,220,370);
        var car=Gelik.cabin(f);
        if(car==null)return;
        for(var rider:car.getPassengers())if(rider instanceof ServerPlayer p){
            var v=s.visit(p);v.passenger=true;v.distracted=0;v.escorted=false;v.boardedAt=f.site;
            if(s.rideLines<2&&(s.pending==null||s.pending.kind!=Kind.RIDE))
                say(f,p,Kind.RIDE,"depart","lets_go");
        }
    }
    void dock(Foma f){
        station(f);s.arrival=now();s.rideLines=0;s.asideAt=0;s.nextIdle=now()+400;
    }
    boolean blocked(Foma f,ServerPlayer p){
        return p!=null&&visible(f,p,8)&&say(f,p,Kind.WARNING,"step_away");
    }
    void impact(Foma f,ServerPlayer p){
        if(!visible(f,p,hear)||f.dispute.down)return;
        var v=arrive(f,p);
        if(v.lastHit!=0&&now()-v.lastHit<9)return;
        if(now()-v.lastHit>260){v.hits=0;v.accomplice=false;}
        v.lastHit=now();v.hits++;
        if(f.travelling()){
            if(Gelik.occupied(f))say(f,null,Kind.WARNING,"armored");
            return;
        }
        f.routine.scold();
        boolean team=s.visitors.entrySet().stream().anyMatch(e->e.getValue()!=v&&e.getValue().lastHit!=0&&
            now()-e.getValue().lastHit<80&&visible(f,find(f,e.getKey()),10));
        if(team){
            for(var friend:s.visitors.values())if(friend.lastHit>0&&now()-friend.lastHit<80)friend.accomplice=true;
            say(f,p,Kind.WARNING,"hands_plural");
        }
        else if(v.hits==1)say(f,p,Kind.WARNING,"my_car");
        else if(v.hits==2)say(f,p,Kind.WARNING,"hands");
        else say(f,p,Kind.WARNING,"last_warning","warning_loud");
    }
    void urgentSeat(Foma f,ServerPlayer guest){
        if(!speaking()&&s.pending==null&&Journey.accepting()&&f.emergency()&&!guest.isPassenger())
            say(f,guest,Kind.ALERT,"in_the_car","sit_down");
    }
    void danger(Foma f,ServerPlayer customer,int enemies,boolean urgent){
        interruptCall(f);
        if(customer!=null&&visible(f,customer,10))say(f,customer,Kind.ALERT,"look_around");
        if(s.pending==null){
            if(urgent)say(f,null,Kind.ALERT,"run_guys","dangerous");
            else if(enemies>=2)say(f,null,Kind.ALERT,"all_of_them","dangerous","instigator");
            else say(f,null,Kind.ALERT,"look_around","warning_loud");
            // Same protection when the story module has reserved a warning.
            if(s.pending==null)say(f,null,Kind.ALERT,urgent?"run_guys":"back_off","warning_loud","warning");
        }
    }
    void resolved(Foma f,int threats,boolean killed,ServerPlayer helper,boolean casualty){
        if(casualty)return;
        if(helper!=null&&visible(f,helper,10)){
            var v=arrive(f,helper);v.thanks=now()+1800;v.heard=true;
            say(f,helper,Kind.COMMENT,"solved","problem");return;
        }
        if(threats>1&&killed)say(f,null,Kind.COMMENT,"riot");
        else if(killed)say(f,null,Kind.COMMENT,"got_him","won_it");
    }
    void react(Foma f,ServerPlayer p,String event){
        station(f);
        if(s.quiet)return;
        if(p!=null&&!visible(f,p,hear)&&!event.equals("shot"))return;
        switch(event){
            case "deposit","collect"->sale(f,p,event,1);
            case "driver"->say(f,p,Kind.CAR,"busy","hands","no_way");
            case "honk"->{
                if(fresh("rescue",500))say(f,p,Kind.CAR,"rescue");
                else say(f,p,Kind.CAR,"not_loud","what");
            }
            case "seat"->{} // Shelter alone is not consent to travel.
            case "radio"->{if(!f.travelling()&&s.visit(p).lastHit>0&&now()-s.visit(p).lastHit<300)say(f,p,Kind.CAR,"hands","what");}
            case "attack"->say(f,p,Kind.WARNING,"warning","back_off");
            case "warn"->say(f,p,Kind.WARNING,"last_warning","warning_loud");
            case "brawl"->say(f,p,Kind.WARNING,"hands_plural","understand","statement");
            case "reckless"->say(f,p,Kind.WARNING,"reckless");
            case "blast"->say(f,null,Kind.WARNING,"rescue","what");
            case "shot"->{if(cooldown("shot",140))say(f,null,Kind.COMMENT,"what");}
            case "aimed"->say(f,p,Kind.WARNING,"hands","understand");
            case "armed"->{if(f.attitude(p)<0) say(f,p,Kind.COMMENT,"back_off","warning");}
            case "flee"->{if(s.pending==null)say(f,null,Kind.ALERT,"run_guys","crowd");}
            case "leave"->{
                if(!Gelik.occupied(f)&&audience(f)){
                    if(company(f).size()>1)say(f,null,Kind.COMMENT,"come","bye");
                    else if(s.nextPhone>now()&&s.phoneCount>0)say(f,null,Kind.COMMENT,"pickup","on_my_way");
                    else say(f,null,Kind.COMMENT,"bye");
                }
            }
            case "defeat"->interruptCall(f);
            case "return"->say(f,null,Kind.COMMENT,"peace","hello");
        }
    }
}
