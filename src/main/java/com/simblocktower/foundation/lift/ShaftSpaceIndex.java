package com.simblocktower.foundation.lift;

import com.simblocktower.foundation.core.Ids.CellKey;
import com.simblocktower.foundation.journal.Event;
import java.util.*;
import java.util.stream.Stream;
import static com.simblocktower.foundation.lift.LiftTypes.*;

/** Absolute, half-open block volumes. Whole travel sweep is conservatively retained until arrival proof.
 * No body, collision or chunk observation is inferred from this logical reservation. */
public final class ShaftSpaceIndex {
    public enum Axis { Z_POS,Z_NEG,X_POS,X_NEG }
    /** Old reservations retain their exact replay semantics; physical docks use standing feet. */
    public enum VerticalReference { LEGACY_BOTTOM, STANDING_FEET }
    public record Box(String dimension,long minX,long minY,long minZ,long maxX,long maxY,long maxZ){
        public Box{com.simblocktower.foundation.core.Ids.text(dimension);if(minX>=maxX||minY>=maxY||minZ>=maxZ)throw new IllegalArgumentException("empty shaft volume");}
        public boolean contains(CellKey c){return dimension.equals(c.dimension())&&c.x()>=minX&&c.x()<maxX&&c.y()>=minY&&c.y()<maxY&&c.z()>=minZ&&c.z()<maxZ;}
        public boolean contains(Box b){return dimension.equals(b.dimension)&&minX<=b.minX&&minY<=b.minY&&minZ<=b.minZ&&maxX>=b.maxX&&maxY>=b.maxY&&maxZ>=b.maxZ;}
        public boolean overlaps(Box b){return dimension.equals(b.dimension)&&minX<b.maxX&&b.minX<maxX&&minY<b.maxY&&b.minY<maxY&&minZ<b.maxZ&&b.minZ<maxZ;}
    }
    /** The trusted commission producer supplies the actual outer width/height, not a room-size assumption.
     * Local lane offsets UP=0, DOWN=4, DOCK=8; the 12-block three-lane span is from D1. */
    public record Layout(String dimension,int x,int z,Axis axis,int width,int height,VerticalReference verticalReference){
        public Layout(String dimension,int x,int z,Axis axis,int width,int height){this(dimension,x,z,axis,width,height,VerticalReference.LEGACY_BOTTOM);}
        public Layout{com.simblocktower.foundation.core.Ids.text(dimension);Objects.requireNonNull(axis);Objects.requireNonNull(verticalReference);if(width<1||width>32||height<1||height>32)throw new IllegalArgumentException("layout bounds");}
        Box box(long loY,long hiY,int from,int to){
            long a=from,b=to;boolean reverse=axis==Axis.X_NEG||axis==Axis.Z_NEG;
            if(reverse){a=1L-to;b=1L-from;}
            return switch(axis){
                case Z_POS,Z_NEG->new Box(dimension,x,loY,z+a,(long)x+width,hiY,z+b);
                case X_POS,X_NEG->new Box(dimension,x+a,loY,z,x+b,hiY,(long)z+width);
            };
        }
        long bottom(int y){return (long)y-(verticalReference==VerticalReference.STANDING_FEET?1:0);}
        public Box dock(int y){long b=bottom(y);return box(b,b+height,8,12);}
        Box stationRow(int y){long b=bottom(y);return box(b,b+height,0,12);}
        public Box volume(Service s){return box(bottom(s.stations().getFirst().height()),bottom(s.stations().getLast().height())+height,0,12);}
        /** Local cross-lane width is measured from the first fixed wall, depth from UP0. */
        CellKey cell(int across,int y,int depth){
            if(depth<0||depth>=12)throw new IllegalArgumentException("shaft local depth");
            return localCell(across,y,depth);
        }
        CellKey doorCell(int across,int y){return localCell(across,y,12);}
        CellKey localCell(int across,int y,int depth){
            if(across<0||across>=width)throw new IllegalArgumentException("shaft local width");
            var b=box(y,(long)y+1,depth,depth+1);
            return switch(axis){case Z_POS,Z_NEG->new CellKey(dimension,Math.addExact(x,across),y,Math.toIntExact(b.minZ()));case X_POS,X_NEG->new CellKey(dimension,Math.toIntExact(b.minX()),y,Math.addExact(z,across));};
        }
        List<Box> envelope(Service s,Car c){
            if(c.phase()==Phase.DORMANT)return List.of();
            int from=s.station(c.station()).height();if(c.phase()!=Phase.MOVING)return List.of(dock(from));
            int to=s.station(c.target()).height(),lane=from<to?0:4;
            long a=bottom(from),b=bottom(to);return List.of(box(a,a+height,lane,12),box(Math.min(a,b),Math.max(a,b)+height,lane,lane+4),box(b,b+height,lane,12));
        }
    }
    private record Column(String dimension,long x,long z){}
    private record Registered(Layout layout,Box volume){}
    private final Map<UUID,Registered> layouts=new HashMap<>();
    private final Map<Column,Set<UUID>> columns=new HashMap<>();
    private static List<Column> columns(Box b){var keys=new ArrayList<Column>();for(long x=Math.floorDiv(b.minX,16);x<=Math.floorDiv(b.maxX-1,16);x++)for(long z=Math.floorDiv(b.minZ,16);z<=Math.floorDiv(b.maxZ-1,16);z++)keys.add(new Column(b.dimension,x,z));return keys;}
    boolean available(Service s,Layout l){
        if(layouts.containsKey(s.id()))return false;var b=l.volume(s);
        for(var col:columns(b))for(var id:columns.getOrDefault(col,Set.of()))if(layouts.get(id).volume.overlaps(b))return false;
        return true;
    }
    void install(Service s,Layout l){if(!available(s,l))throw new IllegalStateException("overlapping shaft layout");var b=l.volume(s);layouts.put(s.id(),new Registered(l,b));for(var col:columns(b))columns.computeIfAbsent(col,k->new HashSet<>()).add(s.id());}
    Optional<Layout> layout(UUID id){return Optional.ofNullable(layouts.get(id)).map(Registered::layout);}
    public Optional<UUID> shaftAt(CellKey c){var col=new Column(c.dimension(),Math.floorDiv(c.x(),16),Math.floorDiv(c.z(),16));return columns.getOrDefault(col,Set.of()).stream().filter(id->layouts.get(id).volume.contains(c)).findFirst();}
    public List<Box> envelope(Service s,Car c){return layout(s.id()).map(l->l.envelope(s,c)).orElse(List.of());}
    boolean intersects(Service s,Car a,Car b){var other=envelope(s,b);return envelope(s,a).stream().anyMatch(x->other.stream().anyMatch(x::overlaps));}
    static Event event(String kind,UUID service,Layout l){return l.verticalReference()==VerticalReference.LEGACY_BOTTOM?Event.of(kind,service,l.dimension,l.x,l.z,l.axis,l.width,l.height):Event.of(kind,service,l.dimension,l.x,l.z,l.axis,l.width,l.height,l.verticalReference);}
    static Layout decode(Event e){var f=e.fields();return new Layout(f.get(1),Integer.parseInt(f.get(2)),Integer.parseInt(f.get(3)),Axis.valueOf(f.get(4)),Integer.parseInt(f.get(5)),Integer.parseInt(f.get(6)),f.size()>7?VerticalReference.valueOf(f.get(7)):VerticalReference.LEGACY_BOTTOM);}
    Stream<Event> snapshot(){return layouts.entrySet().stream().map(e->event("snapshot.lift.layout.v1",e.getKey(),e.getValue().layout));}
}
