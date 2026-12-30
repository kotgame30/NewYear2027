package shelterchecks;

import frostbases.*;
import static frostbases.RaidPolicy.Action.*;
import static frostbases.StationMenu.*;
import static shelterchecks.Scenario.*;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;

/** Disposable copies of the two human-playable worlds. Travel is accelerated
 * by the test. No test-generated item, block, power, role or owner is used. */
final class DuelPair {
    private static final BlockPos CORE=new BlockPos(96,10,96);
    private final BlockPos orange,cyan;
    private static final BlockPos EXCHANGE=new BlockPos(96,10,77);
    private final ServerLevel w;
    private final Scenario q;
    private final ServerPlayer master,scout;
    private final boolean second;
    private final BlockPos gun,monitor,spring,lens,beam,bank,bell;
    private long started;
    private ItemStack sheet;
    private boolean arrival;
    DuelPair(Scenario q,ServerLevel w,boolean second){
        this.q=q;this.w=w;this.second=second;
        master=second?q.guest:q.owner;scout=second?q.owner:q.guest;
        bank=pad(-3).south();lens=pad(0);beam=pad(1);
        monitor=pad(second?2:-2);spring=pad(second?-2:-1);
        gun=pad(second?-1:2).south().above();
        bell=pad(-8).north(second?15:19);
        orange=pad(-12).north(26);
        cyan=pad(0).north(26);
    }
    private BlockPos pad(int offset){return new BlockPos(96+(second?-1:1)*(offset+6),10,100);}
    private static Item part(String id){
        var item=BuiltInRegistries.ITEM.get(ResourceLocation.parse("frostbases:"+id));
        check(item!=Items.AIR,"registered fixture "+id);return item;
    }
    private PowerNode node(BlockPos pos){return (PowerNode)w.getBlockEntity(pos);}
    private CompoundTag tray(){return node(monitor).saveWithoutMetadata(w.registryAccess()).getCompound("post");}
    private int stock(){return node(gun).dial()>>4&7;}
    private int count(ServerPlayer p){return p.getInventory().countItem(part("impression"));}
    private static void select(ServerPlayer p,Item item){
        var inv=p.getInventory();
        check(p.containerMenu==p.inventoryMenu && p.inventoryMenu.getCarried().isEmpty(),"empty cursor");
        for(int i=0;i<36;i++){
            var stack=inv.getItem(i);
            if(item==Items.AIR?!stack.isEmpty():!stack.is(item))continue;
            if(i!=inv.selected)p.inventoryMenu.clicked(i<9?36+i:i,inv.selected,ClickType.SWAP,p);
            p.inventoryMenu.broadcastChanges();
            check(item==Items.AIR?p.getMainHandItem().isEmpty():p.getMainHandItem().is(item),"selected "+item);
            return;
        }
        throw new AssertionError("Missing physical item "+item+" in "+p.getInventory().items);
    }
    private void barrel(ServerPlayer p,BlockPos at){
        q.position(p,at);
        select(p,Items.AIR);
        q.use(p,at);
        check(p.containerMenu instanceof ChestMenu,"ordinary barrel at "+at);
    }
    private void collect(ServerPlayer p,BlockPos pos){
        barrel(p,pos);
        for(int i=0;i<27;i++)if(p.containerMenu.getSlot(i).hasItem())
            p.containerMenu.clicked(i,0,ClickType.QUICK_MOVE,p);
        p.closeContainer();
        check(((Container)w.getBlockEntity(pos)).isEmpty(),"all items actually taken");
        select(p,Items.WRITABLE_BOOK);
        var guide=p.getMainHandItem().get(DataComponents.WRITABLE_BOOK_CONTENT);
        check(guide!=null && guide.pages().size()==(p==master?4:3),"legible notebook pages");
        select(p,Items.AIR);
    }
    private BlockHitResult aim(ServerPlayer p,BlockPos at,Vec3 point){
        p.lookAt(Anchor.EYES,point);
        var hit=w.clip(new ClipContext(p.getEyePosition(),point,ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
        check(hit.getType()==HitResult.Type.BLOCK && hit.getBlockPos().equals(at),
            "aim at "+at+" from "+p.position()+" hit "+hit.getBlockPos()+" "+hit.getDirection());
        return hit;
    }
    private void use(ServerPlayer p,BlockHitResult hit){
        var result=p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
        check(result.consumesAction(),"physical contact "+hit.getBlockPos()+" "+result);
    }
    private void install(BlockPos at,String name){
        select(master,part(name));
        int before=master.getMainHandItem().getCount();
        master.teleportTo(w,at.getX()+.5,10,at.getZ()-(at.equals(gun)?.92:2.4),0,28);
        BlockPos support=at.below();
        var hit=aim(master,support,support.getCenter().add(0,at.equals(gun)?.17:.48,0));
        check(hit.getDirection()==Direction.UP,"upper mounting surface "+at);
        use(master,hit);
        check(master.getMainHandItem().getCount()==before-1 && w.getBlockEntity(at)!=null,"paid install "+name);
        if(!at.equals(CORE) && !name.equals("cable"))check(node(at).front()==Direction.NORTH,"orientation "+at);
    }
    private void layout(){
        install(bank,"battery");
        check(node(bank).charge()==150000,"the actual starter battery");
        for(int i=-2;i<=2;i++)install(pad(i).south(),"cable");
        install(gun,second?"ratchet":"lancer");
        install(lens,"lens");install(beam,"beam");
        install(monitor,"viewer");install(spring,"dummy");
        check(master.getInventory().countItem(part("cable"))==0,"five physical links");
    }
    private void load(){
        select(master,Part.ROUND.item());
        master.teleportTo(w,gun.getX()+.68,10,gun.getZ()+2.65,180,4);
        use(master,aim(master,gun,gun.getCenter().add(.18,-.16,.36)));
        check(stock()==2 && master.getMainHandItem().isEmpty(),"paid rear tray");
    }
    private void key(int id){
        check(master.containerMenu instanceof StationMenu m && m.clickMenuButton(master,id),"owner action "+id);
    }
    private void cabinet(BlockPos at,int button){
        select(master,Part.SPANNER.item());
        master.teleportTo(w,at.getX()+.5,10,at.getZ()-2.35,0,15);
        q.use(master,at);key(button);
        master.closeContainer();select(master,Items.AIR);
    }
    private void screen(){
        select(master,Items.AIR);
        master.teleportTo(w,monitor.getX()-.58,10,monitor.getZ()-2.35,0,19);
        q.use(master,monitor);
        check(master.containerMenu instanceof StationMenu,"local screen");
        master.containerMenu.broadcastChanges();
    }
    private void pull(){
        scout.setShiftKeyDown(true);
        var lip=monitor.getCenter().add(0,-.27,-.4075);
        var hit=aim(scout,monitor,lip);
        scout.gameMode.useItemOn(scout,w,scout.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
        check(scout.containerMenu==scout.inventoryMenu,"no control from the tray");
    }
    private void privatePost(){
        check(!RaidPolicy.permits(scout,CORE,READ_CONTROLLER) && !RaidPolicy.permits(scout,CORE,CONFIGURE),
            "the other player has no controller rights");
    }


    void step(){
        switch(q.phase){
            case 1->{
                if(!arrival){
                    arrival=true;
                    master.teleportTo(w,96.5,10,42.5,0,-9);
                    scout.teleportTo(w,96.5,10,65.5,0,-2);
                    q.delay=65;return;
                }
                check(w.getSharedSpawnPos().equals(new BlockPos(96,10,42)) && w.getBlockState(CORE.below()).is(Blocks.GOLD_BLOCK)
                    && w.getBlockState(gun.below(2)).is(Blocks.RED_CONCRETE) && w.getBlockState(beam.north(8)).is(Blocks.AMETHYST_BLOCK),
                    "fresh matching Negative template and distant protected spawn "+w.getSharedSpawnPos());
                check(!master.isCreative() && !scout.isCreative() && !RaidPolicy.permits(master,CORE,READ_CONTROLLER),
                    "unregistered fresh survival users");
                q.position(master,orange);q.position(scout,cyan);q.next(16);
            }
            case 2->{
                collect(master,orange);collect(scout,cyan);
                check(master.getInventory().countItem(Items.PAPER)==1 && master.getInventory().countItem(part("core"))==1
                    && scout.getInventory().countItem(Items.SHIELD)==1 && scout.getInventory().countItem(Items.PAPER)==0,
                    "one sheet and one core, one shield");
                pass("both ordinary barrel kits including notebook pages, no QA grants");
                q.position(master,CORE);
                scout.teleportTo(w,pad(0).getX()+.5,10,86.5,0,0);
                started=w.getGameTime();
                q.next(18);
            }
            case 3->{
                // The lab jumped from spawn to the cupboards and then here.
                // Wait for ordinary view-distance loading, as a walker would.
                for(int cx=5;cx<=7;cx++)for(int cz=5;cz<=7;cz++){
                    if(w.getChunkSource().getChunkNow(cx,cz)==null){
                        check(w.getGameTime()-started<560,"still loading claim chunk "+cx+","+cz);
                        q.delay=4;return;
                    }
                }
                install(CORE,"core");q.use(master,CORE);
                var menu=panel(master).view();
                check(menu.title().equals("Новое убежище") &&
                    menu.lines().stream().anyMatch(x->x.text().startsWith("Закрепить") && x.enabled()),
                    "actual registration UI after all chunks loaded "+menu);
                started=w.getGameTime();
                q.next(1);
            }
            case 4->{
                check(w.getGameTime()-started<400,"waiting for client registration");
                if(!RaidPolicy.permits(master,CORE,READ_CONTROLLER))return;
                master.closeContainer();privatePost();
                layout();q.next(18);
            }
            case 5->{
                for(var at:new BlockPos[]{lens,beam,monitor})check((node(at).dial()&3)==3,"live device "+at);
                check((node(gun).dial()&1)==0 && (node(spring).dial()&1)==0,"both installations start safe");
                load();cabinet(spring,SWITCH);q.next(12);
            }
            case 6->{cabinet(gun,SettingDial.FUNCTION+2);q.next(10);}
            case 7->{
                cabinet(gun,SWITCH);
                master.teleportTo(w,pad(0).getX()+.5,10,95.35,0,3);
                q.next(154);
            }
            case 8->{
                check((node(gun).dial()&3)==3 && stock()==2 && scout.getHealth()==20 && (node(beam).dial()&4)==0,
                    "blue wait mark sheltered from armed post, charge "+stock()+" hp "+scout.getHealth());
                pass("real hand-built five-cable station, loaded from back, waiting mark safe");
                screen();q.next(12);
            }
            case 9->{
                key(EXPOSE);
                check(tray().getBoolean("trayPaper") && master.getInventory().countItem(Items.PAPER)==0,"sole blank in tray");
                master.closeContainer();
                var start=bell.north(2);
                check(w.getBlockState(start.below()).is(Blocks.ORANGE_GLAZED_TERRACOTTA) &&
                    w.getBlockState(scout.blockPosition().below()).is(Blocks.LIGHT_BLUE_CONCRETE),
                    "both starting marks");
                master.teleportTo(w,start.getX()+.5,10,start.getZ()+.5,0,24);
                q.next(10);
            }
            case 10->{
                use(master,aim(master,bell,bell.getCenter()));
                scout.teleportTo(w,beam.getX()+.5,10,95.55,0,8);
                started=w.getGameTime();q.next(7);
            }
            case 11->{
                check(tray().hasUUID("trayPhoto") && (node(monitor).dial()&(1<<22))!=0
                    && (node(spring).dial()>>>7&7)==6 && (node(beam).dial()&4)!=0
                    && count(master)+count(scout)==0, "one sensor edge, physical print and dummy");
                q.next(0);
            }
            case 12->{
                check(w.getGameTime()-started<85,"live defence timeout "+node(gun).dial()+" stock "+stock());
                if(stock()==2 || scout.getHealth()==20)return;
                pass("armed "+node(gun).type()+" covered the actual beam mark, remaining charges "+stock());
                scout.teleportTo(w,monitor.getX()+.5,10,monitor.getZ()-2.35,0,28);
                screen();q.next(11);
            }
            case 13->{started=w.getGameTime();q.next(0);}
            case 14->{
                var age=w.getGameTime()-started;
                check(age<55,"time at lip");
                pull();
                if(second){
                    if(age<12){q.delay=0;return;}
                    key(EJECT);
                }else if(count(scout)==0){q.delay=0;return;}
                scout.setShiftKeyDown(false);
                check(count(master)==(second?1:0) && count(scout)==(second?0:1) && (second || age>=20)
                    && !tray().getBoolean("trayPaper") && !tray().hasUUID("trayPhoto"),"one actual holder");
                master.closeContainer();privatePost();q.next(10);
            }
            case 15->{
                var holder=second?master:scout;
                select(holder,part("impression"));
                sheet=holder.getMainHandItem().copy();
                holder.gameMode.useItem(holder,w,holder.getMainHandItem(),InteractionHand.MAIN_HAND);
                check(holder.containerMenu instanceof PrintMenu && holder.containerMenu.stillValid(holder),"winner reads sole print");
                q.next(12);
            }
            case 16->{
                var holder=second?master:scout;
                holder.closeContainer();barrel(holder,EXCHANGE);
                var menu=holder.containerMenu;
                int index=27;
                while(index<menu.slots.size() && !ItemStack.matches(menu.getSlot(index).getItem(),sheet))index++;
                check(index<menu.slots.size(),"print still held");
                menu.clicked(index,0,ClickType.QUICK_MOVE,holder);
                holder.closeContainer();
                check(count(master)+count(scout)==0 && ItemStack.matches(sheet,((Container)w.getBlockEntity(EXCHANGE)).getItem(0)),
                    "same original deposited in the public barrel");
                privatePost();
                pass("ordinary "+(second?"reversed owner":"scout")+" won the race and delivered the sole original");
                q.finish();
            }
            default->throw new AssertionError("duel phase "+q.phase);
        }
    }
}
