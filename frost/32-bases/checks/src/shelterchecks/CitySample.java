package shelterchecks;

import frostbases.*;
import static shelterchecks.PowerTrial.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

/** Same two windows on a private pre-release save. The 40 armed snowball heads and 40 motion sensors
 * are a synthetic load, not a way to acquire or switch these in the campaign. */
final class CitySample {
    private static final BlockPos DESK=new BlockPos(121,62,14);
    private static final BlockPos START=new BlockPos(123,82,1);
    private static final BlockPos FIRST=START.east().north();
    private final PowerTrial t;
    private final ReleaseTrial jig;
    private final Set<Long> tickets;
    private final List<BlockPos> heads=new ArrayList<>();
    private final List<PowerNode> stores=new ArrayList<>();
    private long[] ticks;
    private int seq;
    static volatile Sample active;

    CitySample(PowerTrial t) {
        this.t=t;
        jig=new ReleaseTrial(t);
        tickets=new HashSet<>(t.w.getForcedChunks());
    }

    static final class Sample {
        final long[] frames=new long[8192];
        private long previous;
        private int n,updates;
        private double rx,tx;
        synchronized void frame(long now) {
            if(previous!=0 && n<frames.length)frames[n++]=now-previous;
            previous=now;
        }
        synchronized void traffic(float received,float sent) {
            rx+=received;tx+=sent;updates++;
        }
        synchronized String report() {
            check(n>12 && updates>60,"insufficient client samples "+n+"/"+updates);
            return "frames "+statistics(Arrays.copyOf(frames,n))+
                String.format(Locale.ROOT," | client average in %.1f out %.1f packet/s (%d readings)",rx/updates,tx/updates,updates);
        }
    }

    private static String statistics(long[] d) {
        double mean=Arrays.stream(d).average().orElseThrow()*1e-6;
        Arrays.sort(d);
        return String.format(Locale.ROOT,"%d mean %.2f med %.2f p95 %.2f max %.2f ms",d.length,mean,
                d[d.length/2]*1e-6,d[(d.length*95-1)/100]*1e-6,d[d.length-1]*1e-6);
    }
    private void wave(String title) {
        t.run(()->{
            seq=reading.getInt("seq");
            check(heads.isEmpty() || seq>0 && reading.getInt("width")>0,"camera stream");
            active=new Sample();t.delay=99;
        });
        t.run(()->{ticks=t.w.getServer().getTickTimesNanos().clone();t.delay=99;});
        t.run(()->{
            Sample sample=active;active=null;
            long[] ring=t.w.getServer().getTickTimesNanos().clone();
            check(ring.length==100 && ticks.length==100,"unexpected sample window");
            long[] all=Arrays.copyOf(ticks,200);
            System.arraycopy(ring,0,all,100,100);
            int images=reading.getInt("seq")-seq;
            long live=heads.stream().map(t::node).filter(n->(n.dial()&11)==3).count();
            check(tickets.equals(t.w.getForcedChunks()),"new chunk tickets");
            System.out.printf(Locale.ROOT,"FROSTBASES CITY %s | ticks %s | %s | active %d/%d live pictures %d loaded %d forced %d%n",
                title,statistics(all),sample.report(),live,heads.size(),images,t.w.getChunkSource().getLoadedChunksCount(),tickets.size());
            check(live==heads.size() && (heads.isEmpty() || images>4 && stores.stream().allMatch(n->n.charge()>0)),"units or video stopped");
        });
    }
    private void row(int i){
        var at=START.south(i*4);
        for(int j=0;j<=9;j++) {
            var next=at.east(j);
            check(t.w.isPositionEntityTicking(next) && t.w.isEmptyBlock(next) && t.w.isEmptyBlock(next.north()),"empty loaded row "+next);
            jig.install(next,j==0 || j==9?"cell":"cable",j==9?Direction.EAST:Direction.WEST);
            if(j==0 || j==9){stores.add(t.node(next));continue;}
            var front=next.north();
            boolean snow=(j&1)==1;
            jig.install(front,snow?"sentry":"watch",Direction.NORTH);
            if(snow) {
                var node=t.node(front);
                var state=node.saveWithoutMetadata(t.w.registryAccess());
                var post=state.getCompound("post");
                post.putInt("stock",4);post.putBoolean("on",true);post.putInt("mode",0);
                node.loadCustomOnly(state,t.w.registryAccess());
                node.setChanged();
            }
            heads.add(front);
        }
    }
    void schedule(){
        t.run(()->{
            t.select(0);
            t.hand(ItemStack.EMPTY);
            t.view(144.0,61,-2.35,144,62.6,4);
            t.delay=168;
        });
        wave("yard12");
        for(int i=0;i<10;i++){int j=i;t.run(()->row(j));}
        t.run(()->{
            for(var pos:BlockPos.betweenClosed(FIRST.offset(-1,-1,-3),FIRST.offset(1,-1,-1)))
                t.w.setBlockAndUpdate(pos,Blocks.TUFF.defaultBlockState());
            t.facing(DESK);t.use(DESK);
            check(t.p.containerMenu instanceof StationMenu,"monitor");
            t.delay=145;
        });
        wave("yard12-camera-and-posts");
        t.run(()->{t.p.closeContainer();t.delay=15;});
    }
    void upgraded(boolean back){
        t.run(()->{
            t.select(0);t.hand(ItemStack.EMPTY);
            t.view(FIRST.getX()+.5,82,FIRST.getZ()-2.35,FIRST.getX()+.5,82.5,FIRST.getZ()+.5);
            t.delay=62;
        });
        t.run(()->{
            var node=t.node(FIRST);
            var data=node.saveWithoutMetadata(t.w.registryAccess()).getCompound("post");
            check(node.type()==PowerType.SENTRY && data.getInt("stock")==4 && data.getInt("mode")==0 &&
                data.getBoolean("on")!=back && data.getInt("line")==0,"old snowball sentry");
            check((t.node(new BlockPos(159,62,10)).dial()>>>23)==9,"old amber nozzle");
            check(t.node(START).charge()>0,"old row charge");
            if(!back){
                t.p.setShiftKeyDown(true);
                try{t.use(FIRST);}finally{t.p.setShiftKeyDown(false);}
                check(t.p.containerMenu instanceof StationMenu m && m.clickMenuButton(t.p,StationMenu.SWITCH),
                    "old owner can disarm the saved head");
                t.p.closeContainer();t.delay=12;
            }
        });
        t.run(()->{
            check(t.node(FIRST).type()==PowerType.SENTRY && (t.node(FIRST).dial()&1)==0,"manual disarm survived");
            pass("old family, stock, owner action, nozzle and cell "+(back?"on return":"after upgrade"));
        });
    }
}
