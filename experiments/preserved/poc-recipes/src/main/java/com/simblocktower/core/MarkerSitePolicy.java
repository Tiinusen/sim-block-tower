package com.simblocktower.core;

import java.util.Objects;

/** A reusable physical marker has two distinct placement situations:
 * when placing a NEW marker in air, the destination must be vacant; when a
 * block has already been placed at the requested position, Minecraft has
 * legitimately filled its source cell.  Only relocation needs a fresh air
 * destination.  The same-world coordinates are value objects, not entities. */
public final class MarkerSitePolicy {
    private MarkerSitePolicy() {}
    @FunctionalInterface public interface Vacancy<P> {
        boolean isVacant(P position);
    }
    public static <P> boolean mayUse(P original,P destination,Vacancy<P> vacancy){
        Objects.requireNonNull(original);Objects.requireNonNull(destination);
        Objects.requireNonNull(vacancy);
        return original.equals(destination)||vacancy.isVacant(destination);
    }
}
