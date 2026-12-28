package frostbases;

import java.lang.reflect.Method;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Read-only coupling. A stopped shaft is distinct from an absent shaft.
 * A Create fan keeps its normal stress, obstruction and rotational network. */
record AirDrive(boolean fitted,int rpm,boolean supply,boolean fault){
    static final AirDrive ELECTRIC=new AirDrive(false,0,false,false);
    private static final AirDrive STOP=new AirDrive(true,0,false,false);
    private static final AirDrive FAULT=new AirDrive(true,0,false,true);
    private static final ResourceLocation FAN=ResourceLocation.fromNamespaceAndPath("create","encased_fan");
    private record Probe(Method speed,Method airflow){}
    private static final ClassValue<Probe> PROBES=new ClassValue<>(){
        @Override protected Probe computeValue(Class<?> type){
            try{return new Probe(type.getMethod("getSpeed"),type.getMethod("getAirFlowDirection"));}
            catch(ReflectiveOperationException | LinkageError ignored){return new Probe(null,null);}
        }
    };

    static AirDrive read(Station f){
        var face=f.n.front();
        var rear=f.at.relative(face.getOpposite());
        if(!f.here(rear))return FAULT;
        var state=f.level().getBlockState(rear);
        if(!BuiltInRegistries.BLOCK.getKey(state.getBlock()).equals(FAN))return ELECTRIC;
        if(!state.hasProperty(BlockStateProperties.FACING) || state.getValue(BlockStateProperties.FACING)!=face ||
            !AirRoute.same(f,rear))return FAULT;
        var fan=f.level().getBlockEntity(rear);
        if(fan==null || fan.isRemoved())return STOP;
        try{
            var methods=PROBES.get(fan.getClass());
            if(methods.speed()==null)return FAULT;
            Object dir=methods.airflow().invoke(fan);
            if(dir==null)return STOP;
            if(!(dir instanceof Direction flow) || flow.getAxis()!=face.getAxis())return FAULT;
            float speed=Math.abs(((Number)methods.speed().invoke(fan)).floatValue());
            if(!Float.isFinite(speed) || speed<=0)return STOP;
            return new AirDrive(true,Math.clamp(Math.round(speed),1,256),flow==face,false);
        }catch(ReflectiveOperationException | ClassCastException | LinkageError ignored){return FAULT;}
    }
    int rate(){
        if(!fitted)return Rules.AIR_RATE.get();
        if(rpm==0)return 0;
        return Math.max(1,Rules.AIR_RATE.get()*Math.min(192,rpm)/64);
    }
}
