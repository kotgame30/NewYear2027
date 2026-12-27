package trace;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.scores.*;

/** Optional D1 relay. Both approaches to D7 are independent of this circuit. */
final class SignalWorks {
    static final String VERSION="dl_works_3",CALM="dl_calm",STEP="dl_echo";
    private static final ResourceLocation GUST=ResourceLocation.fromNamespaceAndPath("bluetrace","crosswind");
    private static final BlockPos HUB=new BlockPos(4019,75,-164);
    private final ServerLevel level;
    private final Trace.Progress data;
    private final Objective board;
    private final int round;
    final boolean exitReady;
    private long busy;
    private int echo;
    private final Set<UUID> gust=new HashSet<>();
    SignalWorks(ServerLevel l,Trace.Progress p,Objective b,int round){
        level=l;data=p;board=b;this.round=round;
        if(!p.flags.containsKey(VERSION))install();
        exitReady=Egress.install(l,p);
        report(Egress.MODEL,exitReady?1:0);
        long lift=p.flags.getOrDefault("upgate",0);
        roof(lift>0&&l.getGameTime()-lift>=Trace.RAISE_TICKS);
        lamps(p.flags.containsKey(CALM)?4:p.flags.getOrDefault(STEP,0));
        report(CALM,p.flags.getOrDefault(CALM,0));report("dl_port",0);report("dl_starboard",0);
    }
    private void report(String key,int val){
        level.getScoreboard().getOrCreatePlayerScore(ScoreHolder.forNameOnly(key),board).set(val);
    }
    private boolean closing;
    // The W11 stair grilles across the cellar release with the A5 signal.
    // The two roof stairs use the same release, including a resumed lift.
    private static final int[][] ROOF={{3948,-180},{3984,-153}};
    void roof(boolean open){
        closing=false;
        if(!open){
            for(var p:level.players())for(int[] c:ROOF)
                if(!p.isSpectator()&&p.getBoundingBox().intersects(c[0]-2,145,c[1],c[0]+3,150,c[1]+1)){
                    closing=true;return;
                }
        }
        var state=Fjord.parse("minecraft:iron_bars[east=true,west=true]");
        for(int[] c:ROOF)for(int col=-2;col<=2;col++)for(int y=145;y<150;y++){
            var at=new BlockPos(c[0]+col,y,c[1]);var old=level.getBlockState(at);
            // These cells were air in W11. Retain anything unrelated.
            if(open&&old.is(Blocks.IRON_BARS))level.setBlock(at,Blocks.AIR.defaultBlockState(),18);
            else if(!open&&old.isAir())add(at.getX(),at.getY(),at.getZ(),state);
        }
    }
    private int placed;
    boolean rock(int x,int y,int z){
        var b=level.getBlockState(new BlockPos(x,y,z));
        return b.is(Blocks.DEEPSLATE)||b.is(Blocks.COBBLED_DEEPSLATE)||b.is(Blocks.STONE)||
            b.is(Blocks.TUFF)||b.is(Blocks.ANDESITE)||b.is(Blocks.DEEPSLATE_BRICKS);
    }
    void add(int x,int y,int z,BlockState next){
        BlockPos at=new BlockPos(x,y,z);
        if(!Trace.inside(at)||next.hasBlockEntity())throw new IllegalArgumentException(at.toString());
        var old=level.getBlockState(at);
        if(old.hasBlockEntity()||!(old.isAir()||old.is(Blocks.LIGHT)))return;
        if(level.setBlock(at,next,Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE|Block.UPDATE_SUPPRESS_DROPS))placed++;
    }
    void add(int x,int y,int z,Block block){add(x,y,z,block.defaultBlockState());}
    private void deck(int x,int z,int floor,int h,int radius){
        for(int dx=0;dx<2;dx++){
            for(int i=-radius;i<=radius;i++){
                int edge=Math.abs(i);
                for(int j=0;j<h;j++){
                    if(j==h-1)add(x+dx,floor+j,z+i,edge==radius?Blocks.WAXED_WEATHERED_CUT_COPPER:Blocks.SPRUCE_PLANKS);
                    else if(edge==radius||edge==0)add(x+dx,floor+j,z+i,j==0?Blocks.POLISHED_DEEPSLATE:Blocks.STRIPPED_SPRUCE_LOG);
                }
            }
            for(int side:new int[]{-1,1})for(int j=0;j<h;j++){
                int at=z+side*(radius+h-j);
                add(x+dx,floor+j,at,Fjord.parse("minecraft:spruce_stairs[facing="+(side<0?"south":"north")+"]"));
                for(int k=0;k<j;k++)add(x+dx,floor+k,at,k==0?Blocks.POLISHED_DEEPSLATE:Blocks.SPRUCE_PLANKS);
            }
        }
    }
    private void install(){
        // Upgrade previous isolated playtests without repeating crag generation.
        if(data.flags.containsKey("dl_works_2")){
            var extra=new Ravine(this);extra.rampart();extra.gallery();
            data.flags.put(VERSION,1);data.setDirty();return;
        }
        // All changes are additive. No pre-existing inventory or solid is cut.
        deck(4017,-164,71,3,3);
        for(int z=-167;z<=-161;z++){
            for(int y=71;y<=75;y++){
                boolean corner=z==-167||z==-161;
                add(4020,y,z,corner?Blocks.STRIPPED_SPRUCE_LOG:y==75?Blocks.WAXED_WEATHERED_CUT_COPPER:Blocks.DEEPSLATE_TILES);
            }
            add(4019,73,z,Blocks.SPRUCE_PLANKS);
        }
        for(int side:new int[]{-1,1}){
            add(4019,75,-164+side*2,Fjord.parse("minecraft:lever[face=wall,facing=west,powered=false]"));
            add(4019,74,-164+side*3,Blocks.CHISELED_COPPER);
            add(4019,75,-164+side*3,Blocks.LANTERN);
        }
        deck(4117,-243,92,4,3);
        for(int z=-246;z<=-240;z++){
            add(4119,95,z,Blocks.DARK_OAK_PLANKS);
            if(z!=-243)add(4119,96,z,Blocks.SPRUCE_FENCE);
        }
        // Overhead supply line pylons. Leave the ramp clear underneath the west saddle.
        for(int[] a:new int[][]{{3844,130,-120,138},{3868,130,-120,138},{3936,144,-191,152},{3960,144,-191,152},{4094,95,-245,100},{4119,96,-243,100}}){
            for(int y=a[1];y<a[3];y++)add(a[0],y,a[2],y==a[1]?Blocks.POLISHED_DEEPSLATE:y==a[3]-2?Blocks.WAXED_CUT_COPPER:Blocks.SPRUCE_LOG);
            for(int i=-1;i<=1;i++)add(a[0],a[3],a[2]+i,Fjord.parse("minecraft:spruce_log[axis=z]"));
            add(a[0],a[3]+1,a[2],Blocks.WAXED_OXIDIZED_CUT_COPPER);
        }
        for(int z=-243;z<=-242;z++)add(4094,100,z,Fjord.parse("minecraft:spruce_log[axis=z]"));
        for(int x:new int[]{3851,3861})for(int y=124;y<=129;y++)add(x,y,-69,Blocks.BARRIER);
        for(int x=3852;x<3861;x++)add(x,129,-69,Blocks.BARRIER);
        for(int[] a:new int[][]{{3853,128,-69},{3860,128,-69},{3830,158,-174},{3821,134,-121},
            {3915,148,-164},{3948,148,-142},{3984,148,-143},{3999,142,-232},{3949,147,-116},
            {3961,117,-242},{3910,104,-242},{3868,86,-196},{3897,89,-192},{3969,75,-164},
            {4018,104,-244},{4105,76,-139},{4105,84,-64},{4118,97,-244}}){
            add(a[0],a[1],a[2],Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL,13));
        }
        // Low spill under the weir, the cable arch and the fixed pendants.
        // Keep ice and snow outside the bright centre. Do not disturb a
        // dynamic switch, a chest cell, a collision hull or stronger light.
        for(int[] a:new int[][]{{3828,132,-120},{3941,147,-139},{3955,147,-139},
            {3976,147,-141},{3992,147,-141},{4097,75,-138},{4113,75,-138},
            {3920,99,-234},{4019,101,-245},{3906,103,-242},{3910,105,-254},
            {3927,127,-152},{3962,115,-239},{3907,100,-253},{3911,100,-253},
            {3914,100,-253},{3918,100,-253}}){
            if(level.getBlockState(new BlockPos(a[0],a[1],a[2])).isAir())
                add(a[0],a[1],a[2],Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL,a[1]>=130||a[1]==75?13:11));
        }
        var terrain=new Ravine(this);
        terrain.build();terrain.rampart();terrain.gallery();
        data.flags.put(VERSION,1);data.setDirty();
        com.mojang.logging.LogUtils.getLogger().info("Distant Light installed {} additive blocks",placed);
    }
    static int side(BlockPos b){return b.equals(HUB.north(2))?-1:b.equals(HUB.south(2))?1:0;}
    static int pulse(int round,int i){
        return ((new int[]{0b0110,0b1011,0b0010,0b1101}[Math.floorMod(round-1,4)]>>i)&1)==0?-1:1;
    }
    static int step(int round,int index,int key){
        return key==pulse(round,index)?index+1:0;
    }
    private void lamps(int n){
        for(int i=0;i<4;i++)report("dl_lamp"+i,n>i?1:0);
    }
    private void flash(int side){
        if(side==echo)return;
        echo=side;
        report("dl_port",side<0?1:0);
        report("dl_starboard",side>0?1:0);
    }
    void press(ServerPlayer p,int key){
        long now=level.getGameTime();
        if(now<busy||!level.getBlockState(HUB.offset(0,0,key*2)).is(Blocks.LEVER))return;
        busy=now+7;
        if(data.flags.containsKey(CALM)||!data.flags.containsKey("sluice"))return;
        int next=step(round,data.flags.getOrDefault(STEP,0),key);
        if(next==4){
            data.flags.put(CALM,1);data.flags.remove(STEP);
            report(CALM,1);flash(0);
        }else if(next==0){
            data.flags.remove(STEP);
        }else{
            data.flags.put(STEP,next);
        }
        lamps(next);
        data.setDirty();
        if(next==4)level.playSound(null,HUB,SoundEvents.BELL_BLOCK,SoundSource.BLOCKS,.78f,1.44f);
        else PassAudio.contact(level,HUB.offset(0,0,key*2),next);
        com.mojang.logging.LogUtils.getLogger().info("Distant Light relay step {}",next);
    }
    static boolean exposed(double x,double y,double z){
        return x>=4032&&x<=4066&&y>100&&y<105&&z>=-246&&z<=-241;
    }
    void release(ServerPlayer p){
        if(!gust.remove(p.getUUID()))return;
        var a=p.getAttribute(Attributes.MOVEMENT_SPEED);if(a!=null)a.removeModifier(GUST);
    }
    void tick(){
        if(closing&&level.getGameTime()%10==0)roof(false);
        boolean calm=data.flags.containsKey(CALM);
        long now=level.getGameTime();
        boolean wind=!calm&&now%120<41;
        boolean any=false;
        for(var p:level.getServer().getPlayerList().getPlayers()){
            boolean active=p.level()==level&&!p.isSpectator()&&!p.isCreative()&&p.isAlive();
            if(active)PassAudio.air(p,!calm&&now%120==100&&exposed(p.getX(),p.getY(),p.getZ()));
            if(active&&HUB.closerToCenterThan(p.position(),11)){
                any=true;
            }
            if(!active||!exposed(p.getX(),p.getY(),p.getZ())){release(p);continue;}
            if(wind&&!p.isShiftKeyDown()&&!p.isBlocking()){
                var a=p.getAttribute(Attributes.MOVEMENT_SPEED);
                if(a!=null&&gust.add(p.getUUID())){
                    a.removeModifier(GUST);
                    a.addTransientModifier(new AttributeModifier(GUST,-.18,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                }
            }else release(p);
            if(wind&&now%5==0)level.sendParticles(p,ParticleTypes.SNOWFLAKE,false,p.getX(),p.getY()+.68,p.getZ()-1.6,4,1.4,.4,.15,.035);
        }
        if(any&&!calm){
            int s=pulse(round,data.flags.getOrDefault(STEP,0));
            flash(now%20<15?s:0);
            if(now%20==0)level.playSound(null,HUB.offset(0,0,2*s),SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.BLOCKS,.32f,s<0?.73f:1.47f);
        }else flash(0);
    }
}
