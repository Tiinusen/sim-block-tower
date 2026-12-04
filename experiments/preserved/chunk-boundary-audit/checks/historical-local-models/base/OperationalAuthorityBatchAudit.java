package com.simblocktower.k3;
import com.simblocktower.neoforge.*;
import net.minecraft.server.MinecraftServer;
import java.nio.file.*;
import java.util.*;
import java.util.function.BooleanSupplier;
public final class OperationalAuthorityBatchAudit {
 static int run(K3RoomProbe probe,ServerFoundationRuntime rt,K3OperationalAuthorityBatch batch)throws Exception{
  var f=probe.getClass().getDeclaredField("steps");f.setAccessible(true);int count=0;
  for(var item:(List<?>)f.get(probe)){
   var label=item.getClass().getDeclaredMethod("label");label.setAccessible(true);var task=item.getClass().getDeclaredMethod("run");task.setAccessible(true);var fn=(BooleanSupplier)task.invoke(item);long limit=System.nanoTime()+20_000_000_000L;
   for(;;){batch.beforePost();rt.post();if(!rt.lane.metrics().inFlight()&&fn.getAsBoolean())break;if(System.nanoTime()>limit)throw new AssertionError("timeout "+label.invoke(item));Thread.sleep(1);}count++;System.out.println("STEP_OK "+count+" "+label.invoke(item));
  }return count;
 }
 public static void main(String[] args)throws Exception{
  var server=new MinecraftServer();server.path=Files.createTempDirectory("sbt-auth-batch-");
  try{for(int phase=1;phase<=2;phase++){
   final int p=phase;var ref=new K3OperationalAuthorityBatch[1];var rt=ServerFoundationRuntime.openBound(server,i->ref[0]!=null&&ref[0].permits(i),real->real);try{
    var a=new K3OfficeFixture(rt,server.level,1039,64,1033,100,K3FinalRoomBatch.INTERVAL);var b=new K3OfficeFixture(rt,server.level,3087,64,1033,200,K3FinalRoomBatch.INTERVAL);var probe=new K3RoomProbe(null,null);CombinedStorageBatchAudit.field(probe,"rt",rt);
    K3RoomProbe.Move mover=(x,y,z)->{for(var room:List.of(a,b))CombinedStorageBatchAudit.move(rt,server.level,room,room.origin.x()+(Math.abs(x-room.origin.x())<100?0:2000));};
    try(var batch=new K3OperationalAuthorityBatch(rt,server.level,a,b,mover,(k,v)->System.out.println("P"+p+"\t"+k+"\t"+v))){ref[0]=batch;if(p==1)batch.enqueueReference(probe);else batch.enqueueRestart(probe);int count=run(probe,rt,batch);System.out.println("K3_OPERATIONAL_AUTHORITY_BATCH_PASS phase="+p+" steps="+count+"; API_DOUBLES_ONLY");}
   }finally{rt.stop();}
   if(args.length==2)Files.copy(server.path.resolve("simblocktower/foundation-v1.journal"),Path.of(args[p-1]));
   server.level.getDataStorage().restore(server.level.getDataStorage().snapshot());
  }}finally{try(var files=Files.walk(server.path)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}
 }
}
