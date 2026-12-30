package fw.market;

import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;

/** A direct entrance from a piece of furniture in the authored house.
 * The service, inventory and guard still belong to the same physical NPC.
 * Ordinary blocks and player-built interiors do not become buttons. */
final class BenchService {
    // Shared by local input prediction and server validation. If only the
    // server consumes the block, Minecraft also sends a UseItem packet.
    static boolean surface(SiteFrame frame,BlockPos pos,net.minecraft.world.level.block.state.BlockState current){
        if(frame==null)return false;
        String id=frame.id();
        if(!NorthHouses.street(frame.design())||!frame.mode().equals("build"))return false;
        var local=frame.source(pos).subtract(frame.origin());
        if(id.equals("sable")){
            if(local.getX()!=-4||local.getZ()< -1||local.getZ()>0||local.getY()<0
               ||local.getY()>(NorthHouses.LOOM.equals(frame.design())?1:0)||!current.is(Blocks.BARRIER))return false;
        }else if(id.equals("crow")){
            if(local.getX()!=3||local.getY()<8||local.getY()>9||local.getZ()< -2||local.getZ()>1)return false;
            if(!current.is(local.getY()==8?Blocks.DARK_OAK_PLANKS:Blocks.BARRIER))return false;
        }else if(id.equals("walrus")||id.equals("grinch")){
            if(local.getX()<2||local.getX()>3||local.getY()<0||local.getY()>1||local.getZ()!=0)return false;
            if(!current.is(local.getY()==0?Blocks.DARK_OAK_PLANKS:Blocks.BARRIER))return false;
        }else if(id.equals("yeti")){
            if(local.getX()<5||local.getX()>6||local.getY()<0||local.getY()>1||local.getZ()!=-2)return false;
            if(!current.is(local.getY()==0?Blocks.POLISHED_DEEPSLATE:Blocks.BARRIER))return false;
        }else return false;
        return true;
    }
    static boolean click(ServerPlayer p,BlockPos pos){
        var b=SiteBook.current;
        if(b==null||b.level!=p.level())return false;
        var current=p.level().getBlockState(pos);
        if(!current.is(Blocks.BARRIER)&&!current.is(Blocks.DARK_OAK_PLANKS)&&!current.is(Blocks.POLISHED_DEEPSLATE))return false;
        String id=SiteGuard.at("crow",pos)?"crow":SiteGuard.at("yeti",pos)?"yeti":SiteGuard.at("walrus",pos)?"walrus":SiteGuard.at("grinch",pos)?"grinch":SiteGuard.at("sable",pos)?"sable":"";
        if(id.isEmpty())return false;
        var frame=SiteBook.moved(id);
        if(!surface(frame,pos,current))return false;
        if(!Market.ready(p)||Page.busy(p))return false;
        var role=ShopRole.values().stream().filter(r->r.face.equals(id)).findFirst().orElseThrow();
        var npc=p.serverLevel().getEntity(role.uuid);
        if(npc==null||ShopRole.identify(npc)!=role)return false;
        var check=new Contact(p,npc,role,frame,pos.immutable(),current);
        if(!check.getAsBoolean())return false;
        Page.open(p,check,false,()->{
            Page.locate(p,role.face);Resident.enter(p,npc,role);
            if(id.equals("grinch")){
                MarketEvents.cue(p,id,"service");
                if(ServicePoint.at(frame,pos,current)==ServicePoint.WRAP)Ribbon.counter(p,npc,0,"");
                else ParcelDesk.open(p,npc);
            }else if(id.equals("sable")){
                MarketEvents.cue(p,id,"measure");Legacy.machine(p,npc);
            }else Resident.service(p,npc,role,0);
        });
        return true;
    }
    // A tall counter is made from solid barrier cells. From the customer
    // side one can reach its face yet the ray to the seated clerk may cross it.
    // Keep this exception tied to that exact player, desk, clerk and page.
    record Contact(ServerPlayer viewer,Entity clerk,ShopRole role,SiteFrame frame,
                   BlockPos pos,BlockState block) implements BooleanSupplier {
        @Override public boolean getAsBoolean(){
            if(!Market.within(viewer,clerk)||ShopRole.identify(clerk)!=role||
                SiteBook.here(role.face)!=frame||!SiteBook.visible(role.face)||
                !pos.closerToCenterThan(viewer.position(),4.7)||viewer.level().getBlockState(pos)!=block||
                !visible(viewer,pos))return false;
            if(viewer.hasLineOfSight(clerk))return true;
            var path=new ClipContext(viewer.getEyePosition(),clerk.getEyePosition(),
                ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,viewer){
                @Override public VoxelShape getBlockShape(BlockState state,BlockGetter world,BlockPos at){
                    return surface(frame,at,state)?Shapes.empty():super.getBlockShape(state,world,at);
                }
            };
            return viewer.level().clip(path).getType()==HitResult.Type.MISS;
        }
    }
    private static boolean visible(ServerPlayer p,BlockPos pos){
        var hit=p.level().clip(new ClipContext(p.getEyePosition(),Vec3.atCenterOf(pos),
            ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
        return hit.getType()==HitResult.Type.BLOCK&&pos.equals(hit.getBlockPos());
    }
}
