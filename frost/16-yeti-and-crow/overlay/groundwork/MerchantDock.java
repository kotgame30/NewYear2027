
package groundwork;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.phys.AABB;

final class MerchantDock {
    static final UUID ID=UUID.fromString("60a51382-ff0b-4009-9279-26ea873d755a");
    static final UUID OLD_ID=UUID.fromString("ca10cf61-592a-4f69-bee0-8d362925f3fc");
    static final BlockPos ANCHOR=new BlockPos(1685,66,-1570);
    static final BlockPos PREVIEW_DOCK=new BlockPos(1671,67,-1568);
    private static final BlockPos LEFT=new BlockPos(1683,69,-1571), RIGHT=new BlockPos(1687,69,-1571);
    private MerchantDock(){}
    private static boolean soft(ServerLevel level,BlockPos p){
        var b=level.getBlockState(p);
        return b.isAir() || b.is(Blocks.SNOW) || b.is(Blocks.SHORT_GRASS) || b.is(Blocks.TALL_GRASS) || b.is(Blocks.FERN);
    }
    private static void setLight(ServerLevel level,BlockPos p){
        if(!Groundwork.protects(level,p))throw new IllegalStateException("Light outside safe spawn");
        if(soft(level,p))Groundwork.setMerchantDockBlock(level,p,Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL,13));
        if(!level.getBlockState(p).is(Blocks.LIGHT) || level.getBlockState(p).getValue(LightBlock.LEVEL)!=13)
            throw new IllegalStateException("Safe lamp location obstructed: "+p);
    }
    // Revert only blocks matching the first local preview, to their original Deep Winter states.
    private static void restorePreviewDock(ServerLevel level){
        var a=new BlockPos(1673,70,-1570);
        var b=new BlockPos(1673,70,-1566);
        if(!level.getBlockState(a).is(Blocks.LIGHT) || !level.getBlockState(b).is(Blocks.LIGHT))return;
        String[] floor={"AASGS","ASGSS","AAAS-","AAA--","AAA--"};
        for(int dx=0;dx<floor.length;dx++)for(int dz=0;dz<5;dz++){
            char kind=floor[dx].charAt(dz);
            var p=new BlockPos(1669+dx,66,-1570+dz);
            if(kind=='-' || !level.getBlockState(p).is(Blocks.SPRUCE_PLANKS))continue;
            var state=kind=='S'?Blocks.SNOW:kind=='G'?Blocks.SHORT_GRASS:Blocks.AIR;
            Groundwork.setMerchantDockBlock(level,p,state.defaultBlockState());
        }
        int[][] groundCover={{1671,-1566,0},{1672,-1567,1},{1672,-1566,0},{1673,-1567,0},{1673,-1566,0}};
        for(var c:groundCover){
            var p=new BlockPos(c[0],67,c[1]);
            if(level.isEmptyBlock(p))Groundwork.setMerchantDockBlock(level,p,
                (c[2]==0?Blocks.SNOW:Blocks.SHORT_GRASS).defaultBlockState());
        }
        Groundwork.setMerchantDockBlock(level,a,Blocks.AIR.defaultBlockState());
        Groundwork.setMerchantDockBlock(level,b,Blocks.AIR.defaultBlockState());
    }

    static void install(ServerLevel level,String tag){
        if(!Groundwork.protects(level,ANCHOR))throw new IllegalStateException("Carriage is outside the protected spawn");
        var old=level.getEntity(OLD_ID);
        var current=level.getEntity(ID);
        if(current!=null && !(current instanceof GreenMerchant))throw new IllegalStateException("Conflicting merchant UUID");
        if(old!=null && !(old instanceof Villager && old.getTags().contains(tag)))
            throw new IllegalStateException("Unexpected legacy entity; not touching it");
        // South edge of the original market, facing north into the plaza.
        // Leave the central aisle, pavilion, exits, and original floor intact.
        for(int dx=-2;dx<=2;dx++)for(int dz=-1;dz<=2;dz++){
            var f=ANCHOR.offset(dx,-1,dz);
            if(!Groundwork.protects(level,f) || !level.getBlockState(f).isSolidRender(level,f))
                throw new IllegalStateException("Missing protected plaza floor: "+f);
            for(int dy=0;dy<5;dy++){
                var p=ANCHOR.offset(dx,dy,dz);
                if(!soft(level,p) && !level.getBlockState(p).is(Blocks.LIGHT))
                    throw new IllegalStateException("Carriage space obstructed: "+p);
            }
        }
        setLight(level,LEFT);setLight(level,RIGHT);
        GreenMerchant merchant=current instanceof GreenMerchant g?g:GreenMerchant.TYPE.get().create(level);
        if(merchant==null)throw new IllegalStateException("Merchant creation failed");
        merchant.moveTo(ANCHOR.getX()+.5,ANCHOR.getY(),ANCHOR.getZ()+.9,180,0);
        merchant.addTag(tag);
        merchant.setCustomName(Component.literal("Гринч • Торговец"));
        if(current==null){
            merchant.setUUID(ID);
            if(!level.addFreshEntity(merchant))throw new IllegalStateException("Merchant spawn rejected");
        }
        restorePreviewDock(level);
        if(old!=null)old.discard();
        long count=level.getEntitiesOfClass(GreenMerchant.class,new AABB(ANCHOR).inflate(16),v->v.getTags().contains(tag)).size();
        if(count!=1)throw new IllegalStateException("Unexpected merchant count: "+count);
        System.out.printf("FROST GREEN MERCHANT READY pos=%s fixtures=2 light=13 oldRemoved=%s%n",ANCHOR,old!=null);
    }
}
