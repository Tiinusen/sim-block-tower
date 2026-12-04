package com.simblocktower.foundation.lift;

import com.simblocktower.foundation.core.Ids.CellKey;
import java.util.*;
import static com.simblocktower.foundation.lift.LiftTypes.*;
import static com.simblocktower.foundation.lift.ShaftSpaceIndex.*;

/** Derived physical geometry of a committed fleet layout. No second car position, scheduler,
 * mutation permission or durable state. The adapter must observe the actual starting pose. */
public final class CabinGeometry {
    private CabinGeometry(){}
    public record Pose(int feetY,int offset){public Pose{if(offset<0||offset>8)throw new IllegalArgumentException("lane offset");}}
    public record Palette(String deck,String roof,String ends){
        public Palette{for(String p:List.of(deck,roof,ends))if(p.isBlank()||p.equals("air"))throw new IllegalArgumentException("solid cabin palette");}
    }
    public record Shape(Pose pose,boolean open,Map<CellKey,String> cells,Box volume,Box interior){public Shape{cells=Map.copyOf(cells);}}
    public record Step(Shape before,Shape after,Map<CellKey,String> expected,Map<CellKey,String> target){
        public Step{expected=Map.copyOf(expected);target=Map.copyOf(target);}
    }
    public static boolean matches(Service service,Layout layout){
        int width=switch(service.profile()){case SERVICE->3;case STANDARD->4;case EXPRESS->5;};
        return layout.verticalReference()==VerticalReference.STANDING_FEET&&layout.width()==width&&layout.height()==5;
    }
    /** v41/v52: fixed side walls outside the moving width, solid deck/roof, glass ends,
     * front end open only in DOCK. Standing Y is one block above actual deck. */
    public static Shape shape(Service s,Layout l,Pose p,boolean open,Palette material){
        if(!matches(s,l)||open&&p.offset()!=8||p.feetY()<s.stations().getFirst().height()||p.feetY()>s.stations().getLast().height())throw new IllegalArgumentException("physical pose/layout");
        int deck=Math.subtractExact(p.feetY(),1);var cells=new LinkedHashMap<CellKey,String>();
        for(int x=1;x<l.width()-1;x++)for(int dy=0;dy<5;dy++)for(int z=0;z<4;z++){
            String value=dy==0?material.deck():dy==4?material.roof():z==0||z==3&&!open?material.ends():"air";
            cells.put(l.cell(x,Math.addExact(deck,dy),p.offset()+z),value);
        }
        // Deep boarding envelope excludes both end columns (including the open door lip).
        var a=l.cell(1,p.feetY(),p.offset()+1);var b=l.cell(l.width()-2,p.feetY()+2,p.offset()+2);
        var interior=new Box(l.dimension(),Math.min(a.x(),b.x()),p.feetY(),Math.min(a.z(),b.z()),1L+Math.max(a.x(),b.x()),(long)p.feetY()+3,1L+Math.max(a.z(),b.z()));
        var a0=l.cell(1,deck,p.offset());var b0=l.cell(l.width()-2,deck+4,p.offset()+3);
        var volume=new Box(l.dimension(),Math.min(a0.x(),b0.x()),deck,Math.min(a0.z(),b0.z()),1L+Math.max(a0.x(),b0.x()),(long)deck+5,1L+Math.max(a0.z(),b0.z()));
        return new Shape(p,open,cells,volume,interior);
    }
    /** Physical foot cells at a dock. Deep cells first (v52); the lip is transit,
     * never a boarding receipt. These are geometric candidates, not rated capacity. */
    public static List<CellKey> dockFeet(Service s,Layout l,UUID station,boolean deepOnly){
        if(!matches(s,l))throw new IllegalArgumentException("dock layout");int y=s.station(station).height();var cells=new ArrayList<CellKey>();
        for(int z=9;z<=(deepOnly?10:11);z++)for(int x=1;x<l.width()-1;x++)cells.add(l.cell(x,y,z));return List.copyOf(cells);
    }
    /** Same-column station-side approach from v52: two cells past the door for
     * boarding, three for clearing the whole door before lateral egress. */
    public static CellKey doorApproach(Layout l,CellKey reference,boolean exiting){
        int across=switch(l.axis()){case Z_POS,Z_NEG->reference.x()-l.x();case X_POS,X_NEG->reference.z()-l.z();};
        if(across<1||across>=l.width()-1)throw new IllegalArgumentException("door column");
        return l.localCell(across,reference.y(),exiting?15:14);
    }
    /** One block of the already committed DOCK -> direction lane -> Y -> DOCK trip.
     * No inference of physical pose from time and no direct UP<->DOWN crossing. */
    public static Optional<Pose> next(Service service,Car car,Pose actual){
        if(!service.id().equals(car.service())||car.phase()!=Phase.MOVING)return Optional.empty();
        int from=service.station(car.station()).height(),to=service.station(car.target()).height();
        int sign=Integer.compare(to,from);if(sign==0)return Optional.empty();
        int lane=sign>0?0:4;int y=actual.feetY(),z=actual.offset();
        if(z<lane||z>8||y<Math.min(from,to)||y>Math.max(from,to))return Optional.empty();
        if(y==from&&z>lane)return Optional.of(new Pose(y,z-1));
        if(z==lane&&y!=to)return Optional.of(new Pose(y+sign,z));
        if(y==to&&z<8)return Optional.of(new Pose(y,z+1));
        return Optional.empty();
    }
    /** The previous actual microstep is required for every pose except the committed source dock. */
    public static Optional<Pose> previous(Service service,Car car,Pose actual){
        if(next(service,car,actual).isEmpty())return Optional.empty();
        int from=service.station(car.station()).height(),to=service.station(car.target()).height(),sign=Integer.compare(to,from),lane=sign>0?0:4;
        int y=actual.feetY(),z=actual.offset();
        if(y==from)return z==8?Optional.empty():Optional.of(new Pose(y,z+1));
        if(z==lane)return Optional.of(new Pose(y-sign,z));
        return Optional.of(new Pose(y,z-1));
    }
    /** Stable operation identity, independent of boot and observation epoch. */
    public static com.simblocktower.foundation.core.Ids.OperationId stepId(UUID car,long revision,Pose from){
        return new com.simblocktower.foundation.core.Ids.OperationId(UUID.nameUUIDFromBytes(("cabin-step-v1:"+car+":"+revision+":"+from.feetY()+":"+from.offset()).getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    }
    public static String command(Pose from,Palette palette){return from.feetY()+":"+from.offset()+":"+palette.deck()+":"+palette.roof()+":"+palette.ends();}
    public static final String DOCK_LIFECYCLE="dock-lifecycle-v1";
    /** Stable original identity: the existing car and committed lifecycle revision. */
    public static com.simblocktower.foundation.core.Ids.OperationId lifecycleId(Action a){
        return new com.simblocktower.foundation.core.Ids.OperationId(UUID.nameUUIDFromBytes((DOCK_LIFECYCLE+":"+a.car()+":"+a.revision()).getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    }
    public static String lifecycleCommand(Palette p){return DOCK_LIFECYCLE+":"+p.deck()+":"+p.roof()+":"+p.ends();}
    public static Map<CellKey,String> dockCells(Service s,Layout l,UUID station,Palette p,boolean materialized){
        var shape=shape(s,l,new Pose(s.station(station).height(),8),true,p);
        if(materialized)return shape.cells();
        var empty=new LinkedHashMap<CellKey,String>();shape.cells().keySet().forEach(k->empty.put(k,"air"));return Map.copyOf(empty);
    }
    /** All affected cells, including AIR, must match. Overlap is represented once and only
     * cells whose values change are eventual write candidates. No implicit clearance/write. */
    public static Optional<Step> step(Service service,Layout layout,Car car,Pose actual,Palette material){
        return next(service,car,actual).map(next->{
            var before=shape(service,layout,actual,actual.offset()==8,material);var after=shape(service,layout,next,next.offset()==8,material);
            var keys=new LinkedHashSet<>(before.cells().keySet());keys.addAll(after.cells().keySet());
            var expected=new LinkedHashMap<CellKey,String>();var target=new LinkedHashMap<CellKey,String>();
            for(var key:keys){expected.put(key,before.cells().getOrDefault(key,"air"));target.put(key,after.cells().getOrDefault(key,"air"));}
            return new Step(before,after,expected,target);
        });
    }
}
