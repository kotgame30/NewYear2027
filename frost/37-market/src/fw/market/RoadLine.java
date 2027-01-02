package fw.market;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;

/**
 * The public road is a chain of independently surveyed returns. The geometry
 * lives in this world's placement book. No global waypoints or base lookups.
 */
final class RoadLine {
    static final List<String> IDS=List.of("foma.route","foma.north","foma.east","foma.meadow");
    static final List<String> PLANS=List.of("file-square","file-pine","file-harbor","file-mine");
    static final List<String> NAMES=List.of("Северные ворота","Еловый разъезд","Гараж Доминика","Мыс Фонарей","Шахта Бобра");
    static final List<String> TRIPS=List.of("Под горой","Речной тракт","Деревянные мосты","К руднику");
    static final int LAST=NAMES.size()-1;
    static int index(SiteFrame f){
        if(f==null||!f.mode().equals("route"))return -1;
        int i=IDS.indexOf(f.id());
        return i>=0&&PLANS.get(i).equals(f.design())?i:-1;
    }

    /** Overlaps are legal only in the common turning bay of consecutive
     * legs and only on a matching block, elevation AND vehicle heading. */
    static boolean junction(SiteFrame one,Course a,SiteFrame two,Course b,AABB area,AABB other){
        int i=index(one),j=index(two);
        if(i<0||j<0||Math.abs(i-j)!=1||a==null||b==null)return false;
        Parking.Site bay=a.stops.get(i<j?1:0);
        if(!bay.equals(b.stops.get(i<j?0:1)))return false;
        var shared=area.intersect(other);
        var bounds=new AABB(bay.pos()).inflate(13,5,13);
        return shared.minX>=bounds.minX&&shared.minY>=bounds.minY&&shared.minZ>=bounds.minZ&&
            shared.maxX<=bounds.maxX&&shared.maxY<=bounds.maxY&&shared.maxZ<=bounds.maxZ;
    }

    static boolean connected(List<Journey.District> routes){
        if(routes.size()!=LAST)return false;
        Set<BlockPos> unique=new HashSet<>();
        for(int i=0;i<LAST;i++){
            var section=routes.get(i);
            if(index(SiteBook.moved("foma."+section.key()))!=i||section.ferry())return false;
            var ends=section.path().stops;
            if(i>0&&!ends.getFirst().equals(routes.get(i-1).path().stops.getLast()))return false;
            if(!unique.add(ends.getFirst().pos()))return false;
        }
        return unique.add(routes.getLast().path().stops.getLast().pos());
    }
    private RoadLine(){}
}
