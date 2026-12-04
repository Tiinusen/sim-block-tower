package com.simblocktower.k3;

import com.simblocktower.foundation.business.RoomVolumeReadback;
import com.simblocktower.foundation.business.RoomVolumeReadback.Status;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.construction.LogicalBuildBook;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.neoforge.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.ChunkPos;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/** Actual native-reader composition with real logical receipts, simulated decoder data only.
 * Does not validate native persistence, exposure, a certificate or operational commission. */
public final class StoredProjectionAudit {
    private static int checks;
    private static void ok(boolean v,String why){checks++;if(!v)throw new AssertionError(why);}
    private static void truncate(K3RoomProbe probe,String boundary)throws Exception{
        var f=probe.getClass().getDeclaredField("steps");f.setAccessible(true);var list=(List<?>)f.get(probe);int stop=-1;
        for(int i=0;i<list.size();i++){var step=list.get(i);var label=step.getClass().getDeclaredMethod("label");label.setAccessible(true);if(boundary.equals(label.invoke(step))){stop=i+1;break;}}
        if(stop<0)throw new AssertionError("missing original fixture boundary");list.subList(stop,list.size()).clear();
    }
    private static <T>T run(ServerFoundationRuntime rt,Supplier<Transition<T>> plan)throws Exception{
        var ticket=rt.lane.submit(plan).orElseThrow();long deadline=System.nanoTime()+10_000_000_000L;
        while(ticket.state()==AsyncCommandLane.State.QUEUED||ticket.state()==AsyncCommandLane.State.PERSISTING){rt.post();if(System.nanoTime()>deadline)throw new AssertionError("lane timeout");Thread.sleep(1);}
        ok(ticket.state()==AsyncCommandLane.State.SUCCEEDED,"real committed command: "+ticket.reason());return ticket.value();
    }
    private static StoredRoomReader.Sample sample(StoredRoomReader reader){
        for(int n=0;n<12&&reader.status()==StoredRoomReader.Status.READING;n++)reader.poll();
        ok(reader.status()==StoredRoomReader.Status.COMPLETE,"storage sample complete: "+reader.detail());return reader.takeSample().orElseThrow();
    }
    private static RoomVolumeReadback.ProjectedInspection fresh(ServerFoundationRuntime rt,K3OfficeFixture a,StoredRoomReader reader){
        try(var review=a.readback.beginProjectedInspection(rt.root.logicalBuilds).orElseThrow()){
            long seq=rt.root.sequence();ok(reader.begin(a.readback),"start absent read with prior logical witness");var data=sample(reader);
            var inspected=review.inspect(data.profileIdentity(),data.fingerprints());
            ok(rt.root.sequence()==seq&&rt.root.roomInputs.retainedFacts()==0&&rt.root.offices.office(a.room()).isEmpty()&&rt.root.builds.summary(a.layout.profile().section().id()).verified()==78&&rt.port.writes()==0,"no authority, writes or commission created by review");
            return inspected;
        }
    }
    public static void main(String[] args)throws Exception{
        var server=new MinecraftServer();server.path=Files.createTempDirectory("sbt-stored-projection-");Map<CellKey,Long> original;LogicalBuildBook oldOwner;int steps;
        try{
            var rt=new ServerFoundationRuntime(server,i->false,real->real);try{
                var a=new K3OfficeFixture(rt,server.level,1039,64,1033,100,K3FinalRoomBatch.INTERVAL);var b=new K3OfficeFixture(rt,server.level,3087,64,1033,200,K3FinalRoomBatch.INTERVAL);
                var probe=new K3RoomProbe(null,null);StoredRoomBatchAudit.field(probe,"rt",rt);
                var batch=new K3FinalRoomBatch(rt,server.level,a,b,(x,y,z)->StoredRoomBatchAudit.move(rt,server.level,a,x),(k,v)->System.out.println(k+"\t"+v));batch.enqueue(probe);truncate(probe,"verify two original logical receipts");steps=StoredRoomBatchAudit.run(probe,rt);
                ok(a.absent()&&rt.root.logicalBuilds.activeCount()==2,"same original K3r5 two logical receipts, absent in simulated world");oldOwner=rt.root.logicalBuilds;
                try(var reader=new StoredRoomReader(server.level,rt.port)){
                    var first=a.readback.expected().keySet().iterator().next();var chunk=new ChunkPos(first.x()>>4,first.z()>>4);var answers=server.level.getChunkSource().chunkMap.answers;var saved=answers.get(chunk).getNow(null);var pending=new CompletableFuture<Optional<CompoundTag>>();answers.put(chunk,pending);
                    try(var review=a.readback.beginProjectedInspection(rt.root.logicalBuilds).orElseThrow()){
                        ok(reader.begin(a.readback),"begin acquisition with logical witness");reader.poll();ok(reader.status()==StoredRoomReader.Status.READING,"native future issued, not completed");
                        var fence=new OperationId(UUID.randomUUID());run(rt,()->rt.root.resources.planMarkPhysicalFence(a.layout.corridor(),fence));run(rt,()->rt.root.resources.planReleaseVerifiedFence(a.layout.corridor(),fence));
                        pending.complete(saved);var data=sample(reader);
                        ok(data.structuralInspection().status()==Status.FINGERPRINT_CHANGED,"saved baseline still missing roofs");
                        ok(review.inspect(data.profileIdentity(),data.fingerprints()).status()==Status.OBSERVATION_CHANGED,"logical ABA during IO invalidates whole projection review");
                    }
                    var match=fresh(rt,a,reader);ok(match.status()==Status.MATCH&&match.logicalReceipts().size()==2,"fresh baseline plus both original logical receipts matches projected function");original=match.logicalReceipts();
                    StoredRoomBatchAudit.move(rt,server.level,a,a.origin.x());for(int i=0;i<6;i++)rt.post();ok(!reader.begin(a.readback)&&reader.status()==StoredRoomReader.Status.REFUSED,"loaded scope refused by same storage reader");
                    a.foreignEdit();StoredRoomBatchAudit.move(rt,server.level,a,b.origin.x());for(int i=0;i<6;i++)rt.post();
                    var blocked=fresh(rt,a,reader);ok(blocked.status()==Status.FINGERPRINT_CHANGED&&blocked.cell().equals(a.layout.corridor())&&blocked.logicalReceipts().isEmpty(),"actual external blocker not hidden by logical roof projection");
                    ok(rt.root.world.inputWatchMetrics().scopes()==0,"all logical reviews released");
                }
            }finally{rt.stop();}
            var reopened=new ServerFoundationRuntime(server,i->false,real->real);try{
                var a=new K3OfficeFixture(reopened,server.level,1039,64,1033,100,K3FinalRoomBatch.INTERVAL);
                boolean foreign=false;try{a.readback.beginProjectedInspection(oldOwner);}catch(IllegalArgumentException ex){foreign=true;}ok(foreign,"old session logical owner cannot be substituted");
                try(var reader=new StoredRoomReader(server.level,reopened.port)){
                    ok(fresh(reopened,a,reader).status()==Status.FINGERPRINT_CHANGED,"reopened journal does not erase stored blocker");
                    StoredRoomBatchAudit.move(reopened,server.level,a,a.origin.x());for(int i=0;i<6;i++)reopened.post();a.restoreFixtureCorridor();
                    StoredRoomBatchAudit.move(reopened,server.level,a,3087);for(int i=0;i<6;i++)reopened.post();
                    var match=fresh(reopened,a,reader);ok(match.status()==Status.MATCH&&match.logicalReceipts().equals(original),"fresh simulated saved baseline after reopen, same original receipts");
                    ok(reopened.root.world.inputWatchMetrics().scopes()==0&&reopened.root.logicalBuilds.activeCount()==2,"no leaked watches or consumed receipts");
                }
            }finally{reopened.stop();}
            if(args.length==1)Files.copy(server.path.resolve("simblocktower/foundation-v1.journal"),Path.of(args[0]));
            System.out.println("STORED_PROJECTION_AUDIT_PASS checks="+checks+" setup="+steps+"; two original logical receipts, no domain commission or physical writes; API_DOUBLES_ONLY");
        }finally{try(var files=Files.walk(server.path)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}
    }
}
