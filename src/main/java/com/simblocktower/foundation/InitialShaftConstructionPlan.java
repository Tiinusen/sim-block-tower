package com.simblocktower.foundation;

import com.simblocktower.foundation.construction.BuildPlanRegistry.*;
import static com.simblocktower.foundation.construction.BuildPlanRegistry.MAX_SECTION_CELLS;
import com.simblocktower.foundation.construction.InitialDoorPlacement;
import com.simblocktower.foundation.core.Ids.CellKey;
import com.simblocktower.foundation.lift.InitialShaftGeometry;
import com.simblocktower.foundation.lift.InitialShaftGeometry.Proposal;
import com.simblocktower.foundation.lift.StationDoor;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Deterministic initial construction sections for the same reviewed geometry used by
 * the first-shaft readback. No direct writes, new owner, registration or positive proof. */
public final class InitialShaftConstructionPlan {
    private InitialShaftConstructionPlan(){}
    private static final Comparator<CellKey> ORDER=Comparator.comparing(CellKey::dimension).thenComparingInt(CellKey::y).thenComparingInt(CellKey::x).thenComparingInt(CellKey::z);
    public record Plan(InitialShaftGeometry.Plan geometry,List<Section> sections){
        public Plan{sections=List.copyOf(sections);}
    }
    public static Plan derive(Proposal p){
        var geometry=InitialShaftGeometry.derive(p);var moving=new HashSet<>(geometry.exclusive());var fixed=new HashSet<>(geometry.cells());fixed.removeAll(moving);
        var doors=doorSections(geometry,moving);var sections=new ArrayList<>(split(geometry,fixed,Kind.TRANSIT,"fixed"));
        var mutable=split(geometry,moving,Kind.SHAFT,"moving");
        if(mutable.size()+doors.size()>128)throw new IllegalArgumentException("initial shaft handover section budget");
        sections.addAll(mutable);sections.addAll(doors);return new Plan(geometry,sections);
    }
    private static List<Section> doorSections(InitialShaftGeometry.Plan geometry,Set<CellKey> remainder){
        var p=geometry.proposal();var result=new ArrayList<Section>();
        for(var station:p.service().stations()){
            var door=StationDoor.shape(p.service(),p.layout(),station.node(),false);
            for(var support:door.supports().stream().sorted(ORDER).toList()){
                var lower=above(support,1);var upper=above(support,2);
                if(!geometry.supports().contains(support)||!Objects.equals(door.leaves().get(lower),geometry.exact().get(lower))||!Objects.equals(door.leaves().get(upper),geometry.exact().get(upper)))throw new IllegalArgumentException("overlapping initial door geometry");
                var section=InitialDoorPlacement.section(id(p,"door",result.size()),p.service().tower(),lower,door.leaves().get(lower),door.leaves().get(upper),"stone");
                for(var spec:section.specs())if(!remainder.remove(spec.cell()))throw new IllegalArgumentException("duplicate initial door scope");
                result.add(section);
            }
        }
        return List.copyOf(result);
    }
    private static CellKey above(CellKey c,int delta){return new CellKey(c.dimension(),c.x(),Math.addExact(c.y(),delta),c.z());}
    private static List<Section> split(InitialShaftGeometry.Plan geometry,Set<CellKey> cells,Kind kind,String role){
        var ordered=cells.stream().sorted(ORDER).toList();var result=new ArrayList<Section>();
        for(int i=0;i<ordered.size();i+=MAX_SECTION_CELLS){
            var specs=ordered.subList(i,Math.min(i+MAX_SECTION_CELLS,ordered.size())).stream().map(c->new Spec(c,geometry.exact().get(c),List.of())).toList();
            result.add(new Section(id(geometry.proposal(),role,result.size()),geometry.proposal().service().tower(),kind,Policy.STRICT,specs));
        }
        return List.copyOf(result);
    }
    private static UUID id(Proposal p,String role,int index){return UUID.nameUUIDFromBytes(("initial-shaft-construction-v1:"+p.service().id()+":"+role+":"+index).getBytes(StandardCharsets.UTF_8));}
}
