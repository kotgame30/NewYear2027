package frostbases;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** Overlap check for the portable garage. No holder, stock or device identifiers. */
public final class GarageBoundaries {
    private GarageBoundaries(){}
    public static boolean occupied(ServerLevel world,BlockPos pos){
        var service=ShelterService.forLevel(world);
        if(service==null||service.store==null||!world.getServer().isSameThread())
            throw new IllegalStateException("Shelter index is not ready");
        return service.store.at(pos)!=null;
    }
}
