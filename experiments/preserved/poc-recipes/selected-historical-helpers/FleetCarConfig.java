package com.simblocktower.core;
import java.util.*;
/** Per-owned-car configuration. Empty explicit stops means default ALL built
 * stops; a customized set always has at least one. Config does not mutate a
 * passenger already assigned to a running batch. */
public final class FleetCarConfig {
    public enum Direction { BOTH, UP, DOWN }
    public Direction direction=Direction.BOTH;
    public Integer home;
    public final SortedSet<Integer> allowed=new TreeSet<>();
    public SortedSet<Integer> stops(Collection<Integer> built){
        TreeSet<Integer> r=new TreeSet<>(built);if(!allowed.isEmpty())r.retainAll(allowed);return r;
    }
    public int home(Collection<Integer> built){SortedSet<Integer>s=stops(built);if(s.isEmpty())throw new IllegalStateException("No permitted built stops");return home!=null&&s.contains(home)?home:s.first();}
    public boolean serves(int from,int to,Collection<Integer> built){
        var s=stops(built);return from!=to&&s.contains(from)&&s.contains(to)&&(direction==Direction.BOTH||direction==Direction.UP&&to>from||direction==Direction.DOWN&&to<from);
    }
    public void toggle(int floor,Collection<Integer> built){
        if(!built.contains(floor))throw new IllegalArgumentException("No built stop");
        var s=stops(built);if(s.contains(floor)){if(s.size()==1||floor==home(built))throw new IllegalStateException("Keep at least one stop and your home floor");s.remove(floor);}else s.add(floor);
        allowed.clear();allowed.addAll(s);
    }
    public void setHome(int floor,Collection<Integer> built){if(!stops(built).contains(floor))throw new IllegalArgumentException("Home must be an allowed built stop");home=floor;}
}
