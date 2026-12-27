package fw.witchvisual;

import java.io.*;
import java.util.Map;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.zip.GZIPInputStream;
import fw.witchvisual.WitchBank.Mesh;

/** A page is an independent gzip member beginning at a mesh boundary. This
 * bounds cold startup work without keeping a second, lower-detail model.
 * Validate a whole range before publishing it. FIRST contains all of 01–06 P1.
 */
final class WitchPages {
    private static final String RES=WitchBank.RES;
    private WitchPages(){}
    private record Page(int start,int count,int offset,int size) {
        void decode(byte[] payload,Mesh[] target)throws IOException {
            try(var src=new DataInputStream(new BufferedInputStream(new GZIPInputStream(
                    new ByteArrayInputStream(payload,offset,size),32768),32768))){
                if(start==0&&(src.readInt()!=0x46574d31||src.readInt()!=target.length))
                    throw new IOException("Wrong page header");
                for(int i=0;i<count;i++)target[start+i]=new Mesh(src);
                if(src.read()!=-1)throw new IOException("Unexpected mesh count at offset "+offset);
            }
        }
    }

    enum Range { ALL, FIRST, REST }
    static boolean load(Map<Integer,Mesh> dest, Range range)throws IOException {
        var index=WitchBank.class.getResourceAsStream(RES+"mesh.pages");
        if(index==null)return false;
        Page[] pages;
        Mesh[] meshes;
        byte[] bytes;
        int lo=0,hi,firstPage,endPage;
        try(var in=new DataInputStream(index)){
            int tag=in.readInt();
            if(tag!=0x46575031&&tag!=0x46575032)throw new IOException("Invalid mesh index");
            pages=new Page[WitchBank.checked(in.readInt(),1,1024)];
            meshes=new Mesh[WitchBank.checked(in.readInt(),1,30000)];
            if(tag==0x46575031&&range!=Range.ALL)return false;
            int prefix=tag==0x46575032?WitchBank.checked(in.readInt(),1,pages.length-1):0;
            firstPage=range==Range.REST?prefix:0;
            endPage=range==Range.FIRST?prefix:pages.length;
            int offset=0,next=0;
            for(int i=0;i<pages.length;i++){
                int count=WitchBank.checked(in.readInt(),1,meshes.length-next);
                int size=WitchBank.checked(in.readInt(),1,64*1024*1024-offset);
                pages[i]=new Page(next,count,offset,size);
                next+=count;offset+=size;
            }
            if(next!=meshes.length||in.read()!=-1)throw new IOException("Unexpected mesh index length");
            lo=pages[firstPage].start;
            hi=endPage<pages.length?pages[endPage].start:meshes.length;
            int begin=pages[firstPage].offset,end=endPage<pages.length?pages[endPage].offset:offset;
            for(int i=firstPage;i<endPage&&begin!=0;i++){
                var p=pages[i];
                pages[i]=new Page(p.start,p.count,p.offset-begin,p.size);
            }
            try(var stream=WitchBank.class.getResourceAsStream(RES+"mesh.bin.gz")){
                if(stream==null)throw new FileNotFoundException("mesh.bin.gz");
                stream.skipNBytes(begin);
                bytes=stream.readNBytes(end-begin);
                if(bytes.length!=end-begin||end==offset&&stream.read()!=-1)throw new IOException("Invalid mesh page size");
            }
        }
        AtomicInteger cursor=new AtomicInteger(firstPage);
        Runnable task=()->{
            try {
                for(int i=cursor.getAndIncrement();i<endPage;i=cursor.getAndIncrement())pages[i].decode(bytes,meshes);
            } catch(IOException ex){throw new UncheckedIOException(ex);}
        };
        // Bounded work on the existing pool, also make progress on this loader.
        int extra=Math.min(range==Range.FIRST?2:6,Math.max(0,Runtime.getRuntime().availableProcessors()/2-1));
        var readers=new CompletableFuture<?>[extra];
        for(int i=0;i<extra;i++)readers[i]=CompletableFuture.runAsync(task);
        try {
            task.run();CompletableFuture.allOf(readers).join();
        }catch(CompletionException|UncheckedIOException ex){throw new IOException("Failed to load mesh pages",ex);}
        for(int i=lo;i<hi;i++){
            Mesh m=meshes[i];
            if(dest.put(m.id,m)!=null)throw new IOException("Repeated mesh "+m.id);
        }
        if(dest.size()!=(range==Range.FIRST?hi:meshes.length))throw new IOException("Incomplete mesh bank");
        return true;
    }
}
