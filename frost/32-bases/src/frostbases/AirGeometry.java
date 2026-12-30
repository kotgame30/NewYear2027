package frostbases;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.shapes.*;

import static net.minecraft.world.level.block.Block.box;

/** Shared 16ths with tools/air_foundry.py. Shapes are made once, not in block
 * queries or render frames. A branch cuts the whole of its inside face,
 * including the collar, out of the junction. The walkable bore is 11.6/16. */
final class AirGeometry {
    static final double BORE=2.2;
    private static final double SKIN=1.875;
    private static final Direction[] DIRECTIONS=Direction.values();
    private static final VoxelShape[] PIPE=new VoxelShape[128],STOP=new VoxelShape[128];
    private static final VoxelShape[] GATE=new VoxelShape[48];
    private AirGeometry(){}
    private static VoxelShape add(VoxelShape a,VoxelShape b){
        return Shapes.joinUnoptimized(a,b,BooleanOp.OR);
    }
    private static VoxelShape cut(VoxelShape a,VoxelShape b){
        return Shapes.joinUnoptimized(a,b,BooleanOp.ONLY_FIRST);
    }
    private static VoxelShape cube(double t){return box(t,t,t,16-t,16-t,16-t);}
    // Front is local north. The upper handle stays towards south on a top hatch.
    private static VoxelShape part(Direction d,double x,double y,double z,double X,double Y,double Z){
        return switch(d){
            case NORTH->box(x,y,z,X,Y,Z);
            case SOUTH->box(16-X,y,16-Z,16-x,Y,16-z);
            case EAST ->box(16-Z,y,x,16-z,Y,X);
            case WEST ->box(z,y,16-X,Z,Y,16-x);
            case UP   ->box(x,16-Z,y,X,16-z,Y);
            case DOWN ->box(x,z,16-Y,X,Z,16-y);
        };
    }
    private static VoxelShape corner(Direction a,double reachA,Direction b,double reachB){
        double[] lo={0,0,0},hi={16,16,16};
        if(a.getAxisDirection()==Direction.AxisDirection.POSITIVE)lo[a.getAxis().ordinal()]=16-reachA;
        else hi[a.getAxis().ordinal()]=reachA;
        if(b.getAxisDirection()==Direction.AxisDirection.POSITIVE)lo[b.getAxis().ordinal()]=16-reachB;
        else hi[b.getAxis().ordinal()]=reachB;
        return box(lo[0],lo[1],lo[2],hi[0],hi[1],hi[2]);
    }
    private static VoxelShape shoulder(Direction a,Direction b,double from,double to,double inset){
        var lo=new double[]{2,2,2};
        var hi=new double[]{14,14,14};
        int i=a.getAxis().ordinal(),j=b.getAxis().ordinal();
        boolean plusA=a.getAxisDirection()==Direction.AxisDirection.POSITIVE;
        boolean plusB=b.getAxisDirection()==Direction.AxisDirection.POSITIVE;
        lo[i]=plusA?14.06:inset;hi[i]=plusA?16-inset:1.94;
        lo[j]=plusB?16-to:from;hi[j]=plusB?16-from:to;
        return box(lo[0],lo[1],lo[2],hi[0],hi[1],hi[2]);
    }
    private static VoxelShape wrap(VoxelShape shell,Direction a,Direction b){
        shell=add(shell,shoulder(a,b,4.7,6.41,1.66));
        shell=add(shell,shoulder(a,b,6.41,8.48,1.25));
        shell=add(shell,shoulder(a,b,8.48,11.38,.93));
        return add(shell,shoulder(a,b,11.38,14.82,.79));
    }
    private static boolean port(int mask,Direction d){return (mask&1<<d.ordinal())!=0;}
    static int line(Direction d){return (1<<d.ordinal())|(1<<d.getOpposite().ordinal());}
    static Direction straight(int mask){
        if(Integer.bitCount(mask)!=2)return null;
        Direction side=DIRECTIONS[Integer.numberOfTrailingZeros(mask)];
        return port(mask,side.getOpposite())?side:null;
    }
    private static VoxelShape outside(int mask,boolean panels){
        double outer=panels?SKIN:1.5;
        var metal=cube(outer);
        for(var d:DIRECTIONS)if(port(mask,d))
            metal=add(metal,part(d,outer,outer,0,16-outer,16-outer,2));
        // Form the folded return first. Cut the corners of its two cheeks
        // together with the casing, including in the reflected orientations.
        if(Integer.bitCount(mask)==2 && straight(mask)==null){
            Direction a=DIRECTIONS[Integer.numberOfTrailingZeros(mask)].getOpposite();
            Direction b=DIRECTIONS[31-Integer.numberOfLeadingZeros(mask)].getOpposite();
            metal=wrap(wrap(metal,a,b),b,a);
        }
        for(var a:DIRECTIONS)if(!port(mask,a))for(var b:DIRECTIONS)
            if(b.ordinal()>a.ordinal() && b.getAxis()!=a.getAxis() && !port(mask,b)){
                if(Integer.bitCount(mask)==2 && port(mask,a.getOpposite()) && port(mask,b.getOpposite())){
                    metal=cut(metal,corner(a,2.09,b,4.70));
                    metal=cut(metal,corner(b,2.09,a,4.70));
                    metal=cut(metal,corner(a,2.47,b,3.54));
                    metal=cut(metal,corner(b,2.47,a,3.54));
                    metal=cut(metal,corner(a,2.72,b,3.04));
                    metal=cut(metal,corner(b,2.72,a,3.04));
                    metal=cut(metal,corner(a,2.88,b,2.88));
                }else{
                    metal=cut(metal,corner(a,2.07,b,3.68));
                    metal=cut(metal,corner(b,2.07,a,3.68));
                    metal=cut(metal,corner(a,2.32,b,2.94));
                    metal=cut(metal,corner(b,2.32,a,2.94));
                    metal=cut(metal,corner(a,2.60,b,2.60));
                }
            }
        for(var d:DIRECTIONS){
            if(port(mask,d)){
                // Two adjacent half-bands make a single joint with one gasket.
                metal=add(metal,part(d,.65,1.85,0,15.35,14.15,1.18));
                metal=add(metal,part(d,1.85,.65,0,14.15,15.35,1.18));
                metal=add(metal,part(d,1.12,1.12,0,14.88,14.88,1.18));
            }else if(panels)metal=add(metal,part(d,4.6,4.4,1.05,11.4,11.6,1.97));
        }
        return metal;
    }
    private static VoxelShape bore(int mask){
        if(mask==0)return Shapes.empty();
        var bore=cube(BORE);
        for(var d:DIRECTIONS)if(port(mask,d))
            bore=add(bore,part(d,BORE,BORE,0,16-BORE,16-BORE,BORE));
        for(var a:DIRECTIONS)if(!port(mask,a))for(var b:DIRECTIONS)
            if(b.ordinal()>a.ordinal() && b.getAxis()!=a.getAxis() && !port(mask,b)){
                if(Integer.bitCount(mask)==2 && port(mask,a.getOpposite()) && port(mask,b.getOpposite())){
                    bore=cut(bore,corner(a,2.61,b,3.88));
                    bore=cut(bore,corner(b,2.61,a,3.88));
                    bore=cut(bore,corner(a,2.86,b,3.26));
                    bore=cut(bore,corner(b,2.86,a,3.26));
                    bore=cut(bore,corner(a,3.02,b,3.02));
                }else{
                    bore=cut(bore,corner(a,2.51,b,3.13));
                    bore=cut(bore,corner(b,2.51,a,3.13));
                    bore=cut(bore,corner(a,2.82,b,2.82));
                }
            }
        return bore;
    }
    private static VoxelShape ferrule(Direction face){
        return add(part(face,0,0,1.6,16,16,2.15),part(face,0,0,13.85,16,16,14.4));
    }
    static VoxelShape pipe(int mask,boolean ferrule,boolean blocked){
        return (blocked?STOP:PIPE)[mask+(ferrule?64:0)];
    }
    static VoxelShape gate(Direction front,boolean damper,boolean open,boolean ferrule){
        return GATE[front.ordinal()+(damper?6:0)+(open?12:0)+(ferrule?24:0)];
    }
    static {
        for(int mask=0;mask<64;mask++){
            var metal=outside(mask,true);
            var bore=bore(mask);
            STOP[mask]=metal.optimize();
            var shell=cut(metal,bore);
            if((mask&3)!=0)for(var d:DIRECTIONS)if(d.getAxis().isHorizontal() && !port(mask,d))
                shell=add(shell,part(d,4.3,1.92,2.12,11.7,14.08,2.30));
            PIPE[mask]=shell.optimize();
            Direction line=straight(mask);
            if(line!=null){
                metal=add(metal,ferrule(line));
                STOP[mask+64]=metal.optimize();
                PIPE[mask+64]=add(shell,cut(ferrule(line),bore)).optimize();
            }else{
                STOP[mask+64]=STOP[mask];
                PIPE[mask+64]=PIPE[mask];
            }
        }
        for(var face:DIRECTIONS)for(int variant=0;variant<8;variant++){
            boolean damper=(variant&1)!=0,open=(variant&2)!=0;
            int mask=line(face);
            var ring=outside(mask,false);
            if((variant&4)!=0)ring=add(ring,ferrule(face));
            ring=cut(ring,bore(mask));
            ring=add(ring,part(face,4,13,0,12,15.65,2.4));
            if(damper){
                ring=add(ring,part(face,.10,4.1,4,1.6,12.5,12));
                ring=add(ring,part(face,14.4,4.1,4,15.9,12.5,12));
                ring=add(ring,part(face,4.3,14.31,4.25,11.7,15.94,11.75));
            }
            // Open leaves stow inside the upper rail, above a crawling player.
            if(open)ring=add(ring,part(face,1.86,12.94,.66,14.14,14.50,12.95));
            else ring=add(ring,part(face,1.86,1.86,damper?1.02:.44,14.14,14.14,damper?1.62:1.72));
            GATE[face.ordinal()+6*variant]=ring.optimize();
        }
    }
}
