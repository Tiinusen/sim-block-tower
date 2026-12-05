package com.simblocktower.foundation.business;

import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.economy.TreasuryRecord.Coins;
import com.simblocktower.foundation.journal.Event;
import java.util.*;
import static com.simblocktower.foundation.business.CashTypes.*;

final class CashCodec {
    private CashCodec(){}
    static Event source(String kind,Source s){return Event.of(kind,s.key().room(),s.key().lease(),s.tower().value(),s.revision(),s.nextPeriod(),s.earned(),s.local(),s.deposited(),s.released(),s.lastClosed(),s.lastOutcome());}
    static Event earned(Source s,RevenueProof status,long due,long officeRevision){var f=new ArrayList<>(source("cash.earn.v1",s).fields());f.add(status.name());f.add(Long.toString(due));f.add(Long.toString(officeRevision));return new Event("cash.earn.v1",f);}
    static Source source(Event e){var f=e.fields();return new Source(new SourceKey(id(f,0),n(f,1)),tower(f,2),n(f,3),n(f,4),n(f,5),n(f,6),n(f,7),n(f,8),n(f,9),Outcome.valueOf(f.get(10)));}
    static Event lot(String kind,Lot l){var p=l.deathPosition();return Event.of(kind,l.serial(),l.source().room(),l.source().lease(),l.tower().value(),l.manager(),l.jobGeneration(),l.amount().coins(),l.amount().notes(),l.revision(),l.phase(),l.queueOrder(),p==null?"":p.dimension(),p==null?0:p.x(),p==null?0:p.y(),p==null?0:p.z());}
    static Lot lot(Event e){var f=e.fields();var pos=f.get(11).isEmpty()?null:new CellKey(f.get(11),Math.toIntExact(n(f,12)),Math.toIntExact(n(f,13)),Math.toIntExact(n(f,14)));return new Lot(n(f,0),new SourceKey(id(f,1),n(f,2)),tower(f,3),id(f,4),n(f,5),new Coins(n(f,6),n(f,7)),n(f,8),Phase.valueOf(f.get(9)),n(f,10),pos);}
    record Settlement(Lot lot,Outcome outcome){}
    static Event settlement(Lot l,Outcome o){var fields=new ArrayList<>(lot("cash.close.v1",l).fields());fields.add(o.name());return new Event("cash.close.v1",fields);}
    static Settlement settlement(Event e){return new Settlement(lot(e),Outcome.valueOf(e.fields().get(15)));}
    static Event pending(String kind,PendingPeriod p){return Event.of(kind,p.key().source().room(),p.key().source().lease(),p.key().period(),p.due(),p.amount(),p.manager(),p.officeRevision());}
    static PendingPeriod pending(Event e){var f=e.fields();return new PendingPeriod(new PendingKey(new SourceKey(id(f,0),n(f,1)),n(f,2)),n(f,3),n(f,4),id(f,5),n(f,6));}
    static long n(List<String> f,int i){return Long.parseLong(f.get(i));}
    private static UUID id(List<String> f,int i){return UUID.fromString(f.get(i));}
    private static TowerId tower(List<String> f,int i){return new TowerId(id(f,i));}
}
