package com.simblocktower.foundation.business;

import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.economy.TreasuryRecord.Coins;
import java.util.*;

public final class CashTypes {
    private CashTypes(){}
    public enum Phase { ASSIGNED, CARRIED, QUEUED, PROCESSING, DROP_PENDING, RECONCILIATION }
    public enum Outcome { NONE, DEPOSITED, RELEASED_DROP, RETURNED_LOCAL }
    public enum ProofKind { PICKUP, QUEUE, SERVICE_START, EXCLUSIVE_DEPOSIT, NO_TRANSFER, DEATH, DROP_RELEASE, RECOVER_CARRIER, RETURN_LOCAL }
    public enum RevenueProof { QUALIFIED, NOT_OPERATING, UNKNOWN }
    public record SourceKey(UUID room,long lease){public SourceKey{Objects.requireNonNull(room);if(lease<1)throw new IllegalArgumentException("lease generation");}}
    /** Local includes the nonspendable remainder. The other columns are disjoint monetary states. */
    public record Source(SourceKey key,TowerId tower,long revision,long nextPeriod,long earned,long local,long deposited,long released,long lastClosed,Outcome lastOutcome){
        public Source {
            Objects.requireNonNull(key);Objects.requireNonNull(tower);Objects.requireNonNull(lastOutcome);
            if(revision<1||nextPeriod<0||earned<0||local<0||deposited<0||released<0||lastClosed<0||(lastClosed==0)!=(lastOutcome==Outcome.NONE))throw new IllegalArgumentException("source shape");
            if(Math.addExact(Math.addExact(local,deposited),released)>earned)throw new IllegalArgumentException("source conservation");
        }
        public long outstanding(){return earned-Math.addExact(Math.addExact(local,deposited),released);}
    }
    public record Lot(long serial,SourceKey source,TowerId tower,UUID manager,long jobGeneration,Coins amount,long revision,Phase phase,long queueOrder,CellKey deathPosition){
        public Lot {
            Objects.requireNonNull(source);Objects.requireNonNull(tower);Objects.requireNonNull(manager);Objects.requireNonNull(amount);Objects.requireNonNull(phase);
            if(serial<1||jobGeneration<1||amount.value()==0||revision<1||queueOrder<0)throw new IllegalArgumentException("lot shape");
            if(!validLocation(phase,queueOrder,deathPosition))throw new IllegalArgumentException("lot phase shape");
            if(phase!=Phase.DROP_PENDING&&phase!=Phase.RECONCILIATION&&deathPosition!=null)throw new IllegalArgumentException("unexpected drop position");
        }
    }
    private static boolean validLocation(Phase phase,long order,CellKey pos){return switch(phase){case QUEUED,PROCESSING->order>0;case ASSIGNED,CARRIED->order==0;case DROP_PENDING->order==0&&pos!=null;case RECONCILIATION->true;};}
    public record PendingKey(SourceKey source,long period){public PendingKey{Objects.requireNonNull(source);if(period<0)throw new IllegalArgumentException("period");}}
    public record PendingPeriod(PendingKey key,long due,long amount,UUID manager,long officeRevision){public PendingPeriod{Objects.requireNonNull(key);Objects.requireNonNull(manager);if(due<0||amount<=0||officeRevision<1)throw new IllegalArgumentException("pending period");}}
    @FunctionalInterface public interface HistoricalProof {RevenueProof status(PendingPeriod period);}
    public record Witness(ProofKind kind,Lot lot,CellKey position){}
    /** Pure, trusted observations. No world mutations inside planning. Exclusive deposit/drop receipt must be replay-safe. */
    @FunctionalInterface public interface CustodyProof {boolean proves(Witness witness);}
    @FunctionalInterface public interface PeriodProof {RevenueProof status(OfficeBook.Office office,long period,long due);}
}
