package groundwork;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.LevelResource;
import static groundwork.CampaignLine.Venue;

/** Coordinates are feet in the Overworld. No chunk generation, tickets, block writes or saved entities. */
final class Venues {
    private static final String ORIGINAL="eb83292d28018afc2e4cd38f23e3addcf725c5618fc087a86b92b4ba2c1aa216";
    private static final List<String> FIELDS=List.of(
        "Западные ступени тайги\t1339\t79\t-1556\t1398\t66\t-1521\t1374\t77\t-1540",
        "Дальняя сосновая опушка на юго-востоке\t1825\t68\t-1230\t1863\t65\t-1195\t1856\t69\t-1222",
        "Восточная гряда у сосняка\t1992\t66\t-1620\t2014\t69\t-1663\t2010\t71\t-1640",
        "За каштанами на северо-западе\t1345\t65\t-1708\t1404\t64\t-1678\t1381\t67\t-1705",
        "Высокий каштановый перевал на северо-востоке\t1843\t97\t-1742\t1863\t94\t-1700\t1866\t103\t-1727",
        "Ближний юго-восточный сосняк\t1852\t71\t-1345\t1876\t73\t-1385\t1884\t70\t-1355",
        "Дальний южный распадок\t1754\t63\t-1214\t1802\t64\t-1194\t1773\t64\t-1196",
        "Западная лощина перед тайгой\t1419\t63\t-1640\t1477\t69\t-1638\t1440\t64\t-1625",
        "Ближняя сосновая низина к югу\t1605\t66\t-1282\t1639\t64\t-1324\t1635\t64\t-1299"
    );
    private static BlockPos pos(String[] a,int i){
        int x=Integer.parseInt(a[i]),y=Integer.parseInt(a[i+1]),z=Integer.parseInt(a[i+2]);
        if(Math.abs((long)x)>29_999_968||Math.abs((long)z)>29_999_968||y< -63||y>316)
            throw new IllegalArgumentException();
        return new BlockPos(x,y,z);
    }
    static Venue decode(String text)throws IOException{
        try{
            String[] a=text.split("\\t",-1);
            if(a.length!=10||!a[0].matches("[\\p{L} .,’'–-]{3,48}"))throw new IllegalArgumentException();
            var v=new Venue(a[0],pos(a,1),pos(a,4),pos(a,7));
            if(!v.valid())throw new IllegalArgumentException();
            return v;
        }catch(RuntimeException invalid){throw new IOException("Event location");}
    }
    static String encode(Venue v){
        StringBuilder b=new StringBuilder(v.label());
        for(int i=0;i<3;i++){
            var p=v.at(i);
            b.append('\t').append(p.getX()).append('\t').append(p.getY()).append('\t').append(p.getZ());
        }
        return b.toString();
    }
    private static boolean standard(ServerLevel w)throws IOException{
        Path file=w.getServer().getWorldPath(LevelResource.ROOT).resolve("lucky-sites.tsv");
        if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)||Files.size(file)>1048576)return false;
        try{
            byte[] fingerprint=java.security.MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file));
            return HexFormat.of().formatHex(fingerprint).equals(ORIGINAL);
        }catch(java.security.NoSuchAlgorithmException impossible){throw new IOException("Event manifest");}
    }
    static List<Venue> read(Path root,ServerLevel world)throws IOException{
        Path file=root.resolve("fw-venues.tsv");
        List<String> lines;
        if(Files.exists(file)){
            if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)||Files.size(file)>32768)throw new IOException("Event table");
            lines=Files.readAllLines(file,StandardCharsets.UTF_8);
        }else if(standard(world))lines=FIELDS;
        else{
            System.out.println("FROST ROTATION CUSTOM MAP NEEDS CONFIG");
            return List.of();
        }
        var venues=new ArrayList<Venue>();
        var areas=new HashSet<String>();
        var sites=new HashSet<BlockPos>();
        for(String row:lines){
            if(row.isBlank()||row.stripLeading().startsWith("#"))continue;
            Venue v=decode(row);
            if(!areas.add(v.label())||venues.size()>=96)throw new IOException("Event table");
            for(int i=0;i<3;i++)if(!sites.add(v.at(i)))throw new IOException("Event table");
            venues.add(v);
        }
        return List.copyOf(venues);
    }
}
