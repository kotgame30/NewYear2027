package privateatlas;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.StairsShape;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.*;
import static privateatlas.Survey.*;

/** Server-side observations for the active physical book, including in a free inventory slot. */
final class Expedition {
    private static final int TRAIL=768;
    private static final int[] DX={0,1,0,-1},DZ={-1,0,1,0},LEVELS={0,1,-1};
    private static final int[][] SAMPLE={{0,0},{4,0},{-4,0},{0,4},{0,-4},{3,3},{-3,-3}};
    private static final int[][] VIEWS={{12,0},{0,12},{-12,0},{0,-12},{8,8},{-8,8},{8,-8},{-8,-8}};
    private static final int[][] CIRCLE;
    static{
        var v=new ArrayList<int[]>();
        for(int z=-8;z<=8;z++)for(int x=-8;x<=8;x++)if(x*x+z*z<=64)v.add(new int[]{x,z});
        v.sort(Comparator.comparingInt(d->d[0]*d[0]+d[1]*d[1]));CIRCLE=v.toArray(int[][]::new);
    }
    boolean automatic,manual,back,clear;
    // The start of the remaining path is distinct from a short-lived navigation notice.
    // This lives only in the active outing, never in the saved plan or on a printed page.
    enum Origin {
        START(""), LIMIT("Старые шаги не помещаются"), JUMP("Прыжок"), FALL("Падение"),
        WATER("Вода"), SUPPORT("Потеря опоры"), MOVED("Перемещение"), GAP("Разрыв");
        final String reason;
        Origin(String reason){this.reason=reason;}
        boolean gap(){return this!=START&&this!=LIMIT;}
        static Origin read(String value,boolean cut){
            for(var origin:values())if(origin.name().equals(value))return origin;
            return cut?GAP:START;
        }
    }
    private Origin origin=Origin.START;
    private int warnUntil;
    final Folio.Page page;
    Survey map;
    private boolean inArea,inscribing,fullMessage;
    private byte arrival=Trail.WALK;
    Expedition(Folio.Page page){this.page=page;}
    final ArrayList<BlockPos> steps=new ArrayList<>();
    private List<BlockPos> sent=List.of(),faded=List.of();
    private boolean fadedDirty;
    private int sentLinks;
    private final Set<BlockPos> dirty=new LinkedHashSet<>();
    private int air,covered,daylight,lastCheck=-100,lastScan=-100,scanPart;
    private Vec3 previous;
    // Only columns actually crossed during this jump can become return steps.
    private final ArrayList<BlockPos> crossed=new ArrayList<>();
    private int movementTick=-1,movements,lastAirTick=-1;
    private BlockPos lastScanAt,lastStructure,lastLook;
    private int lookTick;
    private boolean courtyard;
    private boolean update,reset;
    private String caution="";
    private static boolean loaded(Level w,BlockPos a){return w.getChunkSource().hasChunk(a.getX()>>4,a.getZ()>>4);}
    private static boolean solid(Level w,BlockPos p){return !w.getBlockState(p).getCollisionShape(w,p).isEmpty();}
    private static boolean stoneCeiling(Level w,BlockPos p){
        int count=0;
        int roof=w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,p.getX(),p.getZ())-p.getY();
        if(roof<6)return false;
        // A thin roof or canopy at any height is weak evidence. Count thickness above the opening.
        for(int y=2;y<=Math.min(roof,32);y++){
            var q=p.above(y);var state=w.getBlockState(q);
            if(!state.is(BlockTags.LEAVES)&&!state.is(BlockTags.LOGS)&&state.isCollisionShapeFullBlock(w,q)){
                if(++count>=3)return true;
            }else count=0;
        }
        // Tall caverns have ceilings far above the player.
        return roof>38&&!w.canSeeSky(p.above(24))&&w.getBrightness(LightLayer.SKY,p)<4;
    }
    private static boolean inside(ServerPlayer p){
        var level=p.serverLevel();var at=p.blockPosition();
        if(!level.dimensionType().hasSkyLight()||!loaded(level,at)||level.canSeeSky(at))return false;
        int n=0;
        for(var d:SAMPLE){
            var q=at.offset(d[0],0,d[1]);
            if(loaded(level,q)&&stoneCeiling(level,q))n++;
        }
        return n>=4&&stoneCeiling(level,at);
    }
    private static boolean masonry(Level w,BlockPos q){
        var state=w.getBlockState(q);
        if(state.is(BlockTags.STONE_BRICKS)||state.is(BlockTags.WALLS)||state.is(BlockTags.PLANKS)
            ||state.is(BlockTags.DOORS)||state.is(BlockTags.STAIRS)||state.is(BlockTags.FENCES))return true;
        String id=BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        return id.equals("bricks")||id.endsWith("_bricks")||id.endsWith("_tiles")
            ||id.startsWith("polished_")||id.endsWith("cut_copper");
    }
    // Use the first visible face only. No structure lookup, named regions or chunk loads.
    private static boolean builtSpace(ServerPlayer p,BlockPos at){
        var w=p.serverLevel();
        if(!w.dimensionType().hasSkyLight()||!loaded(w,at))return false;
        var eye=p.getEyePosition();
        int needed=masonry(w,at.below())?2:3;
        for(var d:VIEWS){
            if(!loaded(w,at.offset(d[0],0,d[1]))||!loaded(w,at.offset(d[0],0,0))||!loaded(w,at.offset(0,0,d[1])))continue;
            var hit=w.clip(new ClipContext(eye,eye.add(d[0],-.65,d[1]),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
            if(hit.getType()==HitResult.Type.BLOCK&&hit.getDirection().getAxis().isHorizontal()
                &&masonry(w,hit.getBlockPos())&&--needed==0)return true;
        }
        return false;
    }
    private boolean local(ServerPlayer p,boolean opening){
        var at=p.blockPosition();
        if(inside(p)){lastStructure=at;return true;}
        if(opening||lastLook==null||p.tickCount-lookTick>=40||!lastLook.equals(at)){
            courtyard=builtSpace(p,at);lastLook=at;lookTick=p.tickCount;
        }
        if(courtyard){lastStructure=at;return true;}
        // A pause in an open square must not split the trip. The radius follows
        // confirmed shelter or masonry only, never the player's own trail.
        if(automatic&&lastStructure!=null&&lastStructure.distSqr(at)<=28*28)return true;
        if(!automatic&&(opening||lastScanAt==null&&previous==null)){
            for(var plan:page.plans.values())if(!plan.impression&&plan.cells.containsKey(band(at))){
                lastStructure=at;return true;
            }
        }
        return false;
    }
    boolean active(){return automatic||manual;}
    // Keep the surface map up to date in open courtyards, never above a hidden room.
    boolean surface(ServerPlayer p){
        if(active()||covered!=0)return p.serverLevel().canSeeSky(p.blockPosition());
        return !inside(p);
    }
    void manual(ServerPlayer p,boolean on){
        manual=on;update=true;
        if(!active())stopReturn();
    }
    void detect(ServerPlayer p,boolean opening){
        if(!opening&&p.tickCount-lastCheck<5&&(lastScanAt==null||lastScanAt.distSqr(p.blockPosition())<=32*32||!active()))return;
        boolean first=lastCheck<0;lastCheck=p.tickCount;
        boolean in=local(p,opening);
        if(in){
            daylight=0;
            if(++covered>=2||first||opening&&!automatic){
                if(!automatic){automatic=true;update=true;}

            }
        }else{
            covered=0;daylight+=5;
            if(daylight>=25&&automatic){
                automatic=false;update=true;
                if(!manual)stopReturn();
            }
        }
    }
    /** Bind to the real page before painting. There is no pending file to save
     * at logout, on death, when the book is dropped or on dimension change. */
    private Survey nearby(BlockPos at){
        for(var d:CIRCLE){
            var p=band(at.offset(d[0],0,d[1]));
            for(var v:page.plans.reversed().values()){
                if(v.impression)continue;
                if(v.cells.size()>=CAP-256&&!v.cells.containsKey(band(at)))continue;
                var cell=v.cells.get(p);
                if(cell!=null&&(cell&DROP)==0)return v;
            }
        }
        return null;
    }
    private void start(ServerPlayer p,boolean continuation){
        var at=p.blockPosition();
        var next=continuation?null:nearby(at);
        if(next==null){
            if(page.plans.size()>=Folio.PLANS){
                if(!fullMessage)warn(p,"Все страницы заняты · возьми ещё одну книгу");
                fullMessage=true;map=null;reset=true;return;
            }
            next=new Survey(UUID.randomUUID(),"План "+(page.plans.size()+1));
        }
        if(next==map&&!continuation)return;
        fullMessage=false;map=next;
        dirty.clear();sentLinks=0;lastScanAt=null;lastScan=-100;
        scanPart=0;update=reset=true;
    }
    void deleted(UUID id){
        if(map!=null&&map.id.equals(id)){map=null;dirty.clear();reset=update=true;inArea=false;}
        fullMessage=false;
    }
    private void remember(ServerPlayer p,BlockPos at){
        byte flag=arrival;
        if(flag==Trail.WALK&&p.onClimbable())flag=Trail.CLIMB;
        page.journal.add(at,flag);arrival=Trail.WALK;
    }
    private void warn(ServerPlayer p,String text){
        caution=text;warnUntil=p.tickCount+60;update=true;
    }
    private void cut(ServerPlayer p,Origin why){
        // A prolonged swim is one break. Even a single new foothold supersedes the
        // previous endpoint, otherwise a second short leap points at a stale gap.
        crossed.clear();
        if(arrival!=Trail.BREAK)arrival=switch(why){
            case MOVED -> Trail.BREAK;
            case WATER -> Trail.WATER;
            case JUMP -> Trail.LEAP;
            case FALL -> Trail.DROP;
            default -> Trail.UNKNOWN;
        };
        if(steps.isEmpty())return;
        faded=List.copyOf(steps);fadedDirty=true;
        steps.clear();back=false;origin=why;air=0;clear=false;
        update=true;
    }
    private boolean seen(ServerPlayer p,Vec3 eye,BlockPos q){
        var target=Vec3.atCenterOf(q);
        double h=p.level().getBlockState(q).is(BlockTags.STAIRS)?.58:.38;
        return p.level().clip(new ClipContext(eye,target.add(0,h,0),
            ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getType()==HitResult.Type.MISS;
    }
    private static boolean floorAt(Level w,BlockPos at){
        if(!loaded(w,at)||!w.getFluidState(at).isEmpty()||!w.getFluidState(at.above()).isEmpty()||solid(w,at.above()))return false;
        var shape=w.getBlockState(at).getCollisionShape(w,at);
        if(w.getBlockState(at).is(BlockTags.STAIRS))return !solid(w,at.above(2));
        return shape.isEmpty()?solid(w,at.below()):shape.max(Direction.Axis.Y)<=0.625;
    }
    private static BlockPos stairUnder(Level w,BlockPos foot){
        if(!loaded(w,foot))return null;
        var step=w.getBlockState(foot).getBlock() instanceof StairBlock?foot:foot.below();
        var state=w.getBlockState(step);
        if(!(state.getBlock() instanceof StairBlock)||state.getValue(StairBlock.HALF)!=Half.BOTTOM
            ||state.getValue(StairBlock.SHAPE)!=StairsShape.STRAIGHT||!state.getFluidState().isEmpty()
            ||solid(w,step.above())||solid(w,step.above(2)))return null;
        return step;
    }
    /** The same straight stair can be crossed in two ways. On the way up the
     * lower half and the top share X/Z. On descent the next landing can be at
     * the foot of the very same block. Keep the first observed crossing. */
    private boolean alreadyDrawn(Level w,BlockPos a,BlockPos b,Link candidate){
        var upper=a.getY()>b.getY()?a:b;
        var tread=stairUnder(w,upper);
        if(tread==null||!tread.above().equals(upper))return false;
        var half=band(tread);
        var base=half.relative(w.getBlockState(tread).getValue(StairBlock.FACING).getOpposite());
        if(candidate.from().equals(base))return map.links.contains(new Link(half,candidate.to()));
        if(candidate.from().equals(half))return map.links.contains(new Link(base,candidate.to()));
        return false;
    }
    /** A player stepping down may be airborne across one tread between server ticks.
     * Only consume an existing, recent and still intact stair sequence in reverse.
     * Never create a new footprint, link, or shortcut based on proximity alone. */
    private boolean retracedStairs(ServerPlayer p,BlockPos old,BlockPos at,int prior,int airborne){
        if(!back||prior<0||steps.size()-prior>6||airborne>11||!p.onGround())return false;
        int dx=old.getX()-at.getX(),dz=old.getZ()-at.getZ(),dy=old.getY()-at.getY();
        if(dy<1||dy>2||Math.abs(dx)+Math.abs(dz)!=2||dx*dz!=0)return false;
        var up=Direction.fromDelta(dx/2,0,dz/2);
        var w=p.level();
        if(!floorAt(w,at)||!floorAt(w,old))return false;
        var middle=at.relative(up);
        boolean visited=false;
        for(int i=prior;i<steps.size();i++){
            var q=steps.get(i);
            boolean between=q.getX()==middle.getX()&&q.getZ()==middle.getZ();
            if(!between&&!(q.getX()==at.getX()&&q.getZ()==at.getZ())&&!(q.getX()==old.getX()&&q.getZ()==old.getZ()))return false;
            if(i>prior){
                var prev=steps.get(i-1);
                int rise=q.getY()-prev.getY();
                int run=(q.getX()-prev.getX())*up.getStepX()+(q.getZ()-prev.getZ())*up.getStepZ();
                if(rise<0||rise>1||run<0||run>1)return false;
            }
            if(!floorAt(w,q))return false;
            var stair=stairUnder(w,q);
            if(stair==null){
                if(between||!w.getBlockState(q.below()).isCollisionShapeFullBlock(w,q.below()))return false;
            }else if(w.getBlockState(stair).getValue(StairBlock.FACING)!=up)return false;
            if(between)visited=true;
        }
        return visited;
    }
    private boolean nearEdge(Level w,BlockPos p,BlockPos at){
        if(Math.abs(p.getX()-at.getX())+Math.abs(p.getZ()-at.getZ())<=1)return true;
        for(int d=0;d<4;d++){
            var q=p.offset(DX[d],0,DZ[d]);var n=map.cells.get(band(q));
            if(n!=null&&(n&(WATER|DROP|LAVA))==0&&floorAt(w,q))return true;
        }
        return false;
    }
    private void put(BlockPos cell,int v){
        if(map.cells.size()>=CAP&&!map.cells.containsKey(cell))return;
        if(map.cells.isEmpty())page.plans.put(map.id,map);
        if(!Objects.equals(map.cells.put(cell,v),v))dirty.add(cell);
    }
    /** Blocks at the foot and head must be open. A ray must reach the visible side of every cell. */
    private void sample(ServerPlayer p,boolean full){
        var w=p.serverLevel();var at=p.blockPosition();var eye=p.getEyePosition();
        int band=floor(at.getY());
        for(int i=0;i<CIRCLE.length;i++){
            // Keep the near field fresh. Split distant observations over adjacent passes.
            if(!full&&i>28&&(i&1)!=scanPart)continue;
            int[] d=CIRCLE[i];var candidate=at.offset(d[0],0,d[1]);
            if(!loaded(w,candidate))continue;
            BlockPos foot=null;int flag=0;
            for(int dy:LEVELS){
                var q=candidate.offset(0,dy,0);
                if(floor(q.getY())==band&&floorAt(w,q)&&seen(p,eye,q)){
                    foot=q;
                    if(solid(w,q)||w.getBlockState(q.below()).is(BlockTags.STAIRS))flag=STEP;
                    break;
                }
            }
            if(foot==null){
                if(!seen(p,eye,candidate))continue;
                var fluid=w.getFluidState(candidate);
                if(fluid.is(FluidTags.WATER)||w.getFluidState(candidate.below()).is(FluidTags.WATER))flag=WATER;
                else if(fluid.is(FluidTags.LAVA)||w.getFluidState(candidate.below()).is(FluidTags.LAVA))flag=LAVA;
                else if(p.onClimbable()&&candidate.equals(at))flag=STEP;
                else if(!solid(w,candidate)&&!solid(w,candidate.above())&&!solid(w,candidate.below())
                    &&!solid(w,candidate.below(2))&&nearEdge(w,candidate,at))flag=DROP;
                else continue;
                foot=candidate;
            }
            int detail=0;
            boolean dry=(flag&(WATER|DROP|LAVA))==0;
            if(dry){
                var face=solid(w,foot)?foot:foot.below();
                var block=w.getBlockState(face);
                if(block.getBlock() instanceof StairBlock){
                    var direction=block.getValue(StairBlock.FACING);
                    for(int j=0;j<4;j++)if(DX[j]==direction.getStepX()&&DZ[j]==direction.getStepZ())detail=(j+1)<<4;
                }else if(w.getBlockState(foot).is(BlockTags.CLIMBABLE))detail=LADDER<<4;
                else if(block.is(BlockTags.PLANKS)||block.is(BlockTags.WOODEN_SLABS))detail=TIMBER<<4;
                else if(w.canSeeSky(foot))detail=COURT<<4;
                else if(masonry(w,face))detail=PAVING<<4;
            }
            int ink=flag;
            for(int j=0;j<4;j++){
                var near=foot.offset(DX[j],0,DZ[j]);
                if(!loaded(w,near))continue;
                var candidateDoor=w.getBlockState(near);
                if(candidateDoor.is(BlockTags.DOORS)||candidateDoor.getBlock() instanceof net.minecraft.world.level.block.FenceGateBlock){
                    var face=w.clip(new ClipContext(eye,Vec3.atCenterOf(near),ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
                    if(face.getType()==HitResult.Type.MISS||face.getBlockPos().equals(near))detail|=1<<j;
                }
                if(!solid(w,near)&&!solid(w,near.above())){
                    if(flag==0&&(floorAt(w,near.below())||floorAt(w,near.above())))ink|=STEP;
                    continue;
                }
                boolean pass=false;
                for(int dy:LEVELS){
                    var q=near.offset(0,dy,0);
                    if(floorAt(w,q)&&seen(p,eye,q)){pass=true;break;}
                }
                if(!pass)ink|=1<<j;
                else if(flag==0)ink|=STEP;
            }
            if(flag!=DROP&&flag!=LAVA&&flag!=WATER&&!solid(w,foot))page.streets.ground(w,foot);
            put(band(foot),ink);
            if(map.feature(band(foot),detail))dirty.add(band(foot));
            if((ink&(WATER|LAVA|DROP))==0&&map.measured(foot))dirty.add(band(foot));
        }
        scanPart^=1;lastScanAt=at;lastScan=p.tickCount;
    }
    /** Walking is a direct observation, even if a jump lands between the staggered ray passes. */
    private void record(BlockPos foot){
        if(!inscribing||map==null)return;
        var c=band(foot);
        int was=map.cells.getOrDefault(c,0);
        if(!map.cells.containsKey(c)||(was&(WATER|LAVA|DROP))!=0)put(c,was&15);
        if(map.measured(foot))dirty.add(c);
    }
    /** A burst of accepted moves can cross several treads between PlayerTick events.
     * Only observe the feet here. The sweep, cave transitions and sending stay on tick. */
    boolean follows(ServerPlayer p){
        if(previous==null||previous.equals(p.position())||previous.distanceToSqr(p.position())>16)return false;
        if(movementTick!=p.tickCount){movementTick=p.tickCount;movements=0;}
        return ++movements<=24;
    }
    void walked(ServerPlayer p){foot(p,p.position(),p.blockPosition());}
    /** At the lip of a tread the player centre may already be over empty space.
     * Minecraft has already resolved the block under the player's feet. Use its X/Z
     * only for real contacts, keeping the measured height (including half steps). */
    private static BlockPos grounded(ServerPlayer p,BlockPos at){
        if(!p.onGround()||p.onClimbable())return at;
        var support=p.mainSupportingBlockPos.orElse(null);
        if(support==null||support.getX()==at.getX()&&support.getZ()==at.getZ()
            ||support.getY()>at.getY()||support.getY()<at.getY()-1||!loaded(p.level(),support))return at;
        var feet=p.getBoundingBox();
        if(feet.minX>=support.getX()+1||feet.maxX<=support.getX()
            ||feet.minZ>=support.getZ()+1||feet.maxZ<=support.getZ())return at;
        var contact=new BlockPos(support.getX(),at.getY(),support.getZ());
        if(!floorAt(p.level(),contact))return at;
        if(p.level().getBlockState(support).is(BlockTags.STAIRS)||!floorAt(p.level(),at))return contact;
        return at;
    }
    /** Ground can still be reported for one movement packet after the centre
     * has passed the lip of a full block. AABB support may arrive a packet later.
     * Do not push a hovering footprint onto the stack. Observe that column as
     * part of the jump so the lower tread must pass the usual support checks. */
    private static boolean overLip(Level w,BlockPos at){
        return !loaded(w,at)||(!solid(w,at)&&!solid(w,at.below()));
    }
    private static boolean sameColumn(BlockPos a,BlockPos b){
        return a.getX()==b.getX()&&a.getZ()==b.getZ();
    }
    private static boolean adjacent(BlockPos a,BlockPos b){
        return Math.abs(a.getX()-b.getX())<=1&&Math.abs(a.getZ()-b.getZ())<=1
            &&Math.abs(a.getY()-b.getY())<=1;
    }
    private void observeJump(ServerPlayer p,BlockPos at){
        if(steps.isEmpty())return;
        if(lastAirTick!=p.tickCount){
            lastAirTick=p.tickCount;
            if(++air>20){cut(p,Origin.FALL);return;}
        }
        var last=crossed.isEmpty()?steps.getLast():crossed.getLast();
        if(sameColumn(last,at))return;
        if(crossed.size()>=10){cut(p,Origin.FALL);return;}
        crossed.add(at);
    }
    /** Walk back across a running jump only when every crossed column has
     * visible, dry support with normal step height. Validate before committing
     * any part of the jump. No path search or interpolation across missing data. */
    private boolean supportedJump(ServerPlayer p,BlockPos landing){
        var w=p.level();
        var last=steps.getLast();
        if(!floorAt(w,last)||!floorAt(w,landing))return false;
        var path=new ArrayList<BlockPos>();
        for(var above:crossed){
            if(sameColumn(above,last))continue;
            BlockPos support=null;
            for(int down=0;down<=3;down++){
                var trial=above.below(down);
                if(!loaded(w,trial))return false;
                if(floorAt(w,trial)){
                    if(adjacent(last,trial)&&seen(p,p.getEyePosition(),trial))support=trial;
                    break;
                }
                if(solid(w,trial)||!w.getFluidState(trial).isEmpty())break;
            }
            if(support==null)return false;
            path.add(support);
            last=support;
        }
        if(!adjacent(last,landing))return false;
        for(var point:path)append(p,point,false);
        append(p,landing,false);
        return true;
    }
    private void append(ServerPlayer p,BlockPos at,boolean retraced){
        var old=steps.getLast();
        if(old.equals(at))return;
        remember(p,at);record(at);
        int previousIndex=steps.lastIndexOf(at);
        if(previousIndex>=0)steps.subList(previousIndex+1,steps.size()).clear();
        else{
            steps.add(at);
            if(back){stopReturn();warn(p,"Сошёл со следа · возврат остановлен");}
            if(steps.size()>TRAIL){
                steps.remove(0);
                if(origin!=Origin.LIMIT){
                    origin=Origin.LIMIT;
                    faded=List.of();fadedDirty=true;
                    warn(p,"Показан последний отрезок");
                }
            }
        }
        var a=band(old);
        var b=band(at);
        if(inscribing&&map!=null&&!retraced&&a.getY()!=b.getY()&&map.cells.containsKey(a)&&map.cells.containsKey(b)&&map.links.size()<LINKS){
            var link=a.getY()<b.getY()?new Link(a,b):new Link(b,a);
            if(link.valid()&&!alreadyDrawn(p.level(),old,at,link)&&map.links.add(link)){
                dirty.add(b);
            }
        }
        if(back&&steps.size()<2){
            stopReturn();
            warn(p,origin.gap()?"Дальше проверь путь сам":"Начало следа");

        }
        update=true;
    }
    private void land(ServerPlayer p,BlockPos at){
        if(steps.isEmpty()){
            steps.add(at);remember(p,at);record(at);update=true;return;
        }
        var old=steps.getLast();
        if(at.equals(old))return;
        if(air<=3&&adjacent(old,at)&&crossed.size()<=1){append(p,at,false);return;}
        if(retracedStairs(p,old,at,steps.lastIndexOf(at),air)){
            append(p,at,true);
            return;
        }
        if(supportedJump(p,at))return;
        cut(p,old.getY()-at.getY()>1?Origin.FALL:Origin.JUMP);
        steps.add(at);remember(p,at);record(at);
    }
    private void foot(ServerPlayer p,Vec3 pos,BlockPos at){
        at=grounded(p,at);
        boolean moved=previous!=null&&previous.distanceToSqr(pos)>4.84;
        if(moved||previous==null&&page.journal.last()!=null&&!at.equals(page.journal.last()))cut(p,Origin.MOVED);
        previous=pos;
        if(p.isSwimming()||p.isInWater()||p.isInLava()||p.getAbilities().flying||p.isPassenger()){
            cut(p,p.isInWater()?Origin.WATER:Origin.SUPPORT);
            remember(p,at);
            arrival=p.isInWater()?Trail.WATER:Trail.UNKNOWN;
        }else if(!p.onClimbable()&&(!p.onGround()||overLip(p.level(),at))){
            observeJump(p,at);
        }else{
            land(p,at);
            crossed.clear();
            air=0;
        }
    }
    void tick(ServerPlayer p,boolean opening){
        detect(p,opening);
        if(!caution.isEmpty()&&p.tickCount>=warnUntil){caution="";update=true;}
        var pos=p.position();var at=p.blockPosition();
        boolean surveying=active()&&(manual||daylight<10);
        if(surveying&&(!inArea||map==null&&!fullMessage||lastScanAt!=null&&lastScanAt.distSqr(at)>32*32)){
            var before=map;
            start(p,false);
            if(map!=null&&map!=before&&page.journal.last()!=null&&page.journal.last().distSqr(at)<16
                &&(before!=null||map.cells.isEmpty()||!map.cells.containsKey(band(page.journal.last()))))
                page.journal.entrance();
        }
        if(surveying&&map!=null&&map.cells.size()>=CAP-200&&!map.cells.containsKey(band(at)))start(p,true);
        inArea=surveying;
        inscribing=surveying&&map!=null;
        foot(p,pos,at);
        if(!inscribing)return;
        // A newly reached band needs visible surroundings in the same frame as the
        // footprint. Do not spend a normal scan interval displaying just the landing.
        boolean landed=p.onClimbable()||p.isInWater()||p.onGround()&&!overLip(p.level(),at);
        boolean newBand=lastScanAt==null||floor(at.getY())!=floor(lastScanAt.getY());
        if((landed||opening&&steps.isEmpty())&&
            (opening||newBand||p.tickCount-lastScan>=18||!at.equals(lastScanAt)&&p.tickCount-lastScan>=4))
            sample(p,opening||lastScanAt==null);
        if(map.entrance==null&&landed&&map.cells.containsKey(band(at))){
            map.entrance=band(at);dirty.add(map.entrance);
        }
        if(back&&steps.size()>1){
            var next=steps.get(steps.size()-2);
            boolean valid=loaded(p.level(),next)&&at.distSqr(next)<=4&&seen(p,p.getEyePosition(),next)
                &&(floorAt(p.level(),next)||p.level().getBlockState(next).is(BlockTags.CLIMBABLE));
            if(clear!=valid){clear=valid;update=true;}
        }
    }
    /** Motion while a different book is active was not observed. Reacquire from the next footprint. */
    void interrupt(){
        previous=null;air=0;crossed.clear();
        stopReturn();
    }
    void stopReturn(){
        if(back||clear){back=false;clear=false;update=true;}
    }
    void toggle(){
        Transfers.check(steps.size()>=2,"Нужны хотя бы два шага");
        back=!back;update=true;clear=false;
        if(back)caution="";
    }
    boolean changed(){return update||!dirty.isEmpty();}
    CompoundTag send(boolean full){
        var t=new CompoundTag();t.putBoolean("auto",automatic);t.putBoolean("manual",manual);
        t.putBoolean("back",back);t.putBoolean("clear",clear);t.putBoolean("cut",origin.gap());
        if(origin!=Origin.START)t.putString("origin",origin.name());
        if(map!=null&&!map.cells.isEmpty())t.putUUID("saved",map.id);
        t.putString("warn",map!=null&&map.cells.size()>=CAP?"Продолжение на следующей странице":caution);
        t.putBoolean("reset",reset||full);
        boolean initial=reset||full;
        if(map!=null&&(initial||!dirty.isEmpty())){
            t.put("map",initial?map.tag():map.patch(dirty,sentLinks));
            sentLinks=map.links.size();
        }
        // Packets for one lease are ordered. Reuse the common prefix, including the sliding 768-step window.
        if(fadedDirty||initial&&!faded.isEmpty()){
            t.putLongArray("faded",faded.stream().mapToLong(BlockPos::asLong).toArray());fadedDirty=false;
        }
        if(initial||update&&!steps.equals(sent)){
            int drop=0,keep=0;
            if(!initial&&!sent.isEmpty()&&!steps.isEmpty()){
                drop=Math.max(0,sent.indexOf(steps.getFirst()));
                while(keep<steps.size()&&drop+keep<sent.size()&&steps.get(keep).equals(sent.get(drop+keep)))keep++;
            }
            if(drop>0)t.putInt("drop",drop);
            if(keep>0)t.putInt("keep",keep);
            var tail=new long[steps.size()-keep];
            for(int i=keep;i<steps.size();i++)tail[i-keep]=steps.get(i).asLong();
            t.putLongArray("steps",tail);sent=List.copyOf(steps);
        }
        reset=false;update=false;dirty.clear();return t;
    }
}
