package frostbases;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.animal.Fox;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.entity.vehicle.ChestBoat;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import static frostbases.PowerType.*;

/** Security optics. A bounded server-side RGB image, not a second player or a world export.
 * Rays traverse only cells intersected by the frustum, stop at the first opaque surface and
 * never query an absent chunk. No map, pose, block names, entity ids or depth leave the server. */
final class Optics {
    private static final int AIR=0, BLACK=0x101822;
    private static final double INF=1e7;
    private record Surface(int rgb,int kind,List<AABB> boxes) {}
    private record Figure(AABB bounds,int rgb,double c,double s) {}
    private static final Surface EMPTY=new Surface(AIR,0,null), NO_DATA=new Surface(BLACK,5,null);
    private final Station lens;
    private final ServerLevel w;
    private final Vec3 eye,look,right,up;
    private final double spread;
    private final int radius,side,ox,oy,oz;
    // Scratch is borrowed only during one synchronous exposure. Keep no
    // geometry, lighting, block references or camera pixels between shots.
    static final class Scratch {
        private Surface[] faces;
        private byte[] light;
        private boolean busy;

        private Scratch rent(int cells){
            if(busy)return new Scratch().rent(cells);
            if(faces==null || faces.length!=cells){
                faces=new Surface[cells];
                light=new byte[cells];
            }
            busy=true;
            return this;
        }
        private void clear(){
            Arrays.fill(faces,null);
            Arrays.fill(light,(byte)0);
            busy=false;
        }
    }
    private Surface[] map;
    private final BlockPos.MutableBlockPos pos=new BlockPos.MutableBlockPos();
    private final List<Figure> figures=new ArrayList<>();
    // At most a five-by-five square of columns, including conservative shape guards.
    private final byte[] coverage=new byte[49];
    private static final class Bin {final List<Figure> figures=new ArrayList<>(4);}
    private Bin[] bins;
    private int columns;
    private byte[] ambient;
    private final int lightFloor;
    private final boolean dusk;
    private final int sky;
    private int furthest;
    private boolean border;
    static float yaw(Station f){return f.type==PERISCOPE?(Math.clamp(f.angle,0,8)-4)*15f:0;}
    static float tilt(Station f){return (Math.clamp(f.pitch,0,4)-1)*12f;}
    Optics(Station f) {
        lens=f;w=f.level();radius=Rules.CAMERA_DISTANCE.get();
        side=2*radius+3;
        ox=f.at.getX()-radius-1;oy=f.at.getY()-radius-1;oz=f.at.getZ()-radius-1;
        double a=Math.toRadians(yaw(f)),b=Math.toRadians(tilt(f));
        Vec3 face=Sensors.front(f),across=new Vec3(-face.z,0,face.x);
        var flat=face.scale(Math.cos(a)).add(across.scale(Math.sin(a)));
        right=new Vec3(-flat.z,0,flat.x);
        look=new Vec3(flat.x*Math.cos(b),-Math.sin(b),flat.z*Math.cos(b));
        up=right.cross(look);
        eye=Vec3.atCenterOf(f.at).add(0,.085,0).add(face.scale(.08)).add(look.scale(.29));
        dusk=f.mode==1 && f.type==PERISCOPE;
        spread=f.mode==2?.48:f.type==LENS?.88:.81;
        sky=w.isDay()?0x90b9c9:0x111823;
        lightFloor=dusk?9:1;
    }
    private boolean available(int x,int z) {
        int cx=x>>4,cz=z>>4;
        int rx=cx-(lens.at.getX()>>4)+3, rz=cz-(lens.at.getZ()>>4)+3;
        if(rx<0 || rz<0 || rx>=7 || rz>=7)return false;
        int i=rx+7*rz;
        if(coverage[i]==0)
            coverage[i]=(byte)(w.shouldTickBlocksAt(ChunkPos.asLong(cx,cz)) &&
                w.getChunkSource().getChunkNow(cx,cz)!=null?1:2);
        return coverage[i]==1;
    }
    private Surface surface(int x,int y,int z) {
        int i=((y-oy)*side+z-oz)*side+x-ox;
        if(map[i]!=null)return map[i];
        if(!available(x,z) || w.isOutsideBuildHeight(y)){
            border=true;return map[i]=NO_DATA;
        }
        pos.set(x,y,z);
        if(lens.n.grid.veil(pos))return map[i]=new Surface(0xd0ece7,4,null);
        var state=w.getBlockState(pos);
        if(state.isAir() || pos.equals(lens.at))return map[i]=EMPTY;
        Block block=state.getBlock();
        if(block==Blocks.GLASS || block==Blocks.GLASS_PANE || block instanceof StainedGlassBlock ||
            block instanceof StainedGlassPaneBlock)return map[i]=EMPTY;
        // Never allow an attachment to request neighbours across an unloaded edge.
        boolean edge=((x&15)==0 && !available(x-1,z)) || ((x&15)==15 && !available(x+1,z)) ||
            ((z&15)==0 && !available(x,z-1)) || ((z&15)==15 && !available(x,z+1));
        if(edge){border=true;return map[i]=NO_DATA;}
        // In particular, do not outline a closed secret panel in the monitor.
        if((block instanceof GateBlock g && g.type==SECRET ||
             block instanceof GateLeaf && state.getValue(GateLeaf.KIND)==GateLeaf.PowerGate.SECRET) &&
                !GateBlock.open(state)){
            state=WallCover.appearance(state,w,pos);
            block=state.getBlock();
        }
        var shape=state.getShape(w,pos);
        if(shape.isEmpty() && state.getFluidState().isEmpty())return map[i]=EMPTY;
        int color=state.getMapColor(w,pos).col;
        int texture=1;
        if(block instanceof PowerBlock pb && pb.type!=SECRET) {
            texture=9;
            color=switch(state.getValue(Equipment.SERIES)) {
                case STANDARD -> 0x577482;case DESPICABLE -> 0xf3b12b;case PHINEAS -> 0x9162a7;};
        } else if (block instanceof LanternBlock || block instanceof TorchBlock || state.getLightEmission(w,pos)>8) {
            color=0xffd079;texture=4;
        } else if(state.is(net.minecraft.tags.BlockTags.PLANKS))texture=2;
        else if(state.is(net.minecraft.tags.BlockTags.LOGS))texture=6;
        else if(block instanceof LeavesBlock){texture=7;color=0x456748;}
        else if(block==Blocks.SNOW || block==Blocks.SNOW_BLOCK){color=0xc5d5df;texture=8;}
        else if(block==Blocks.BRICKS || block==Blocks.STONE_BRICKS || block==Blocks.MOSSY_STONE_BRICKS ||
            block==Blocks.DEEPSLATE_BRICKS || block==Blocks.POLISHED_BLACKSTONE_BRICKS)texture=10;
        else if(block instanceof DoorBlock || block instanceof TrapDoorBlock)texture=3;
        if(color==0)color=0x656771;
        int light=lux(x,y,z);
        double lum=texture==4?1.35:(.18+.82*(light/15d));
        if(texture!=4 && !state.canOcclude())lum+=.10;
        // Light is normally stored in the air cell next to an opaque block.
        int rgb=tone(color,lum);
        return map[i]=new Surface(rgb,texture,shape.isEmpty() || shape==net.minecraft.world.phys.shapes.Shapes.block()?null:shape.toAabbs());
    }
    private static int tone(int rgb,double amount) {
        return Math.min(255,(int)(((rgb>>16)&255)*amount))<<16 |
            Math.min(255,(int)(((rgb>>8)&255)*amount))<<8 | Math.min(255,(int)((rgb&255)*amount));
    }
    // All the cuboids in one pose reuse an eye-relative basis. Head and body
    // yaw are independent. No skin, team, held stack or name is ever queried.
    private final class Pose {
        final double cos,sin,dx,dy,dz,light;
        Pose(Entity entity,float yaw,double light){
            var box=entity.getBoundingBox();
            double a=Math.toRadians(yaw);
            cos=Math.cos(a);sin=Math.sin(a);
            double x=entity.getX()-eye.x,z=entity.getZ()-eye.z;
            dx=x*cos+z*sin;dz=z*cos-x*sin;dy=box.minY-eye.y;
            this.light=light;
        }
        void box(double x,double y,double z,double width,double height,double depth,int color){
            var b=new AABB(dx+x-width*.5,dy+y,dz+z-depth*.5,dx+x+width*.5,dy+y+height,dz+z+depth*.5);
            figures.add(new Figure(b,tone(color,light),cos,sin));
        }
    }
    private void model(LivingEntity e,boolean stand,double lum) {
        double h=e.getBoundingBox().getYsize();
        double scale=Math.min(1.25,h/1.53);
        var body=new Pose(e,e.yBodyRot,lum);
        var head=new Pose(e,e.getYHeadRot(),lum);
        boolean crouching=e.isCrouching();
        boolean helm=!e.getItemBySlot(EquipmentSlot.HEAD).isEmpty();
        boolean coat=!e.getItemBySlot(EquipmentSlot.CHEST).isEmpty();
        boolean bones=e instanceof net.minecraft.world.entity.monster.AbstractSkeleton;
        boolean husk=e instanceof net.minecraft.world.entity.monster.Zombie;
        double stride=Math.sin(e.tickCount*.57)*Math.min(.18,Math.hypot(e.getX()-e.xo,e.getZ()-e.zo));
        double lean=crouching?.14:0, legs=h*(crouching?.31:.37);
        int face=stand?0xb58a5c:bones?0xd4d3bb:husk?0x72965a:0xdfa684;
        int cloth=coat?0xa9bbc0:stand?0x967446:bones?0xbbbbaf:husk?0x328c84:0xb64c36;
        int pants=stand?0x785339:bones?0xb9b9a2:husk?0x4b4d86:0x486684;
        double crown=helm?.48:.455;
        head.box(0,.73*h,lean,crown*scale,.265*h,crown*scale,helm?0xbfcbd0:stand?0xbc945f:bones?face:husk?face:0x543b31);
        if(!stand){
            head.box(0,.73*h,lean+crown*scale*.41,crown*scale*.88,(helm?.12:.19)*h,.11*scale,face);
            // Two dark cuts on the front are enough to read direction at 96 px.
            for(int i=-1;i<2;i+=2)
                head.box(i*.111*scale,h*.832,lean+crown*scale*.41+.061*scale,.08*scale,h*.037,.019*scale,0x423734);
        }
        double chest=(coat?.52:stand?.25:.46)*scale;
        body.box(0,legs,lean*.41,chest,.735*h-legs,(coat?.32:.256)*scale,cloth);
        body.box(0,legs-.012,lean*.41,chest+.012,.06*h,(coat?.33:.27)*scale,stand?0x684525:0x503f30);
        for(int i=-1;i<2;i+=2){
            double legX=i*.117*scale,armX=i*(chest*.5+.092*scale);
            double step=i*stride*scale;
            double legWidth=(stand || bones?.11:.218)*scale;
            body.box(legX,0,step*.6-lean*.17,legWidth,legs,.212*scale,pants);
            body.box(legX,0,step*.6+.021-lean*.17,legWidth+.006,h*.075,.246*scale,stand?0x745535:0x362e31);
            double armWidth=(stand || bones?.115:.193)*scale;
            if(husk || bones){
                body.box(armX,h*.607,.23*scale,armWidth,.117*h,.61*scale,face);
            }else{
                body.box(armX,h*.46,lean*.55-step,armWidth,.25*h,.22*scale,cloth);
                body.box(armX,h*.365,lean*.55-step,armWidth,.096*h,.214*scale,face);
            }
        }
        if(stand)body.box(0,0,0,.62,.067,.62,0x959694);
    }
    // Recognisable silhouettes at 64–128 pixels. Use only visible colour, size
    // and posture. No animal's equipment, owner, custom name or passengers.
    private void foxShape(Pose pose,double h,double b,Fox fox){
        boolean snow=fox.getVariant()==Fox.Type.SNOW;
        int coat=snow?0xeaf0ee:0xd67430,shade=snow?0xb7c9da:0xa94a18;
        int chest=snow?0xffffff:0xffe6be, ends=snow?0x8597ae:0x49312c;
        double low=fox.isSleeping()?.07:fox.isCrouching()?.24:.32;
        double shoulder=fox.isSleeping()?.47:fox.isSitting()?.81:.75;
        pose.box(0,low*h,0,b*.66,(shoulder-low)*h,b*.98,coat);
        if(fox.isSleeping()){
            pose.box(0,.1*h,b*.43,b*.66,.32*h,b*.43,chest);
            pose.box(-.34*b,.13*h,-.09*b,b*.3,h*.26,.85*b,shade);
            return;
        }
        double chin=fox.isSitting()?.61:fox.isCrouching()?.33:.43,face=fox.isSitting()?.245:.51;
        pose.box(0,h*chin,face*b,.74*b,h*.41,.55*b,coat);
        pose.box(0,h*chin,(face+.31)*b,.43*b,h*.19,.28*b,chest);
        pose.box(0,h*(chin+.092),(face+.455)*b,.2*b,h*.11,.08*b,0x292639);
        // A seated animal curls its brush around its paws. Keep every low
        // segment inside the body radius so a tip cannot pierce a cart wall.
        if(fox.isSitting() || fox.isPassenger()){
            pose.box(.24*b,.10*h,-.23*b,.33*b,h*.28,.40*b,shade);
            pose.box(.31*b,.11*h,.11*b,.25*b,h*.25,.33*b,chest);
        } else {
            pose.box(0,.4*h,-.586*b,b*.35,h*.32,.46*b,shade);
            pose.box(0,.48*h,-.845*b,b*.35,h*.29,.21*b,chest);
        }
        for(int i=-1;i<=1;i+=2){
            pose.box(i*.244*b,h*(chin+.395),(face-.088)*b,.176*b,h*.21,.156*b,ends);
            pose.box(i*.244*b,h*(chin+.395),(face-.02)*b,.153*b,h*.176,.052*b,coat);
            pose.box(i*.226*b,h*(chin+.21),(face+.28)*b,.117*b,h*.076,.04*b,0x241e24);
            pose.box(i*.21*b,0,.33*b,b*.17,(low+.05)*h,.194*b,ends);
            pose.box(i*.21*b,0,-.335*b,b*.17,(low+.05)*h,.194*b,ends);
        }
    }
    private void animal(LivingEntity e,double lum) {
        var pose=new Pose(e,e.yBodyRot,lum);
        var box=e.getBoundingBox();
        double h=box.getYsize(),b=box.getXsize();
        if(e instanceof Fox fox){foxShape(pose,h,b,fox);return;}
        if(e instanceof Chicken){
            pose.box(0,.27*h,0,b*.93,h*.45,b*1.04,0xe2dfd8);
            pose.box(0,.57*h,.42*b,b*.68,h*.43,b*.65,0xfffbec);
            pose.box(0,.71*h,.85*b,b*.68,h*.14,b*.34,0xeaaa30);
            pose.box(0,.55*h,.79*b,b*.31,h*.16,b*.185,0xcd3432);
            for(int i=-1;i<2;i+=2)pose.box(i*.19*b,0,0,b*.15,.28*h,.19*b,0xc7994e);
            return;
        }
        boolean creeper=e instanceof net.minecraft.world.entity.monster.Creeper;
        boolean wool=e instanceof Sheep sheep && !sheep.isSheared();
        int fur=creeper?0x6da84f:e instanceof Sheep sheep?(wool?sheep.getColor().getTextureDiffuseColor():0xddb9a2):
            e instanceof net.minecraft.world.entity.animal.Pig?0xd88c7a:0x8c785f;
        double hoof=creeper?.23:wool?.32:.39;
        pose.box(0,h*hoof,0,b*(wool?.98:.82),h*((creeper?.68:.88)-hoof),b*(creeper?.58:1.26),fur);
        pose.box(0,h*.64,creeper?0:b*.63,b*.64,h*.36,b*.6,fur);
        if(wool)pose.box(0,h*.648,b*.844,b*.48,h*.258,b*.25,0xe6c6b3);
        if(e instanceof net.minecraft.world.entity.animal.Pig)
            pose.box(0,h*.67,b*.956,b*.31,h*.157,b*.159,0xe7a398);
        for(int i=-1;i<2;i+=2)for(int j=-1;j<2;j+=2){
            pose.box(b*i*.236,0,b*j*(creeper?.25:.41),b*.26,h*hoof,b*.3,creeper?0x447142:0x705a48);
        }
    }
    // Only the outside of a wagon or boat. A closed trunk looks the same
    // empty or full. Never query a vehicle capability, passenger, name or tag.
    private void transport(VehicleEntity e,double lum){
        boolean cart=e instanceof AbstractMinecart;
        var pose=new Pose(e,cart?((AbstractMinecart)e).getMotionDirection().toYRot():e.getYRot(),lum);
        int side=cart?0x929faa:0xb98040, edge=cart?0xd4dedb:0xe4b567, inner=cart?0x374151:0x825026;
        double width=cart?.92:1.04, length=cart?1.12:1.66, lip=cart?.56:.44;
        pose.box(0,.05,0,width-.13,.15,length-.09,inner);
        for(int s=-1;s<2;s+=2){
            pose.box(s*(width-.09)*.5,.14,0,.09,lip-.14,length,side);
            pose.box(0,.14,s*(length-.09)*.5,width-.18,lip-.14,.09,side);
            pose.box(s*(width-.09)*.5,lip,0,.115,.07,length+.01,edge);
            pose.box(0,lip,s*(length-.09)*.5,width-.18,.07,.115,edge);
        }
        boolean chest=e instanceof ChestBoat || e instanceof AbstractMinecart car &&
            car.getDisplayBlockState().getBlock() instanceof ChestBlock;
        if(!chest)return;
        double z=cart?0:-.34, y=lip-.24;
        pose.box(0,y,z,.67,.39,.66,0xbb6f23);
        pose.box(0,y+.39,z,.69,.07,.68,0x563925);
        pose.box(0,y+.46,z,.68,.155,.67,0xf1ad4a);
        pose.box(0,y+.33,z+.345,.105,.18,.045,0xffdb74);
    }

