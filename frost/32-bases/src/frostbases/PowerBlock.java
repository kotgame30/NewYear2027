package frostbases;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.material.*;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.*;

class PowerBlock extends Block implements EntityBlock {
    final PowerType type;
    static final BooleanProperty LINED=BooleanProperty.create("lined");

    static PowerBlock create(PowerType type) {
        return switch (type) {
            case CABLE -> new Wire();
            case HATCH, LOCK, SHUTTER, SECRET -> new GateBlock(type);
            case LAMP -> new Lamp();
            case DAMPER, GRILLE -> new AirBlock(type);
            case DUCT -> new AirBlock.Pipe();
            case BLOWER -> new AirBlock.Casing();
            default -> type.recess()?new Recess(type):new PowerBlock(type);
        };
    }

    PowerBlock(PowerType type) {
        super(properties(type));
        this.type = type;
        var state = defaultBlockState().setValue(Equipment.SERIES, EquipmentSeries.STANDARD);
        if(type.recess())state=state.setValue(LINED,false);
        if (type != PowerType.CABLE && type != PowerType.DUCT) state = state.setValue(facingKey(), Direction.NORTH);
        registerDefaultState(state);
    }
    private static Properties properties(PowerType type) {
        var p = Properties.of().strength(type == PowerType.CABLE ? Conduit.BARE.hardness() : 5f, type.paired() ? 1200f : 6f)
            .noOcclusion().noLootTable().pushReaction(PushReaction.BLOCK).sound(SoundType.METAL);
        if(type.trap())p.dynamicShape().isSuffocating((s,l,b)->false).isViewBlocking((s,l,b)->false).isRedstoneConductor((s,w,pos)->false);
        if(type.camera())p.dynamicShape().isSuffocating((s,l,b)->false).isViewBlocking((s,l,b)->false);
        if(type.recess())p.isRedstoneConductor((s,w,pos)->false);
        if(type.air())p.isSuffocating((s,l,b)->false).isViewBlocking((s,l,b)->false).isRedstoneConductor((s,l,b)->false);
        if (type.door()) p.strength(GateBlock.hardness(type),1200).isSuffocating((s,l,b)->false);
        return type == PowerType.LAMP ? p.lightLevel(s -> s.getValue(BlockStateProperties.LIT) ? 15 : 0) : p;
    }
    DirectionProperty facingKey() { return Equipment.FACING; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(Equipment.SERIES, Equipment.FACING);
    }
    /** Public physical support, independent of owner, power and style. */
    static Direction cameraMount(Level world,BlockPos pos,Direction front) {
        Direction back=front.getOpposite();
        if(supportsBracket(world,pos,back))return back;
        if(supportsBracket(world,pos,Direction.DOWN))return Direction.DOWN;
        return supportsBracket(world,pos,Direction.UP)?Direction.UP:null;
    }
    private static boolean bracketChunk(Level world,BlockPos at) {
        return world instanceof net.minecraft.server.level.ServerLevel server ?
                server.getChunkSource().getChunkNow(at.getX()>>4,at.getZ()>>4)!=null : world.hasChunkAt(at);
    }
    private static boolean supportsBracket(Level world,BlockPos pos,Direction side) {
        var at=pos.relative(side);
        if(!bracketChunk(world,at))return false;
        var support=world.getBlockState(at);
        // Two opposed camera brackets are not each other's bearing wall.
        if(support.getBlock() instanceof DecoyLens ||
            support.getBlock() instanceof PowerBlock instrument && instrument.type.camera())return false;
        return support.isFaceSturdy(world,at,side.getOpposite()) || side!=Direction.UP &&
            support.getBlock() instanceof PowerBlock wire && wire.type==PowerType.CABLE;
    }
    static boolean mountAreaLoaded(Level world,BlockPos pos,Direction front){
        // Both vertical supports share this chunk. A neighbour still
        // loading is never evidence that a mounted device should drop.
        return bracketChunk(world,pos) && bracketChunk(world,pos.relative(front.getOpposite()));
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        var state = defaultBlockState().setValue(Equipment.SERIES, Equipment.Kit.series(ctx.getItemInHand()));
        if (type == PowerType.CABLE) return state;
        // A wall panel follows its supporting surface even when placed at an angle.
        var face = ctx.getClickedFace();
        var facing = type.airway() || type == PowerType.LAMP || (type.wall() || type == PowerType.METER || type == PowerType.REMOTE || type == PowerType.CALL || type == PowerType.INLET) && face.getAxis().isHorizontal()
            ? face : ctx.getHorizontalDirection().getOpposite();
        return state.setValue(facingKey(), facing);
    }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter w, BlockPos pos, CollisionContext ctx) {
        if(type.trap())return TrapGeometry.shape(type,state.getValue(Equipment.FACING),w,pos,false);
        if (WallCover.lined(state))return Shapes.block();
        if(type.camera() && w instanceof Level world){
            var facing=state.getValue(Equipment.FACING);
            return MachineOutline.of(type,facing,cameraMount(world,pos,facing));
        }
        if (type.station()) return Station.shape(type,state.getValue(Equipment.FACING));
        if (type == PowerType.CHARGER)return box(1,0,1,15,12,15);
        if (type == PowerType.SHREDDER)return box(1,0,1,15,14,15);
        if (type == PowerType.SOLAR) return box(0,0,0,16,13,16);
        if (type == PowerType.CRANK || type == PowerType.CELL) return box(1,0,1,15,14,15);
        if (type != PowerType.METER && type != PowerType.REMOTE && type != PowerType.CALL) return Shapes.block();
        return switch (state.getValue(Equipment.FACING)) {
            case SOUTH -> box(0,0,0,16,16,6);
            case WEST -> box(10,0,0,16,16,16);
            case EAST -> box(0,0,0,6,16,16);
            default -> box(0,0,10,16,16,16);
        };
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new PowerNode(pos, state); }

    @Override public void setPlacedBy(Level w, BlockPos pos, BlockState state, LivingEntity who, ItemStack stack) {
        if (who instanceof ServerPlayer p && w.getBlockEntity(pos) instanceof PowerNode n) {
            n.install(p, PowerKit.carried(stack, type));
            if(n.station!=null)n.station.unpack(stack);
            if(type.trap())n.station.trap.placed(p);
        }
    }
    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState s, Level w, BlockPos pos,
            Player p, InteractionHand hand, BlockHitResult hit) {
        if(type.trap() && (Part.wrench(stack) || PhysicalPanel.selector(stack) || type==PowerType.DROP_FLOOR && !p.isShiftKeyDown() &&
                WallCover.material(stack)!=null)){
            if(p instanceof ServerPlayer sp && w.getBlockEntity(pos) instanceof PowerNode node)
                node.station.use(sp,stack,hit);
            return ItemInteractionResult.sidedSuccess(w.isClientSide);
        }
        if(type.station() && p instanceof ServerPlayer sp && w.getBlockEntity(pos) instanceof PowerNode node &&
            node.station.supply.tryUse(sp,stack,hit))return ItemInteractionResult.sidedSuccess(false);
        if(type.storage() && hand==InteractionHand.MAIN_HAND && !p.isShiftKeyDown() &&
            Part.wrench(p.getOffhandItem()) && stack.getItem() instanceof PowerKit kit && kit.type.storage()){
            if(p instanceof ServerPlayer sp && w.getBlockEntity(pos) instanceof PowerNode node)
                SupplyService.swap(node,sp,stack,hit);
            return ItemInteractionResult.sidedSuccess(w.isClientSide);
        }
        if (stack.getItem() instanceof BlockItem && (type.air() ||
            type==PowerType.DIFFUSER && stack.getItem() instanceof PowerKit part && part.type.air()))
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        if(!type.air() && !type.turret() && !p.isShiftKeyDown() && (Part.wrench(stack) || type.portable() && (Part.PACK.is(stack) || Part.RADIO.is(stack)) ||
                type==PowerType.DISPATCH && Part.AERIAL.is(stack))){
            if(p instanceof ServerPlayer sp && w.getBlockEntity(pos) instanceof PowerNode node){
                if(node.fittings!=null && (node.lined() || type.embedded() || type.portable()))FittingMenu.open(node,sp);
                else if(type==PowerType.INLET)node.panel.reverse(sp);
                else if(type.access())node.access.interact(sp,hand);
                else if(node.station!=null && type!=PowerType.LAST_SEAL && node.permitted(sp))StationMenu.open(node.station,sp);
                else node.open(sp);
            }
            return ItemInteractionResult.sidedSuccess(w.isClientSide);
        }
        if(type.plant() && !p.isShiftKeyDown() && (!(stack.getItem() instanceof BlockItem) ||
            type==PowerType.FABRICATOR && Pattern.component(stack))){
            if(p instanceof ServerPlayer sp && w.getBlockEntity(pos) instanceof PowerNode node)node.plant.use(sp,stack,hit);
            return ItemInteractionResult.sidedSuccess(w.isClientSide);
        }
        if (stack.getItem() instanceof Finder) return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        if (type.station() && ((type==PowerType.SLUICE || type==PowerType.CISTERN) && stack.is(Items.SNOW_BLOCK) && !p.isShiftKeyDown() || type==PowerType.SNARE && stack.is(net.minecraft.world.item.Items.STRING) || !(stack.getItem() instanceof BlockItem)) && !(stack.getItem() instanceof FieldTools)) {
            if (p instanceof ServerPlayer sp && w.getBlockEntity(pos) instanceof PowerNode node)
                node.station.use(sp,stack,hit);
            return ItemInteractionResult.sidedSuccess(w.isClientSide);
        }
        if (stack.getItem() instanceof FieldTools) return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        if (LineProbe.supports(type) && !p.isShiftKeyDown() && PhysicalPanel.selector(stack)) {
            if (p instanceof ServerPlayer sp && w.getBlockEntity(pos) instanceof PowerNode node)
                LineProbe.start(node,sp);
            return ItemInteractionResult.sidedSuccess(w.isClientSide);
        }
        if (type.engine() && !p.isShiftKeyDown() && PowerNode.fuel(stack)) {
            if (p instanceof ServerPlayer sp && w.getBlockEntity(pos) instanceof PowerNode node)
                PhysicalPanel.feedOrSwitch(node,sp,stack,hit);
            return ItemInteractionResult.sidedSuccess(w.isClientSide);
        }
        if (type.door() && !p.isShiftKeyDown() && WallCover.accepts(type==PowerType.SECRET,stack)) {
            if (p instanceof ServerPlayer sp && w.getBlockEntity(pos) instanceof PowerNode node)
                node.access.paint(sp,stack,pos);
            return ItemInteractionResult.sidedSuccess(w.isClientSide);
        }
        if (type.access() && (p.isShiftKeyDown() || !(stack.getItem() instanceof BlockItem))) {
            if (p instanceof ServerPlayer sp && w.getBlockEntity(pos) instanceof PowerNode node)
                if (!InatorButton.press(node,sp,hit)) node.access.interact(sp, hand);
            return ItemInteractionResult.sidedSuccess(w.isClientSide);
        }
        if (type == PowerType.CABLE && Part.CUTTERS.is(stack)) {
            if (p instanceof ServerPlayer sp && w.getBlockEntity(pos) instanceof PowerNode n) n.adjust(sp, hit);
            return ItemInteractionResult.sidedSuccess(w.isClientSide);
        }
        // Aiming at a socket with a lead or a lamp is an explicit wiring action. Otherwise
        // right-click opens the cabinet, including when holding another machine. Sneak to build.
        if (type == PowerType.CABLE && stack.getItem() instanceof BlockItem)
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        if (attachment(stack) || stack.getItem() instanceof PowerKit kit && kit.type == PowerType.METER &&
                hit.getDirection().getAxis().isHorizontal()) {
            Direction face = hit.getDirection(), front = s.getValue(facingKey());
            if (type.socket(front, face)) return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
            if (type!=PowerType.SECRET && (face!=front || !p.isShiftKeyDown())) return guide(type,p,w);
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }
    static boolean attachment(ItemStack stack) {
        return stack.getItem() instanceof PowerKit kit && (kit.type == PowerType.CABLE || kit.type == PowerType.LAMP);
    }
    static ItemInteractionResult guide(PowerType type, Player p, Level w) {
        if (p instanceof ServerPlayer)
            p.displayClientMessage(net.minecraft.network.chat.Component.translatable("power.frostbases.port." + type.id()), true);
        return ItemInteractionResult.sidedSuccess(w.isClientSide);
    }
    @Override protected boolean triggerEvent(BlockState state, Level level, BlockPos pos, int id, int value) {
        var be=level.getBlockEntity(pos);
        return be instanceof PowerNode n && n.motionEvent(id) || LineProbe.event(be,id,value) ||
            InatorButton.event(be,id) || super.triggerEvent(state,level,pos,id,value);
    }
    @Override protected InteractionResult useWithoutItem(BlockState s, Level w, BlockPos pos, Player who, BlockHitResult hit) {
        if (who instanceof ServerPlayer p && w.getBlockEntity(pos) instanceof PowerNode n) {
            if(n.plant!=null)n.plant.use(p,p.getMainHandItem(),hit);
            else if(n.station!=null)n.station.use(p,p.getMainHandItem(),hit);
            else PhysicalPanel.use(n,p,hit);
        }
        return InteractionResult.sidedSuccess(w.isClientSide);
    }
    @Override protected boolean hasAnalogOutputSignal(BlockState state){return type!=null && type.comparator();}
    @Override protected int getAnalogOutputSignal(BlockState state,Level level,BlockPos pos){
        return type.comparator() && level.getBlockEntity(pos) instanceof PowerNode n?n.indication():0;
    }
    @Override protected boolean isSignalSource(BlockState state) { return type == PowerType.METER || type.sourceSignal(); }
    @Override protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction dir) {
        if((type==PowerType.SEQUENCER || type==PowerType.ESCAPE) && dir!=state.getValue(Equipment.FACING).getOpposite())return 0;
        if(type.sourceSignal() && level.getBlockEntity(pos) instanceof PowerNode unit){
            if(!unit.active || unit.station==null)return 0;
            if(type==PowerType.TRIP){
                // Direction points from receiver to source. A tongue facing
                // the door must not power it. A lintel mount instead keeps
                // its support quiet and leaves the exposed face available.
                var front=state.getValue(Equipment.FACING);
                var door=unit.station.contactDoor;
                boolean lintel=door!=null && door.getY()<pos.getY();
                if(dir==(lintel?front:front.getOpposite()))return 0;
            }
            return unit.station.output;
        }
        return type == PowerType.METER && dir != state.getValue(Equipment.FACING) &&
            level.getBlockEntity(pos) instanceof PowerNode n && n.panel.cut && n.active ? 15 : 0;
    }
    @Override protected void tick(BlockState state, net.minecraft.server.level.ServerLevel level,
            BlockPos pos, net.minecraft.util.RandomSource random) {
        if(type.trap() && level.getBlockEntity(pos) instanceof PowerNode node)node.station.trap.spring();
        if((type.bracket() || type.turret()) && level.getBlockEntity(pos) instanceof PowerNode n &&
            (type.turret() || n.trackedMount()) && n.unsupported() &&
            (type.turret()?level.hasChunkAt(pos.below()):mountAreaLoaded(level,pos,n.front()))){
            var service=ShelterService.forLevel(level);
            if(service!=null && !service.paused() && !service.reserved(pos) && n.editableFootprint()){
                level.destroyBlock(pos,true);
                return;
            }
        }
        if (type == PowerType.METER || type.sourceSignal()) level.updateNeighborsAt(pos,this);
        if(type.comparator())level.updateNeighbourForOutputSignal(pos,this);
    }
    @Override protected void neighborChanged(BlockState s, Level w, BlockPos p, Block neighbor, BlockPos from, boolean moving) {
        if (w.getBlockEntity(p) instanceof PowerNode n) {
            n.neighbor(from);
            n.checkMount();
        }
    }
    @Override protected void onRemove(BlockState s, Level w, BlockPos pos, BlockState next, boolean moving) {
        if (!next.is(this)) {
            boolean seal=Dissolve.erasing(w,pos);
            if(type==PowerType.SLUICE && !w.isClientSide && w.getBlockEntity(pos) instanceof PowerNode node)node.station.sluice.failSafe();
            if (!w.isClientSide && w.getBlockEntity(pos) instanceof PowerNode unit && unit.fittings!=null)unit.fittings.release();
            if(type==PowerType.LAST_SEAL && !w.isClientSide && w.getBlockEntity(pos) instanceof PowerNode f && f.station.cassette){
                f.station.cassette=false;Block.popResource(w,pos,Part.CASSETTE.stack());
            }
            if (type.plant() && !w.isClientSide && w.getBlockEntity(pos) instanceof PowerNode n)n.plant.release();
            if(!w.isClientSide && type==PowerType.VIEWER && w.getBlockEntity(pos) instanceof PowerNode n)n.station.tray.release();
            if (!w.isClientSide && w.getBlockEntity(pos) instanceof PowerNode n) n.releaseFuel();
            for (int i = 1; i < type.cells(); i++) {
                var other = PowerFoot.other(s, pos, i);
                if (w.hasChunkAt(other) && w.getBlockState(other) == PowerFoot.part(s, i)) {
                    if(seal)w.setBlock(other,net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),Dissolve.FLAGS);
                    else w.removeBlock(other,false);
                }
            }
        }
        super.onRemove(s, w, pos, next, moving);
        if (!w.isClientSide && (type == PowerType.METER || type.sourceSignal()) && !next.is(this) && !Dissolve.erasing(w,pos)) w.updateNeighborsAt(pos,this);
    }
    @Override public boolean onDestroyedByPlayer(BlockState state, Level w, BlockPos pos, Player player,
            boolean harvest, FluidState fluid) {
        if (!w.isClientSide && (RaidPolicy.held(w, pos) || type.paired() &&
            (!(w.getBlockEntity(pos) instanceof PowerNode n) || !n.editableFootprint()))) return false;
        if(!w.isClientSide && player instanceof ServerPlayer sp)Combat.tamper(sp,pos);
        return super.onDestroyedByPlayer(state, w, pos, player, harvest, fluid);
    }

    @Override public ItemStack getCloneItemStack(BlockState state, HitResult hit, LevelReader view, BlockPos pos, Player player) {
        return FrostBases.kit(type).stack(state.getValue(Equipment.SERIES), 0);
    }
    @Override protected List<ItemStack> getDrops(BlockState state, LootParams.Builder loot) {
        var be = loot.getOptionalParameter(LootContextParams.BLOCK_ENTITY);
        if (!(be instanceof PowerNode n) || n.getLevel() == null || RaidPolicy.held(n.getLevel(), n.getBlockPos()))
            return List.of();
        if(n.type().turret())return Combat.drops(n,loot.getOptionalParameter(LootContextParams.THIS_ENTITY));
        return List.of(n.kit(true));
    }

    private static final class Recess extends PowerBlock {
        Recess(PowerType type){super(type);}
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){
            b.add(Equipment.SERIES,Equipment.FACING,LINED);
        }
    }

    private static final class Lamp extends PowerBlock {
        Lamp() {
            super(PowerType.LAMP);
            registerDefaultState(defaultBlockState().setValue(BlockStateProperties.LIT, false));
        }
        @Override DirectionProperty facingKey() { return BlockStateProperties.FACING; }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(Equipment.SERIES, BlockStateProperties.FACING, BlockStateProperties.LIT);
        }
        @Override protected VoxelShape getShape(BlockState s, BlockGetter w, BlockPos p, CollisionContext ctx) {
            return switch (s.getValue(facingKey())) {
                case UP -> box(1,0,1,15,14,15);
                case DOWN -> box(1,2,1,15,16,15);
                case EAST -> box(0,1,1,14,15,15);
                case WEST -> box(2,1,1,16,15,15);
                case SOUTH -> box(1,1,0,15,15,14);
                default -> box(1,1,2,15,15,16);
            };
        }
    }

    enum Line implements StringRepresentable {
        COLD, LIVE, LOW;
        @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
    }
    static final class Wire extends PowerBlock {
        static final BooleanProperty BAND = BooleanProperty.create("sleeve");
        static final EnumProperty<Line> LINE = EnumProperty.create("line", Line.class);
        private static final VoxelShape[] SHAPES = new VoxelShape[64], COLLISIONS = new VoxelShape[64];
        static {
            var arms = new VoxelShape[]{box(5,0,5,11,5,11), box(5,11,5,11,16,11), box(5,5,0,11,11,5),
                box(5,5,11,11,11,16), box(0,5,5,5,11,11), box(11,5,5,16,11,11)};
            for (int mask = 0; mask < 64; mask++) {
                VoxelShape shape = box(5,5,5,11,11,11);
                for (int i = 0; i < 6; i++) if ((mask & (1 << i)) != 0) shape = Shapes.or(shape, arms[i]);
                SHAPES[mask] = shape;
                // Horizontal runs are low enough to step across without jumping. The outline
                // still includes the whole collar, so it remains easy to aim the shears.
                COLLISIONS[mask] = (mask & 1 << Direction.UP.ordinal()) == 0
                    ? Shapes.join(shape, box(0,0,0,16,9.5,16), BooleanOp.AND) : shape;
            }
        }
        Wire() {
            super(PowerType.CABLE);
            var state = defaultBlockState().setValue(LINE, Line.COLD).setValue(BAND, false);
            for (Direction side : PowerGrid.SIDES) state = state.setValue(prop(side), false);
            registerDefaultState(state);
        }
        private static BooleanProperty prop(Direction side) { return PipeBlock.PROPERTY_BY_DIRECTION.get(side); }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(Equipment.SERIES, LINE, BAND, LINED);
            for (Direction side : PowerGrid.SIDES) b.add(prop(side));
        }
        @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
        private static int mask(BlockState s) {
            int mask = 0;
            for (Direction d : PowerGrid.SIDES) if (s.getValue(prop(d))) mask |= 1 << d.ordinal();
            return mask;
        }
        @Override protected VoxelShape getShape(BlockState s, BlockGetter w, BlockPos pos, CollisionContext ctx) {
            if(s.getValue(LINED))return Shapes.block();
            int arms=mask(s);
            // The cut leaves a real gap. With cutters only, the outline follows
            // the two mating ends so a second click on the same spot can join
            // them. No collision, electrical port or model in the gap.
            if(w instanceof Level level && ctx.isHoldingItem(Part.CUTTERS.item())){
                for(Direction d:PowerGrid.SIDES){
                    int bit=1<<d.ordinal();
                    if((arms&bit)!=0)continue;
                    var other=pos.relative(d);
                    if(!level.hasChunkAt(other))continue;
                    var state=level.getBlockState(other);
                    if(state.is(this) && !state.getValue(LINED) &&
                            (s.getValue(BAND) || state.getValue(BAND)) &&
                            !state.getValue(prop(d.getOpposite())))arms|=bit;
                }
            }
            return SHAPES[arms];
        }
        @Override protected VoxelShape getCollisionShape(BlockState s, BlockGetter w, BlockPos pos, CollisionContext ctx) {
            return s.getValue(LINED)?Shapes.block():COLLISIONS[mask(s)];
        }
        private static Conduit.Protection protection(BlockState state,BlockGetter view,BlockPos pos){
            if(state.getValue(LINED) && view.getBlockEntity(pos) instanceof PowerNode node)
                return Conduit.protection(node.lining);
            return Conduit.BARE;
        }
        @Override protected float getDestroyProgress(BlockState state,Player p,BlockGetter w,BlockPos pos){
            return super.getDestroyProgress(state,p,w,pos)*Conduit.BARE.hardness()/protection(state,w,pos).hardness();
        }
        @Override public float getExplosionResistance(BlockState state,BlockGetter w,BlockPos pos,Explosion explosion){
            return protection(state,w,pos).blast();
        }
        static BlockState wire(BlockState s, int mask, Line line) {
            s = s.setValue(LINE, line);
            for (Direction d : PowerGrid.SIDES) s = s.setValue(prop(d), (mask & 1 << d.ordinal()) != 0);
            return s;
        }
    }
}
