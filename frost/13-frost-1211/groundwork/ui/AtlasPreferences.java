package groundwork;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Client preference only. No world, player, map, or note data is written. */
final class AtlasPreferences {
    private static final String FILE="luckygroundwork-atlas-ui.properties";
    private static Path file(Path root){return root.resolve("config").resolve(FILE);}

    static boolean load(Path gameDirectory){
        try(var in=Files.newInputStream(file(gameDirectory))){
            return new String(in.readNBytes(48),StandardCharsets.US_ASCII).strip().equals("highContrast=true");
        }catch(IOException|SecurityException ignored){return false;}
    }

    static boolean save(Path gameDirectory,boolean highContrast){
        Path target=file(gameDirectory), temp=null;
        try{
            Files.createDirectories(target.getParent());
            temp=Files.createTempFile(target.getParent(),"luckygroundwork-atlas-ui-",".tmp");
            Files.writeString(temp,"highContrast="+highContrast+"\n",StandardCharsets.US_ASCII);
            try{
                Files.move(temp,target,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
            }catch(AtomicMoveNotSupportedException e){
                Files.move(temp,target,StandardCopyOption.REPLACE_EXISTING);
            }
            return true;
        }catch(IOException|SecurityException ignored){return false;}
        finally{
            if(temp!=null)try{Files.deleteIfExists(temp);}catch(IOException|SecurityException ignored){}
        }
    }

    private AtlasPreferences(){}
}