    private boolean inCone(Entity e) {
        if(!e.isAlive() || e.isInvisible() || e.isSpectator() || !available(e.getBlockX(),e.getBlockZ()))return false;
        var box=e.getBoundingBox();
        var v=box.getCenter().subtract(eye);
        double along=v.dot(look);
        // Conservative bound for limbs crossing the edges. Dramatically reduces
        // candidates in a crowded room behind the wall-mounted lens.
        double pad=Math.max(1,Math.max(box.getYsize(),box.getXsize()));
        return along+pad>0 && Math.abs(v.dot(right))<along*spread+pad &&
            Math.abs(v.dot(up))<along*spread*.5625+pad;
    }
    private void actors(){
        var box=new AABB(eye,eye).inflate(radius);
        List<LivingEntity> people=new ArrayList<>();
        List<ItemEntity> drops=new ArrayList<>();
        w.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(LivingEntity.class),box,this::inCone,people,48);
        w.getEntities(EntityType.ITEM,box,this::inCone,drops,16);
        people.sort(Comparator.comparingDouble(e->e.distanceToSqr(eye)));
        var wagons=new ArrayList<VehicleEntity>();
        w.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(VehicleEntity.class),box,
            e->Sensors.transport(e) && inCone(e),wagons,8);
        var visible=new ArrayList<Entity>(people.size()+wagons.size()+drops.size());
        visible.addAll(people);visible.addAll(wagons);visible.addAll(drops);
        for(Entity e:visible) {
            var volume=e.getBoundingBox();
            int light=w.getMaxLocalRawBrightness(e.blockPosition());
            double lum=.14+.86*Math.max(light,lightFloor)/15d;
            if(e instanceof VehicleEntity vehicle) {
                if(figures.size()<172)transport(vehicle,lum);
                continue;
            }
            if(figures.size()<144 && e instanceof LivingEntity living && volume.getYsize()>1.14 &&
                (e instanceof ServerPlayer || e instanceof ArmorStand || e instanceof net.minecraft.world.entity.monster.AbstractSkeleton ||
                e instanceof net.minecraft.world.entity.monster.Zombie))model(living,e instanceof ArmorStand,lum);
            else if(figures.size()<144 && e instanceof LivingEntity living &&
                (e instanceof net.minecraft.world.entity.animal.Animal || e instanceof net.minecraft.world.entity.monster.Creeper))
                animal(living,lum);
            else figures.add(new Figure(volume.move(-eye.x,-eye.y,-eye.z),
                tone(e instanceof ItemEntity?0xf8c277:0xadb79a,lum),1,0));
        }
    }
    /** Project only coarse bounds onto 8x8 tiles. Each candidate is still tested
     * per ray and clipped against the same opaque foreground as an empty tile. */
    private void index(int width,int height){
        columns=width/8;
        bins=new Bin[columns*((height+7)/8)];
        double scale=width/(2*spread);
        for(var f:figures){
            var box=f.bounds;
            double loX=INF,loY=INF,hiX=-INF,hiY=-INF;
            boolean crosses=false;
            for(int i=0;i<8;i++){
                double u0=(i&1)==0?box.minX:box.maxX;
                double y=(i&2)==0?box.minY:box.maxY;
                double v0=(i&4)==0?box.minZ:box.maxZ;
                double x=u0*f.c-v0*f.s,z=u0*f.s+v0*f.c;
                double depth=x*look.x+y*look.y+z*look.z;
                if(depth<=1e-5){crosses=true;continue;}
                double u=width*.5+scale*(x*right.x+y*right.y+z*right.z)/depth;
                double v=height*.5-scale*(x*up.x+y*up.y+z*up.z)/depth;
                loX=Math.min(loX,u);hiX=Math.max(hiX,u);
                loY=Math.min(loY,v);hiY=Math.max(hiY,v);
            }
            if(hiX==-INF)continue;
            if(crosses){loX=loY=0;hiX=width;hiY=height;}
            if(hiX<0 || hiY<0 || loX>=width || loY>=height)continue;
            int left=Math.max(0,(int)loX)/8,rightmost=Math.min(width-1,(int)hiX)/8;
            int top=Math.max(0,(int)loY)/8,bottom=Math.min(height-1,(int)hiY)/8;
            for(int row=top;row<=bottom;row++)for(int col=left;col<=rightmost;col++){
                int k=row*columns+col;
                if(bins[k]==null)bins[k]=new Bin();
                bins[k].figures.add(f);
            }
        }
    }
    private double hit(AABB b,double x,double y,double z,double ix,double iy,double iz) {
        double x0=(b.minX-x)*ix,x1=(b.maxX-x)*ix;
        double near=Math.max(0,Math.min(x0,x1)),far=Math.max(x0,x1);
        double y0=(b.minY-y)*iy,y1=(b.maxY-y)*iy;
        near=Math.max(near,Math.min(y0,y1));far=Math.min(far,Math.max(y0,y1));
        if(far<near)return INF;
        double z0=(b.minZ-z)*iz,z1=(b.maxZ-z)*iz;
        near=Math.max(near,Math.min(z0,z1));far=Math.min(far,Math.max(z0,z1));
        return far>=near?near:INF;
    }
    private int lux(int x,int y,int z) {
        int i=((y-oy)*side+z-oz)*side+x-ox;
        if(ambient[i]==0)ambient[i]=(byte)(1+Math.max(lightFloor,w.getMaxLocalRawBrightness(pos.set(x,y,z))));
        return ambient[i]-1;
    }
    private int ray(double dx,double dy,double dz,Bin bin) {
        double ix=1/(Math.abs(dx)<1e-8?1e-8:dx),iy=1/(Math.abs(dy)<1e-8?1e-8:dy),iz=1/(Math.abs(dz)<1e-8?1e-8:dz);
        int sx=ix>0?1:-1,sy=iy>0?1:-1,sz=iz>0?1:-1;
        int x=(int)Math.floor(eye.x),y=(int)Math.floor(eye.y),z=(int)Math.floor(eye.z);
        double tx=(x+(sx>0?1:0)-eye.x)*ix,ty=(y+(sy>0?1:0)-eye.y)*iy,tz=(z+(sz>0?1:0)-eye.z)*iz;
        double depth=0,limit=radius/Math.sqrt(dx*dx+dy*dy+dz*dz);
        int face=0;
        int entity=0;
        double nearest=limit;
        if(bin!=null)for(int j=0;j<bin.figures.size();j++){
            var f=bin.figures.get(j);
            double u=dx*f.c+dz*f.s,v=dz*f.c-dx*f.s;
            double iu=1/(Math.abs(u)<1e-8?1e-8:u),iv=1/(Math.abs(v)<1e-8?1e-8:v);
            double dist=hit(f.bounds,0,0,0,iu,iy,iv);
            if(dist<nearest){
                nearest=dist;
                var b=f.bounds;
                double py=dist*dy,px=dist*u;
                double light=Math.abs(py-b.maxY)<1e-5?1.12:Math.abs(py-b.minY)<1e-5?.61:
                    Math.abs(px-b.maxX)<1e-5 || Math.abs(px-b.minX)<1e-5?.78:.97;
                entity=tone(f.rgb,light*(1-.18*dist/radius));
            }
        }
        while(depth<nearest){
            var cell=surface(x,y,z);
            if(cell==NO_DATA)return BLACK;
            if(cell!=EMPTY){
                double t=depth;
                if(cell.boxes!=null) {
                    t=INF;
                    for(int j=0;j<cell.boxes.size();j++)
                        t=Math.min(t,hit(cell.boxes.get(j),eye.x-x,eye.y-y,eye.z-z,ix,iy,iz));
                }
                if(t<nearest && t<=Math.min(tx,Math.min(ty,tz))+.00001){
                    double u=face==1?eye.z+t*dz:eye.x+t*dx;
                    double v=face==2?eye.z+t*dz:eye.y+t*dy;
                    int a=(int)Math.floor(u*16),b=(int)Math.floor(v*16);
                    int grain=(a*32719+b*1627+((a^b)*13))&15;
                    double light=face==2?(sy<0?1:.6):face==1?.8:.93;
                    if(cell.kind!=4) {
                        int ax=a&15,by=b&15;
                        if(cell.kind==8)light*=.98+grain*.002;
                        else {
                            if(ax==0 || by==0)light*=.76;
                            if(cell.kind==2 && ((by&3)==0 || ((ax+((by>>2)&1)*8)&15)==0))light*=.82;
                            if(cell.kind==3 && (ax&3)==2)light*=.68;
                            if(cell.kind==6)light*=face==2?(Math.max(Math.abs(8-ax),Math.abs(8-by))%3==0?.79:1):
                                (ax%4==0?.72:.91);
                            if(cell.kind==7)light*=grain<5?.68:1.04;
                            if(cell.kind==9 && (ax==2 || ax==14 || by==2 || by==14))light*=.65;
                            if(cell.kind==10 && (by%6==0 || (ax+((by/6)&1)*4)%8==0))light*=.70;
                            light*=.95+grain*.009;
                        }
                        // The preceding cell and the hit are both confirmed loaded.
                        int l=lux(x-(face==1?sx:0),y-(face==2?sy:0),z-(face==3?sz:0));
                        int v0=lux(x,y,z);
                        if(l>v0)light*=(.18+.82*l/15)/(.18+.82*v0/15);
                    }
                    furthest=Math.max(furthest,(int)(t*10));
                    return tone(cell.rgb,light*(1-.28*t/radius));
                }
            }
            if(tx<=ty && tx<=tz){depth=tx;tx+=Math.abs(ix);x+=sx;face=1;}
            else if(ty<=tz){depth=ty;ty+=Math.abs(iy);y+=sy;face=2;}
            else {depth=tz;tz+=Math.abs(iz);z+=sz;face=3;}
        }
        furthest=Math.max(furthest,(int)(nearest*10));
        return entity!=0?entity:dy>.03?sky:0x37444a;
    }
    byte[] expose(int width){
        var scratch=lens.n.grid.optics.rent(side*side*side);
        map=scratch.faces;
        ambient=scratch.light;
        try{
            return sample(width);
        }finally{
            map=null;
            ambient=null;
            scratch.clear();
        }
    }
    private byte[] sample(int width){
        actors();
        int h=width*9/16;
        index(width,h);
        byte[] image=new byte[width*h*2];
        int i=0;
        for(int y=0;y<h;y++){
            double v=(h-2*y-1)*spread/width;
            int row=(y>>3)*columns;
            for(int x=0;x<width;x++){
                double u=(2*x+1-width)*spread/width;
                int rgb=ray(look.x+u*right.x+v*up.x,look.y+u*right.y+v*up.y,look.z+u*right.z+v*up.z,bins[row+(x>>3)]);
                if(dusk){
                    int g=((rgb>>16&255)*30+(rgb>>8&255)*58+(rgb&255)*12)/100;
                    rgb=(g*2/3<<16)|(Math.min(255,g+18)<<8)|(g*4/5);
                }
                int pixel=(rgb>>8&0xf800)|(rgb>>5&0x07e0)|(rgb>>3&31);
                image[i++]=(byte)(pixel>>8);image[i++]=(byte)pixel;
            }
        }
        return image;
    }
    boolean covered(){return furthest<12;}
    String state(){return covered()?"Объектив перекрыт":border?"Край покрытия":"Прямой эфир";}
}
