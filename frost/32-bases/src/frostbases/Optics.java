package frostbases;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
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
    private record Figure(AABB bounds,int rgb) {}
    private static final Surface EMPTY=new Surface(AIR,0,null), NO_DATA=new Surface(BLACK,5,null);
    private final Station lens;
    private final ServerLevel w;
    private final Vec3 eye,look,right,up;
    private final double spread;
    private final int radius,side,ox,oy,oz;
    private final Surface[] map;
    private final BlockPos.MutableBlockPos pos=new BlockPos.MutableBlockPos();
    private final List<Figure> figures=new ArrayList<>();
    // At most a five-by-five square of columns, including conservative shape guards.
    private final byte[] coverage=new byte[49];
    private static final class Bin {final List<Figure> figures=new ArrayList<>(4);}
    private Bin[] bins;
    private int columns;
    private final byte[] ambient;
    private final int lightFloor;
    private final boolean dusk;
    private final int sky;
    private int furthest;
    private boolean border;
    static float yaw(Station f){return f.type==PERISCOPE?(Math.clamp(f.angle,0,8)-4)*15f:0;}
    static float tilt(Station f){return (Math.clamp(f.pitch,0,4)-1)*12f;}
    Optics(Station f) {
        lens=f;w=f.level();radius=Rules.CAMERA_DISTANCE.get();
        side=2*radius+3;map=new Surface[side*side*side];
        ambient=new byte[map.length];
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
        int light=Math.max(lightFloor,w.getMaxLocalRawBrightness(pos));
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
    private void actors(){
        var box=new AABB(eye,eye).inflate(radius);
        // Bound both query output and the number of tested silhouettes. A pile
        // of items in front of a hopper must not crowd people out of the picture.
        List<LivingEntity> people=new ArrayList<>();
        List<ItemEntity> drops=new ArrayList<>();
        w.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(LivingEntity.class),box,
            e->e.isAlive() && !e.isInvisible() && !e.isSpectator(),people,48);
        w.getEntities(EntityType.ITEM,box,e->e.isAlive() && !e.isInvisible(),drops,16);
        ArrayList<Entity> visible=new ArrayList<>(people.size()+drops.size());
        visible.addAll(people);visible.addAll(drops);
        for(Entity e:visible) {
            if(figures.size()>112)break;
            if(!(e instanceof LivingEntity || e instanceof ItemEntity) || e.isInvisible() ||
                 e.isSpectator() || !e.isAlive() || !available(e.getBlockX(),e.getBlockZ()))continue;
            var volume=e.getBoundingBox();
            if(volume.getCenter().subtract(eye).dot(look)<-.5)continue;
            int light=w.getMaxLocalRawBrightness(e.blockPosition());
            double lum=.14+.86*Math.max(light,lightFloor)/15d;
            if(e instanceof ServerPlayer || e instanceof ArmorStand){
                // Neutral clothing and head, with the current height and pose. No identity data.
                double h=volume.getYsize(),b=volume.minY,x=e.getX(),z=e.getZ();
                if(h<1.15){figures.add(new Figure(volume,tone(0xbb8760,lum)));continue;}
                double leg=Math.sin(e.tickCount*.57)*Math.min(.17,Math.hypot(e.getX()-e.xo,e.getZ()-e.zo));
                boolean side=Math.abs(e.getLookAngle().x)>.705;
                boolean helm=!((LivingEntity)e).getItemBySlot(EquipmentSlot.HEAD).isEmpty();
                boolean coat=!((LivingEntity)e).getItemBySlot(EquipmentSlot.CHEST).isEmpty();
                double brow=b+h*(helm?.77:.91);
                figures.add(new Figure(new AABB(x-.234,b+h*.72,z-.234,x+.234,brow,z+.234),tone(0xe4ac87,lum)));
                figures.add(new Figure(new AABB(x-.244,brow,z-.244,x+.244,b+h,z+.244),tone(helm?0xb3b6b9:0x513b33,lum)));
                double across=side?.14:.24,depth=side?.24:.14;
                figures.add(new Figure(new AABB(x-across,b+h*.35,z-depth,x+across,b+h*.72,z+depth),tone(coat?0x879ba9:0xb04b34,lum)));
                for(int s:new int[]{-1,1}){
                    double fx=x+(side?leg:.135)*s,fz=z+(side?.135:leg)*s;
                    figures.add(new Figure(new AABB(fx-.12,b,fz-.123,fx+.12,b+h*.38,fz+.123),tone(0x485c71,lum)));
                    double arm=x+(side?-leg:.327)*s,az=z+(side?.327:-leg)*s;
                    figures.add(new Figure(new AABB(arm-.11,b+h*.37,az-.11,arm+.11,b+h*.7,az+.11),tone(coat?0x708490:0xd0683b,lum)));
                }
            } else figures.add(new Figure(volume,tone(e instanceof ItemEntity?0xf8c277:0xadb79a,lum)));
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
                double x=((i&1)==0?box.minX:box.maxX)-eye.x;
                double y=((i&2)==0?box.minY:box.maxY)-eye.y;
                double z=((i&4)==0?box.minZ:box.maxZ)-eye.z;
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
            double dist=hit(f.bounds,eye.x,eye.y,eye.z,ix,iy,iz);
            if(dist<nearest){nearest=dist;entity=f.rgb;}
        }
        while(depth<nearest){
            var cell=surface(x,y,z);
            if(cell==NO_DATA)return BLACK;
            if(cell!=EMPTY){
                double t=depth;
                if(cell.boxes!=null) {
                    t=INF;
                    for(var q:cell.boxes)t=Math.min(t,hit(q,eye.x-x,eye.y-y,eye.z-z,ix,iy,iz));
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
        actors();
        int h=width*9/16;
        index(width,h);
        byte[] image=new byte[width*h*2];
        int i=0;
        for(int y=0;y<h;y++)for(int x=0;x<width;x++){
            double u=(2*x+1-width)*spread/width,v=(h-2*y-1)*spread/width;
            int rgb=ray(look.x+u*right.x+v*up.x,look.y+u*right.y+v*up.y,look.z+u*right.z+v*up.z,bins[(y>>3)*columns+(x>>3)]);
            if(dusk){
                int g=((rgb>>16&255)*30+(rgb>>8&255)*58+(rgb&255)*12)/100;
                rgb=(g*2/3<<16)|(Math.min(255,g+18)<<8)|(g*4/5);
            }
            int pixel=(rgb>>8&0xf800)|(rgb>>5&0x07e0)|(rgb>>3&31);
            image[i++]=(byte)(pixel>>8);image[i++]=(byte)pixel;
        }
        return image;
    }
    String state(){return furthest<12?"Объектив перекрыт":border?"Край покрытия":"Прямой эфир";}
}
