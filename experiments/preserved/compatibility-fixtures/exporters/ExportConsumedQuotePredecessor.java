package com.simblocktower.foundation;
import com.simblocktower.foundation.construction.*;
import com.simblocktower.foundation.construction.BuildPlanRegistry.*;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.economy.TreasuryRecord.Coins;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.tower.TowerRegistry.Actor;
import java.nio.file.*;
import java.util.*;
import static com.simblocktower.foundation.construction.BuildPayments.*;
/** Compile and execute with unmodified I0.15b classes only. */
public final class ExportConsumedQuotePredecessor {
    static UUID id(long n){return new UUID(905,n);}
    public static void main(String[] args)throws Exception{
        Path out=Path.of(args[0]);if(Files.exists(out))throw new IllegalArgumentException("destination exists");
        Path f=Files.createTempFile("sbt-i15b-legacy-quote-",".journal");Files.delete(f);
        var actor=new Actor(id(101),false);var tower=new TowerId(id(1));var coins=new Coins(2,0);
        try{
            try(var h=new BusinessEconomySuite.H(new FileJournal(f))){
                h.setup(1,4,64);
                for(int n=1;n<=2;n++){
                    var specs=new ArrayList<Spec>();for(int i=1;i<=(n==1?8:2);i++)specs.add(new Spec(new CellKey("world",32+i,65,n),"stone",List.of()));
                    var s=new Section(id(110098+n),tower,Kind.ROOM,Policy.STRICT,specs);
                    var q=new Quote(new CrewOrders.Order(s.id(),tower,actor.player(),h.r.towers.membership(actor.player()).orElseThrow().generation(),id(120098+n),coins.value(),1,id(10104)),s,new CellKey("world",39,65,1),coins,"fixture-price-v1");
                    h.run(()->h.r.buildPayments.planQuote(actor,q,x->true));
                    if(n==1){h.run(()->h.r.buildPayments.planArm(actor,q.order().payment(),x->true));h.run(()->h.r.buildPayments.planObserve(q.order().payment(),x->Outcome.EXCLUSIVE_DEBIT));h.run(()->h.r.buildPayments.planConsume(q.order().payment()));}
                    else h.run(()->h.r.buildPayments.planCancel(actor,q.order().payment()));
                }
            }
            try(var r=new SimulationRoot(new FileJournal(f))){r.exportCheckpoint(out);}
        }finally{Files.deleteIfExists(f);}
    }
}
