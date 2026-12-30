package fw.aware;

import com.google.gson.Gson;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import northatlas.AtlasPoints;
import java.io.*;
import java.util.*;

/** One signed-off catalogue for the dedicated server and native page. A root has the original
 * number of its book; unlocks, paid ranks and loadout keys are distinct persistent fields. */
final class Chapters {
    static final int CAP=260;
    static final int CHECK=140, WRAP=173, SATCHEL=174, RESCUE=175,
        SALVAGE=141, HONE=176, RIVET=177, ZERO=178,
        INSIGHT=142, CATCH=179, SEVER=180, FIELD=181,
        MOON=143, RESIDUE=182, BUFFER=183, STONE=184,
        RESERVE=144, GROUND=185, SPLINT=186, ELBOW=187, KEEP=188,
        RAGE=145, FURY=189, WILD=190, REDSPIN=191, LAST=192,
        AGE=146, FALSE_TRAIL=193, THREAD=194, SCENT=195, CHASE=196,
        CANVAS=147, POT=197, BUNK=198, POCKET=199, WARMTH=200,
        VOW=148, AEGIS=201, RETURN=202, CONSECRATE=203, BANNER=204,
        STRIDE=149, RELOAD=205, BREACH=206, PRESSURE=207, ADVANCE=208,
        CADENCE=150, DANCE=209, CROSS=210, RIPOSTE=211, SPIRAL=212,
        GLOOM=151, GRIP=213, COPY=214, CROSSING=215, VANISH=216,
        DEDICATION=152, SCRIBE=217, RIME=218, IMPULSE=219, ECHO=220,
        HALLMARK=153, SETTING=221, TEMPER=222, MIRROR=223, MASTERWORK=224,
        DOMINION=154, POWDER=225, SPAN=226, SPLINTER=227, LANTERN=228, CITADEL=229,
        GUARDIAN=155, FEATHER=230, PAW=231, HORN=232, WOLF=233, TOTEM=234,
        SUN=156, CINDER=235, RING=236, LENS=237, REKINDLE=238, ECLIPSE=239,
        DEBT=157, TETHER=240, OFFERING=241, LANCE=242, GRAVE=243, OSSUARY=244,
        STAR=158, PULSE=245, WING=246, CUP=247, VIGIL=248, DAWN=249,
        RAIN=171, SIGNAL=250, WATCH=251, NARROW=252, FROST=253, AURORA=254,
        BREATH=172, RANGE=255, ARC=256, NEST=257, FOCUS=258, PRECISION=259;
    record Book(double aspect,int number,int id,String key,String name,String kind,String trial,String task,String intro,
                int gate,int price,int x,int y,Node[] nodes) {}
    record Node(int id,int chapter,int number,String key,String name,String type,int[] cost,
                int[][][] req,int[][] extra,boolean base,int x,int y,int size,Edge[] edges,Body[] rows) {}
    record Edge(int from,int to,int[] xy) {}
    record Body(int x,int y,int w,int h,int heroH,int bottomY) {}
    static final Book[] books;
    static final Book[] owners=new Book[CAP];
    static final Node[] nodes=new Node[CAP];
    static final int[] ACTIVE;
    static {
        try(var in=Chapters.class.getResourceAsStream("/assets/frosteye/chapters.json")){
            books=new Gson().fromJson(new InputStreamReader(Objects.requireNonNull(in),java.nio.charset.StandardCharsets.UTF_8),Book[].class);
        }catch(IOException e){throw new ExceptionInInitializerError(e);}
        var keys=new HashSet<String>();
        for(var b:books){
            if(b.nodes.length<4||b.nodes.length>6||b.nodes[0].id!=b.id||books[b.number-1]!=b)throw new IllegalStateException(b.name);
            for(var n:b.nodes){
                if(n.chapter!=b.id||nodes[n.id]!=null||!keys.add(n.key)||n.rows.length!=n.cost.length+1)throw new IllegalStateException(n.key);
                owners[n.id]=b;nodes[n.id]=n;
            }
        }
        if(books.length!=21||keys.size()!=108)throw new IllegalStateException("Incomplete Northern Atlas");
        ACTIVE=Arrays.stream(nodes).filter(n->n!=null&&active(n.id)).mapToInt(Node::id).toArray();
    }
    static Node node(int id){return id>=0&&id<CAP?nodes[id]:null;}
    static Book owner(int id){return id>=0&&id<CAP?owners[id]:null;}
    static boolean root(int id){return owner(id)!=null&&owner(id).id==id;}
    static boolean added(int id){return node(id)!=null&&!nodes[id].base;}
    static boolean active(int id){return added(id)&&("active".equals(nodes[id].type)||attack(id));}
    static boolean attack(int id){return added(id)&&"attack".equals(nodes[id].type);}
    static String key(int id){return nodes[id].key;}
    static boolean magic(int id){return owner(id)!=null&&owner(id).number>=13&&owner(id).number<=19;}
    static int baseRank(ServerPlayer p,int id){
        if(id==MOON)return Alchemy.r(p,16);
        if(id>=91&&id<=105)return Alchemy.r(p,id-90);
        if(Stealth.managed(id))return Stealth.paid(p,id);
        return Codex.rank(p,id);
    }
    static int owned(ServerPlayer p,int id){
        return Math.clamp(AtlasPoints.special(p,key(id)),0,nodes[id].cost.length);
    }
    static int rankOf(ServerPlayer p,int id){
        if(p==null)return 0;
        if(!added(id))return baseRank(p,id);
        int lv=owned(p,id);
        if(lv==0)return 0;
        int root=nodes[id].chapter;
        return id!=root&&baseRank(p,root)<1?0:lv;
    }
    static boolean has(ServerPlayer p,int id){return rankOf(p,id)>0;}
    static boolean test(ServerPlayer p,int[][] group){
        for(int[] edge:group)if(rankOf(p,edge[0])<edge[1])return false;
        return true;
    }
    static boolean purchase(ServerPlayer p,int id,int expected){
        Node n=node(id);
        if(n==null||expected<0||expected>=n.cost.length||!p.getServer().isSameThread()||!AtlasPoints.canUse(p)||
            !Codex.known(p,n.chapter)||rankOf(p,id)!=expected)return false;
        if(!SeasonProgress.canStudy(p,id))return false;
        if(n.base)return switch(id){
            case MOON->Transmute.learnRank(p);
            case RESERVE->Codex.defend(p,id,expected);
            case RAIN->Archery.learn(p,id,expected);
            default->Codex.learn(p,id);
        };
        if(id==n.chapter&&Codex.invested(p,Codex.read(p))<owners[id].gate)return false;
        if(expected>0&&!test(p,n.extra))return false;
        boolean any=n.req.length==0;
        for(var group:n.req)if(test(p,group)){any=true;break;}
        if(!any||!AtlasPoints.chargeSpecial(p,n.key,expected,n.cost[expected]))return false;
        Mastery.refresh(p);
        if(id==n.chapter)p.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.PLAYERS,.36f,1.22f);
        return true;
    }
    static void read(ServerPlayer p,int[] ranks){
        ranks[MOON]=Alchemy.r(p,16);
        for(var b:books)for(var n:b.nodes)if(!n.base)ranks[n.id]=rankOf(p,n.id);
    }
    static void clearChildren(ServerPlayer p,int root){
        for(int i=0;i<4;i++)if(owner(Loadout.get(p,i))==owner(root))Alchemy.state(p).remove("bind"+i);
        for(var n:owner(root).nodes)if(!n.base)AtlasPoints.clearSpecial(p,n.key,n.cost);
        Melee.state(p).clockChanged=true;
    }
    private Chapters(){}
}
