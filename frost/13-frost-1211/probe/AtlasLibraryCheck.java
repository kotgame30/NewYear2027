package groundwork;
import java.util.UUID;
import java.util.Arrays;
import java.util.Random;
import java.util.function.Consumer;
import java.lang.reflect.InvocationTargetException;
import java.io.*;
import net.minecraft.nbt.*;
import net.minecraft.core.HolderLookup;
import groundwork.AtlasLibrary.Clip;

public class AtlasLibraryCheck {
    private static final int SIZE=394, CELLS=SIZE*SIZE;
    private static int corruptions;

    private static CompoundTag first(CompoundTag root) {
        return root.getList("books",Tag.TAG_COMPOUND).getCompound(0);
    }

    private static ListTag pins(CompoundTag entry) {
        return entry.getList("pins",Tag.TAG_COMPOUND);
    }

    private static AtlasLibrary read(CompoundTag root) throws Exception {
        var loader=AtlasLibrary.class.getDeclaredMethod("load",CompoundTag.class,HolderLookup.Provider.class);
        loader.setAccessible(true);
        var bytes=new ByteArrayOutputStream();
        NbtIo.writeCompressed(root,bytes);
        var loaded=NbtIo.readCompressed(new ByteArrayInputStream(bytes.toByteArray()),NbtAccounter.unlimitedHeap());
        return (AtlasLibrary)loader.invoke(null,loaded,null);
    }
    private static void reject(CompoundTag root,Consumer<CompoundTag> breakData) throws Exception {
        var damaged=root.copy();
        breakData.accept(damaged);
        try {
            read(damaged);
            throw new AssertionError("Corruption accepted: "+breakData);
        } catch (InvocationTargetException failure) {
            if (!(failure.getCause() instanceof IllegalStateException)) throw failure;
            corruptions++;
        }
    }

    private static void geography() {
        assert AtlasLibrary.SIZE==SIZE && AtlasLibrary.STEP==14 && AtlasLibrary.CELLS==CELLS;
        assert AtlasLibrary.cellX(1680)==197 && AtlasLibrary.cellX(1679)==196;
        assert AtlasLibrary.cellZ(-1576)==197 && AtlasLibrary.cellZ(-1577)==196;
        for(int i=0;i<5500;i++) {
            int expected=(i+8)/14;
            assert AtlasLibrary.cellX(-1070+i)==expected;
            assert AtlasLibrary.cellZ(-4326+i)==expected;
        }
        for(int x:new int[]{-1070,4429}) for(int z:new int[]{-4326,1173}) {
            int cx=AtlasLibrary.cellX(x), cz=AtlasLibrary.cellZ(z);
            assert cx==(x<0?0:393) && cz==(z<0?0:393);
            assert Math.abs(AtlasLibrary.sample(1680,cx,-1070,4429)-x)<=5;
            assert Math.abs(AtlasLibrary.sample(-1576,cz,-4326,1173)-z)<=5;
        }
        for(int origin:new int[]{1680,-1576}) {
            int low=origin-2750, high=origin+2749;
            assert AtlasLibrary.sample(origin,0,low,high)==low;
            assert AtlasLibrary.sample(origin,393,low,high)==high;
            assert AtlasLibrary.sample(origin,197,low,high)==origin+7;
            assert AtlasLibrary.sample(origin,197,origin+13,high)==origin+13;
            assert AtlasLibrary.sample(origin,197,low,origin)==origin;
            assert AtlasLibrary.sample(origin,197,origin+14,high)==Integer.MIN_VALUE;
            assert AtlasLibrary.sample(origin,197,low,origin-1)==Integer.MIN_VALUE;
        }
    }

