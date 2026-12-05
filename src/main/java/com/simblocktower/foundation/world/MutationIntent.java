package com.simblocktower.foundation.world;
import com.simblocktower.foundation.core.Ids.*;
import java.util.Objects;
import static com.simblocktower.foundation.core.Ids.text;
public record MutationIntent(OperationId id,TowerId tower,CellKey cell,long expectedRevision,String before,String after){
    public MutationIntent{Objects.requireNonNull(id);Objects.requireNonNull(tower);Objects.requireNonNull(cell);text(before);text(after);if(expectedRevision<0||before.equals(after))throw new IllegalArgumentException("intent");}
}
