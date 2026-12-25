package shelterchecks;

import java.util.List;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.capabilities.Capabilities;

/** Called by the parent QA mode with a disposable pad. Use the same game-mode
 * entry points as a human; no private fields, menu bypasses or forged seal NBT. */
final class SealQa {
    private static ResourceLocation id(String key){return ResourceLocation.fromNamespaceAndPath("frostbases",key);}
    private static ItemStack kit(String key){return new ItemStack(BuiltInRegistries.ITEM.get(id(key)));}
    private static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    private static void hand(ServerPlayer p,ItemStack s){p.getInventory().setItem(p.getInventory().selected,s);}
    private static void aim(ServerLevel w,ServerPlayer p,BlockPos at){
        p.teleportTo(w,at.getX()+.5,at.getY(),at.getZ()-2.35,0,0);
        p.lookAt(Anchor.EYES,Vec3.atCenterOf(at));p.setDeltaMovement(Vec3.ZERO);
    }
    private static InteractionResult use(ServerLevel w,ServerPlayer p,BlockPos at,Direction face,boolean sneak){
        var target=Vec3.atCenterOf(at).add(Vec3.atLowerCornerOf(face.getNormal()).scale(.49));
        p.lookAt(Anchor.EYES,target);p.setShiftKeyDown(sneak);
        try{return p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,new BlockHitResult(target,face,at,false));}
        finally{p.setShiftKeyDown(false);}
    }
    private static ItemStack recipe(ServerLevel w,String key){
        return w.getRecipeManager().byKey(id(key)).orElseThrow().value().getResultItem(w.registryAccess()).copyWithCount(1);
    }
    private static boolean block(ServerLevel w,BlockPos p,String key){return w.getBlockState(p).is(BuiltInRegistries.BLOCK.get(id(key)));}
    private static boolean broken(ServerLevel w,BlockPos p){return w.getBlockState(p).toString().contains("broken=true");}
    private static final String[] SERIES={"standard","despicable","phineas"};
    private static final String[] MOUNTS={"wall","floor","ceiling"};
    private static BlockPos decoy(BlockPos origin,int i){return origin.offset(5+i*4,i==2?2:0,3);}
    private static boolean dropped(ServerLevel w,BlockPos at,String series){
        return w.getEntitiesOfClass(ItemEntity.class,new AABB(at).inflate(2)).stream().anyMatch(entity->{
            ItemStack item=entity.getItem();
            return item.is(BuiltInRegistries.ITEM.get(id("decoy_lens"))) &&
                series.equals(item.getOrDefault(DataComponents.BLOCK_STATE,BlockItemStateProperties.EMPTY).properties().get("series"));
        });
    }
    /** @return the number of game ticks before the next stage; -1 means completed.
     * Stages 0..10. origin must be a free area, not another player's shelter. */
    static int step(ServerLevel w,ServerPlayer owner,ServerPlayer guest,BlockPos origin,int phase){
        BlockPos door=origin,seal=door.north();
        check(owner.isAlive() && guest.isAlive(),"seal phase "+phase+" actors alive: owner="+owner.isAlive()+", guest="+guest.isAlive());
        switch(phase){
            case 0->{
                // This entire pad belongs to the disposable test only.
                for(int x=-4;x<=15;x++)for(int z=-5;z<=6;z++){
                    var cell=origin.offset(x,-1,z);w.getChunkAt(cell);
                    w.setBlockAndUpdate(cell,Blocks.STONE_BRICKS.defaultBlockState());
                }
                aim(w,owner,door);hand(owner,new ItemStack(Items.OAK_DOOR));
                check(use(w,owner,door.below(),Direction.UP,false).consumesAction()&&
                    w.getBlockState(door).is(Blocks.OAK_DOOR),"ordinary wooden door installed");
                aim(w,owner,door);hand(owner,kit("mechanical_seal"));
                var placed=use(w,owner,door,Direction.NORTH,true);
                check(placed.consumesAction() && block(w,seal,"mechanical_seal"),
                    "physical seal attached to closed door: result="+placed+", door="+w.getBlockState(door)
                    +", seal="+w.getBlockState(seal)+", hand="+owner.getMainHandItem()+", alive="+owner.isAlive()
                    +", mayBuild="+owner.mayBuild()+", distanceOK="+owner.canInteractWithBlock(door,0));
                check(owner.getMainHandItem().isEmpty() && !broken(w,seal),"one seal item used");
                return 4;
            }
            case 1->{
                aim(w,owner,door);hand(owner,ItemStack.EMPTY);use(w,owner,door,Direction.NORTH,false);
                check(w.getBlockState(door).getValue(BlockStateProperties.OPEN),"owner opened actual door");
                return 6;
            }
            case 2->{
                check(!broken(w,seal),"owner opening did not revoke mechanical seal");
                aim(w,owner,door);use(w,owner,door,Direction.NORTH,false);
                check(!w.getBlockState(door).getValue(BlockStateProperties.OPEN),"owner closes");
                return 6;
            }
            case 3->{
                check(!broken(w,seal),"owner close still intact");
                aim(w,guest,door);hand(guest,ItemStack.EMPTY);use(w,guest,door,Direction.NORTH,false);
                check(w.getBlockState(door).getValue(BlockStateProperties.OPEN),"guest opens freely: no lock/claim");
                return 6;
            }
            case 4->{
                check(broken(w,seal),"actual foreign opening left irreversible witness");
                var be=w.getBlockEntity(seal);check(be!=null,"persistent mechanical witness");
                var tag=be.saveWithoutMetadata(w.registryAccess());
                check(tag.getAllKeys().stream().allMatch(k->List.of("installer","entrance","own_open").contains(k))
                    && tag.hasUUID("installer")&&tag.getUUID("installer").equals(owner.getUUID())
                    && !tag.toString().contains(guest.getUUID().toString()),"save has only installer/entrance, never visitor identity");
                check(be.getUpdateTag(w.registryAccess()).isEmpty(),"no private coordinates/installer on block entity update");
                aim(w,guest,door);use(w,guest,door,Direction.NORTH,false);
                aim(w,guest,seal);hand(guest,kit("mechanical_seal"));
                use(w,guest,seal,Direction.NORTH,false);
                check(broken(w,seal)&&guest.getMainHandItem().getCount()==1,"guest cannot erase witness");
                return 4;
            }
            case 5->{
                aim(w,owner,seal);hand(owner,kit("mechanical_seal"));
                check(!w.getBlockState(door).getValue(BlockStateProperties.OPEN),"entrance closed before re-seal");
                use(w,owner,seal,Direction.NORTH,false);
                check(!broken(w,seal)&&owner.getMainHandItem().isEmpty(),"owner re-seals by spending one fresh seal");
                return 4;
            }
            case 6->{
                aim(w,guest,door);hand(guest,ItemStack.EMPTY);
                check(guest.gameMode.destroyBlock(door),"seal has no protection against physical removal of door");
                return 8;
            }
            case 7->{
                check(broken(w,seal),"door destruction leaves broken seal");
                for(int i=0;i<3;i++){
                    var at=decoy(origin,i);Direction face=i==0?Direction.NORTH:i==1?Direction.UP:Direction.DOWN;
                    var support=at.relative(face.getOpposite());
                    w.setBlockAndUpdate(support,Blocks.STONE_BRICKS.defaultBlockState());
                    aim(w,owner,at);hand(owner,recipe(w,"decoy_lens_"+SERIES[i]));
                    check(use(w,owner,support,face,false).consumesAction() && block(w,at,"decoy_lens"),
                        "decoy real placement "+SERIES[i]+" "+MOUNTS[i]);
                    check(w.getBlockState(at).toString().contains("series="+SERIES[i]) &&
                        w.getBlockState(at).toString().contains("mount="+MOUNTS[i]),"series and mount preserved");
                    check(w.getBlockEntity(at)==null,"no camera identity/block entity");
                    for(Direction d:Direction.values())
                        check(w.getCapability(Capabilities.EnergyStorage.BLOCK,at,d)==null,"no fake FE port");
                }
                return 8;
            }
            case 8->{
                var at=decoy(origin,0);aim(w,guest,at);hand(guest,ItemStack.EMPTY);
                use(w,guest,at,Direction.NORTH,false);
                check(guest.containerMenu==guest.inventoryMenu,"guest cannot open a nonexistent camera");
                // Destroy each actual decoy; the recovered item keeps the finish, never a real lens.
                for(int i:new int[]{0,2}){
                    at=decoy(origin,i);aim(w,guest,at);hand(guest,new ItemStack(Items.IRON_PICKAXE));
                    check(guest.gameMode.destroyBlock(at)&&dropped(w,at,SERIES[i]),"decoy recovery "+SERIES[i]);
                }
                var support=decoy(origin,1).below();
                aim(w,guest,decoy(origin,1));check(guest.gameMode.destroyBlock(support),"remove fake camera floor support");
                return 8;
            }
            case 9->{
                var at=decoy(origin,1);
                check(w.isEmptyBlock(at)&&dropped(w,at,SERIES[1]),"floor decoy falls and returns proper shell");
                // A freestanding cache entrance also has builder provenance; it must
                // remain freely openable but a visitor cannot impersonate its installer.
                for(int i=0;i<2;i++){
                    BlockPos entry=origin.offset(5+i*4,0,-3);BlockPos witness=entry.north();
                    var item=i==0?Items.OAK_TRAPDOOR:Items.OAK_FENCE_GATE;
                    var expected=i==0?Blocks.OAK_TRAPDOOR:Blocks.OAK_FENCE_GATE;
                    aim(w,owner,entry);hand(owner,new ItemStack(item));
                    check(use(w,owner,entry.below(),Direction.UP,false).consumesAction()&&w.getBlockState(entry).is(expected),"actual entrance " + item);
                    aim(w,guest,entry);hand(guest,kit("mechanical_seal"));
                    var refused=use(w,guest,entry,Direction.NORTH,true);
                    check(w.isEmptyBlock(witness)&&guest.getMainHandItem().getCount()==1,"foreign entrance provenance " + item+", result="+refused);
                    aim(w,owner,entry);hand(owner,kit("mechanical_seal"));
                    var placed=use(w,owner,entry,Direction.NORTH,true);
                    check(block(w,witness,"mechanical_seal")&&owner.getMainHandItem().isEmpty(),"owner seals own entrance " + item+", result="+placed);
                }
                System.out.println("FROSTBASES OK passive seal: owner quiet, foreign opening/destruction recorded, private tag, replacement; trapdoor and fence gate provenance; decoy camera three finishes and mounts, no FE or menus, recovered shells");
                return -1;
            }
            default->throw new AssertionError("Unexpected seal QA phase "+phase);
        }
    }
}
