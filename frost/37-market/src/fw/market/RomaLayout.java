package fw.market;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/** Identify the exact native R13.2 house source, never guess from seed or
 * mutate the map. A different native export must supply its own integration. */
public final class RomaLayout {
    private static volatile Boolean shifted;
    private RomaLayout(){}
    public static boolean shifted(){
        var hit=shifted;if(hit!=null)return hit;
        try{
            var field=Class.forName("groundwork.MerchantDock").getDeclaredField("ANCHOR");field.setAccessible(true);
            var anchor=(BlockPos)field.get(null);
            if(anchor.equals(new BlockPos(1685,66,-1570)))hit=false;
            else if(anchor.equals(new BlockPos(-824,66,-1496)))hit=true;
            else throw new IllegalStateException("Unsupported native merchant layout: "+anchor.toShortString());
            shifted=hit;return hit;
        }catch(ReflectiveOperationException e){throw new IllegalStateException("Cannot identify native merchant layout",e);}
    }
    public static BlockPos home(String role){
        boolean r=shifted();return switch(role){
            case "grinch"->r?new BlockPos(-824,66,-1496):new BlockPos(1685,66,-1570);
            case "yeti"->r?new BlockPos(1320,65,824):new BlockPos(1655,65,-1569);
            case "crow"->r?new BlockPos(3192,69,-4088):new BlockPos(1679,69,-1600);
            case "walrus"->r?new BlockPos(4072,63,-1176):new BlockPos(1736,63,-1500);
            case "beaver"->r?new BlockPos(2896,66,-2526):new BlockPos(1600,66,-1614);
            case "sable"->r?new BlockPos(264,80,-3768):new BlockPos(1704,80,-1547);
            default->throw new IllegalArgumentException(role);
        };
    }
    public static BlockPos board(){return shifted()?new BlockPos(1664,66,-1573):new BlockPos(1682,66,-1573);}
    public static Direction boardFacing(){return shifted()?Direction.EAST:Direction.SOUTH;}
}
