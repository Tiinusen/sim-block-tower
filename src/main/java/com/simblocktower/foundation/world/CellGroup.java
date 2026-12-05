package com.simblocktower.foundation.world;

import com.simblocktower.foundation.core.Ids.*;
import java.util.*;

/** A bounded simultaneous physical diff. The authority is a committed domain action, not
 * a new logical owner. Every cell, including unchanged support/clearance, is observed. */
public record CellGroup(OperationId id,TowerId tower,UUID subject,long revision,UUID session,long epoch,String command,List<Delta> cells){
    public record Delta(CellKey key,long revision,String before,String after){
        public Delta{Objects.requireNonNull(key);if(revision<0||revision==Long.MAX_VALUE)throw new IllegalArgumentException("cell revision");field(key.dimension());field(before);field(after);}
        public boolean changes(){return !before.equals(after);}
    }
    public CellGroup{
        Objects.requireNonNull(id);Objects.requireNonNull(tower);Objects.requireNonNull(subject);Objects.requireNonNull(session);field(command);
        cells=cells.stream().sorted(Comparator.comparing((Delta d)->d.key().dimension()).thenComparingInt(d->d.key().x()).thenComparingInt(d->d.key().y()).thenComparingInt(d->d.key().z())).toList();
        if(revision<1||epoch<0||cells.isEmpty()||cells.size()>96||cells.stream().map(Delta::key).distinct().count()!=cells.size()||cells.stream().noneMatch(Delta::changes))throw new IllegalArgumentException("group scope");
    }
    private static void field(String s){if(s==null||s.isBlank()||s.length()>128||s.indexOf('\t')>=0||s.indexOf('\n')>=0||s.indexOf('\r')>=0)throw new IllegalArgumentException("group field");}
    public Set<CellKey> keys(){return cells.stream().map(Delta::key).collect(java.util.stream.Collectors.toUnmodifiableSet());}
    /** A proven no-effect attempt may obtain a fresh observation epoch, never a new original. */
    public boolean sameOriginal(CellGroup other){return id.equals(other.id)&&tower.equals(other.tower)&&subject.equals(other.subject)&&revision==other.revision&&command.equals(other.command)&&cells.equals(other.cells);}
    public interface Port{
        WorldCellsPort.Observation observe(CellKey key);
        /** Write-free checks including ALL bodies, support, permission and neighboring chunks. */
        boolean ready(CellGroup group,Map<CellKey,WorldCellsPort.Observation> observed);
        /** Repeat readiness after ACK; APPLIED includes exact rider readback, not just blocks.
         * REFUSED_NO_WRITE promises no block or body effect. Any partial/ambiguous effect is UNKNOWN. */
        WorldCellsPort.WriteResult compareWrite(CellGroup group,Map<CellKey,WorldCellsPort.Observation> observed);
    }
}
