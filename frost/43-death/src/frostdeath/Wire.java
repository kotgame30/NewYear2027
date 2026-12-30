package frostdeath;

import java.util.*;
import net.minecraft.network.*;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** The client never receives another player's NBT, true lot ID or world coordinates. */
final class Wire {
    static final UUID NONE=new UUID(0,0);
    static final int BOOK=0, OWN=1, PRICE=2, PROMPT=3, CLOSED=4, VAULT=5, INSPECT=6, LESSON=7, DONE=8,
        CARRIER=9, QUICK=10, PEOPLE=11, DESK=12, REDEEM=13, PUBLIC=14, FIXED=15, VERIFY=16, CONTEST=17,
        GROUND=18, MINE=19, DELIVERY=20, DRILL=21, SETTLED=22, JOB=23, STOP_JOB=24, PROPOSAL=25, LOSSES=26, STUB=27,
        FOLD=28, UNSEAL=29, BAG=30, FOUND=31, DEED=32, OPENED=33, REPORTS=34;
    static final int LIST=0, OPEN=1, TAKE=2, ALL=3, HIDE=4, SEND=5, STAMP=6, DECLINE=7, STOW=8, ACK=9,
        RATIONS=10, DROP=11, GIVE=12, PASS=13, CHECK=14, BACK=15, ACCEPT=16, CANCEL=17, REOPEN=18, PREPARE=19, GARAGE=20, HISTORY=21, QUIET=22, SKIP=23, STRAP=24;
    static final int MAX=640, BASKET=256;
    /** Campaign clocks display minutes on short intervals and hours once a full hour remains. */
    static String coins(int n){
        int unit=n%10,teens=n%100;
        return n+(teens>=11&&teens<=14?" монет":unit==1?" монета":unit>=2&&unit<=4?" монеты":" монет");
    }
    static String takeCoins(int n){return n==1?"Взять 1 монету":"Взять "+coins(n);}
    static String time(long ticks){
        long seconds=(Math.max(0L,ticks)+19)/20;
        long mins=seconds/60;
        return (mins>=60?mins/60+":"+(mins%60<10?"0":"")+mins%60:String.valueOf(mins))+":"+
            (seconds%60<10?"0":"")+seconds%60;
    }
    static String duration(int seconds){
        int m=seconds/60,s=seconds%60;
        return m==0?s+" с":m+" мин"+(s==0?"":" "+s+" с");
    }
    static final String KEY="key.frostdeath.trail";
    record Intent(UUID page,int verb,int row,int amount,Map<Integer,Integer> basket) implements CustomPacketPayload {
        static final Type<Intent> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("frostdeath","act"));
        public Type<Intent> type(){return TYPE;}
        Intent(UUID page,int verb,int row,int amount){this(page,verb,row,amount,Map.of());}
        void write(RegistryFriendlyByteBuf b) {
            b.writeUUID(page);b.writeVarInt(verb);b.writeVarInt(row);b.writeVarInt(amount);
            b.writeVarInt(basket.size());basket.forEach((k,v)->{b.writeVarInt(k);b.writeVarInt(v);});
        }
        static Intent read(RegistryFriendlyByteBuf b) {
            UUID id=b.readUUID();
            int verb=b.readVarInt(),row=b.readVarInt(),qty=b.readVarInt(),n=b.readVarInt();
            if(n<0||n>BASKET)throw new IllegalArgumentException("Invalid number of selections");
            Map<Integer,Integer> cart=new LinkedHashMap<>();
            for(int i=0;i<n;i++)if(cart.put(b.readVarInt(),b.readVarInt())!=null)throw new IllegalArgumentException("Duplicate selection");
            return new Intent(id,verb,row,qty,Map.copyOf(cart));
        }
    }
    static final int CROWDED=1, LEFT=2, ACTIVE=4, CLOSED_ROW=8, PACK=16, INSIDE=32, ENCHANTED=64, REST=128, SPECIAL=256, COIN=512, SOLD=1024, PUBLIC_ROW=2048, NO_COST=4096,
        RESTRICTED=8192, DANGER=16384, SAMPLE=32768, FIRM=65536, CARRIER_ROW=131072, INCLUDED=262144, WORN_OUT=524288, PARKED=1048576, PARCEL=2097152, NO_ROOM=4194304, ONLY_ONE=8388608;
    record Line(int key,String icon,String name,String hint,String detail,int count,int cost,int portion,int tone,
                int cell,int flags,String source,String result,int family,int variable) {
        Line(int key,String icon,String name,String hint,String detail,int count,int cost,int portion,int tone,
             int cell,int flags,String source,String result,int family){
            this(key,icon,name,hint,detail,count,cost,portion,tone,cell,flags,source,result,family,0);
        }
        Line withValue(int amount){
            return new Line(key,icon,name,hint,detail,count,cost,portion,tone,cell,flags,source,result,family,amount);
        }
        Line(int key,String icon,String name,String hint,String detail,int count,int cost,int portion,int tone){
            this(key,icon,name,hint,detail,count,cost,portion,tone,-1,0,"","",key);
        }
        boolean has(int flag){return (flags&flag)!=0;}
        Line layout(int place,int mask,String from,String to,int pricing){
            return new Line(key,icon,name,hint,detail,count,cost,portion,tone,place,mask,from,to,pricing,variable);
        }
        void write(RegistryFriendlyByteBuf b){
            b.writeVarInt(key);b.writeUtf(icon,192);b.writeUtf(name,128);b.writeUtf(hint,224);b.writeUtf(detail,768);
            b.writeVarInt(count);b.writeVarInt(cost);b.writeVarInt(portion);b.writeVarInt(tone);
            b.writeVarInt(cell);b.writeVarInt(flags);b.writeUtf(source,80);b.writeUtf(result,144);b.writeVarInt(family);b.writeVarInt(variable);
        }
        static Line read(RegistryFriendlyByteBuf b){
            return new Line(b.readVarInt(),b.readUtf(192),b.readUtf(128),b.readUtf(224),b.readUtf(768),
                b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),
                b.readVarInt(),b.readVarInt(),b.readUtf(80),b.readUtf(144),b.readVarInt(),b.readVarInt());
        }
    }
    /** Work already accepted on the server. No currency value is computed from this snapshot. */
    record MachiningSlip(int piece,int completed,int seconds,int total,int nextSeconds,int station,int credit){
        int next(){return station<0?Math.floorMod(completed,3):station;}
        JobPlan task(){return new JobPlan(next(),piece,credit<=nextSeconds);}
        static MachiningSlip read(RegistryFriendlyByteBuf in){
            var v=new MachiningSlip(in.readUnsignedByte(),in.readVarInt(),in.readVarInt(),in.readVarInt(),in.readVarInt(),in.readByte(),in.readVarInt());
            if(v.piece>2||v.completed<0||v.seconds<0||v.seconds>=v.total||v.nextSeconds<1||
                v.nextSeconds>10||v.nextSeconds>v.total-v.seconds||v.station< -1||v.station>JobPlan.LAST||
                v.credit<1||v.credit>v.total-v.seconds)throw new IllegalArgumentException("Invalid production slip");
            return v;
        }
        void write(RegistryFriendlyByteBuf out){
            out.writeByte(piece);out.writeVarInt(completed);out.writeVarInt(seconds);out.writeVarInt(total);out.writeVarInt(nextSeconds);out.writeByte(station);out.writeVarInt(credit);
        }
    }
    record Page(UUID id,int mode,String title,String hint,String action,int budget,List<Line> lines,int ticks,String preview,String stow,
                int allowed,int priority,int baseSeconds,int unitSeconds,int feedback,
                int counterScope,int funds,MachiningSlip bench) implements CustomPacketPayload {
        Page(UUID id,int mode,String title,String hint,String action,int budget,List<Line> lines,int ticks,String preview,String stow,
             int allowed,int priority,int baseSeconds,int unitSeconds,int feedback,int counterScope,int funds){
            this(id,mode,title,hint,action,budget,lines,ticks,preview,stow,allowed,priority,baseSeconds,unitSeconds,feedback,counterScope,funds,null);
        }
        Page work(MachiningSlip step){
            return new Page(id,mode,title,hint,action,budget,lines,ticks,preview,stow,allowed,priority,baseSeconds,unitSeconds,feedback,counterScope,funds,step);
        }
        Page(UUID id,int mode,String title,String hint,String action,int budget,List<Line> lines,int ticks,String preview,String stow,
             int allowed,int priority,int baseSeconds,int unitSeconds,int feedback){
            this(id,mode,title,hint,action,budget,lines,ticks,preview,stow,allowed,priority,baseSeconds,unitSeconds,feedback,0,-1);
        }
        Page slip(int scope,int money){
            return new Page(id,mode,title,hint,action,budget,lines,ticks,preview,stow,allowed,priority,baseSeconds,unitSeconds,feedback,scope,money,bench);
        }
        static final int INFO=0, ATTENTION=1, RECEIVED=2;
        Page(UUID id,int mode,String title,String hint,String action,int budget,List<Line> lines,int ticks,String preview,String stow,
             int allowed,int priority,int baseSeconds,int unitSeconds){
            this(id,mode,title,hint,action,budget,lines,ticks,preview,stow,allowed,priority,baseSeconds,unitSeconds,INFO);
        }
        Page message(int disposition){
            return new Page(id,mode,title,hint,action,budget,lines,ticks,preview,stow,allowed,priority,baseSeconds,unitSeconds,disposition,counterScope,funds,bench);
        }
        Page(UUID id,int mode,String title,String hint,String action,int budget,List<Line> lines,int ticks,String preview,String stow,
             int allowed,int priority){this(id,mode,title,hint,action,budget,lines,ticks,preview,stow,allowed,priority,0,0);}
        String durationFor(int debt){return duration(debt<=0?0:baseSeconds+unitSeconds*debt);}
        Page(UUID id,int mode,String title,String hint,String action,int budget,List<Line> lines,int ticks,String preview,String stow){
            this(id,mode,title,hint,action,budget,lines,ticks,preview,stow,0,0);
        }
        boolean permits(Contraband.Action action){return (allowed&(1<<action.ordinal()))!=0;}
        Page(UUID id,int mode,String title,String hint,String action,int budget,List<Line> lines,int ticks){
            this(id,mode,title,hint,action,budget,lines,ticks,"","");
        }
        Page(UUID id,int mode,String title,String hint,String action,int budget,List<Line> lines){
            this(id,mode,title,hint,action,budget,lines,0);
        }
        static final Type<Page> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("frostdeath","page"));
        public Type<Page> type(){return TYPE;}
        void write(RegistryFriendlyByteBuf b){
            b.writeUUID(id);b.writeVarInt(mode);b.writeUtf(title,128);b.writeUtf(hint,480);b.writeUtf(action,80);b.writeVarInt(budget);b.writeVarInt(ticks);
            b.writeUtf(preview,220);b.writeUtf(stow,220);b.writeVarInt(allowed);b.writeVarInt(priority);b.writeVarInt(baseSeconds);b.writeVarInt(unitSeconds);b.writeByte(feedback);b.writeVarInt(counterScope);b.writeVarInt(funds);
            b.writeVarInt(lines.size());for(var row:lines)row.write(b);
            if(mode==JOB||mode==STOP_JOB){
                b.writeBoolean(bench!=null);if(bench!=null)bench.write(b);
            }
        }
        static Page read(RegistryFriendlyByteBuf b){
            var id=b.readUUID();int mode=b.readVarInt();
            var title=b.readUtf(128);var hint=b.readUtf(480);var action=b.readUtf(80);int budget=b.readVarInt(),ticks=b.readVarInt();
            String preview=b.readUtf(220),stow=b.readUtf(220);int allowed=b.readVarInt(),priority=b.readVarInt(),base=b.readVarInt(),unit=b.readVarInt(),feedback=b.readUnsignedByte(),scope=b.readVarInt(),funds=b.readVarInt();
            int n=b.readVarInt();
            if(n<0||n>MAX)throw new IllegalArgumentException("Invalid page size");
            List<Line> list=new ArrayList<>(n);
            for(int i=0;i<n;i++)list.add(Line.read(b));
            var progress=(mode==JOB||mode==STOP_JOB)&&b.readBoolean()?MachiningSlip.read(b):null;
            return new Page(id,mode,title,hint,action,budget,List.copyOf(list),ticks,preview,stow,allowed,priority,base,unit,feedback,scope,funds,progress);
        }
    }
    record Bearing(int angle,String label,int mood,int parcelAngle,String way,String time,int action) implements CustomPacketPayload {
        Bearing(int angle,String label,int mood){this(angle,label,mood,0,"","",0);}
        boolean loaded(){return action!=0;}
        static final Type<Bearing> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("frostdeath","trail"));
        public Type<Bearing> type(){return TYPE;}
        void write(RegistryFriendlyByteBuf b){b.writeInt(angle);b.writeUtf(label,180);b.writeVarInt(mood);b.writeInt(parcelAngle);b.writeUtf(way,100);b.writeUtf(time,20);b.writeVarInt(action);}
        static Bearing read(RegistryFriendlyByteBuf b){return new Bearing(b.readInt(),b.readUtf(180),b.readVarInt(),b.readInt(),b.readUtf(100),b.readUtf(20),b.readVarInt());}
    }
    // Entity IDs only, scoped to players in sight and in the same dimension. No names, positions or NBT.
    record Unit(String icon,String name,int count){}
    record Load(int ticks,int size,List<Unit> visible){}
    record Harness(UUID token,List<Load> bags) implements CustomPacketPayload {
        static final Type<Harness> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("frostdeath","bags"));
        public Type<Harness> type(){return TYPE;}
        void write(RegistryFriendlyByteBuf b){
            b.writeUUID(token);b.writeByte(bags.size());
            for(var load:bags){
                b.writeVarInt(load.ticks);b.writeVarInt(load.size);b.writeByte(load.visible.size());
                for(var el:load.visible){b.writeUtf(el.icon,192);b.writeUtf(el.name,128);b.writeVarInt(el.count);}
            }
        }
        static Harness read(RegistryFriendlyByteBuf b){
            var nonce=b.readUUID();int n=b.readUnsignedByte();
            if(n>3)throw new IllegalArgumentException("Invalid straps");
            var list=new ArrayList<Load>();
            for(int j=0;j<n;j++){
                int t=b.readVarInt(),size=b.readVarInt(),qty=b.readUnsignedByte();
                if(qty>8||qty>size)throw new IllegalArgumentException("Invalid preview");
                var items=new ArrayList<Unit>();
                for(int i=0;i<qty;i++)items.add(new Unit(b.readUtf(192),b.readUtf(128),b.readVarInt()));
                list.add(new Load(t,size,List.copyOf(items)));
            }
            return new Harness(nonce,List.copyOf(list));
        }
    }
    record Watch(UUID token,List<Integer> remaining) implements CustomPacketPayload {
        static final Type<Watch> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("frostdeath","watch"));
        public Type<Watch> type(){return TYPE;}
        void write(RegistryFriendlyByteBuf b){b.writeUUID(token);b.writeByte(remaining.size());remaining.forEach(b::writeVarInt);}
        static Watch read(RegistryFriendlyByteBuf b){
            UUID nonce=b.readUUID();int n=b.readUnsignedByte();
            if(n>3)throw new IllegalArgumentException("Invalid clocks");
            var list=new ArrayList<Integer>();
            for(int i=0;i<n;i++)list.add(b.readVarInt());
            return new Watch(nonce,List.copyOf(list));
        }
    }
    record Packs(List<Integer> ids) implements CustomPacketPayload {
        static final Type<Packs> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("frostdeath","straps"));
        public Type<Packs> type(){return TYPE;}
        void write(RegistryFriendlyByteBuf b){b.writeVarInt(ids.size());ids.forEach(b::writeVarInt);}
        static Packs read(RegistryFriendlyByteBuf b){
            int count=b.readVarInt();
            if(count<0||count>256)throw new IllegalArgumentException("Invalid visibility list");
            List<Integer> ids=new ArrayList<>(count);
            for(int i=0;i<count;i++)ids.add(b.readVarInt());
            return new Packs(List.copyOf(ids));
        }
    }
    // The client may opt in or confirm that its own sound started. It never picks
    // a line, a gesture, the recipients, or any workshop outcome.
    record Cycle(int root,int tool,int jig,int finished,long at,int duration,int left,int total) implements CustomPacketPayload {
        static final Type<Cycle> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("frostdeath","cycle"));
        public Type<Cycle> type(){return TYPE;}
        void write(RegistryFriendlyByteBuf b){
            b.writeVarInt(root);b.writeByte(tool);b.writeByte(jig);b.writeVarInt(finished);
            b.writeLong(at);b.writeVarInt(duration);b.writeVarInt(left);b.writeVarInt(total);
        }
        static Cycle read(RegistryFriendlyByteBuf b){
            return new Cycle(b.readVarInt(),b.readByte(),b.readByte(),b.readVarInt(),
                b.readLong(),b.readVarInt(),b.readVarInt(),b.readVarInt());
        }
    }
    record Ear(UUID sequence,int status) implements CustomPacketPayload {
        static final int NO_PACK=0, READY=1, STARTED=2, SKIP=3;
        static final Type<Ear> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("frostdeath","ear"));
        public Type<Ear> type(){return TYPE;}
        void write(RegistryFriendlyByteBuf b){b.writeUUID(sequence);b.writeByte(status);}
        static Ear read(RegistryFriendlyByteBuf b){return new Ear(b.readUUID(),b.readUnsignedByte());}
    }
    record Saying(UUID sequence,int root,String id) implements CustomPacketPayload {
        static final Type<Saying> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("frostdeath","saying"));
        public Type<Saying> type(){return TYPE;}
        void write(RegistryFriendlyByteBuf b){b.writeUUID(sequence);b.writeVarInt(root);b.writeUtf(id,40);}
        static Saying read(RegistryFriendlyByteBuf b){return new Saying(b.readUUID(),b.readVarInt(),b.readUtf(40));}
    }
    record Stage(UUID key,int root,int action,int facing,long start,int length,float x,float z,float yaw) implements CustomPacketPayload {
        static final Type<Stage> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("frostdeath","stage"));
        public Type<Stage> type(){return TYPE;}
        static Stage stop(UUID key){return new Stage(key,-1,0,0,0,0,0,0,0);}
        void write(RegistryFriendlyByteBuf b){
            b.writeUUID(key);b.writeVarInt(root);
            if(root<0)return;
            b.writeByte(action);b.writeByte(facing);b.writeLong(start);b.writeVarInt(length);
            b.writeFloat(x);b.writeFloat(z);b.writeFloat(yaw);
        }
        static Stage read(RegistryFriendlyByteBuf b){
            var id=b.readUUID();int root=b.readVarInt();
            if(root<0)return stop(id);
            var shot=new Stage(id,root,b.readUnsignedByte(),b.readUnsignedByte(),b.readLong(),b.readVarInt(),b.readFloat(),b.readFloat(),b.readFloat());
            if(shot.action>=GarageDirection.Action.values().length||shot.facing>=GarageDirection.Facing.values().length||
                shot.length<10||shot.length>1200||!Float.isFinite(shot.x+shot.z+shot.yaw)||Math.abs(shot.x)>9||Math.abs(shot.z)>10)
                throw new IllegalArgumentException("Invalid acting beat");
            return shot;
        }
    }
    static void register(RegisterPayloadHandlersEvent event) {
        var r=event.registrar("21");
        r.playToClient(Harness.TYPE,StreamCodec.of((buf,v)->v.write(buf),Harness::read),(v,ctx)->InventoryRack.receive(v));
        r.playToClient(Watch.TYPE,StreamCodec.of((buf,v)->v.write(buf),Watch::read),(v,ctx)->InventoryRack.receive(v));
        r.playToClient(Stage.TYPE,StreamCodec.of((buf,v)->v.write(buf),Stage::read),(v,ctx)->DirectionView.receive(v));
        r.playToClient(Cycle.TYPE,StreamCodec.of((buf,v)->v.write(buf),Cycle::read),(v,ctx)->Machining.receive(v));
        r.playToClient(Saying.TYPE,StreamCodec.of((buf,v)->v.write(buf),Saying::read),(v,ctx)->Booth.receive(v));
        r.playToServer(Ear.TYPE,StreamCodec.of((buf,v)->v.write(buf),Ear::read),(v,ctx)->{
            if(ctx.player() instanceof ServerPlayer p&&FrostDeath.current!=null){
                var garage=FrostDeath.current.shipping;
                if(v.status()==Ear.SKIP)garage.direction.skip(p.getUUID());
                garage.speech.ear(p,v);
            }
        });
        r.playToClient(Packs.TYPE,StreamCodec.of((buf,v)->v.write(buf),Packs::read),(v,ctx)->Client.straps(v));
        r.playToServer(Intent.TYPE,StreamCodec.of((buf,v)->v.write(buf),Intent::read),(v,ctx)->{
            if(ctx.player() instanceof ServerPlayer p&&FrostDeath.current!=null)FrostDeath.current.request(p,v);
        });
        r.playToClient(Page.TYPE,StreamCodec.of((buf,v)->v.write(buf),Page::read),(v,ctx)->Client.open(v));
        r.playToClient(Bearing.TYPE,StreamCodec.of((buf,v)->v.write(buf),Bearing::read),(v,ctx)->Client.bearing(v));
    }
    static void send(ServerPlayer p,CustomPacketPayload v){
        if(p.server.getPlayerList().getPlayer(p.getUUID())==p)PacketDistributor.sendToPlayer(p,v);
    }
}