    private static void migration() throws Exception {
        var id=UUID.randomUUID();
        var legacy=new CompoundTag();
        var books=new ListTag();
        var book=new CompoundTag();
        var marks=new ListTag();
        byte[] old=new byte[128*128];
        for(int i=0;i<old.length;i++) old[i]=(byte)(1+i%7);
        old[old.length-1]=8;
        for(int x:new int[]{0,127}) for(int z:new int[]{0,127}) {
            var mark=new CompoundTag();
            mark.putInt("x",x);
            mark.putInt("z",z);
            mark.putInt("kind",3);
            mark.putString("label","Стоянка");
            marks.add(mark);
        }
        book.putUUID("id",id);
        book.put("pins",marks);
        book.putByteArray("terrain",old);
        books.add(book);
        legacy.put("books",books);
        legacy.putInt("format",1);
        var migrated=read(legacy);
        assert migrated.isDirty() && migrated.exists(id);
        var view=migrated.view(id);
        byte[] cells=view.getByteArray("terrain");
        assert cells.length==CELLS && pins(view).size()==4;
        for(int z=0;z<SIZE;z++) for(int x=0;x<SIZE;x++) {
            int u=x-133,v=z-133;
            int expected=u>=0 && v>=0 && u<128 && v<128 ? old[v*128+u] : 0;
            assert cells[z*SIZE+x]==expected;
        }
        for(int i=0;i<4;i++) {
            var pin=marks.getCompound(i).copy();
            pin.putInt("x",pin.getInt("x")+133);
            pin.putInt("z",pin.getInt("z")+133);
            assert pin.equals(pins(view).getCompound(i));
        }
        var current=migrated.save(new CompoundTag(),null);
        var entry=first(current);
        assert current.getInt("format")==2 && entry.getUUID("id").equals(id);
        assert !entry.contains("terrain") && entry.contains("chart",Tag.TAG_BYTE_ARRAY);
        var reloaded=read(current);
        assert !reloaded.isDirty() && reloaded.view(id).equals(view);
        reject(legacy,r->first(r).putByteArray("terrain",new byte[128*128-1]));
        reject(legacy,r->first(r).getByteArray("terrain")[0]=9);
        reject(legacy,r->pins(first(r)).getCompound(0).putInt("z",128));
        reject(current,r->r.putInt("format",3));
        reject(current,r->r.remove("books"));
        reject(current,r->r.getList("books",Tag.TAG_COMPOUND).add(first(r).copy()));
        reject(current,r->first(r).remove("pins"));
        reject(current,r->pins(first(r)).add(pins(first(r)).getCompound(0).copy()));
        reject(current,r->pins(first(r)).getCompound(0).remove("x"));
        reject(current,r->pins(first(r)).getCompound(0).putInt("kind",0));
        reject(current,r->pins(first(r)).getCompound(0).putString("label","\u202E"));
        reject(current,r->first(r).putIntArray("area",new int[]{1,1,SIZE}));
        reject(current,r->first(r).putIntArray("area",new int[]{1,2}));
        reject(current,r->first(r).remove("chart"));
        byte[] compressed=entry.getByteArray("chart");
        reject(current,r->first(r).putByteArray("chart",Arrays.copyOf(compressed,compressed.length-1)));
        reject(current,r->first(r).putByteArray("chart",Arrays.copyOf(compressed,compressed.length+1)));
        reject(current,r->first(r).getByteArray("chart")[0]^=1);
        reject(current,r->first(r).putByteArray("chart",new byte[CELLS+1025]));
        reject(current,r->first(r).putByteArray("chart",AtlasLibrary.encode(new byte[CELLS-1])));
        reject(current,r->first(r).putByteArray("chart",AtlasLibrary.encode(new byte[CELLS+1])));
        byte[] bad=cells.clone();
        bad[CELLS-1]=-1;
        reject(current,r->first(r).putByteArray("chart",AtlasLibrary.encode(bad)));
    }

    private static int rawSize(CompoundTag packet) throws IOException {
        var bytes=new ByteArrayOutputStream();
        NbtIo.write(packet,new DataOutputStream(bytes));
        return bytes.size();
    }

    // Diagnostic only. Neither CI speed nor the player's CPU is a gameplay condition.
    private static void timeCodec(String name,byte[] cells) {
        long[] pack=new long[80],unpack=new long[80];
        for(int i=-20;i<pack.length;i++) {
            long start=System.nanoTime();
            var bytes=AtlasLibrary.encode(cells);
            long middle=System.nanoTime();
            var decoded=AtlasLibrary.decode(bytes);
            long end=System.nanoTime();
            assert Arrays.equals(cells,decoded);
            if(i<0)continue;
            pack[i]=middle-start;
            unpack[i]=end-middle;
        }
        Arrays.sort(pack);
        Arrays.sort(unpack);
        System.out.printf("Atlas %s median pack/unpack %d/%d us (80 rounds after warmup)%n",
            name,pack[40]/1000,unpack[40]/1000);
    }

