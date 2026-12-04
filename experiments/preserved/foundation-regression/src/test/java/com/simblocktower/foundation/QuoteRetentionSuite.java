package com.simblocktower.foundation;
import com.simblocktower.foundation.construction.*;
import com.simblocktower.foundation.construction.BuildPlanRegistry.*;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.tower.TowerRegistry.Actor;
import java.nio.file.*;
import java.util.*;
import static com.simblocktower.foundation.construction.BuildPayments.*;
/** Terminal quote payload retention: actual predecessor snapshot and current round trip. */
public final class QuoteRetentionSuite {
    private static int checks;
    private static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
    private static UUID id(long n){return new UUID(905,n);}
    private static Map<String,Long> counts(Path file)throws Exception{
        var result=new HashMap<String,Long>();try(var j=new FileJournal(file)){j.replayState(x->{},e->result.merge(e.kind(),1L,Long::sum),t->{});}return result;
    }
    public static void main(String[] args)throws Exception{
        var dir=Files.createTempDirectory("sbt-quote-retention-");
        try{
            var old=dir.resolve("legacy");var cp=dir.resolve("compact");Files.copy(Path.of("VERIFIERING/compatibility/i15b-consumed-quote-checkpoint.bin"),old);
            ok(counts(old).get("snapshot.build.quote.spec.v1")==10,"predecessor actually retained ten duplicate specs");
            Quote consumed,cancelled;
            try(var h=new BusinessEconomySuite.H(new FileJournal(old))){
                var a=h.r.buildPayments.view(id(120099)).orElseThrow();var b=h.r.buildPayments.view(id(120100)).orElseThrow();consumed=a.quote();cancelled=b.quote();
                ok(a.phase()==Phase.CONSUMED&&b.phase()==Phase.CANCELLED,"actual terminal states");
                ok(consumed.section().specs().size()==8&&cancelled.section().specs().size()==2,"exact legacy quote contents");
                ok(h.r.buildPayments.retainedQuoteSpecs()==2,"only cancelled specs retained");
                ok(h.r.builds.section(consumed.section().id()).orElseThrow().equals(consumed.section()),"canonical build owner");
                h.run(()->h.r.buildPayments.planQuote(new Actor(id(101),false),consumed,q->{throw new AssertionError("duplicate repriced");}));
                var altered=new Quote(consumed.order(),new Section(consumed.section().id(),consumed.section().tower(),Kind.ROOM,Policy.STRICT,List.of(new Spec(consumed.section().specs().getFirst().cell(),"glass",List.of()))),consumed.marker(),consumed.tender(),consumed.pricingVersion());
                h.reject(()->h.r.buildPayments.planQuote(new Actor(id(101),false),altered,q->true));
                h.run(()->h.r.buildPayments.planConsume(id(120099)));h.run(()->h.r.buildPayments.planObserve(id(120099),q->{throw new AssertionError("duplicate debit observation");}));
                ok(h.r.crewOrders.activeCount()==1&&h.r.buildPayments.unresolvedCount()==0,"no duplicate order or obligation");

            }
            try(var r=new SimulationRoot(new FileJournal(old))){r.exportCheckpoint(cp);}
            var c=counts(cp);ok(c.get("snapshot.build.quote.compact.v1")==1&&c.get("snapshot.build.quote.spec.v1")==2,"eight duplicate snapshot rows removed, cancelled quote retained");
            try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){
                ok(h.r.buildPayments.view(id(120099)).orElseThrow().quote().equals(consumed)&&h.r.buildPayments.view(id(120100)).orElseThrow().quote().equals(cancelled),"new compact snapshot exact round trip");
                ok(h.r.buildPayments.retainedQuoteSpecs()==2,"no rehydrated duplicate storage");
                var s=new Section(id(110101),consumed.section().tower(),Kind.ROOM,Policy.STRICT,List.of(new Spec(new CellKey("world",35,65,2),"stone",List.of())));
                var o=consumed.order();var q=new Quote(new CrewOrders.Order(s.id(),s.tower(),o.buyer(),o.membershipGeneration(),id(120101),o.price(),o.size(),o.reception()),s,consumed.marker(),consumed.tender(),consumed.pricingVersion());
                h.run(()->h.r.buildPayments.planQuote(new Actor(id(101),false),q,x->true));h.run(()->h.r.buildPayments.planArm(new Actor(id(101),false),id(120101),x->true));
                h.run(()->h.r.buildPayments.planObserve(id(120101),x->Outcome.EXCLUSIVE_DEBIT));h.run(()->h.r.buildPayments.planConsume(id(120101)));
                ok(h.r.buildPayments.retainedQuoteSpecs()==2,"live consumption compacts on durable install");
            }
            try(var r=new SimulationRoot(new FileJournal(cp))){ok(r.buildPayments.retainedQuoteSpecs()==2&&r.buildPayments.view(id(120101)).orElseThrow().phase()==Phase.CONSUMED&&r.crewOrders.activeCount()==2,"new suffix replay compacts and retains identities");}
            System.out.printf("QUOTE_RETENTION_JVM_PASS %d checks / 1 group%n",checks+BusinessEconomySuite.fixtureChecks());
        }finally{try(var files=Files.walk(dir)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}
    }
}
