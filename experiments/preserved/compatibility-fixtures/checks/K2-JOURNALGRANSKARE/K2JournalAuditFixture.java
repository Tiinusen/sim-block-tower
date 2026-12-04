package com.simblocktower.foundation;

import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.construction.*;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.tower.TowerGeometry.*;
import com.simblocktower.foundation.tower.TowerRegistry.Actor;
import java.nio.file.*;
import java.util.*;

/** Synthetic evidence, solely to test the reviewer, never a Minecraft PASS. */
public final class K2JournalAuditFixture {
    static UUID id(long n){return K2JournalAudit.id(n);}
    static void reject(Path a,Path b)throws Exception{try{K2JournalAudit.audit(a,b);throw new AssertionError("false positive");}catch(IllegalArgumentException|java.io.IOException expected){System.out.println("REJECTED "+expected.getMessage());}}
    public static void main(String[] args)throws Exception{
        Path d=Files.createTempDirectory("sbt-review-test-");try{
            Path journal=d.resolve("j"),log=d.resolve("e.tsv");
            var tower=new TowerId(id(1));var host=new Actor(id(2),true);var member=new Actor(id(3),false);
            var layout=OfficeProbeLayout.create(tower,id(4),id(5),new CellKey("world",47,64,1),"fixture_lower","fixture_upper");var section=layout.profile().section();
            try(var h=new BusinessEconomySuite.H(new FileJournal(journal))){
                h.run(()->h.r.towers.planIssue(host,tower.value(),member.player()));
                h.run(()->h.r.towers.planPlace(member,tower.value(),0,"Audit fixture",new Placement(new CellKey("world",46,64,0),Facing.NORTH,new Template(20,10,5,10),new HeightLimits(-64,320))));
                h.run(()->h.r.towers.planStart(host,0));
                for(var n:layout.profile().nodes())h.run(()->h.r.routes.planNode(n));for(var e:layout.profile().edges())h.run(()->h.r.routes.planEdge(e));
                h.run(()->h.r.builds.planRegister(section));var proof=new RoomVolumeReadback(layout.profile(),h.r.builds,h.r.routes,h.r.world,h.world);h.world.blocks.putAll(proof.expected());
                for(var spec:section.specs()){
                    var token=h.r.buildAssignments.assign(id(8),tower,section.id(),spec.cell(),1000).orElseThrow();
                    for(int i=0;i<8;i++){var r=h.run(()->h.r.buildExecutor.planStep(token,h.world,(w,o)->CellWorkDriver.Access.ALLOW));if(r.status()==CellWorkDriver.Status.VERIFIED)break;if(i==7)throw new AssertionError("fixture verify");}
                }
                h.run(()->h.r.commissioning.planDeclare(RoomCommissioning.Intent.office(layout.office())));h.advance(100);
                if(!h.run(()->h.r.commissioning.planStep(section.id(),h.world,proof)).progressed())throw new AssertionError("fixture commission");h.advance(110);
            }
            String prefix="2026-01-01T00:00:00Z\t"+UUID.randomUUID()+"\t";
            String text=String.join("\n",List.of("SAVE\tfixture","START\tfixture","FIXTURE\tfixture","DOOR_DYNAMIC_LIMITATION\tfixture","INGRESS\tfixture","ABSENT\tlogical cursor=90, commission attempts=1 SAFE_PENDING_NOT_PARITY","REGISTERED\tcursor=110, writes=0","COMPLETE\tPASS_K2_SCOPED; G-U0=NOT_RUN","STOP\tfixture").stream().map(s->prefix+s).toList())+"\n";
            Files.writeString(log,text);var before=Files.readAllBytes(journal);K2JournalAudit.audit(log,journal);if(!Arrays.equals(before,Files.readAllBytes(journal)))throw new AssertionError("input journal altered");
            Files.writeString(log,text.replace("logical cursor=90","logical cursor=105"));reject(log,journal);
            Files.writeString(log,text.replace("PASS_K2_SCOPED","FAIL"));reject(log,journal);
            Files.writeString(log,text.replace("INGRESS\tfixture","STEP\tfixture"));reject(log,journal);
            Files.writeString(log,text.replace("writes=0","writes=1"));reject(log,journal);
            Files.writeString(log,text);var corrupted=before.clone();corrupted[corrupted.length-1]^=1;Path bad=d.resolve("bad");Files.write(bad,corrupted);reject(log,bad);
            System.out.println("K2_REVIEW_FIXTURE_PASS: consistent synthetic example and five negative examples; no physical acceptance");
        }finally{try(var files=Files.walk(d)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}
    }
}
