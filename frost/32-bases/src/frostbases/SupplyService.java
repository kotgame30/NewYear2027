package frostbases;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import static frostbases.GuestRole.*;
import static frostbases.PowerType.*;

/** Permission to deliver to a particular machine, or close one particular
 * open cable junction through its service hatch. Neither operation grants
 * read access, general cable editing, ownership or safe passage. */
final class SupplyService {
    private final Station f;
    private Joint permit;
    private long receiptUntil,nextFailure;
    private String receipt="";
    SupplyService(Station f){this.f=f;}

    /** Server-only references die on unload. Changing either block or cutting
     * the same arm a second time invalidates an old offer, even in-place. */
    record Joint(UUID home,PowerNode socket,PowerNode end,Direction feed,Direction edge,
                 int a,int b,boolean outer) {
        String label(){
            return (feed==Direction.DOWN?"Снизу":"Сзади")+" → "+switch(edge){
                case UP -> "вверх";
                case DOWN -> "вниз";
                case NORTH -> "север";
                case SOUTH -> "юг";
                case WEST -> "запад";
                case EAST -> "восток";
            };
        }
        PowerNode collar(){return outer?end:socket;}
        Direction side(){return outer?edge.getOpposite():edge;}
    }
    static boolean supports(PowerType type){
        return type==SENTRY || type==DIFFUSER || type.turret() && type!=DUMMY ||
            type.detector() && !type.mechanical();
    }
    private PowerNode wire(BlockPos at,Base home){
        if(!f.here(at) || !home.contains(at) || f.service().reserved(at) ||
            !(f.level().getBlockEntity(at) instanceof PowerNode n) || n.type()!=CABLE ||
            n.owner()==null || n.lined() || !n.livePort())return null;
        return n;
    }
    Joint find(){return find(null,false);}
    Joint after(Joint selected){return find(selected,true);}
    private Joint find(Joint selected,boolean next){
        if(!supports(f.type) || f.enabled || f.busy() || f.started>=0 || f.sabotaged() ||
            f.still!=null && (f.still.connected() || f.still.busy()) || f.n.lined() ||
            f.service()==null || f.service().reserved(f.at) || !f.n.livePort())return null;
        var home=f.service().store.at(f.at);
        if(home==null || home.detached() || !home.owner().equals(f.n.owner()) || !f.service().online(home))return null;
        boolean accept=selected==null;
        for(var feed:new Direction[]{f.n.front().getOpposite(),Direction.DOWN}){
            var socket=wire(f.at.relative(feed),home);
            if(socket==null)continue;
            for(var side:PowerGrid.SIDES){
                if(side==feed.getOpposite())continue;
                var other=wire(socket.getBlockPos().relative(side),home);
                if(other==null)continue;
                boolean inner=socket.insulated(side), outer=other.insulated(side.getOpposite());
                // Cables can share current regardless of installer. Only the
                // owner of a sleeve can authorise changing that sleeve.
                if(inner==outer || !home.owner().equals((outer?other:socket).owner()))continue;
                var joint=new Joint(home.id(),socket,other,feed,side,socket.jointRevision,other.jointRevision,outer);
                if(accept)return joint;
                if(joint.equals(selected)){
                    if(!next)return joint;
                    accept=true;
                }
            }
        }
        return null;
    }
    boolean valid(Joint selected){return selected!=null && find(selected,false)!=null;}
    void cancel(){permit=null;}
    void assign(Joint selected){permit=selected;receiptUntil=nextFailure=0;}

    private String guidance(){
        long seconds=Math.max(0,(f.guestEnd-f.clock()+19)/20);
        String what=f.guestRole==REPAIR?"ПКМ ремкомплектом · "+permit.label():
            f.guestRole==ROUNDS?f.guestRole.label(f)+" · правый лоток с тыла":f.guestRole.label+" · ПКМ по прибору";
        return "Снято · "+what+" · разово "+seconds+" с · без прохода";
    }