    private static void printing() throws Exception {
        var a=new AtlasLibrary();
        var id=a.create();
        int blank=rawSize(a.packet(id,true));
        assert blank<2048;
        var root=a.save(new CompoundTag(),null);
        byte[] noise=new byte[CELLS];
        var random=new Random(5500);
        for(int i=0;i<CELLS;i++) noise[i]=(byte)random.nextInt(9);
        timeCodec("empty",new byte[CELLS]);
        timeCodec("noise",noise);
        first(root).putByteArray("chart",AtlasLibrary.encode(noise));
        a=read(root);
        var clip=new Clip(300,360,34,0x80000005);
        assert clip.valid() && clip.contains(300,360) && clip.contains(333,393);
        assert !clip.contains(299,360) && !clip.contains(334,393);
        assert a.edit(id,300,360,1,"Я".repeat(22));
        assert a.edit(id,301,360,2,"Скрыто");
        assert a.edit(id,334,360,3,"Вне района");
        for(int i=3;i<31;i++) assert a.edit(id,i,0,1,"終".repeat(22));
        long stale=a.view(id).getLong("revision");
        assert a.edit(id,333,393,5,"Последняя");
        var source=a.view(id);
        long revision=source.getLong("revision");
        assert stale==31 && revision==32;
        a=read(a.save(new CompoundTag(),null));
        assert a.view(id).equals(source);
        assert a.duplicate(id,clip,stale)==null && a.duplicate(UUID.randomUUID(),clip,revision)==null;
        for(var bad:new Clip[]{new Clip(-1,0,1,-1),new Clip(0,-1,1,-1),new Clip(0,0,0,-1),
                new Clip(0,0,-1,-1),new Clip(0,0,395,-1),new Clip(393,393,2,-1),
                new Clip(0,361,34,-1),new Clip(Integer.MAX_VALUE,0,1,-1)}) {
            assert !bad.valid() && a.duplicate(id,bad,revision)==null;
        }
        assert !a.isDirty();
        var full=a.packet(id,true);
        var delta=a.packet(id,false);
        int noisy=rawSize(full), marks=rawSize(delta);
        assert Arrays.equals(AtlasLibrary.decode(full.getByteArray("chart")),noise);
        full.remove("chart");
        assert full.equals(delta) && !delta.contains("terrain") && !delta.contains("chart");
        assert pins(delta).equals(pins(source)) && delta.getLong("revision")==revision;
        assert noisy>65536 && noisy<160*1024 && marks<4096;
        pins(delta).clear();
        assert a.view(id).equals(source);
        var print=a.duplicate(id,clip,revision);
        assert print!=null && !print.equals(id) && a.isDirty();
        var area=a.view(print);
        assert Arrays.equals(area.getIntArray("area"),new int[]{300,360,34});
        assert read(a.save(new CompoundTag(),null)).view(print).equals(area);
        assert !a.current(id,stale) && a.current(id,revision);
        assert area.getLong("revision")==0 && pins(area).size()==2;
        assert pins(area).getCompound(0).equals(pins(source).getCompound(0));
        assert pins(area).getCompound(1).equals(pins(source).getCompound(31));
        byte[] map=area.getByteArray("terrain");
        for(int z=0;z<SIZE;z++) for(int x=0;x<SIZE;x++) {
            int i=z*SIZE+x;
            assert map[i]==(x>=300 && x<=333 && z>=360 ? noise[i] : 0);
        }
        var unmarked=a.view(a.duplicate(id,new Clip(0,0,SIZE,0),revision));
        assert pins(unmarked).isEmpty() && Arrays.equals(noise,unmarked.getByteArray("terrain"));
        var single=a.view(a.duplicate(id,new Clip(333,393,1,Integer.MIN_VALUE),revision));
        assert pins(single).size()==1 && pins(single).getCompound(0).equals(pins(source).getCompound(31));
        assert a.edit(print,300,360,0,"") && a.view(id).equals(source);
        assert a.edit(id,333,393,1,"Подмена") && a.duplicate(id,clip,revision)==null;
        var restored=read(a.save(new CompoundTag(),null));
        assert restored.view(print).equals(a.view(print)) && restored.view(id).equals(a.view(id));
        assert pins(restored.view(print)).getCompound(0).getString("label").equals("Последняя");
        System.out.printf("PASS: raw NbtIo.write bytes blank=%d noisy+32=%d pins-only=%d; clip 34x34, bit 32, stale revision, independent prints%n",
                blank,noisy,marks);
    }

