package groundwork;

import java.util.HashSet;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/** Hand-collected room cells only; no scanning or world data except the server's private floor origin. */
final class AtlasFolio {
    static final int RADIUS=12, TILE=6, FLOOR_STEP=3, MAX_ROOMS=24, MAX_FOLIOS=8, LABEL_LIMIT=22;
    private static final String[] NOTES={"seen","guess","answer"};

    record Cell(int u,int v,int floor) {
        boolean valid(){
            return inRange(u) && inRange(v) && inRange(floor);
        }
        static Cell read(CompoundTag room){
            return new Cell(room.getInt("u"),room.getInt("v"),room.getInt("floor"));
        }
        static Cell target(CompoundTag room){
            int[] packed=room.getIntArray("to");
            return packed.length==3?new Cell(packed[0],packed[1],packed[2]):null;
        }
        int[] coordinates(){return new int[]{u,v,floor};}
    }

    private static boolean inRange(int local){return local>=-RADIUS && local<=RADIUS;}

    static boolean validHeight(int y){return y>=-2048 && y<=2047;}

    static Cell locate(int anchorX,int anchorZ,int originY,int worldX,int worldY,int worldZ){
        // Arithmetic in long prevents incorrect tiles even at extreme inputs.
        long u=Math.floorDiv((long)worldX-anchorX+TILE/2,TILE);
        long v=Math.floorDiv((long)worldZ-anchorZ+TILE/2,TILE);
        long floor=Math.floorDiv((long)worldY-originY,FLOOR_STEP);
        if(u<-RADIUS || u>RADIUS || v<-RADIUS || v>RADIUS || floor<-RADIUS || floor>RADIUS)return null;
        return new Cell((int)u,(int)v,(int)floor);
    }

    static CompoundTag create(int originY){
        var folio=new CompoundTag();
        folio.putInt("oy",originY);
        folio.put("rooms",new ListTag());
        return folio;
    }

    static ListTag rooms(CompoundTag folio){return folio.getList("rooms",Tag.TAG_COMPOUND);}

    static int roomIndex(ListTag rooms,Cell cell){
        for(int i=0;i<rooms.size();i++)if(Cell.read(rooms.getCompound(i)).equals(cell))return i;
        return -1;
    }

    static boolean validRoomData(int kind,String label,String seen,String guess,String answer){
        return kind>=1 && kind<=4 && AtlasLibrary.validText(label,LABEL_LIMIT)
            && AtlasLibrary.validText(seen,AtlasLibrary.NOTE_LIMIT)
            && AtlasLibrary.validText(guess,AtlasLibrary.NOTE_LIMIT)
            && AtlasLibrary.validText(answer,AtlasLibrary.NOTE_LIMIT);
    }

    static CompoundTag room(Cell cell,int kind,String label,String seen,String guess,String answer){
        var tag=new CompoundTag();
        tag.putInt("u",cell.u);tag.putInt("v",cell.v);tag.putInt("floor",cell.floor);
        tag.putInt("kind",kind);tag.putString("label",label.strip());
        String[] values={seen.strip(),guess.strip(),answer.strip()};
        for(int i=0;i<NOTES.length;i++)if(!values[i].isEmpty())tag.putString(NOTES[i],values[i]);
        return tag;
    }

    static void filter(CompoundTag folio,int mode){
        for(var value:rooms(folio)){
            var room=(CompoundTag)value;
            if(mode==AtlasLibrary.PRINT_PLAIN)room.remove("seen");
            if(mode!=AtlasLibrary.PRINT_CLUES && mode!=AtlasLibrary.PRINT_ALL)room.remove("guess");
            if(mode!=AtlasLibrary.PRINT_ALL)room.remove("answer");
        }
    }

    static boolean validSaved(CompoundTag folio){
        var rooms=rooms(folio);
        boolean surveyed=folio.contains(AtlasSurvey.KEY);
        if(folio.size()!=(surveyed?3:2) || !folio.contains("oy",Tag.TAG_INT) || !validHeight(folio.getInt("oy"))
                || folio.get("rooms")!=rooms || rooms.isEmpty() && !surveyed || rooms.size()>MAX_ROOMS)return false;
        if(surveyed && (!folio.contains(AtlasSurvey.KEY,Tag.TAG_INT_ARRAY)
                || !AtlasSurvey.valid(folio.getIntArray(AtlasSurvey.KEY))))return false;
        var occupied=new HashSet<Cell>();
        for(var value:rooms){
            var room=(CompoundTag)value;
            var cell=Cell.read(room);
            if(!room.contains("u",Tag.TAG_INT) || !room.contains("v",Tag.TAG_INT)
                    || !room.contains("floor",Tag.TAG_INT) || !room.contains("kind",Tag.TAG_INT)
                    || !room.contains("label",Tag.TAG_STRING) || !cell.valid() || !occupied.add(cell)
                    || !validRoomData(room.getInt("kind"),room.getString("label"),
                        room.getString("seen"),room.getString("guess"),room.getString("answer"))
                    || !room.getString("label").equals(room.getString("label").strip()))return false;
            int fields=5;
            for(String note:NOTES)if(room.contains(note)){
                String text=room.getString(note);
                if(!room.contains(note,Tag.TAG_STRING) || text.isEmpty() || !text.equals(text.strip()))return false;
                fields++;
            }
            if(room.contains("to")){
                var target=Cell.target(room);
                if(target==null || !target.valid() || target.equals(cell))return false;
                fields++;
            }
            if(fields!=room.size())return false;
        }
        for(var value:rooms){
            var room=(CompoundTag)value;
            if(room.contains("to") && !occupied.contains(Cell.target(room)))return false;
        }
        return true;
    }

    private AtlasFolio(){}
}
