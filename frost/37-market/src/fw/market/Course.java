package fw.market;

import java.io.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.phys.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;

/** Centre line in surveyed world coordinates. Distances are measured along the path,
 * headings are in the same convention as the model (vehicle nose points towards -Z). */
final class Course {
    record Point(double x,double y,double z,double yaw,double grade) {
        Point(double x,double y,double z,double yaw){this(x,y,z,yaw,Double.NaN);}
        boolean profiled(){return Double.isFinite(grade);}
        // Height of the design plane under an individual wheel or cell centre.
        double height(double px,double pz){
            if(!profiled())return y;
            double a=Math.toRadians(yaw);
            return y-grade*((px-x)*Math.sin(a)+(pz-z)*Math.cos(a));
        }
        Vec3 pos(){return new Vec3(x,y,z);}
        Vec3 local(double side,double rear){
            return pos().add(new Vec3(side,0,rear).yRot((float)Math.toRadians(yaw)));
        }
        Parking.Site stop(){
            return new Parking.Site(BlockPos.containing(pos()),Math.floorMod((int)Math.round(yaw/90),4));
        }
    }
    private final double[] distances,heading,cornerSpeed2,grade;
    final boolean profiled;
    private final Point[] points;
    final double length,second;
    final List<Parking.Site> stops;
    private Course(List<Double> dist,List<Point> road,int middle)throws IOException{
        distances=dist.stream().mapToDouble(Double::doubleValue).toArray();
        points=road.toArray(Point[]::new);
        if(middle<1||road.size()<30||dist.size()!=road.size())throw new IOException("Incomplete survey");
        length=dist.getLast();second=dist.get(middle);
        if(dist.getFirst()!=0||second<10||length-second<10||road.getFirst().pos().distanceTo(road.getLast().pos())>.02)
            throw new IOException("Open road survey");
        for(int i=1;i<points.length;i++){
            double step=distances[i]-distances[i-1];
            if(!(step>0&&step<=1.05)||Math.abs(points[i].pos().distanceTo(points[i-1].pos())-step)>.07)
                throw new IOException("Invalid step "+i);
        }
        stops=List.of(road.getFirst().stop(),road.get(middle).stop());
        heading=Arrays.stream(points).mapToDouble(Point::yaw).toArray();
        cornerSpeed2=new double[points.length];
        // Straight legacy surveys retain their original clearance test, including
        // the ice crossing. A graded road records tyre height along the centre.
        profiled=road.stream().anyMatch(p->Math.abs(p.y-points[0].y)>.0001);
        grade=new double[points.length];
        if(profiled)for(int i=1;i<points.length-1;i++){
            int left=i-1,right=i+1;
            while(left>0&&distances[i]-distances[left]<.22)left--;
            while(right<points.length-1&&distances[right]-distances[i]<.22)right++;
            grade[i]=(points[right].y-points[left].y)/(distances[right]-distances[left]);
        }
        planCorners(middle);
    }
    // At some joins the survey changes curvature in a single 20 cm sample.
    // Keep every centre point and both docks fixed. Even at the sharpest join
    // the filtered heading moves a corner by at most 6 cm, inside MARGIN.
    private void planCorners(int middle){
        int last=points.length-1;
        for(int pass=0;pass<4;pass++){
            var old=heading.clone();
            for(int i=1;i<last;i++){
                if(i==middle)continue;
                double yaw=points[i].yaw;
                // The bypass fork can be less than a centimetre from the previous knot.
                double t=(distances[i]-distances[i-1])/(distances[i+1]-distances[i-1]);
                double tangent=Mth.lerp(t,Mth.wrapDegrees(old[i-1]-yaw),Mth.wrapDegrees(old[i+1]-yaw));
                double delta=(tangent+old[i]-yaw)*.5;
                heading[i]=yaw+Math.clamp(delta,-1.2,1.2);
            }
        }
        for(int i=0;i<=last;i++){
            double bend=Math.abs(steer(distances[i]));
            double limit=profiled?Math.clamp(.626-.014*bend-.30*Math.abs(grade[i]),.146,.606):
                Math.clamp(.29-.0045*bend,.125,.29);
            cornerSpeed2[i]=limit*limit;
        }
        // v² changes by 2*a*distance. Work back from every bend and forward
        // from its exit so the driver eases off before it and reopens gradually.
        for(int i=last-1;i>=0;i--)
            cornerSpeed2[i]=Math.min(cornerSpeed2[i],cornerSpeed2[i+1]+(profiled?.024:.010)*(distances[i+1]-distances[i]));
        for(int i=1;i<=last;i++)
            cornerSpeed2[i]=Math.min(cornerSpeed2[i],cornerSpeed2[i-1]+(profiled?.019:.010)*(distances[i]-distances[i-1]));
        for(int pass=0;pass<4;pass++){
            var old=cornerSpeed2.clone();
            for(int i=1;i<last;i++)cornerSpeed2[i]=(old[i-1]+2*old[i]+old[i+1])*.25;
        }
    }
    double cornerSpeed(double s){
        s=Math.clamp(s,0,length);
        int i=Arrays.binarySearch(distances,s);
        if(i>=0)return Math.sqrt(cornerSpeed2[i]);
        i=-i-1;
        double t=(s-distances[i-1])/(distances[i]-distances[i-1]);
        return Math.sqrt(Mth.lerp(t,cornerSpeed2[i-1],cornerSpeed2[i]));
    }
    // A compact, surveyed-height loop for a new map. Straight approaches and a
    // six-block turning radius give room for pedestrians at both tailgates.
    static Course circuit()throws IOException {
        var road=new ArrayList<Point>();var dist=new ArrayList<Double>();
        for(int half=0;half<2;half++){
            double x=half*12+.5,z=.5;
            int sign=half==0?1:-1;
            for(int i=0;i<40;i++)road.add(new Point(x,0,z-sign*i*.2,-half*180));
            for(int i=0;i<100;i++){
                double a=Math.PI*i/100;
                road.add(new Point(x+sign*6*(1-Math.cos(a)),0,z-sign*(8+6*Math.sin(a)),-half*180-Math.toDegrees(a)));
            }
            for(int i=0;i<40;i++)road.add(new Point(x+sign*12,0,z+sign*(-8+.2*i),-(half+1)*180));
        }
        road.add(new Point(.5,0,.5,-360));
        dist.add(0D);
        for(int i=1;i<road.size();i++)dist.add(dist.getLast()+road.get(i).pos().distanceTo(road.get(i-1).pos()));
        return new Course(dist,road,180);
    }
    Course place(SiteFrame frame)throws IOException{
        var road=new ArrayList<Point>(points.length);
        var origin=BlockPos.containing(points[0].pos());
        for(var p:points){
            var v=frame.local(p.x-origin.getX(),p.y-origin.getY(),p.z-origin.getZ());
            road.add(new Point(v.x,v.y,v.z,p.yaw-frame.degrees()));
        }
        return new Course(Arrays.stream(distances).boxed().toList(),road,Arrays.binarySearch(distances,second));
    }
    SitePlan.Box box(){
        var v=BlockPos.containing(points[0].pos());
        var b=SitePlan.Box.between(v,v);
        for(int i=1;i<points.length;i++)b=b.include(BlockPos.containing(points[i].pos()));
        return SitePlan.Box.between(b.low().offset(-4,-2,-4),b.high().offset(4,4,4));
    }
    List<Point> samples(){return List.of(points);}
    static Course editable(String data)throws IOException{
        if(data.length()>1_000_000)throw new IOException("Слишком большой файл маршрута");
        var road=new ArrayList<Point>();var dist=new ArrayList<Double>();int middle=-1;
        try{
            for(String raw:data.split("\\R")){
                if(raw.isBlank()||raw.strip().startsWith("#"))continue;
                double[] p=Arrays.stream(raw.strip().split(",")).mapToDouble(Double::parseDouble).toArray();
                if(p.length!=6||Arrays.stream(p).anyMatch(v->!Double.isFinite(v))||p[0]>1600||
                    Math.abs(p[1])>1024||Math.abs(p[3])>1024||Math.abs(p[2])>96||Math.abs(p[4])>3600||road.size()>12000)
                    throw new IOException("Проверь границы локального пути.");
                if(road.isEmpty()&&p[2]!=0||p[5]!=0&&p[2]!=Math.rint(p[2]))
                    throw new IOException("Первая остановка на нулевой высоте, вторая на целой отметке");
                if(p[5]==2){if(middle!=-1)throw new IOException("Больше двух остановок");middle=road.size();}
                if(p[5]!=0&&(p[5]!=1&&p[5]!=2||Math.abs(p[4]/90-Math.rint(p[4]/90))>.0001||
                    Math.abs(p[1]-Math.floor(p[1])-.5)>.0001||Math.abs(p[3]-Math.floor(p[3])-.5)>.0001))
                    throw new IOException("Стоянка по центру блока и вдоль оси");
                Point next=new Point(p[1],p[2],p[3],p[4]);
                if(!road.isEmpty()){
                    Point last=road.getLast();
                    var dir=next.pos().subtract(last.pos());
                    double heading=Math.toDegrees(Math.atan2(-dir.x,-dir.z));
                    if(Math.abs(dir.y)>dir.horizontalDistance()*.205+.00003)
                        throw new IOException("Слишком крутой подъём у "+p[0]+" м.");
                    if(Math.abs(Mth.wrapDegrees(last.yaw-next.yaw))>dir.length()*18+.5||
                        Math.abs(Mth.wrapDegrees(heading-last.yaw))>9)
                        throw new IOException("Резкий поворот или неверное направление у "+p[0]+" м.");
                }
                road.add(next);dist.add(p[0]);
            }
        }catch(NumberFormatException bad){throw new IOException("Ожидаются числовые точки CSV",bad);}
        if(road.isEmpty()||Math.abs(Mth.wrapDegrees(road.getFirst().yaw-road.getLast().yaw))>.1)
            throw new IOException("Проверь стык пути");
        return new Course(dist,road,middle);
    }
    String localFile(){
        var base=BlockPos.containing(points[0].pos());
        var buf=new StringBuilder("# metres,x,y,z,yaw,stop   1=home 2=second\n");
        for(int i=0;i<points.length;i++){
            Point p=points[i];
            buf.append(String.format(java.util.Locale.ROOT,"%.5f,%.5f,%.5f,%.5f,%.4f,%d%n",distances[i],
                p.x-base.getX(),p.y-base.getY(),p.z-base.getZ(),p.yaw,i==0?1:distances[i]==second?2:0));
        }
        return buf.toString();
    }
    static Course read(String file)throws IOException{
        var road=new ArrayList<Point>();var dist=new ArrayList<Double>();int middle=-1;
        try(var stream=Course.class.getResourceAsStream("/catalog/"+file+".csv")){
            if(stream==null)throw new IOException("Missing winter route");
            try(var r=new BufferedReader(new InputStreamReader(stream,java.nio.charset.StandardCharsets.UTF_8))){
                for(String s;(s=r.readLine())!=null;){
                    if(s.isBlank()||s.startsWith("#"))continue;
                    var a=Arrays.stream(s.strip().split(",")).mapToDouble(Double::parseDouble).toArray();
                    if(a.length!=6||Arrays.stream(a).anyMatch(v->!Double.isFinite(v)))throw new IOException("Bad survey");
                    if(a[5]==2)middle=road.size();
                    dist.add(a[0]);road.add(new Point(a[1],a[2],a[3],a[4]));
                }
            }
        }
        return new Course(dist,road,middle);
    }
    double start(int index){return index==0?0:second;}
    double end(int index){return index==0?second:length;}

