package groundwork;
import java.util.UUID;
import java.io.*;
import net.minecraft.nbt.*;
import net.minecraft.core.HolderLookup;
public class AtlasLibraryCheck {
    private static AtlasLibrary read(CompoundTag root) throws Exception {
        var loader=AtlasLibrary.class.getDeclaredMethod("load",CompoundTag.class,HolderLookup.Provider.class);
        loader.setAccessible(true);
        var bytes=new ByteArrayOutputStream();
        NbtIo.writeCompressed(root,bytes);
        var loaded=NbtIo.readCompressed(new ByteArrayInputStream(bytes.toByteArray()),NbtAccounter.unlimitedHeap());
        return (AtlasLibrary)loader.invoke(null,loaded,null);
    }
    public static void main(String[] args) throws Exception {
        if (!AtlasLibraryCheck.class.desiredAssertionStatus()) throw new AssertionError("Run with -ea");
        assert AtlasLibrary.cellX(1680)==64 && AtlasLibrary.cellX(1679)==63;
        assert AtlasLibrary.cellZ(-1576)==64 && AtlasLibrary.cellZ(-1577)==63;
        var a=new AtlasLibrary();
        var original=a.create();
        var missing=UUID.randomUUID();
        assert a.exists(original) && !a.exists(missing) && a.duplicate(missing)==null;
        assert a.view(missing)==null && !a.edit(missing,1,1,1,"test");
        assert !a.edit(original,-1,0,1,"x") && !a.edit(original,0,128,1,"x");
        assert !a.edit(original,1,0,6,"x") && !a.edit(original,0,1,1,"§c");
        assert !a.edit(original,1,2,1,"xx\n") && !a.edit(original,1,2,1,"\u202E");
        assert !a.edit(original,1,2,1,"a".repeat(23)) && a.edit(original,1,2,1,"a".repeat(22));
        assert a.edit(original,1,2,0,"");
        var seeded=a.save(new CompoundTag(),null);
        seeded.getList("books",Tag.TAG_COMPOUND).getCompound(0).getByteArray("terrain")[22]=8;
        assert a.view(original).getByteArray("terrain")[22]==0;
        a=read(seeded);
        assert a.view(original).getByteArray("terrain")[22]==8;
        for(int i=0;i<32;i++) assert a.edit(original,i,i,1,"База");
        assert !a.edit(original,32,32,1,"База");
        var copy=a.duplicate(original);
        assert !AtlasLibrary.stamp(original).equals(AtlasLibrary.stamp(copy));
        assert !copy.equals(original) && a.view(copy).equals(a.view(original));
        assert a.edit(copy,2,2,4,"Тайник") && a.edit(original,1,1,0,"");
        var exposed=a.view(copy);
        exposed.getByteArray("terrain")[22]=0;
        exposed.getList("pins",Tag.TAG_COMPOUND).getCompound(0).putString("label","cheat");
        assert a.view(copy).getByteArray("terrain")[22]==8;
        assert a.view(copy).getList("pins",Tag.TAG_COMPOUND).getCompound(0).getString("label").equals("База");
        var fresh=read(a.save(new CompoundTag(),null));
        assert !fresh.isDirty() && fresh.view(copy).equals(a.view(copy));
        assert fresh.view(copy).getList("pins",Tag.TAG_COMPOUND).size()==32;
        assert fresh.view(original).getList("pins",Tag.TAG_COMPOUND).size()==31;
        assert fresh.view(copy).getList("pins",Tag.TAG_COMPOUND).getCompound(2).getString("label").equals("Тайник");
        assert fresh.view(original).getList("pins",Tag.TAG_COMPOUND).getCompound(1).getString("label").equals("База");
        assert !fresh.edit(copy,2,2,4,"Тайник");
        assert !fresh.isDirty();
        assert fresh.edit(copy,2,2,3,"Пост") && fresh.isDirty();
        for(int i=2;i<512;i++) assert fresh.create()!=null;
        assert fresh.create()==null && fresh.duplicate(original)==null;
        System.out.println("PASS: Atlas library cells, labels, pin cap, independent copies, view isolation, compressed NBT reload, dirty flags and 512-page cap");
    }
}
