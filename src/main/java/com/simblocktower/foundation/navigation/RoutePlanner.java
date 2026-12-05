package com.simblocktower.foundation.navigation;

import java.util.*;
import com.simblocktower.foundation.navigation.RouteNetwork.*;

/** Deterministic, budgeted shortest route over registered links only. No terrain reads. */
public final class RoutePlanner {
    public static final int MAX_LEGS=64;
    public static final class BudgetExceeded extends IllegalArgumentException {public BudgetExceeded(){super("ROUTE_SEARCH_BUDGET");}}
    private record Candidate(UUID node,long cost) {}
    private final RouteNetwork network;
    public RoutePlanner(RouteNetwork network){this.network=network;}
    public Optional<List<Leg>> plan(UUID from,UUID to,Set<Mode> allowed,int edgeBudget){
        if(edgeBudget<1||edgeBudget>4096)throw new IllegalArgumentException("route budget");
        if(network.node(from).isEmpty()||network.node(to).isEmpty())throw new IllegalArgumentException("unknown route endpoint");
        var modes=Set.copyOf(allowed);
        var costs=new HashMap<UUID,Long>();var previous=new HashMap<UUID,Edge>();
        var queue=new PriorityQueue<Candidate>(Comparator.comparingLong(Candidate::cost).thenComparing(Candidate::node));
        costs.put(from,0L);queue.add(new Candidate(from,0));int remaining=edgeBudget;
        while(!queue.isEmpty()){
            var c=queue.remove();if(costs.get(c.node())!=c.cost())continue;
            if(c.node().equals(to))return Optional.of(reconstruct(from,to,previous));
            if(remaining==0)throw new BudgetExceeded();
            var outgoing=network.outgoing(c.node(),remaining);remaining-=outgoing.size();
            for(var e:outgoing){if(!e.enabled()||!modes.contains(e.mode()))continue;relax(c,e,costs,previous,queue);}
        }
        return Optional.empty();
    }
    private static void relax(Candidate c,Edge e,Map<UUID,Long> costs,Map<UUID,Edge> previous,PriorityQueue<Candidate> queue){
        long cost=Math.addExact(c.cost(),e.duration());
        Long old=costs.get(e.to());if(old!=null&&cost>=old)return;
        costs.put(e.to(),cost);previous.put(e.to(),e);queue.add(new Candidate(e.to(),cost));
    }
    private static List<Leg> reconstruct(UUID from,UUID to,Map<UUID,Edge> previous){
        var legs=new ArrayList<Leg>();UUID node=to;
        while(!node.equals(from)){if(legs.size()==MAX_LEGS)throw new BudgetExceeded();var e=previous.get(node);legs.add(new Leg(e.id(),e.revision()));node=e.from();}
        Collections.reverse(legs);return List.copyOf(legs);
    }
}
