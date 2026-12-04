package com.simblocktower.k3;
import com.simblocktower.foundation.core.Ids.CellKey;
import net.minecraft.server.level.ServerLevel;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import static com.simblocktower.k3.ScheduledInputReadback.Status.*;
/** Local API-double check only. No claim about actual vanilla or actual queue coverage. */
public final class ScheduledInputReadbackCheck {
    private static int checks;
    private static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
    private static void reject(Runnable r){try{r.run();}catch(IllegalArgumentException ex){checks++;return;}throw new AssertionError("not rejected");}
    private static CellKey c(int x,int y,int z){return new CellKey("minecraft:overworld",x,y,z);}
    public static void main(String[] args)throws Exception{
        var l=new ServerLevel();var read=new ScheduledInputReadback(l);var a=c(15,64,0);var b=c(16,64,0);var scope=List.of(a,b);
        var ca=l.getChunkSource().getChunkNow(0,0);var cb=l.getChunkSource().getChunkNow(1,0);
        ok(read.sample(scope).status()==EMPTY_QUEUES_AT_POST,"only empty visible queues, not authority");
        ca.blockCount=1;ok(read.sample(scope).status()==PENDING&&read.sample(scope).blockTicks()==1,"block pending at any height of dependency chunk");
        ca.blockCount=0;cb.fluidCount=2;ok(read.sample(scope).status()==PENDING&&read.sample(scope).fluidTicks()==2,"fluid pending");
        ca.blockCount=3;ok(read.sample(scope).blockTicks()==3&&read.sample(scope).fluidTicks()==2&&read.sample(scope).chunksRead()==2,"both queues across chunks");
        l.absent.add(ServerLevel.key(0,0));ok(read.sample(scope).status()==PENDING&&read.sample(scope).unknown()==1&&read.sample(scope).chunksRead()==1,"known pending dominates unknown without pretending full read");
        cb.fluidCount=0;ok(read.sample(scope).status()==UNKNOWN&&read.sample(scope).unknown()==1,"absent is not empty");
        ok(l.getChunkSource().getChunkNow(0,0)==null,"no load requested");
        l.absent.clear();ok(read.sample(scope).status()==PENDING,"original queue remains, no draining");
        ca=l.getChunkSource().getChunkNow(0,0);ca.blockCount=-1;ok(read.sample(scope).status()==UNKNOWN,"overflow/invalid count not evidence");
        ca.blockCount=0;ok(read.sample(scope).status()==EMPTY_QUEUES_AT_POST,"fresh observation only");
        reject(()->read.sample(List.of()));reject(()->read.sample(List.of(a,c(1,100,2))));reject(()->read.sample(List.of(new CellKey("foreign",0,64,0))));
        var over=new ArrayList<CellKey>();for(int i=0;i<65;i++)over.add(c(i*16,64,0));reject(()->read.sample(over));
        var refused=new AtomicBoolean();var t=new Thread(()->{try{read.sample(scope);}catch(IllegalStateException ex){refused.set(true);}});t.start();t.join();ok(refused.get(),"off-owner rejected");
        System.out.println("K3_SCHEDULED_INPUT_READBACK_LOCAL_PASS checks="+checks+"; API doubles only; physical .103 queue access NOT_RUN; no operational authority");
    }
}