    // On the outbound leg only this clearing is wide enough to pass a parked vehicle.
    // Measure the alternative's arc length so that speed, wheel rotation, braking and
    // reverse all use actual metres travelled, including the two changes of direction.
    static final double FORK=7,MERGE=25;
    private Vec3 shoulder(double s){
        double t=Math.clamp(Math.min((s-FORK)/9.9,(MERGE-s)/8.1),0,1);
        double offset=2.4*t*t*t*(10+t*(6*t-15));
        return at(s).local(offset,0);
    }
    Course bypass()throws IOException{
        if(second<=MERGE+2||at(16.9).pos().distanceToSqr(new Vec3(1776.08,64,-1212.66))>.01)return null;
        var dist=new ArrayList<Double>();
        var road=new ArrayList<Point>();
        for(int i=0;distances[i]<FORK;i++){
            dist.add(distances[i]);road.add(points[i]);
        }
        double metres=FORK;
        dist.add(metres);road.add(at(FORK));
        int samples=(int)Math.round((MERGE-FORK)*10);
        for(int i=1;i<=samples;i++){
            double s=FORK+i*.1;
            Vec3 p=shoulder(s),tangent=shoulder(s+.2).subtract(shoulder(s-.2));
            double yaw=Math.toDegrees(Math.atan2(-tangent.x,-tangent.z));
            Point next=i==samples?at(MERGE):new Point(p.x,p.y,p.z,yaw);
            metres+=road.getLast().pos().distanceTo(next.pos());
            dist.add(metres);road.add(next);
        }
        int middle=-1;
        for(int i=0;i<points.length;i++){
            if(distances[i]<=MERGE)continue;
            if(distances[i]==second)middle=road.size();
            dist.add(distances[i]+(metres-MERGE));road.add(points[i]);
        }
        return new Course(dist,road,middle);
    }
    // At full lock the outside rear corner swings past the closed passenger door.
    // Reserve room for it before choosing where somebody will step out.
    boolean passesClear(int stop,AABB standing){
        AABB margin=standing.inflate(.18);
        for(int i=0;i<points.length;i++){
            if(distances[i]<start(stop)||distances[i]>end(stop))continue;
            if(points[i].pos().distanceToSqr(margin.getCenter())<25&&new Hull(at(distances[i])).touches(margin))return false;
        }
        return true;
    }
    Point at(double s){
        s=Math.clamp(s,0,length);
        int i=Arrays.binarySearch(distances,s);
        if(i>=0){
            var p=points[i];
            return new Point(p.x,p.y,p.z,heading[i],profiled?grade[i]:Double.NaN);
        }
        i=-i-1;
        var a=points[i-1];var b=points[i];
        double t=(s-distances[i-1])/(distances[i]-distances[i-1]);
        return new Point(Mth.lerp(t,a.x,b.x),Mth.lerp(t,a.y,b.y),Mth.lerp(t,a.z,b.z),
            heading[i-1]+Mth.wrapDegrees(heading[i]-heading[i-1])*t,
            profiled?Mth.lerp(t,grade[i-1],grade[i]):Double.NaN);
    }
    double steer(double s){
        double lo=Math.max(0,s-.85),hi=Math.min(length,s+.85);
        double curvature=Math.toRadians(Mth.wrapDegrees(at(hi).yaw-at(lo).yaw))/(hi-lo);
        return Math.clamp(Math.toDegrees(Math.atan(2.832*curvature)),-40,40);
    }