    private static void copies() throws Exception {
        var a=new AtlasLibrary();
        var original=a.create();
        var missing=UUID.randomUUID();
        assert a.exists(original) && !a.exists(missing) && a.duplicate(missing)==null;
        assert a.view(missing)==null && !a.edit(missing,1,1,1,"test");
        assert a.packet(missing,true)==null && a.packet(missing,false)==null;
        assert !a.edit(original,-1,0,1,"x") && !a.edit(original,0,SIZE,1,"x");
        assert !a.edit(original,65535,0,1,"x") && !a.edit(original,0,0,-1,"x");
        assert !a.edit(original,0,0,1,null) && !a.edit(original,0,0,1,"\uD800");
        assert !a.edit(original,1,0,6,"x") && !a.edit(original,0,1,1,"§c");
        assert !a.edit(original,1,2,1,"xx\n") && !a.edit(original,1,2,1,"\u202E");
        assert !a.edit(original,1,2,1,"a".repeat(23)) && a.edit(original,1,2,1,"a".repeat(22));
        assert a.edit(original,1,2,0,"");
        var seeded=a.save(new CompoundTag(),null);
        var terrain=AtlasLibrary.decode(first(seeded).getByteArray("chart"));
        terrain[22]=8;
        first(seeded).putByteArray("chart",AtlasLibrary.encode(terrain));
        assert a.view(original).getByteArray("terrain")[22]==0;
        a=read(seeded);
        assert a.view(original).getByteArray("terrain")[22]==8;
        for(int i=0;i<32;i++) assert a.edit(original,i,i,1,"База");
        assert !a.edit(original,32,32,1,"База");
        var copy=a.duplicate(original);
        assert !AtlasLibrary.stamp(original).equals(AtlasLibrary.stamp(copy));
        var expected=a.view(original);
        expected.putLong("revision",0);
        assert !copy.equals(original) && a.view(copy).equals(expected);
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
    }

    private static CompoundTag book(CompoundTag root,UUID id) {
        var books=root.getList("books",Tag.TAG_COMPOUND);
        for(int i=0;i<books.size();i++) {
            var entry=books.getCompound(i);
            if(entry.getUUID("id").equals(id))return entry;
        }
        throw new AssertionError("Missing book "+id);
    }

    private static void routes() throws Exception {
        var a=new AtlasLibrary();
        var src=a.create();
        var all=new Clip(0,0,SIZE,-1);
        var clip=new Clip(300,300,94,0x8000000f);
        assert a.edit(src,350,301,5,"Старт");
        assert a.edit(src,301,301,3,"Чужая база");
        assert a.edit(src,299,301,5,"Вне рамки");
        assert a.edit(src,300,300,5,"Тайная роща");
        for(int i=4;i<31;i++)assert a.edit(src,300+i,302,5,"Не выбрано");
        assert a.edit(src,393,393,5,"Финиш");
        var root=a.save(new CompoundTag(),null);
        var cells=new byte[CELLS];
        Arrays.fill(cells,(byte)7);
        first(root).putByteArray("chart",AtlasLibrary.encode(cells));
        a=read(root);
        assert a.seal(src,clip,31)==null && a.seal(src,new Clip(300,300,94,7),32)==null;
        assert a.seal(src,new Clip(-1,0,1,-1),32)==null && !a.isDirty();
        var id=a.seal(src,clip,32);
        assert id!=null && !src.equals(id) && a.sealed(id) && !a.sealed(src);
        var saved=a.save(new CompoundTag(),null);
        assert saved.getInt("format")==3;
        reject(saved,r->r.putInt("format",2));
        reject(saved,r->book(r,id).remove("pending"));
        reject(saved,r->book(r,id).putInt("stage",2));
        reject(saved,r->book(r,id).putInt("stages",2));
        reject(saved,r->book(r,id).putLong("revision",-1));
        reject(saved,r->book(r,id).putIntArray("area",new int[]{0,0,5}));
        reject(saved,r->book(r,id).getList("pending",Tag.TAG_COMPOUND).getCompound(0).putInt("kind",2));
        reject(saved,r->book(r,id).getList("pending",Tag.TAG_COMPOUND).set(0,pins(book(r,id)).getCompound(0).copy()));
        reject(saved,r->pins(book(r,id)).getCompound(0).putString("extra","Подмена"));
        var original=pins(a.view(src));
        assert a.edit(src,393,393,5,"Подмена");
        int[] selected={0,3,31};
        for(int i=0;i<3;i++) {
            a=read(a.save(new CompoundTag(),null));
            assert a.sealed(id) && a.current(id,i);
            var expected=new CompoundTag();
            var visible=new ListTag();
            for(int j=0;j<=i;j++)visible.add(original.getCompound(selected[j]).copy());
            expected.put("pins",visible);
            expected.putLong("revision",i);
            expected.putInt("stage",i+1);
            expected.putInt("stages",3);
            assert a.packet(id,false).equals(expected);
            expected.putByteArray("chart",AtlasLibrary.encode(new byte[CELLS]));
            assert a.packet(id,true).equals(expected);
            expected.remove("chart");
            expected.putByteArray("terrain",new byte[CELLS]);
            assert a.view(id).equals(expected);
            assert !a.edit(id,350,301,0,"") && a.duplicate(id)==null;
            assert a.duplicate(id,all,i)==null && a.seal(id,all,i)==null;
            assert !a.merge(src,33,id,i,all) && !a.merge(id,i,src,33,all);
            var target=visible.getCompound(i);
            int x=target.getInt("x"),z=target.getInt("z");
            assert !a.arrive(id,x-1,z) && !a.arrive(id,x,z-1) && !a.isDirty();
            assert a.arrive(id,x,z) && a.current(id,i+1) && a.isDirty();
            assert !a.arrive(id,x,z);
        }
        assert !a.sealed(id) && !a.view(id).contains("stage") && !a.packet(id,true).contains("stages");
        assert a.save(new CompoundTag(),null).getInt("format")==2;
        assert a.duplicate(id)!=null && a.edit(id,393,393,4,"Готово");
        var path=a.create();
        for(int i=0;i<32;i++)assert a.edit(path,i,0,5,"Путь");
        var longest=a.seal(path,all,32);
        assert a.sealed(longest) && a.view(longest).getInt("stages")==32;
        for(int i=0;i<32;i++)assert a.arrive(longest,i,0);
        assert !a.sealed(longest);
    }

