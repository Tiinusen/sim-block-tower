package com.simblocktower.core;

import java.util.*;
import java.util.function.Predicate;
import com.simblocktower.core.ConstructionOrders.Cell;
import com.simblocktower.core.ConstructionOrders.Job;
import com.simblocktower.core.RoomTemplate.Material;
import com.simblocktower.core.TowerWorld.Tower;
import com.simblocktower.core.TowerWorld.WorldView;

/**
 * The receipt's finished bitset is NOT proof that its blocks still exist.
 * Audit the physical world once, just before commissioning, then requeue
 * missing/incorrect cells without debiting the player again.
 *
 * This is deliberately not a per-tick scan; a 2,595-cell Express shaft needs
 * one final check, not 2,595 checks for every builder target.
 */
public final class ConstructionCompletionAudit {
    private ConstructionCompletionAudit(){}

    public static boolean physicallyMatches(Tower tower,Cell cell,WorldView world){
        Material actual=world.read(cell.pos());
        return actual==cell.material()||TransitSystem.approvedOpening(
            tower,cell.pos(),cell.material(),actual);
    }

    /** Returns how many cells were reopened for the EXISTING paid job.
     * Never modifies a commissioned receipt or a still-incomplete job. */
    public static int reopenMismatches(Job job,Predicate<Cell> matchesPhysical){
        Objects.requireNonNull(job);Objects.requireNonNull(matchesPhysical);
        if(job.commissioned||!job.complete())return 0;
        int reopened=0;
        for(Cell cell:job.cells){
            if(!matchesPhysical.test(cell)&&job.finished.remove(cell.pos()))reopened++;
        }
        return reopened;
    }
}