    /** Separating axes for an oriented car rectangle vs a world-aligned voxel or actor box.
     * Axis-aligned bounds alone falsely block a path through trees on every bend. */
    static final class Hull {
        final double cos,sin,ac,as,x,z,dx,dz;
        final double halfWidth,halfLength;
        final AABB bounds;
        Hull(Point p){this(p,0);}
        Hull(Point p,double margin){
            halfWidth=1.025+margin;halfLength=2.55+margin;
            double a=Math.toRadians(p.yaw);
            cos=Math.cos(a);sin=Math.sin(a);ac=Math.abs(cos);as=Math.abs(sin);
            x=p.x+.15*sin;z=p.z+.15*cos;
            dx=halfWidth*ac+halfLength*as;dz=halfLength*ac+halfWidth*as;
            double lift=p.profiled()?.16+Math.abs(p.grade)*3.25:0;
            bounds=new AABB(x-dx,p.y+.01-lift,z-dz,x+dx,p.y+2.10+lift,z+dz);
        }
        boolean touches(AABB box){
            if(!bounds.intersects(box))return false;
            double u=(box.maxX+box.minX)*.5-x,v=(box.maxZ+box.minZ)*.5-z;
            double w=box.getXsize()*.5,d=box.getZsize()*.5;
            return Math.abs(u*cos-v*sin)<halfWidth+ac*w+as*d &&
                Math.abs(u*sin+v*cos)<halfLength+as*w+ac*d;
        }
    }
    static boolean blocksPerson(Point p,AABB body){
        return Gelik.blocks(p,body)||new Hull(p).touches(body);
    }
    static boolean loaded(ServerLevel w,Point p){
        var b=BlockPos.containing(p.pos());
        return w.hasChunksAt(b.offset(-4,0,-4),b.offset(4,0,4));
    }
    enum Risk { CLEAR, UNLOADED, PERSON, OBJECT }
    private static final double MARGIN=.10;
    static Scan survey(ServerLevel world){return new Scan(world,null,false);}
    static Risk safety(ServerLevel w,Point p,Foma f,boolean living){
        return new Scan(w,f,living).test(p,0);
    }

