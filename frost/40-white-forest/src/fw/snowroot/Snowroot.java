package fw.snowroot;

import java.util.*;
import java.util.function.Supplier;
import java.io.*;
import java.nio.charset.StandardCharsets;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(Snowroot.ID)
public final class Snowroot {
    static final String ID="snowroot";
    static final DeferredRegister<Block> BLOCKS=DeferredRegister.create(Registries.BLOCK,ID);
    static final Map<String,Supplier<Block>> blocks=new LinkedHashMap<>();
    static final IntegerProperty BEAT=IntegerProperty.create("beat",0,15);
    record Piece(VoxelShape[] pose) {}
    record Key(BlockPos at,Vec3 center,Set<BlockPos> motion) {}
    static final Map<Long,Piece> shape=new HashMap<>();
    static final Map<Long,String> click=new HashMap<>();
    static final Map<String,Key> keys=new LinkedHashMap<>();
    static final Map<String,float[]> spots=new LinkedHashMap<>();

    static DataInputStream stream(String name){
        var s=Snowroot.class.getResourceAsStream("/data/snowroot/"+name);
        if(s==null)throw new IllegalStateException(name);
        return new DataInputStream(new BufferedInputStream(s,65536));
    }
    static List<String> rows(String name){
        try(var f=new BufferedReader(new InputStreamReader(stream(name),StandardCharsets.UTF_8))){
            return f.lines().filter(line->!line.isBlank()).toList();
        }catch(IOException x){throw new UncheckedIOException(x);}
    }
    static int i(String s){return Integer.parseInt(s);}
    static float f(String s){return Float.parseFloat(s);}
    static BlockPos xyz(String[] r,int v){return Site.block(i(r[v]),i(r[v+1]),i(r[v+2]));}
    static void map(){
        for(String row:rows("keys.txt")){
            String[] r=row.split("\\|");keys.put(r[0],new Key(xyz(r,1),Site.world(f(r[4]),f(r[5]),f(r[6])),new HashSet<>()));
        }
        for(String row:rows("interact.txt")){
            String[] r=row.split("\\|");click.put(xyz(r,0).asLong(),r[3]);
        }
        for(String row:rows("locations.txt")){
            String[] a=row.split("\\|");spots.put(a[0],new float[]{f(a[1]),f(a[2]),f(a[3]),f(a[4]),f(a[5])});
        }
        // An arrival from the other branch must also have a safe retry. The two
        // thresholds are internal checkpoints, not additional numbered rooms.
        spots.put("25north",new float[]{164.5f,48,-46.5f,-7,0});
        spots.put("11west",new float[]{199.5f,44,-20.5f,-86,-4});
        for(var spot:spots.values()){spot[0]+=Site.X;spot[1]+=Site.Y;spot[2]+=Site.Z;}
        try(var in=stream("shape.bin")){
            int n=in.readInt();
            for(int j=0;j<n;j++){
                BlockPos bp=Site.block(in.readInt(),in.readInt(),in.readInt());
                String use=in.readUTF(),moving=in.readUTF();
                if(!use.isEmpty())click.put(bp.asLong(),use);
                if(!moving.isEmpty())keys.get(moving).motion.add(bp);
                VoxelShape[] shapes=new VoxelShape[moving.isEmpty()?1:16];
                for(int k=0;k<shapes.length;k++){
                    VoxelShape s=Shapes.empty();
                    for(int t=in.readInt();t>0;t--)s=Shapes.joinUnoptimized(s,Shapes.box(in.readFloat(),in.readFloat(),in.readFloat(),in.readFloat(),in.readFloat(),in.readFloat()),BooleanOp.OR);
                    shapes[k]=s.optimize();
                }
                shape.put(bp.asLong(),new Piece(shapes));
            }
        }catch(IOException err){throw new UncheckedIOException(err);}
    }
    static Block of(String id){return blocks.get(id).get();}
    static boolean here(Level world,BlockPos p){return Site.here(world,p);}
    static int value(Level level,String k){
        Key key=keys.get(k);
        if(key==null||!level.hasChunkAt(key.at))return 0;
        var state=level.getBlockState(key.at);
        return state.hasProperty(BEAT)?state.getValue(BEAT):0;
    }
    public Snowroot(IEventBus events){
        map();
        for(String row:rows("blocks.txt")){
            String[] v=row.split(" ");int light=i(v[2]);
            blocks.put(v[0],BLOCKS.register(v[0],()->create(v[1],light)));
        }
        BLOCKS.register(events);
    }
    static Block create(String kind,int light){
        var p=BlockBehaviour.Properties.of().strength(-1f,3600000f).noLootTable().lightLevel(s->light)
            .sound(switch(kind){case "ice","glass"->SoundType.GLASS;case "root"->SoundType.WOOD;case "snow"->SoundType.SNOW;default->SoundType.DEEPSLATE;});
        return switch(kind){
            case "half"->new Half(p.noOcclusion());
            case "glass"->new Freeze(p.noOcclusion().isViewBlocking((s,l,b)->false).isSuffocating((s,l,b)->false));
            case "pulse"->new Pulse(p);
            case "mount"->new Stand(p.noOcclusion().dynamicShape().noTerrainParticles().isViewBlocking((s,l,b)->false).isSuffocating((s,l,b)->false));
            default -> new Block(p);
        };
    }
    static final class Freeze extends TransparentBlock{
        Freeze(Properties p){super(p);}
    }
    static final class Half extends Block{
        static final VoxelShape S=Shapes.box(0,0,0,1,.5,1);
        Half(Properties p){super(p);}
        @Override public VoxelShape getShape(BlockState s,BlockGetter g,BlockPos p,CollisionContext ctx){return S;}
        @Override public boolean useShapeForLightOcclusion(BlockState s){return true;}
    }
    static class Pulse extends Block{
        Pulse(Properties p){super(p);registerDefaultState(stateDefinition.any().setValue(BEAT,0));}
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder){builder.add(BEAT);}
    }
    static final class Stand extends Pulse{
        Stand(Properties p){super(p);}
        @Override protected RenderShape getRenderShape(BlockState state){return RenderShape.INVISIBLE;}
        @Override public VoxelShape getShape(BlockState state,BlockGetter g,BlockPos at,CollisionContext ctx){
            Piece a=shape.get(at.asLong());if(a==null)return Shapes.empty();
            return a.pose[a.pose.length==1?0:state.getValue(BEAT)];
        }
        @Override public VoxelShape getCollisionShape(BlockState s,BlockGetter g,BlockPos p,CollisionContext c){return getShape(s,g,p,c);}
        @Override public VoxelShape getVisualShape(BlockState s,BlockGetter g,BlockPos p,CollisionContext c){return getShape(s,g,p,c);}
        @Override public boolean propagatesSkylightDown(BlockState s,BlockGetter g,BlockPos p){return true;}
    }
}