    private static void merging() throws Exception {
        var a=new AtlasLibrary();
        var src=a.create();
        var dst=a.create();
        assert a.edit(src,390,390,5,"А") && a.edit(src,391,391,2,"Б");
        assert a.edit(src,389,391,4,"Вне рамки");
        assert a.edit(dst,391,391,2,"Конфликт");
        var root=a.save(new CompoundTag(),null);
        var cells=new byte[CELLS];
        cells[0]=4;
        cells[CELLS-1]=6;
        cells[CELLS-2]=2;
        book(root,src).putByteArray("chart",AtlasLibrary.encode(cells));
        var known=new byte[CELLS];
        known[CELLS-2]=8;
        book(root,dst).putByteArray("chart",AtlasLibrary.encode(known));
        a=read(root);
        var from=a.view(src);
        var before=a.view(dst);
        var all=new Clip(390,390,4,-1);
        var partial=new Clip(390,390,4,5);
        assert !a.merge(dst,1,src,3,all) && !a.merge(src,3,src,3,partial);
        assert !a.merge(dst,0,src,3,partial) && !a.merge(dst,1,src,2,partial);
        assert !a.merge(dst,1,src,3,new Clip(390,390,5,0));
        assert !a.isDirty() && a.view(dst).equals(before) && a.view(src).equals(from);
        assert a.merge(dst,1,src,3,partial) && a.isDirty() && a.current(dst,2);
        known[CELLS-1]=6;
        assert Arrays.equals(a.view(dst).getByteArray("terrain"),known);
        assert pins(a.view(dst)).size()==2 && pins(a.view(dst)).getCompound(1).equals(pins(from).getCompound(0));
        assert !a.merge(dst,2,src,3,partial);
        assert a.edit(dst,390,390,5,"Новая") && a.view(src).equals(from);
        var full=a.create();
        for(int i=0;i<31;i++)assert a.edit(full,i,0,1,"Пост");
        a=read(a.save(new CompoundTag(),null));
        before=a.view(full);
        assert !a.merge(full,31,src,3,all) && !a.isDirty() && a.view(full).equals(before);
        assert a.merge(full,31,src,3,partial) && pins(a.view(full)).size()==32;
        assert a.merge(full,32,src,3,new Clip(0,0,SIZE,1));
        assert a.view(full).getByteArray("terrain")[0]==4 && a.view(src).equals(from);
        assert !a.merge(full,33,src,3,new Clip(0,0,SIZE,0));
    }

    public static void main(String[] args) throws Exception {
        if (!AtlasLibraryCheck.class.desiredAssertionStatus()) throw new AssertionError("Run with -ea");
        geography();
        migration();
        copies();
        printing();
        routes();
        merging();
        System.out.println("PASS: sealed routes 3/32 targets, packet privacy, restart at final target, atomic merge and conflicts");
        System.out.printf("PASS: Atlas world 5500x5500, 4 corners, partial cells, format 1 -> 2 (128 + 2*133 = 394), %d corruptions rejected, labels, isolation, dirty flags, 512 pages%n",corruptions);
    }
}