    /** One read-only segment of one server tick. The driver looks ahead, then checks
     * the actual movement in 10 cm steps. Reuse broad phase candidates, never a
     * "clear" result. Discard before anyone can move or place a block. */
    static final class Scan {
        private final ServerLevel world;
        private final Foma driver;
        private final boolean living;
        private AABB area;
        private List<Entity> actors=List.of();
        private final List<AABB> blocks=new ArrayList<>();
        private final BlockPos[] support=new BlockPos[4];
        Scan(ServerLevel w,Foma f){this(w,f,true);}
        private Scan(ServerLevel w,Foma f,boolean living){
            world=w;driver=f;this.living=living;
        }
        private void collect(AABB box){
            // Do not widen a query across the edge of loaded terrain.
            area=box.inflate(1.65,.45,1.65);
            if(!world.hasChunksAt(BlockPos.containing(area.minX,area.minY,area.minZ),
                    BlockPos.containing(area.maxX,area.maxY,area.maxZ)))area=box;
            if(living){
                var cabin=Gelik.cabin(driver);
                actors=world.getEntities(driver,area.inflate(.08),e->!e.isSpectator()&&!(e instanceof Gelik)&&
                    (cabin==null||e.getVehicle()!=cabin)&&(e instanceof LivingEntity||e.isVehicle()||
                      e.canBeCollidedWith()||e instanceof Boat||e instanceof AbstractMinecart));
            }
            blocks.clear();
            for(var shape:world.getBlockCollisions(driver,area))
                blocks.addAll(shape.toAabbs());
        }
        private static final double STEP=.395;
        private final double[] heights=new double[4];

