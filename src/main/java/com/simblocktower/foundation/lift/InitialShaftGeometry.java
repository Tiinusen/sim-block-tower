package com.simblocktower.foundation.lift;

import com.simblocktower.foundation.core.Ids.CellKey;
import java.util.*;
import com.simblocktower.foundation.journal.Event;
import static com.simblocktower.foundation.lift.LiftTypes.*;
import static com.simblocktower.foundation.lift.ShaftSpaceIndex.*;

/** Exact first-car geometry, independent of an already registered Fleet service.
 * Does not build, claim, reserve, observe or prove a shaft. */
public final class InitialShaftGeometry {
    private InitialShaftGeometry(){}
    public record Proposal(Service service,Layout layout,UUID car,UUID station,CabinGeometry.Palette palette,boolean callControls){
        /** Retain old exact declarations and replay geometry. */
        public Proposal(Service service,Layout layout,UUID car,UUID station,CabinGeometry.Palette palette){this(service,layout,car,station,palette,false);}
        public Proposal{Objects.requireNonNull(service);Objects.requireNonNull(layout);Objects.requireNonNull(car);Objects.requireNonNull(station);Objects.requireNonNull(palette);}
    }
    public record Plan(Proposal proposal,Map<CellKey,String> exact,Set<CellKey> exclusive,Set<CellKey> supports,Box volume){
        public Plan{exact=Map.copyOf(exact);exclusive=Set.copyOf(exclusive);supports=Set.copyOf(supports);}
        public Set<CellKey> cells(){var keys=new HashSet<>(exact.keySet());keys.addAll(supports);return Set.copyOf(keys);}
    }
    public record Registration(Service service,Layout layout,Car car){}
    /** Decode only the existing exact three-event initial registration prefix. No new Fleet event. */
    public static Registration registrationPrefix(List<Event> events){
        if(events.size()<3||!events.get(0).kind().equals("lift.service.v1")||!events.get(1).kind().equals("lift.layout.v1")||!events.get(2).kind().equals("lift.car.create.v1"))throw new IllegalArgumentException("shaft transfer requires initial Fleet registration");
        var service=LiftCodec.decodeService(events.get(0));var layout=ShaftSpaceIndex.decode(events.get(1));var car=LiftCodec.decodeCar(events.get(2));
        if(!events.get(1).fields().getFirst().equals(service.id().toString())||!car.equals(new Car(car.id(),service.id(),car.station(),null,Direction.NONE,Phase.IDLE,1,0)))throw new IllegalArgumentException("shaft transfer Fleet identity");
        service.station(car.station());return new Registration(service,layout,car);
    }
    /** Exclusive cell partition does not depend on initial car palette or station. */
    public static Set<CellKey> exclusive(Service service,Layout layout){
        return derive(new Proposal(service,layout,service.id(),service.stations().getFirst().node(),new CabinGeometry.Palette("iron","iron","glass"))).exclusive();
    }
    /** Historical construction targets must describe the initial car, not just its scope.
     * Infer the three palette roles from the canonical dock geometry; no extra owner or profile. */
    public static boolean initialTargetsMatch(Registration r,Map<CellKey,String> targets){
        var l=r.layout();int y=r.service().station(r.car().station()).height();
        try{
            var palette=new CabinGeometry.Palette(targets.get(l.cell(1,y-1,8)),targets.get(l.cell(1,y+3,8)),targets.get(l.cell(1,y,8)));
            var plan=derive(new Proposal(r.service(),l,r.car().id(),r.car().station(),palette));
            return targets.keySet().equals(plan.exclusive())&&targets.entrySet().stream().allMatch(e->plan.supports().contains(e.getKey())?StationDoor.support(e.getValue()):Objects.equals(plan.exact().get(e.getKey()),e.getValue()));
        }catch(NullPointerException|IllegalArgumentException|ArithmeticException e){return false;}
    }
    /** Bounded first loaded slice only: full three-lane span, stone side walls,
     * one docked car, all other moving cells AIR, closed stone frontage
     * except at the declared closed doors and their supports.
     * Door supports are read from their existing owned material, not invented.
     * A 512-block observation-height ceiling is a commissioning budget, not balance policy. */
    public static Plan derive(Proposal p){
        var s=p.service();var l=p.layout();var v=l.volume(s);
        if(!CabinGeometry.matches(s,l)||v.maxY()-v.minY()>512||!Set.of("stone","iron","glass","obsidian").containsAll(List.of(p.palette().deck(),p.palette().roof(),p.palette().ends())))throw new IllegalArgumentException("unsupported initial shaft geometry");
        var cabin=CabinGeometry.shape(s,l,new CabinGeometry.Pose(s.station(p.station()).height(),8),true,p.palette());
        var exact=new HashMap<CellKey,String>();var exclusive=new HashSet<CellKey>();var supports=new HashSet<CellKey>();
        for(long y=v.minY();y<v.maxY();y++)for(int x=0;x<l.width();x++)for(int z=0;z<12;z++){
            var cell=l.cell(x,Math.toIntExact(y),z);
            if(x==0||x==l.width()-1)exact.put(cell,"stone");
            else {exclusive.add(cell);exact.put(cell,cabin.cells().getOrDefault(cell,"air"));}
        }
        for(long y=v.minY();y<v.maxY();y++)for(int x=0;x<l.width();x++)exact.put(l.localCell(x,Math.toIntExact(y),12),"stone");
        for(var station:s.stations()){
            var door=StationDoor.shape(s,l,station.node(),false);
            exact.putAll(door.leaves());exclusive.addAll(door.leaves().keySet());supports.addAll(door.supports());exclusive.addAll(door.supports());
            door.supports().forEach(exact::remove);
            if(p.callControls()){
                var button=StationCallButton.at(s,l,station.node());
                if(!"stone".equals(exact.replace(button.cell(),button.target())))throw new IllegalArgumentException("call control not in fixed frontage");
            }
        }
        return new Plan(p,exact,exclusive,supports,v);
    }
}
