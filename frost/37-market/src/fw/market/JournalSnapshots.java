package fw.market;

import java.nio.file.*;
import net.minecraft.nbt.CompoundTag;

/** Coalesce snapshots of the clock and road, never financial operations. The
 * worker receives deep copies and cannot touch any Minecraft state. Its slow
 * write and fsync happen in a private file. Only the atomic rename shares a
 * gate with the server's synchronous publication. */
final class JournalSnapshots implements AutoCloseable {
    private final Path journal;
    private final Thread worker;
    private final Object rename=new Object();
    private volatile long generation;
    private volatile Exception error;
    private record Entry(long generation,CompoundTag snapshot){}
    private Entry latest;
    private boolean closed;

    JournalSnapshots(Path journal){
        this.journal=journal;
        worker=Thread.ofPlatform().daemon().name("FrostMarket snapshots").unstarted(this::run);
        worker.start();
    }

    Exception error(){return error;}

    // All producers run on the logical server thread.
    synchronized void offer(CompoundTag state){
        if(!closed&&error==null){
            latest=new Entry(generation,state.copy());
            notifyAll();
        }
    }

    /** Called immediately before a synchronous journal replace. Even if the
     * worker is between fsync and rename, it must either finish before us or
     * discard the older version. No worker blocks a transaction on its fsync. */
    void supersede(){
        synchronized(this){latest=null;}
        synchronized(rename){generation++;}
    }

    private synchronized Entry take()throws InterruptedException{
        while(!closed&&latest==null)wait();
        var job=latest;latest=null;return job;
    }

    private void run(){
        try{
            for(Entry job;(job=take())!=null;){
                if(job.generation()!=generation)continue;
                Path tmp=Ledger.prepare(journal,job.snapshot());
                try{
                    synchronized(rename){
                        if(job.generation()==generation)Ledger.replace(tmp,journal);
                    }
                }finally{Files.deleteIfExists(tmp);}
            }
        }catch(Exception e){
            error=e;
        }
    }
    public void close(){
        supersede();
        synchronized(this){closed=true;notifyAll();}
        // Never allow an outstanding task to outlive its world.
        boolean interrupted=false;
        while(worker.isAlive())try{worker.join();}
        catch(InterruptedException e){interrupted=true;}
        if(interrupted)Thread.currentThread().interrupt();
    }
}