        private static boolean lowerSlab(BlockState state){
            return state.getBlock() instanceof SlabBlock&&state.getValue(SlabBlock.TYPE)==SlabType.BOTTOM;
        }
        // The grade was sampled at cell centres. Half-block tread quantisation
        // contributes <= .25 m, the wheelbase and vertical curves the remainder.
        // A missing slab, a full block across the track or water is a real stop.
        private boolean wheel(Point p,int i){
            var v=p.local(i<2?-.815:.815,(i&1)==0?-1.42:1.42);
            int x=Mth.floor(v.x),z=Mth.floor(v.z);
            double y=p.height(x+.5,z+.5);
            BlockPos foot=new BlockPos(x,Mth.floor(y+STEP),z);
            if(foot.equals(support[i]))return Math.abs(heights[i]-y)<=STEP;
            BlockPos base=foot.below();
            var ground=world.getBlockState(base);
            var upper=world.getBlockState(foot);
            if(!ground.getFluidState().isEmpty()||!upper.getFluidState().isEmpty()||
                ground.is(Blocks.ICE)||ground.is(Blocks.PACKED_ICE)||ground.is(Blocks.BLUE_ICE)||
                ground.is(Blocks.FROSTED_ICE)||ground.is(Blocks.MAGMA_BLOCK)||ground.is(Blocks.POWDER_SNOW)||
                ground.hasBlockEntity()||upper.hasBlockEntity())return false;
            double at=foot.getY();
            if(lowerSlab(ground))at-=.5;
            else if(!ground.isFaceSturdy(world,base,Direction.UP))return false;
            else if(lowerSlab(upper))at+=.5;
            if(Math.abs(y-at)>STEP)return false;
            support[i]=foot;heights[i]=at;
            return true;
        }
        private Risk profiled(Point p,Hull hull){
            // Road furniture and obstacles are tested against the tilted chassis
            // rather than an axis-aligned step over every uphill voxel.
            for(var obstacle:blocks){
                if(!hull.touches(obstacle))continue;
                double x=(obstacle.minX+obstacle.maxX)*.5,z=(obstacle.minZ+obstacle.maxZ)*.5;
                double y=p.height(x,z);
                if(obstacle.maxY>y+STEP&&obstacle.minY<y+2.10)return Risk.OBJECT;
            }
            for(int i=0;i<4;i++)if(!wheel(p,i))return Risk.OBJECT;
            return Risk.CLEAR;
        }
        // The server can simulate a section before a passenger has been sent it.
        // Match ChunkMap.isChunkTracked: crossing into a pending chunk unpairs
        // the driver or one piece of the car even though the seat is still held.
        // Reuse a positive result only within this sweep, on this game tick.
        private int sentMinX,sentMaxX=-1,sentMinZ,sentMaxZ=-1;
        private boolean sent(Point p){
            if(driver==null)return true;
            var car=Gelik.cabin(driver);
            if(car==null||!car.isVehicle())return true;
            // All eight tracked origins, including the tailgate pivot, are
            // within 2.44 m. Include a small margin for steering and float poses.
            int minX=Mth.floor(p.x-2.6)>>4,maxX=Mth.floor(p.x+2.6)>>4;
            int minZ=Mth.floor(p.z-2.6)>>4,maxZ=Mth.floor(p.z+2.6)>>4;
            if(sentMinX<=minX&&maxX<=sentMaxX&&sentMinZ<=minZ&&maxZ<=sentMaxZ)return true;
            for(var rider:car.getPassengers()){
                if(!(rider instanceof ServerPlayer player)||player.hasDisconnected())continue;
                var view=player.getChunkTrackingView();
                var sender=player.connection.chunkSender;
                // The renderer also needs the neighbouring columns for light
                // and face culling. A lone delivered chunk can keep a passenger
                // mounted while the windshield and even the car render as sky.
                // Include one more visible strip beyond the glass. Never request
                // tickets or require columns outside the rider's tracking view.
                for(int x=minX-2;x<=maxX+2;x++)for(int z=minZ-2;z<=maxZ+2;z++){
                    if(!view.contains(x,z)){
                        if(x>=minX&&x<=maxX&&z>=minZ&&z<=maxZ)return false;
                        continue;
                    }
                    if(sender.isPending(ChunkPos.asLong(x,z)))return false;
                    if(x>=minX-1&&x<=maxX+1&&z>=minZ-1&&z<=maxZ+1&&!world.hasChunk(x,z))return false;
                }
            }
            sentMinX=minX;sentMaxX=maxX;sentMinZ=minZ;sentMaxZ=maxZ;
            return true;
        }
        Risk clearance(Point p){return sent(p)?test(p,MARGIN):Risk.UNLOADED;}
        private Risk test(Point p,double margin){
            if(!loaded(world,p))return Risk.UNLOADED;
            Hull hull=new Hull(p,margin);
            var box=hull.bounds;
            if(!world.getWorldBorder().isWithinBounds(box))return Risk.OBJECT;
            if(area==null||box.minX<area.minX||box.maxX>area.maxX||box.minZ<area.minZ||
                box.maxZ>area.maxZ||box.minY<area.minY||box.maxY>area.maxY)collect(box);
            if(!actors.isEmpty()){
                boolean parked=false;
                var near=box.inflate(.08);
                for(var e:actors){
                    var bounds=e.getBoundingBox();
                    if(!near.intersects(bounds))continue;
                    // A spider at y + 2.01 stands ON the hard roof. The 10 cm
                    // clearance halo would otherwise stop both gears forever.
                    // Do not exempt people or anything below the actual roof.
                    if(driver!=null&&driver.travelling()&&e instanceof Mob&&bounds.minY>=p.y+2.00999&&
                        Gelik.aboveRoof(world,p,bounds))continue;
                    // Use the physical rotating section boxes with their 5 cm
                    // margin and the normal hull (already wider than the body).
                    // Piling terrain and wildlife clearance on top of both made
                    // the front corner clip the queue at a perfectly safe bell.
                    if(e instanceof net.minecraft.world.entity.player.Player){
                        if(blocksPerson(p,bounds))return Risk.PERSON;
                        continue;
                    }
                    if(!hull.touches(bounds.inflate(.06)))continue;
                    if(e instanceof LivingEntity||e.isVehicle()||e.getDeltaMovement().horizontalDistanceSqr()>.0004)
                        return Risk.PERSON;
                    parked=true;
                }
                if(parked)return Risk.OBJECT;
            }
            if(p.profiled())return profiled(p,hull);
            for(var obstacle:blocks)if(hull.touches(obstacle))return Risk.OBJECT;
            for(int i=0;i<4;i++){
                var foot=BlockPos.containing(p.local(i<2?-.815:.815,(i&1)==0?-1.42:1.42));
                if(foot.equals(support[i]))continue;
                var base=foot.below();
                var state=world.getBlockState(base);
                if(!state.isFaceSturdy(world,base,Direction.UP)||!state.getFluidState().isEmpty()||
                    !world.getBlockState(foot).getFluidState().isEmpty())return Risk.OBJECT;
                support[i]=foot;
            }
            return Risk.CLEAR;
        }
    }

    // Bound the swept corners between successive tests. On either lane, 5 cm of centre
    // travel and the corresponding rotation move a corner by less than 10 cm.
    Risk sweep(ServerLevel w,Foma f,double from,double to){
        return sweep(new Scan(w,f),from,to);
    }
    Risk sweep(Scan scan,double from,double to){
        int n=Math.max(1,(int)Math.ceil(Math.abs(to-from)/.10));
        for(int i=0;i<n;i++){
            var risk=scan.clearance(at(Mth.lerp((i+.5)/n,from,to)));
            if(risk!=Risk.CLEAR)return risk;
        }
        return scan.clearance(at(to));
    }
}
