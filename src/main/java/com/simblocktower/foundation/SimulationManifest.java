package com.simblocktower.foundation;

import com.simblocktower.foundation.journal.JournalEngine;
import java.util.List;

/** Frozen, reviewed module order and explicitly supported predecessor manifests.
 * Never derive allowed historical prefixes from the runtime registration order. */
final class SimulationManifest {
    private SimulationManifest(){}
    static final List<String> CURRENT=List.of(
        "effect-outbox", "effect-inbox", "scheduler", "occurrences",
        "physical-fences", "world-cells", "tower-registry-v1", "save-identity-v1",
        "treasury-record-v1", "land-purchases-v1", "calendar-timeline-v1", "floor-registry-v1",
        "land-preparation-v1", "build-plan-v1", "scaffold-support-v1", "route-network-v1",
        "person-registry-v1", "trip-coordinator-v1", "person-schedule-v1", "lift-health-v1",
        "lift-fleet-v1", "reception-book-v1", "office-book-v1", "manager-cash-v1",
        "treasury-access-v1", "service-book-v1", "service-visits-v1", "hotel-book-v1",
        "housing-ledger-v1", "condo-book-v1", "maintenance-budget-v1", "repair-book-v1",
        "security-incidents-v1", "security-hazards-v1", "security-search-v1", "progression-v1",
        "worksite-book-v1", "crew-orders-v1", "logical-build-v1", "room-commissioning-v1",
        "build-payments-v1", "applicant-arrivals-v1", "service-demand-v1", "waste-book-v1", "arrival-sources-v1", "room-inputs-v1");
    private static final List<Integer> REVIEWED_PREFIXES=List.of(6, 8, 11, 15, 19, 21, 25, 28, 30, 33, 36, 37, 40, 41, 43, 44, 45);
    static void configure(JournalEngine journal){
        journal.requireModuleManifest(CURRENT);
        for(int length:REVIEWED_PREFIXES)journal.allowEmptyExtension(CURRENT.subList(0,length));
    }
}
