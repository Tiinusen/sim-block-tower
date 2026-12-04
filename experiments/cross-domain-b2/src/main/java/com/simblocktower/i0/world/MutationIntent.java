package com.simblocktower.i0.world;
import com.simblocktower.i0.core.*;
/** Immutable desired effect. 'before' must match the claimed logical and real block. */
public record MutationIntent(OperationId id,TowerId tower,CellKey cell,
                             long expectedRevision,String before,String after) {
    public MutationIntent {
        if(id==null||tower==null||cell==null||expectedRevision<0||
           before==null||before.isBlank()||after==null||after.isBlank()||before.equals(after))
            throw new IllegalArgumentException("invalid cell mutation");
    }
}
