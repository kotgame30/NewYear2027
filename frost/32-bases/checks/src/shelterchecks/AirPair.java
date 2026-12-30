package shelterchecks;

import frostbases.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.*;
import net.minecraft.world.scores.PlayerTeam;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import static frostbases.RaidPolicy.Action.*;
import static frostbases.StationMenu.*;
import static shelterchecks.Scenario.*;

/** Two real survival clients on the disposable loopback server. A single
 * visitor tries the same room with a sector pass, after expiry of the exit
 * grace period, as a teammate and finally as an intruder. The last exercise
 * uses ordinary client movement, including after the owner has logged out. */
final class AirPair {
    private static final BlockPos CORE=new BlockPos(96,10,96);
    private static final BlockPos SIGN=CORE.east(4).south(3),JET=SIGN.west(),FAN=SIGN.east();
    private static final BlockPos ENTRY=CORE.west(6).north(4),EXIT=ENTRY.south(7);
    private final Scenario q;
    private final ServerLevel w;
    private final ServerPlayer owner,visitor;
    private PlayerTeam allies;
    private int since,frontier;
    private double held;
    AirPair(Scenario q,ServerLevel w){this.q=q;this.w=w;owner=q.owner;visitor=q.guest;}
    private void next(int wait){since=q.ticks;q.next(wait);}
    private PowerNode node(BlockPos at){return (PowerNode)w.getBlockEntity(at);}
    private void key(int id){
        check(owner.containerMenu instanceof StationMenu m && m.clickMenuButton(owner,id),"control "+id);
    }
    private static ItemStack item(String id){
        var stack=new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("frostbases:"+id)));
        check(!stack.isEmpty(),id);return stack;
    }
    private void use(BlockPos pos,Direction side,double lift,ItemStack held,boolean sneak){
        q.hand(owner,held);
        var hit=new BlockHitResult(pos.getCenter().relative(side,.5).add(0,lift,0),side,pos,false);
        owner.setShiftKeyDown(sneak);
        try{
            var result=owner.gameMode.useItemOn(owner,w,owner.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
            check(result.consumesAction(),"use "+pos+" "+result);
        }finally{owner.setShiftKeyDown(false);}
    }
    private void behind(BlockPos pos){
        owner.teleportTo(w,pos.getX()+.5,10,pos.getZ()+2.38,180,25);
    }
    private void cabinet(BlockPos pos,int command){
        behind(pos);
        use(pos,Direction.SOUTH,0,pos.equals(SIGN)?Part.SPANNER.stack():ItemStack.EMPTY,!pos.equals(SIGN));
        key(command);
        if(owner.containerMenu!=owner.inventoryMenu)owner.closeContainer();
    }
    private void prepare(){
        for(int i=-2;i<=1;i++){
            var p=SIGN.offset(i,-1,0);
            w.removeBlock(p,false);w.setBlockAndUpdate(p.below(),Blocks.STONE_BRICKS.defaultBlockState());
            q.position(owner,p.above());
            if(i==-2){
                var pack=q.recipe("battery_standard");
                CustomData.update(DataComponents.CUSTOM_DATA,pack,t->t.putInt("remaining_fe",150000));
                use(p.below(),Direction.UP,0,pack,false);
                check(node(p)!=null && node(p).charge()>0,"real reserve");
            }else q.place(owner,p,"cable_standard");
        }
        // A disarmed air cannon issues a real marked-sector permit. Its
        // zero magazine means the first assignment after VIEW is PASS.
        for(var p:new BlockPos[]{JET,SIGN,FAN}){
            q.position(owner,p);
            q.place(owner,p,p.equals(SIGN)?"squall_standard":p.equals(JET)?"diffuser_standard":"blower_standard");
            check(node(p).front()==Direction.NORTH,"north port "+p);
        }
        q.position(owner,FAN);
    }
    private void enclose(){
        for(int x=-2;x<=3;x++)for(int y=0;y<=2;y++)for(int z=-5;z<=0;z++){
            if(y<2 && (x>-2 && x<3 && z>-5 && z<0 || z==0 && y==0 && x<2))continue;
            var at=SIGN.offset(x,y,z);
            check(w.isEmptyBlock(at),"clear test window "+at);
            w.setBlockAndUpdate(at,Blocks.GLASS.defaultBlockState());
        }
    }
    private void together(){
        owner.teleportTo(w,99.5,10,95.49,0,10);
    }
    private boolean clean(ServerPlayer p){
        return p.getHealth()>=20 && !p.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) && !p.hasEffect(MobEffects.DIG_SLOWDOWN);
    }
    private void closed(){
        check(!RaidPolicy.permits(visitor,CORE,CONFIGURE) && !RaidPolicy.permits(visitor,CORE,READ_CONTROLLER),
            "no controller rights");
    }
    private void grille(BlockPos at,Direction outward){
        var stand=at.getCenter().relative(outward,2.77);
        owner.teleportTo(w,stand.x,10,stand.z,outward.getOpposite().toYRot(),22);
        use(at.relative(outward.getOpposite()),outward,0,q.recipe("grille_standard").copyWithCount(1),true);
        check(node(at)!=null && node(at).front()==outward,"mounted grille "+at);
    }
    private void lift(BlockPos at,Direction outward){
        var stand=at.getCenter().relative(outward,2.77);
        owner.teleportTo(w,stand.x,10,stand.z,outward.getOpposite().toYRot(),17);
        use(at,outward,.395,ItemStack.EMPTY,false);
        check(w.getBlockState(at).getValue(BlockStateProperties.OPEN),"grip "+at);
    }
    private void beginDuct(){
        // Build backwards so each ordinary placement has a free stance.
        for(int i=6;i>=1;i--){
            var at=ENTRY.south(i);
            q.position(owner,at);q.place(owner,at,"duct_standard");
        }
        grille(ENTRY,Direction.NORTH);grille(EXIT,Direction.SOUTH);
    }
    private void marker(Item item){q.hand(visitor,item==Items.AIR?ItemStack.EMPTY:new ItemStack(item));}
    private boolean crawling(){return visitor.getPose()==Pose.SWIMMING && visitor.getBbHeight()<.8f;}
    void step(){
        switch(q.phase){
            case 1->{
                q.place(owner,CORE,"core_standard");q.use(owner,CORE);
                check(panel(owner).view().title().equals("Новое убежище"),"registration");next(1);
            }
            case 2->{
                if(!RaidPolicy.permits(owner,CORE,READ_CONTROLLER))return;
                check(!owner.isCreative() && !visitor.isCreative() && clean(owner) && clean(visitor),"survival pair");
                q.position(visitor,CORE.west(6));prepare();next(18);
            }
            case 3->{
                owner.teleportTo(w,103.75,10,99.5,90,28);
                use(FAN,Direction.EAST,0,item("frost_dose"),false);
                check(owner.getMainHandItem().isEmpty(),"load at the rotor handle");next(7);
            }
            case 4->{
                behind(JET);use(JET,Direction.SOUTH,0,item("resin_dose"),false);
                check(owner.getMainHandItem().isEmpty(),"load the independent jet");
                enclose();next(8);
            }
            case 5->{
                cabinet(JET,SWITCH);
                visitor.teleportTo(w,99.58,10,101.38,0,0);
                next(13);
            }
            case 6->{
                behind(SIGN);use(SIGN,Direction.SOUTH,0,Part.SPANNER.stack(),false);key(PERMIT);next(4);
            }
            case 7->{key(ASSIGN);next(4);}
            case 8->{
                key(DELIVERY+8);owner.closeContainer();closed();
                visitor.teleportTo(w,99.58,10,96.98,0,0);next(9);
            }
            case 9->{cabinet(JET,PUFF);together();next(50);}
            case 10->{
                check((node(JET).dial()&4)!=0 && clean(owner) && clean(visitor),"active resin, marked sector");
                cabinet(SIGN,PERMIT);together();next(17);
            }
            case 11->{check(clean(owner) && clean(visitor),"short exit grace");next(27);}
            case 12->{
                check(clean(owner) && visitor.hasEffect(MobEffects.DIG_SLOWDOWN),"same resin reaches the intruder only");
                closed();pass("independent nozzle, owner unaffected, real pass then exit grace then resin");
                var board=w.getScoreboard();
                allies=board.addPlayerTeam("qa_air");
                board.addPlayerToTeam(owner.getScoreboardName(),allies);
                board.addPlayerToTeam(visitor.getScoreboardName(),allies);
                next(130);
            }
            case 13->{
                check(owner.isAlliedTo(visitor) && clean(owner) && clean(visitor),"allied pair");
                cabinet(FAN,SettingDial.FUNCTION+1);together();next(50);
            }
            case 14->{
                int left=node(FAN).saveWithoutMetadata(w.registryAccess()).getCompound("post").getCompound("air").getInt("cells");
                check(left==16 && clean(owner) && clean(visitor),"32 cells, no harm to allies, left "+left);
                w.getScoreboard().removePlayerTeam(allies);next(30);
            }
            case 15->{
                check(clean(owner) && visitor.hasEffect(MobEffects.MOVEMENT_SLOWDOWN),"old air rechecks live alliance");
                closed();pass("the same occupied cells protect allies and test each new contact");
                q.position(visitor,CORE.west(2).north(5));beginDuct();next(15);
            }
            case 16->{lift(ENTRY,Direction.NORTH);lift(EXIT,Direction.SOUTH);q.position(owner,CORE);next(88);}
            case 17->{
                visitor.teleportTo(w,90.5,10,91.05,0,5);
                check(clean(visitor) && !visitor.isSpectator(),"visitor at the entrance");next(12);
            }
            case 18->{marker(Items.CYAN_DYE);next(0);}
            case 19->{
                check(q.ticks-since<185,"walk in "+visitor.position()+" "+visitor.getPose());
                if(visitor.getZ()<94)return;
                check(crawling(),"real entry pose");marker(Items.AIR);next(16);
            }
            case 20->{
                held=visitor.getZ();
                check(crawling() && held>=94 && held<95.6,"still in the first half "+held);
                frontier=(int)Math.floor(visitor.getBoundingBox().maxZ-.045)+1;
                check(!RaidPolicy.frozen(w,ENTRY),"the network was active");
                System.out.println("FROSTBASES SWITCH · owner leaves, only guest remains");
                owner.connection.disconnect(Component.literal("End local air shift"));next(20);
            }
            case 21->{
                check(w.getServer().getPlayerList().getPlayer(owner.getUUID())==null && RaidPolicy.frozen(w,ENTRY),
                    "actual owner logout, frozen shelter");
                check(crawling() && visitor.isAlive(),"survived the interruption");
                marker(Items.ORANGE_DYE);next(40);
            }
            case 22->{
                double front=visitor.getBoundingBox().maxZ;
                System.out.println("FROSTBASES DUCT held="+held+" front="+front+" wall="+frontier);
                check(crawling() && front<=frontier+.005 && front>=frontier-.12,"cannot cross to the next section");
                marker(Items.LIME_DYE);next(0);
            }
            case 23->{
                check(q.ticks-since<175,"retreat "+visitor.position()+" "+visitor.getPose());
                if(visitor.getZ()>91.25)return;
                marker(Items.AIR);next(20);
            }
            case 24->{
                check(clean(visitor) && visitor.isAlive() && visitor.getZ()<91.35 && visitor.getForcedPose()==null &&
                    visitor.getPose()==Pose.STANDING && w.noCollision(visitor,visitor.getBoundingBox()) &&
                    RaidPolicy.frozen(w,ENTRY),"walk back to the available side, no damage or stuck pose");
                pass("owner offline, no new duct branch, genuine reverse crawl and normal pose on exit");
                q.finish();
            }
            default->throw new IllegalStateException("unknown air phase "+q.phase);
        }
    }

    /** Vanilla held items signal only the operator of this disposable client.
     * Moving, blocked corrections and the pose itself use the ordinary game. */
    @EventBusSubscriber(modid="frostbases_checks",value=Dist.CLIENT)
    public static final class Keys {
        private static boolean driving;
        @SubscribeEvent public static void move(net.neoforged.neoforge.client.event.ClientTickEvent.Post event){
            if(!Boolean.getBoolean("frostbases.clientCheck") || !"airPair".equals(System.getProperty("frostbases.capture")))return;
            var mc=net.minecraft.client.Minecraft.getInstance();
            if(mc.player==null || mc.level==null || mc.getCurrentServer()==null ||
                !mc.getCurrentServer().ip.startsWith("127.0.0.1:") || mc.screen!=null)return;
            var held=mc.player.getMainHandItem();
            boolean enter=held.is(Items.CYAN_DYE),forward=held.is(Items.ORANGE_DYE),back=held.is(Items.LIME_DYE);
            if(!driving && !enter && !forward && !back)return;
            driving=enter || forward || back;
            double z=mc.player.getZ();
            mc.options.keyShift.setDown(enter && z<92.32);
            mc.options.keyUp.setDown(enter && z<94.05 || forward);
            mc.options.keyDown.setDown(back && z>91.14);
        }
    }
}
