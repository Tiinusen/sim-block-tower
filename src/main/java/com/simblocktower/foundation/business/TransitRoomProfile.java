package com.simblocktower.foundation.business;

import com.simblocktower.foundation.construction.BuildPlanRegistry;
import com.simblocktower.foundation.core.Ids.CellKey;
import com.simblocktower.foundation.navigation.RouteNetwork;
import java.util.*;
import java.util.function.BiPredicate;

/** First supported circulation profile: exact static same-owner support and clearance.
 * No business registration, physical witness, mutation or movement authority. */
final class TransitRoomProfile {
    private TransitRoomProfile(){}
    static boolean current(RoomCommissioning.Intent i,RoomVolumeReadback.Profile p,BuildPlanRegistry builds){
        return valid(i,p,(c,target)->builds.claimAt(c).filter(t->t.tower().equals(i.tower())&&t.spec().target().equals(target)&&builds.verifiedTaskOwnershipCurrent(t)).isPresent());
    }
    static boolean forFrame(RoomCommissioning.Intent i,RoomVolumeReadback.Profile p,BuildPlanRegistry builds){
        return valid(i,p,(c,target)->builds.verifiedClaimForFrame(c,i.tower(),target));
    }
    private static boolean valid(RoomCommissioning.Intent i,RoomVolumeReadback.Profile p,BiPredicate<CellKey,String> verified){
        if(i.kind()!=RoomCommissioning.Kind.TRANSIT||!i.section().equals(p.section().id())||!i.tower().equals(p.section().tower())||p.section().kind()!=BuildPlanRegistry.Kind.TRANSIT||p.section().policy()!=BuildPlanRegistry.Policy.STRICT||!p.functionalStates().isEmpty())return false;
        if(!anchors(i,p))return false;
        var expected=new HashMap<>(p.external());p.section().specs().forEach(s->expected.put(s.cell(),s.target()));
        return p.walks().values().stream().flatMap(Collection::stream).allMatch(c->footprint(expected,c))&&expected.entrySet().stream().allMatch(e->verified.test(e.getKey(),e.getValue()));
    }
    private static boolean anchors(RoomCommissioning.Intent i,RoomVolumeReadback.Profile p){
        var used=new HashSet<UUID>();p.edges().forEach(e->{used.add(e.from());used.add(e.to());});
        var nodes=p.nodes().stream().map(RouteNetwork.Node::id).collect(java.util.stream.Collectors.toSet());return nodes.equals(Set.copyOf(i.nodes()))&&used.equals(nodes);
    }
    private static boolean footprint(Map<CellKey,String> e,CellKey c){
        var below=new CellKey(c.dimension(),c.x(),Math.addExact(c.y(),-1),c.z());var above=new CellKey(c.dimension(),c.x(),Math.addExact(c.y(),1),c.z());
        return "air".equals(e.get(c))&&"air".equals(e.get(above))&&("stone".equals(e.get(below))||"iron".equals(e.get(below)));
    }
}
