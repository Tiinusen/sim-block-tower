package com.simblocktower.foundation.navigation;

import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.tower.TowerRegistry;
import com.simblocktower.foundation.tower.FloorRegistry;
import java.util.*;
import java.util.stream.Stream;

/** Registered transport topology, not a Minecraft terrain pathfinder. Only commissioned connections may be enabled. */
public final class RouteNetwork {
    public enum NodeKind { INTERIOR, ENTRANCE }
    public enum Mode { WALK, STAIRS, ESCALATOR, SKYBRIDGE, OUTDOOR, LIFT }
    public record Node(UUID id,TowerId tower,CellKey anchor,NodeKind kind) {
        public Node { Objects.requireNonNull(id);Objects.requireNonNull(tower);Objects.requireNonNull(anchor);Objects.requireNonNull(kind); }
    }
    public record Edge(UUID id,UUID from,UUID to,Mode mode,long duration,long revision,boolean enabled) {
        public Edge {
            Objects.requireNonNull(id);Objects.requireNonNull(from);Objects.requireNonNull(to);Objects.requireNonNull(mode);
            if(from.equals(to)||duration<1||revision<1)throw new IllegalArgumentException("invalid route edge");
        }
    }
    public record Leg(UUID edge,long revision) {
        public Leg {Objects.requireNonNull(edge);if(revision<1)throw new IllegalArgumentException("edge revision");}
    }
    private final JournalEngine journal;
    private final TowerRegistry towers;
    private final FloorRegistry floors;
    private final Map<UUID,Node> nodes=new HashMap<>();
    private final Map<UUID,Edge> edges=new HashMap<>();
    private final Map<UUID,NavigableSet<UUID>> outgoing=new HashMap<>();
    public RouteNetwork(JournalEngine journal,TowerRegistry towers,FloorRegistry floors){
        this.journal=journal;this.towers=towers;this.floors=floors;
        journal.registerModule(new CheckpointModule("route-network-v1",Map.of("route.node.v1",this::installNode,"route.edge.v1",this::installEdge,"route.edge.change.v1",this::changeEdge),
                Map.of("snapshot.route.node.v1",this::installNode,"snapshot.route.edge.v1",this::installEdge),this::snapshot));
    }
    public Optional<Node> node(UUID id){journal.requireHealthy();return Optional.ofNullable(nodes.get(id));}
    public Optional<Edge> edge(UUID id){journal.requireHealthy();return Optional.ofNullable(edges.get(id));}
    public Optional<Node> nodeForFrame(UUID id){journal.requireFrameValidation();return Optional.ofNullable(nodes.get(id));}
    public Optional<Edge> edgeForFrame(UUID id){journal.requireFrameValidation();return Optional.ofNullable(edges.get(id));}
    public Optional<Edge> current(Leg leg){return edge(leg.edge()).filter(e->e.enabled()&&e.revision()==leg.revision());}
    /** Called by future actual commissioning owner, never a client-supplied geometry claim. */
    public Transition<Boolean> planNode(Node node){
        journal.requirePlanning();validateNode(node);var old=nodes.get(node.id());
        if(old!=null){if(!old.equals(node))throw new IllegalArgumentException("node identity reuse");return Transition.done(false);}
        return Transition.of(true,nodeEvent("route.node.v1",node));
    }
    public Transition<Boolean> planEdge(Edge edge){
        journal.requirePlanning();validateEdge(edge);var old=edges.get(edge.id());
        if(old!=null){if(!old.equals(edge))throw new IllegalArgumentException("edge identity reuse");return Transition.done(false);}
        if(edge.revision()!=1)throw new IllegalArgumentException("initial edge revision");
        return Transition.of(true,edgeEvent("route.edge.v1",edge));
    }
    public Transition<Boolean> planChange(UUID id,long expectedRevision,long duration,boolean enabled){
        journal.requirePlanning();var old=requiredEdge(id);
        if(old.revision()!=expectedRevision)throw new IllegalArgumentException("stale topology revision");
        if(old.duration()==duration&&old.enabled()==enabled)return Transition.done(false);
        var next=new Edge(id,old.from(),old.to(),old.mode(),duration,Math.addExact(old.revision(),1),enabled);
        return Transition.of(true,edgeEvent("route.edge.change.v1",next));
    }
    public List<Edge> outgoing(UUID node,int limit){
        journal.requireHealthy();if(limit<1||limit>4096)throw new IllegalArgumentException("adjacency budget");
        var ids=outgoing.getOrDefault(node,Collections.emptyNavigableSet());
        if(ids.size()>limit)throw new RoutePlanner.BudgetExceeded();
        return ids.stream().map(edges::get).toList();
    }
    public void validateRestored(){journal.requireHealthy();nodes.values().forEach(this::validateNode);edges.values().forEach(this::validateEdge);}
    private void validateNode(Node n){
        var core=towers.core(n.tower().value()).orElseThrow(()->new IllegalArgumentException("unknown tower"));
        if(towers.status(core.id())!=TowerRegistry.CoreStatus.ACTIVE||!core.placement().origin().dimension().equals(n.anchor().dimension()))throw new IllegalArgumentException("inactive/wrong dimension");
        if(!floors.containsHeight(n.tower(),n.anchor().y())||towers.ownerAt(n.anchor()).filter(n.tower()::equals).isEmpty())throw new IllegalArgumentException("route node outside own estate");
    }
    private Node requiredNode(UUID id){return Optional.ofNullable(nodes.get(id)).orElseThrow(()->new IllegalArgumentException("unknown route node"));}
    private Edge requiredEdge(UUID id){return Optional.ofNullable(edges.get(id)).orElseThrow(()->new IllegalArgumentException("unknown route edge"));}
    private void validateEdge(Edge e){
        Node a=requiredNode(e.from()),b=requiredNode(e.to());
        if(!a.anchor().dimension().equals(b.anchor().dimension()))throw new IllegalArgumentException("cross-dimension connection not supported");
        if(e.mode()==Mode.OUTDOOR){if(a.tower().equals(b.tower())||a.kind()!=NodeKind.ENTRANCE||b.kind()!=NodeKind.ENTRANCE)throw new IllegalArgumentException("outdoor requires distinct tower entrances");}
        else if(!a.tower().equals(b.tower()))throw new IllegalArgumentException("inter-tower route must use entrances");
    }
    private void installNode(Event e){var f=e.fields();var n=new Node(uuid(f,0),new TowerId(uuid(f,1)),new CellKey(f.get(2),Integer.parseInt(f.get(3)),Integer.parseInt(f.get(4)),Integer.parseInt(f.get(5))),NodeKind.valueOf(f.get(6)));if(nodes.putIfAbsent(n.id(),n)!=null)throw new IllegalStateException("duplicate route node");}
    private void installEdge(Event e){var edge=decodeEdge(e);validateEdge(edge);if(edges.putIfAbsent(edge.id(),edge)!=null)throw new IllegalStateException("duplicate route edge");outgoing.computeIfAbsent(edge.from(),k->new TreeSet<>()).add(edge.id());}
    private void changeEdge(Event e){var n=decodeEdge(e);var old=requiredEdge(n.id());if(!old.from().equals(n.from())||!old.to().equals(n.to())||old.mode()!=n.mode()||n.revision()!=Math.addExact(old.revision(),1))throw new IllegalStateException("invalid edge update");edges.put(n.id(),n);}
    private static UUID uuid(List<String> f,int i){return UUID.fromString(f.get(i));}
    private static Edge decodeEdge(Event e){var f=e.fields();return new Edge(uuid(f,0),uuid(f,1),uuid(f,2),Mode.valueOf(f.get(3)),Long.parseLong(f.get(4)),Long.parseLong(f.get(5)),Boolean.parseBoolean(f.get(6)));}
    private static Event nodeEvent(String kind,Node n){var c=n.anchor();return Event.of(kind,n.id(),n.tower().value(),c.dimension(),c.x(),c.y(),c.z(),n.kind());}
    private static Event edgeEvent(String kind,Edge e){return Event.of(kind,e.id(),e.from(),e.to(),e.mode(),e.duration(),e.revision(),e.enabled());}
    private Stream<Event> snapshot(){return Stream.concat(nodes.values().stream().map(n->nodeEvent("snapshot.route.node.v1",n)),edges.values().stream().map(e->edgeEvent("snapshot.route.edge.v1",e)));}
}
