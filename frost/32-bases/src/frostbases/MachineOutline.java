package frostbases;

import java.util.EnumMap;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import static frostbases.PowerType.*;

/** Fixed machine envelopes, including the front working parts and the
 * manifold seats. The same geometry is used for picking and collision for all
 * finishes. Never tessellate the round skins or a moving linkage per tick. */
final class MachineOutline {
    private MachineOutline(){}
    private static final EnumMap<PowerType,VoxelShape[]> SHAPES=new EnumMap<>(PowerType.class);
    static {
        for(var type:new PowerType[]{CISTERN,BOOSTER,SLUICE,HORN,LENS,PERISCOPE,SHOVE,PAINT_JET}){
            var row=new VoxelShape[type.camera()?12:4];
            for(int i=0;i<row.length;i++){
                var cast=new Casting(i%4);
                if(type.trap())cast.cartridge(type);
                else if(type.hydraulic())cast.hydraulics(type);
                else cast.instrument(type,i/4);
                row[i]=cast.shape.optimize();
            }
            SHAPES.put(type,row);
        }
    }
    static VoxelShape of(PowerType type,Direction face){
        return of(type,face,null);
    }
    static VoxelShape of(PowerType type,Direction face,Direction mount){
        int i=switch(face){case EAST->1;case SOUTH->2;case WEST->3;default->0;};
        if(type.camera())i+=mount==Direction.DOWN?4:mount==Direction.UP?8:0;
        return SHAPES.get(type)[i];
    }
    private static final class Casting {
        final int turns;
        VoxelShape shape=Shapes.empty();
        Casting(int turns){this.turns=turns;}
        void box(double a,double b,double c,double x,double y,double z){
            for(int i=0;i<turns;i++){
                double oldA=a,oldX=x;a=16-z;x=16-c;c=oldA;z=oldX;
            }
            shape=Shapes.or(shape,Block.box(a,b,c,x,y,z));
        }
        void cartridge(PowerType type){
            // Continuous face against the opening. The fittings between
            // this plate and the anchor do not fill all four corners.
            if(type==SHOVE){
                box(0,0,3.8,16,16,5.43);
                box(.9,.94,.18,15.1,15.17,4.12);
                box(1.81,1.56,5.43,14.19,14.44,15.39);
                box(.14,3.77,5.43,1.81,12.41,14.41);
                box(14.19,5.41,5.43,15.26,10.43,13.93);
            }else{
                box(0,0,2.38,16,16,4.81);
                box(1.03,1,.48,14.97,15.44,2.38);
                box(6.11,1.23,.1,9.89,4.73,.51);
                box(1.49,.63,4.81,10.88,14.99,13.76);
                box(.21,2.59,7.35,1.49,13.26,11.44);
                box(10.88,1.67,4.81,15.62,13.89,13.58);
            }
            box(4.93,4.93,13.43,11.07,11.07,16);
            box(4.62,0,4.62,11.38,1.21,11.38);
            box(5.71,13.61,5.52,10.29,16,10.48);
        }
        void instrument(PowerType type,int mount){
            if(mount==0)box(2,1.5,14,14,14.5,16);
            else if(mount==1)box(4,0,7,12,2.4,15);
            else {
                box(4.5,14.7,10,11.5,16,15.8);
                box(5.5,4,12.5,10.5,15,15.3);
            }
            box(5,1.5,7,11,5.25,15);
            if(type==HORN){
                box(1,4,5,15,14,14.5);
                box(3.5,6,4,12.5,13,6);
                box(4,14,7,12,15.5,13);
            }else{
                box(4,5,3.2,12,14,11.5);
                box(5.2,7,1.2,10.8,12.5,4);
                box(6,3,5,10,7,8);
                if(type==PERISCOPE)box(.5,4,5.5,15.5,9,9.5);
            }
        }
        void hydraulics(PowerType type){
            // The through-wall valve retains a complete rear seal. Common
            // electronics and FE ingress stop short of the working spindle.
            if(type==SLUICE){
                box(0,0,13,16,16,16);
                box(1,1,4,15,14,13);
                box(2.5,4,.4,9.6,11.3,4);
                box(3.5,11,2.4,8.5,14,4);
                box(1,0,4,15,1,13);
            }else{
                box(1,0,2,15,2.5,14);
                box(5.5,5.5,12,10.5,10.5,16);
                if(type==CISTERN){
                    box(2,2,4,14,13.7,13);
                    box(4,2,12.5,12,13,14.75);
                    box(1.25,1.3,1.25,15,13.5,4.5);
                    box(2,7,.55,7,13,1.5);
                    box(4,13.5,5,12,14.5,11);
                }else{
                    box(2.5,2.5,4,13.5,13.5,13.75);
                    box(3,3.8,.5,13,13,4);
                    box(1.5,3,2.25,3,14.5,6);
                    box(13,3,1.5,15.5,14.5,6);
                    box(2,13,3,14,14.8,5.7);
                }
            }
            box(0,5.5,5.5,16,10.5,10.5);
            box(5.5,13,5.5,10.5,16,10.5);
        }
    }
}
