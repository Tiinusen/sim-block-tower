package com.simblocktower.foundation.world;

import com.simblocktower.foundation.core.Ids.CellKey;
import com.simblocktower.foundation.journal.JournalEngine;
import java.util.*;

/** Session-local reverse index of explicitly watched logical cell dependencies. No history,
 * no Minecraft access, no durable state, no physical proof. Changes are fed by the existing
 * committed cell/fence owners. Unrelated cells never invalidate a scope; ABA does. */
public final class CellInputWatch {
    private static final int MAX_SCOPE_CELLS=512,MAX_SCOPES=4096,MAX_REFERENCES=131072;
    private final JournalEngine journal;
    private final Map<CellKey,Set<Witness>> byCell=new HashMap<>();
    private int scopes,references;
    CellInputWatch(JournalEngine journal){this.journal=journal;}
    public final class Witness implements AutoCloseable {
        private final Set<CellKey> cells;private boolean changed,closed;
        private Witness(Set<CellKey> cells){this.cells=cells;}
        public boolean unchanged(){journal.requireHealthy();return !closed&&!changed;}
        @Override public void close(){journal.checkThread();if(closed)return;closed=true;scopes--;references-=cells.size();
            for(var c:cells){var set=byCell.get(c);set.remove(this);if(set.isEmpty())byCell.remove(c);}
        }
    }
    Witness open(Set<CellKey> requested){if(!journal.idle())throw new IllegalStateException("watch capture requires committed idle projection");var cells=Set.copyOf(requested);
        if(cells.isEmpty()||cells.size()>MAX_SCOPE_CELLS||scopes>=MAX_SCOPES||references>MAX_REFERENCES-cells.size())throw new IllegalStateException("logical dependency watch budget");
        var witness=new Witness(cells);for(var c:cells)byCell.computeIfAbsent(c,k->new HashSet<>()).add(witness);scopes++;references+=cells.size();return witness;
    }
    void changed(CellKey cell){journal.checkThread();var set=byCell.get(cell);if(set!=null)for(var witness:set)witness.changed=true;}
    public record Metrics(int scopes,int cellKeys,int references){}
    Metrics metrics(){journal.checkThread();return new Metrics(scopes,byCell.size(),references);}
}