    /** A private glint on the actual receiver. Even a current order grants
     * no marker through walls, at range, on a live machine or on another port. */
    void indicate(){
        var role=f.guestRole;
        if(f.guest==null || role==VIEW || role==PASS || f.enabled || f.guestEnd<=f.clock())return;
        var p=f.level().getServer().getPlayerList().getPlayer(f.guest);
        if(p==null || p.level()!=f.level() || p.distanceToSqr(f.at.getCenter())>36 ||
            !f.invited(p) || !role.accepts(f) || role==REPAIR && !valid(permit))return;
        Vec3 eye=p.getEyePosition(),aim=f.at.getCenter();
        if(f.type==SNARE)aim=aim.add(0,-.45,0);
        else if(role==ROUNDS && f.combat.behind(p)){
            var rear=f.n.front().getOpposite();
            // Mark the exposed side of the tray, beyond a rear cable collar.
            aim=aim.add(Vec3.atLowerCornerOf(rear.getNormal()).scale(.36))
                .add(Vec3.atLowerCornerOf(rear.getCounterClockWise().getNormal()).scale(.25)).add(0,-.16,0);
        }else if(f.type.wall())aim=aim.subtract(Sensors.front(f).scale(.32));
        var direction=aim.subtract(eye).normalize();
        var hit=f.level().clip(new ClipContext(eye,aim.add(direction.scale(.08)),
            ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
        if(hit.getType()!=HitResult.Type.BLOCK || !hit.getBlockPos().equals(f.at))return;
        var point=hit.getLocation().subtract(direction.scale(.095));
        f.level().sendParticles(p,ParticleTypes.HAPPY_VILLAGER,false,point.x,point.y,point.z,2,.028,.028,.028,0);
        if(p.getMainHandItem().isEmpty() && p.containerMenu==p.inventoryMenu && f.clock()>=nextFailure &&
            p.pick(Math.min(Rules.REACH.get(),p.blockInteractionRange()+.5),1,false) instanceof BlockHitResult focus &&
            focus.getType()==HitResult.Type.BLOCK && focus.getBlockPos().equals(f.at))f.hint(p,guidance());
    }
    void withdrawn(){
        if(f.guest==null || f.guestRole==VIEW || f.guestRole==PASS)return;
        var p=f.level().getServer().getPlayerList().getPlayer(f.guest);
        receipt="Заказ отозван · приём закрыт";
        receiptUntil=f.clock()+100;
        if(p!=null && f.invited(p))f.hint(p,receipt);
    }

    /** Only tell a visitor about their own order. The owner gets a brief
     * local readout even while the menu obscures the action bar. */
    private boolean report(ServerPlayer p,String text,boolean done){
        f.hint(p,text);
        long now=f.clock();
        if(done || now>=nextFailure){
            receipt=text;
            receiptUntil=now+180;
            nextFailure=now+50;
            var owner=f.level().getServer().getPlayerList().getPlayer(f.n.owner());
            if(owner!=null && owner.level()==f.level() && owner.distanceToSqr(f.at.getCenter())<64 && f.n.inReach(owner))
                f.hint(owner,text);
        }
        return true;
    }
    void read(CompoundTag tag){
        if(!f.enabled && receiptUntil>f.clock())tag.putString("status",receipt);
        String mount=backing(f.n);
        if(!mount.isEmpty())tag.putString("mount",mount);
    }
    boolean tryUse(ServerPlayer p,ItemStack held,BlockHitResult hit){
        var role=f.guestRole;
        if(role==VIEW || role==PASS || !p.getUUID().equals(f.guest))return false;
        if(f.service()==null || !f.service().player(p) || p.containerMenu!=p.inventoryMenu ||
            !p.containerMenu.getCarried().isEmpty() || !f.n.inReach(p) || !p.mayBuild())return true;
        if(!f.invited(p)){
            if(f.guestEnd<=f.clock()){
                f.revoke();f.n.persist();
                return report(p,"Срок заказа истёк · предмет остался в руке",true);
            }
            f.hint(p,"Приём закрыт · нужен хозяин и доступный пост");return true;
        }
        if(PhysicalPanel.repeating(f.n,p,61))return true;
        if(!role.accepts(f) || role==REPAIR && !valid(permit)){
            f.revoke();f.n.persist();
            return report(p,role==REPAIR?"Стык изменился · допуск снят":"Лоток закрыт · заказ снят",true);
        }
        if(held.isEmpty() || held!=p.getMainHandItem() || p.isShiftKeyDown()){
            f.hint(p,guidance());return true;
        }
        if(p.isCreative())return report(p,"Заказ доступен только в выживании",false);
        if(role==REPAIR){
            if(!Part.REPAIR_KIT.clean(held))
                return report(p,"Для муфты нужен один обычный ремкомплект",false);
            if(hit==null || !hit.getBlockPos().equals(f.at) ||
                !permit.collar().repairJoint(permit.side(),f.n.owner()))
                return report(p,"Проверь стык и нажми ПКМ по прибору",false);
            held.shrink(1);
            ToolPulse.repair(p,f.at);
            f.revoke();f.n.persist();
            p.getInventory().setChanged();p.inventoryMenu.broadcastChanges();
            return report(p,"Муфта соединена · прибор остался выключен",true);
        }
        if(role==ROUNDS && !f.combat.tray(p,hit))
            return report(p,role.label(f)+" · правый лоток на задней панели",false);
        int before=f.charge;
        if(!role.supply(f,p,held))
            return report(p,"Не принято · "+role.label(f)+(f.still!=null?" · проверь смесь":" · без меток"),false);
        f.revoke();f.n.persist();
        p.getInventory().setChanged();p.inventoryMenu.broadcastChanges();
        String delivered=role.label(f)+" × "+(f.charge-before);
        return report(p,delivered+" · принято, заказ закрыт",true);
    }

    /** A shared power path is visible at the mounting point. No line length,
     * identity, network name or remote inventory is disclosed. */
    static String backing(PowerNode n){
        if(!n.type().bracket() && !n.type().turret() && !n.type().door() && n.type()!=SENTRY && n.type()!=DIFFUSER ||
            n.owner()==null || n.lined() || n.getLevel()==null)return "";
        var w=n.getLevel();
        var side=n.type().bracket()?PowerBlock.cameraMount(w,n.getBlockPos(),n.front()):Direction.DOWN;
        if(foreign(n,side))return n.socket(side)?"Чужая опора · общий ток, личный доступ":"Чужая опора · доступ к прибору свой";
        var back=n.front().getOpposite();
        if(back!=side && n.socket(back) && foreign(n,back))return "Чужой кабель сзади · общий ток, личный доступ";
        if(side!=Direction.DOWN && n.socket(Direction.DOWN) && foreign(n,Direction.DOWN))return "Чужой кабель снизу · общий ток, личный доступ";
        return "";
    }
    private static boolean foreign(PowerNode n,Direction side){
        if(side==null)return false;
        var w=n.getLevel();
        var at=n.getBlockPos().relative(side);
        return w.hasChunkAt(at) && w.getBlockEntity(at) instanceof PowerNode support && support.type()==CABLE &&
            !support.lined() && support.owner()!=null && !n.owner().equals(support.owner());
    }

    /** Exchange only the energy cartridge. The installed cabinet, its
     * contacts, owner, discharge policy and FE spent this tick stay put.
     * Returning the old item in the same hand also works with a full bag. */
    static void swap(PowerNode n,ServerPlayer p,ItemStack held,BlockHitResult hit){
        var service=ShelterService.forLevel(p.level());
        if(!n.type().storage() || !n.permitted(p) || service==null || !service.mayWire(p,n.getBlockPos()) ||
            !n.livePort() || p.containerMenu!=p.inventoryMenu || !p.containerMenu.getCarried().isEmpty() ||
            p.isCreative() || !p.mayBuild() || held!=p.getMainHandItem() || held.getCount()!=1 ||
            !Part.wrench(p.getOffhandItem()) || !p.level().mayInteract(p,n.getBlockPos())){
            ShelterService.hint(p,"Для замены нужен свой исправный накопитель");return;
        }
        if(n.enabled() || hit.getDirection()!=n.front()){
            ShelterService.hint(p,"Выключи накопитель и нажми по передней панели");return;
        }
        var kit=FrostBases.kit(n.type());
        int fe=PowerKit.carried(held,n.type());
        if(fe>n.type().volume() || !ItemStack.isSameItemSameComponents(held,kit.stack(n.series(),fe))){
            ShelterService.hint(p,"Нужен накопитель того же типа и серии без меток");return;
        }
        if(p.getCooldowns().isOnCooldown(kit) || PhysicalPanel.repeating(n,p,96))return;
        var old=n.kit(true);
        int returned=n.charge();
        n.bank.restore(fe);
        p.setItemInHand(InteractionHand.MAIN_HAND,old);
        n.persist();n.sound(EquipmentSeries.Signal.CONTACT);
        p.getCooldowns().addCooldown(kit,20);
        p.getInventory().setChanged();p.inventoryMenu.broadcastChanges();
        ShelterService.hint(p,"В приборе "+fe+" FE · в руке "+returned+" FE · питание выключено");
    }
}
