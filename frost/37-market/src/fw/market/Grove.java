package fw.market;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.util.HexFormat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;

/** A single optional post office in a surveyed stand of birch and chestnut.
 * Never infer consent from tree tags, a seed, distance to spawn or an empty claim.
 * The operator supplies a separate digest made from the untouched survey.
 * There is intentionally no in-game command to bless the current terrain. */
final class Grove {
    static final String DESIGN="north-grove";
    static boolean active(SiteFrame f){
        return f.id().equals("grinch")&&DESIGN.equals(f.design())&&f.mode().equals("build");
    }
    private final MessageDigest digest;
    private final String expected;
    private final SiteFrame frame;
    Grove(SiteBook book,SiteFrame f)throws IOException{
        var file=book.dir.resolve("grove.sha256");
        if(!active(f)||!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)||Files.size(file)>68)
            throw new IOException("Нет контрольной суммы исходного участка · grove.sha256");
        expected=Files.readString(file,StandardCharsets.US_ASCII).strip();
        if(!expected.matches("[0-9a-f]{64}"))throw new IOException("Проверь grove.sha256");
        frame=f;
        try{digest=MessageDigest.getInstance("SHA-256");}
        catch(NoSuchAlgorithmException e){throw new IOException(e);}
        add(f.line());
    }
    private void add(String line){digest.update((line+"\n").getBytes(StandardCharsets.UTF_8));}
    void witness(BlockPos pos,BlockState s)throws IOException{
        if(SiteCheck.clear(s))return; // snow and one-block herbs may change between check and apply
        var id=BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString();
        int y=pos.getY()-frame.anchor().getY();
        boolean ok=switch(id){
            case "minecraft:grass_block","minecraft:dirt","minecraft:mossy_cobblestone" -> y<=1;
            case "minecraft:large_fern","minecraft:tall_grass" -> y<=3;
            case "minecraft:birch_log","windswept:chestnut_log" -> s.hasProperty(RotatedPillarBlock.AXIS);
            case "minecraft:birch_leaves","windswept:chestnut_leaves" ->
                s.hasProperty(LeavesBlock.PERSISTENT)&&!s.getValue(LeavesBlock.PERSISTENT);
            default -> false;
        };
        if(!ok||!s.getFluidState().isEmpty()||s.hasBlockEntity())
            throw SiteCheck.bad("В роще есть посторонний блок",pos);
        String axis=s.hasProperty(RotatedPillarBlock.AXIS)?"/"+s.getValue(RotatedPillarBlock.AXIS).getSerializedName():"";
        add(pos.getX()+" "+pos.getY()+" "+pos.getZ()+" "+id+axis);
    }
    void verify()throws IOException{
        if(!expected.equals(HexFormat.of().formatHex(digest.digest())))
            throw new IOException("Роща не совпала с исходным обмером. Подготовь чистую площадку для north1.");
    }
}
