package com.simblocktower.foundation.construction;

import com.simblocktower.foundation.core.Ids.*;
import java.util.*;
import java.util.function.LongSupplier;

/** Transient assignment of future work, never ownership of occupied body/support volume.
 * Reassignment does not give permission to move an existing physical body. */
public final class BuildAssignments {
    public record Token(UUID session,long generation,UUID builder,TowerId tower,UUID section,CellKey cell,long expires) {}
    private final BuildPlanRegistry plans;
    private final LongSupplier clock;
    private final Thread owner=Thread.currentThread();
    private void checkThread(){if(Thread.currentThread()!=owner)throw new IllegalStateException("owner thread only");}
    private final UUID session=UUID.randomUUID();
    private final Map<UUID,Token> builders=new HashMap<>();
    private final Map<CellKey,Token> cells=new HashMap<>();
    private final NavigableSet<Token> deadlines=new TreeSet<>(Comparator.comparingLong(Token::expires).thenComparingLong(Token::generation));
    private long generation;
    public BuildAssignments(BuildPlanRegistry plans,LongSupplier clock){this.plans=plans;this.clock=clock;}
    @FunctionalInterface public interface LeaseGuard {boolean permits(UUID builder,UUID section,CellKey cell);}
    private LeaseGuard guard=(b,s,c)->true;
    public void installGuard(LeaseGuard guard){checkThread();this.guard=Objects.requireNonNull(guard);}
    public boolean builderFree(UUID builder){checkThread();var t=builders.get(builder);return t==null||!current(t,clock.getAsLong());}
    /** Read-only companion-cell exclusion; stale leases do not reserve future work. */
    public boolean unassigned(CellKey cell){checkThread();var t=cells.get(cell);return t==null||!current(t,clock.getAsLong());}
    public boolean free(UUID builder,CellKey cell){checkThread();long now=clock.getAsLong();var own=builders.get(builder);var other=cells.get(cell);return (own==null||!current(own,now))&&(other==null||!current(other,now));}
    /** Builder/tower identity must come from server's future PersonRegistry, not client input. */
    public Optional<Token> assign(UUID builder,TowerId tower,UUID section,CellKey cell,long ttl){
        checkThread();Objects.requireNonNull(builder);Objects.requireNonNull(tower);if(ttl<1)throw new IllegalArgumentException("lease TTL");
        if(!guard.permits(builder,section,cell))return Optional.empty();
        long now=clock.getAsLong();var task=plans.task(section,cell).orElse(null);
        if(task==null||task.state()!=BuildPlanRegistry.State.PENDING||!task.tower().equals(tower))return Optional.empty();
        var own=builders.get(builder);if(own!=null&&!current(own,now)){release(own);own=null;}
        if(own!=null)return own.cell().equals(cell)&&own.section().equals(section)?Optional.of(own):Optional.empty();
        var other=cells.get(cell);if(other!=null&&!current(other,now)){release(other);other=null;}
        if(other!=null)return Optional.empty();
        generation=Math.addExact(generation,1);var token=new Token(session,generation,builder,tower,section,cell,Math.addExact(now,ttl));
        builders.put(builder,token);cells.put(cell,token);deadlines.add(token);return Optional.of(token);
    }
    /** A selector cannot borrow another controller's existing mandate, even for the same cell. */
    public Optional<Token> assignFresh(UUID builder,TowerId tower,UUID section,CellKey cell,long ttl){
        checkThread();var own=builders.get(builder);if(own!=null&&valid(own))return Optional.empty();
        return assign(builder,tower,section,cell,ttl);
    }
    public boolean valid(Token token){checkThread();return token.equals(builders.get(token.builder()))&&token.equals(cells.get(token.cell()))&&current(token,clock.getAsLong())&&guard.permits(token.builder(),token.section(),token.cell());}
    private boolean current(Token token,long now){return now<token.expires()&&plans.task(token.section(),token.cell()).filter(t->t.state()==BuildPlanRegistry.State.PENDING&&t.tower().equals(token.tower())).isPresent();}
    public boolean release(Token token){checkThread();boolean removed=builders.remove(token.builder(),token);cells.remove(token.cell(),token);if(removed)deadlines.remove(token);return removed;}
    /** Bounded owner-tick cleanup of future assignment tokens, not physical support/body clearance. */
    public int pruneExpired(int budget){checkThread();if(budget<1||budget>128)throw new IllegalArgumentException("cleanup budget");long now=clock.getAsLong();int count=0;
        while(count<budget&&!deadlines.isEmpty()&&deadlines.first().expires()<=now){release(deadlines.first());count++;}return count;
    }
}
