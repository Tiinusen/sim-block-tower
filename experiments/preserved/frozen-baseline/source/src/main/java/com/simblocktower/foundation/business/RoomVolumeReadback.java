package com.simblocktower.foundation.business;

import com.simblocktower.foundation.construction.BuildPlanRegistry;
import com.simblocktower.foundation.construction.LogicalBuildBook;
import com.simblocktower.foundation.core.Ids.CellKey;
import com.simblocktower.foundation.navigation.RouteNetwork;
import com.simblocktower.foundation.world.WorldCellsPort;
import com.simblocktower.foundation.world.CellInputWatch;
import com.simblocktower.foundation.world.WorldMutationGateway;
import java.util.*;

/** Current-only observation of an explicitly reviewed room profile and its declared dependencies.
 * Not a classifier, a certificate, a complete vanilla-ingress model or an authority to write.
 * Every call reads the actual volume anew. In particular, MATCH cannot be cached as an offscreen proof. */
public final class RoomVolumeReadback implements ReceptionBook.Qualification {
    public static final int MAX_OBSERVED_CELLS=512;
    private static final Comparator<CellKey> ORDER=Comparator.comparing(CellKey::dimension).thenComparingInt(CellKey::x).thenComparingInt(CellKey::y).thenComparingInt(CellKey::z);
    public enum Status { MATCH, WRONG_PROFILE, BUILD_PENDING, ROUTE_CHANGED, UNAVAILABLE, BLOCK_DATA_ONLY, FINGERPRINT_CHANGED, MANAGED_DEPENDENCY_UNSAFE, OBSERVATION_CHANGED }
    public record Result(Status status,CellKey cell){public boolean matches(){return status==Status.MATCH;}}
    /** A finite, reviewed set of coherent multi-cell functional states; never a mutation permit.
     * E.g. both door halves open or both closed, with all other properties exact. */
    public record StateGroup(List<Map<CellKey,String>> variants){
        public StateGroup{
            variants=variants.stream().map(Map::copyOf).toList();
            if(variants.size()<2||variants.size()>8||new HashSet<>(variants).size()!=variants.size())throw new IllegalArgumentException("functional variant count");
            var keys=variants.getFirst().keySet();
            if(keys.isEmpty()||keys.size()>8||variants.stream().anyMatch(v->!v.keySet().equals(keys)))throw new IllegalArgumentException("functional variant cell set");
            for(var variant:variants)variant.values().forEach(com.simblocktower.foundation.core.Ids::text);
        }
        public Set<CellKey> cells(){return variants.getFirst().keySet();}
        boolean allowsCell(CellKey key,String state){return variants.stream().anyMatch(v->v.get(key).equals(state));}
        boolean coherent(java.util.function.Function<CellKey,String> fingerprint){return variants.stream().anyMatch(v->v.entrySet().stream().allMatch(e->e.getValue().equals(fingerprint.apply(e.getKey()))));}
    }
    /** Section is the exact canonical plan; external dependencies are read-only, not claimed by this object.
     * Nodes/edges retain the reviewed revisions. The profile author must justify the declared dependency set. */
    public record Profile(String version,BuildPlanRegistry.Section section,Map<CellKey,String> external,List<RouteNetwork.Node> nodes,List<RouteNetwork.Edge> edges,Map<UUID,List<CellKey>> walks,List<StateGroup> functionalStates){
        public Profile(String version,BuildPlanRegistry.Section section,Map<CellKey,String> external,List<RouteNetwork.Node> nodes,List<RouteNetwork.Edge> edges,Map<UUID,List<CellKey>> walks){this(version,section,external,nodes,edges,walks,List.of());}
        public Profile{
            com.simblocktower.foundation.core.Ids.text(version);Objects.requireNonNull(section);
            external=Map.copyOf(external);nodes=List.copyOf(nodes);edges=List.copyOf(edges);
            var paths=new HashMap<UUID,List<CellKey>>();walks.forEach((id,path)->paths.put(id,List.copyOf(path)));walks=Map.copyOf(paths);
            if(external.isEmpty()||section.specs().size()+external.size()>MAX_OBSERVED_CELLS||nodes.isEmpty()||nodes.size()>32||edges.isEmpty()||edges.size()>64)throw new IllegalArgumentException("profile observation bound");
            validateCells(section,external);validateRoutes(section,nodes,edges,walks,external.keySet());
            functionalStates=List.copyOf(functionalStates);validateStates(section,external,functionalStates);
        }
        private static void validateStates(BuildPlanRegistry.Section section,Map<CellKey,String> external,List<StateGroup> groups){
            if(groups.size()>32)throw new IllegalArgumentException("functional group budget");
            var expected=new HashMap<>(external);section.specs().forEach(s->expected.put(s.cell(),s.target()));var used=new HashSet<CellKey>();
            for(var group:groups){
                var canonical=new HashMap<CellKey,String>();for(var cell:group.cells()){
                    if(!expected.containsKey(cell)||!used.add(cell))throw new IllegalArgumentException("unbound or overlapping functional group");
                    canonical.put(cell,expected.get(cell));
                }
                if(!group.variants().contains(canonical))throw new IllegalArgumentException("canonical state missing");
            }
        }
        private static void validateCells(BuildPlanRegistry.Section section,Map<CellKey,String> external){
            var dimension=section.specs().getFirst().cell().dimension();var own=new HashSet<CellKey>();
            for(var s:section.specs()){if(!dimension.equals(s.cell().dimension()))throw new IllegalArgumentException("cross-dimensional room profile");own.add(s.cell());}
            for(var e:external.entrySet()){com.simblocktower.foundation.core.Ids.text(e.getValue());if(!dimension.equals(e.getKey().dimension())||own.contains(e.getKey()))throw new IllegalArgumentException("external dependency overlaps or crosses dimension");}
        }
        private static void validateRoutes(BuildPlanRegistry.Section section,List<RouteNetwork.Node> nodes,List<RouteNetwork.Edge> edges,Map<UUID,List<CellKey>> walks,Set<CellKey> external){
            var anchors=new HashMap<UUID,CellKey>();for(var n:nodes)if(!n.tower().equals(section.tower())||anchors.putIfAbsent(n.id(),n.anchor())!=null)throw new IllegalArgumentException("foreign/duplicate route node");
            var declared=new HashSet<>(external);section.specs().forEach(s->declared.add(s.cell()));
            var ids=new HashSet<UUID>();for(var e:edges){validateWalk(e,anchors,walks.get(e.id()),declared);if(!ids.add(e.id()))throw new IllegalArgumentException("duplicate reviewed route");}
            if(!ids.equals(walks.keySet()))throw new IllegalArgumentException("unbound walk path");
        }
        private static void validateWalk(RouteNetwork.Edge edge,Map<UUID,CellKey> anchors,List<CellKey> path,Set<CellKey> declared){
            if(!edge.enabled()||edge.mode()!=RouteNetwork.Mode.WALK||path==null||path.size()<2||path.size()>64||!path.getFirst().equals(anchors.get(edge.from()))||!path.getLast().equals(anchors.get(edge.to())))throw new IllegalArgumentException("invalid reviewed walk");
            CellKey previous=null;for(var cell:path){requireFootprint(cell,declared);if(previous!=null&&!adjacent(previous,cell))throw new IllegalArgumentException("non-contiguous walk");previous=cell;}
        }
        private static void requireFootprint(CellKey foot,Set<CellKey> declared){
            if(!declared.contains(foot)||!declared.contains(offsetY(foot,1))||!declared.contains(offsetY(foot,-1)))throw new IllegalArgumentException("walk support/clearance observation omitted");
        }
        private static CellKey offsetY(CellKey c,int delta){return new CellKey(c.dimension(),c.x(),Math.addExact(c.y(),delta),c.z());}
        private static boolean adjacent(CellKey a,CellKey b){return a.dimension().equals(b.dimension())&&a.y()==b.y()&&Math.abs((long)a.x()-b.x())+Math.abs((long)a.z()-b.z())==1;}

    }
    private final Profile profile;
    private final BuildPlanRegistry builds;
    private final RouteNetwork routes;
    private final WorldMutationGateway gateway;
    private final WorldCellsPort world;
    private final NavigableMap<CellKey,String> expected;
    private final Map<CellKey,StateGroup> variants;
    private final String profileIdentity;
    public RoomVolumeReadback(Profile profile,BuildPlanRegistry builds,RouteNetwork routes,WorldMutationGateway gateway,WorldCellsPort world){
        this.profile=Objects.requireNonNull(profile);this.builds=Objects.requireNonNull(builds);this.routes=Objects.requireNonNull(routes);this.gateway=Objects.requireNonNull(gateway);this.world=Objects.requireNonNull(world);
        if(!builds.usesGateway(gateway))throw new IllegalArgumentException("room proof gateway mismatch");
        var cells=new TreeMap<CellKey,String>(ORDER);profile.section().specs().forEach(s->cells.put(s.cell(),s.target()));cells.putAll(profile.external());expected=Collections.unmodifiableNavigableMap(cells);
        var index=new HashMap<CellKey,StateGroup>();profile.functionalStates().forEach(g->g.cells().forEach(c->index.put(c,g)));variants=Map.copyOf(index);profileIdentity=RoomProfileDigest.of(profile);
    }
    /** Only the actual profile bound to the same coordinator may replace its strict *current* readback. */
    boolean boundTo(BuildPlanRegistry b,RouteNetwork r,WorldCellsPort w){return builds==b&&routes==r&&world==w;}
    boolean boundToLedger(BuildPlanRegistry b,RouteNetwork r,WorldMutationGateway g){return builds==b&&routes==r&&gateway==g;}
    public boolean boundToWorld(WorldCellsPort port){return world==port;}
    public String profileIdentity(){return profileIdentity;}
    public Profile profile(){return profile;}
    public Map<CellKey,String> expected(){return expected;}
    /** Deliberately different type from a current physical Result; no Qualification or
     * live Observation can be constructed by a successful detached structural comparison. */
    public record DetachedInspection(Status status,CellKey cell){}
    /** Pure structural inspection of a complete detached sample (e.g. native storage).
     * MATCH here is NOT a Qualification, live availability, freshness, saved generation,
     * logical ownership or dependency closure. Never feeds ordered input or write permits. */
    public DetachedInspection inspectFingerprints(Map<CellKey,String> fingerprints){
        var sample=Map.copyOf(fingerprints);
        var shape=sampleShape(sample);return shape.status()==Status.MATCH?inspectKnownShape(sample):shape;
    }
    private DetachedInspection inspectKnownShape(Map<CellKey,String> sample){
        for(var e:expected.entrySet())if(!matchesState(e.getKey(),e.getValue(),sample.get(e.getKey())))return new DetachedInspection(Status.FINGERPRINT_CHANGED,e.getKey());
        for(var group:profile.functionalStates())if(!group.coherent(sample::get))return new DetachedInspection(Status.FINGERPRINT_CHANGED,group.cells().stream().min(ORDER).orElseThrow());
        return new DetachedInspection(Status.MATCH,null);
    }
    private DetachedInspection sampleShape(Map<CellKey,String> sample){
        if(!expected.keySet().containsAll(sample.keySet()))return new DetachedInspection(Status.WRONG_PROFILE,null);
        for(var key:expected.keySet())if(!sample.containsKey(key))return new DetachedInspection(Status.UNAVAILABLE,key);
        return new DetachedInspection(Status.MATCH,null);
    }
    /** Candidate structural/ledger comparison, not a ManagedRegionCertificate. A MATCH
     * says only that the supplied baseline plus these original logical receipts describes
     * the reviewed room. No claim about sample provenance, coverage or exposure is made. */
    public record ProjectedInspection(Status status,CellKey cell,Map<CellKey,Long> logicalReceipts){
        public ProjectedInspection{logicalReceipts=Map.copyOf(logicalReceipts);}
    }
    private record ProjectionPlan(Map<CellKey,BuildPlanRegistry.Task> tasks,Map<CellKey,LogicalBuildBook.Receipt> pending){
        ProjectionPlan{tasks=Map.copyOf(tasks);pending=Map.copyOf(pending);}
    }
    /** Capture BEFORE requesting asynchronous baseline data. Existing bounded cell witness
     * guards the canonical ledger across acquisition, not physical storage freshness. */
    public Optional<ProjectionReview> beginProjectedInspection(LogicalBuildBook logical){
        if(!logical.boundTo(builds,gateway))throw new IllegalArgumentException("foreign logical owner");
        var witness=gateway.watchInputs(expected.navigableKeySet());
        boolean retained=false;
        try{var plan=projectionPlan(logical);if(plan.isEmpty())return Optional.empty();
            var review=new ProjectionReview(logical,plan.orElseThrow(),witness);retained=true;return Optional.of(review);
        }finally{if(!retained)witness.close();}
    }
    public final class ProjectionReview implements AutoCloseable {
        private final LogicalBuildBook logical;private final ProjectionPlan plan;private final CellInputWatch.Witness witness;
        private ProjectionReview(LogicalBuildBook logical,ProjectionPlan plan,CellInputWatch.Witness witness){this.logical=logical;this.plan=plan;this.witness=witness;}
        public ProjectedInspection inspect(String identity,Map<CellKey,String> baseline){
            if(!profileIdentity.equals(identity))return rejectedProjection(Status.WRONG_PROFILE,null);
            if(!witness.unchanged()||!projectionPlan(logical).filter(plan::equals).isPresent())return rejectedProjection(Status.OBSERVATION_CHANGED,null);
            var sample=Map.copyOf(baseline);var shape=sampleShape(sample);if(shape.status()!=Status.MATCH)return rejectedProjection(shape.status(),shape.cell());
            return inspectProjected(plan,sample);
        }
        /** Explicit DIAGNOSTIC managed-region closure port, not inferred from a detached block map.
         * The resulting session-local certificate retains this review; it is revoked on any
         * logical witness change, physical closure loss, or close. No physical Qualification. */
        public Optional<ProjectedCertificate> certifyDiagnostic(String identity,Map<CellKey,String> baseline,java.util.function.BooleanSupplier closure){
            Objects.requireNonNull(closure);var sample=Map.copyOf(baseline);var inspected=inspect(identity,sample);
            if(inspected.status()!=Status.MATCH||inspected.logicalReceipts().isEmpty()||!closure.getAsBoolean())return Optional.empty();
            if(!inspect(identity,sample).equals(inspected)||!closure.getAsBoolean())return Optional.empty();
            return Optional.of(new ProjectedCertificate(this,sample,inspected.logicalReceipts(),closure));
        }
        @Override public void close(){witness.close();}
    }
    /** Candidate certificate, NOT persisted or automatically restored. A trusted runtime must
     * establish actual baseline provenance and complete ingress/body/BE/work/custody closure
     * before supplying the closure predicate. No such general production composition yet. */
    public final class ProjectedCertificate {
        private final ProjectionReview review;private final Map<CellKey,String> baseline;private final Map<CellKey,Long> receipts;private final java.util.function.BooleanSupplier closure;private boolean revoked;
        private ProjectedCertificate(ProjectionReview review,Map<CellKey,String> baseline,Map<CellKey,Long> receipts,java.util.function.BooleanSupplier closure){this.review=review;this.baseline=baseline;this.receipts=receipts;this.closure=closure;}
        public RoomVolumeReadback profile(){return RoomVolumeReadback.this;}
        public Map<CellKey,Long> receipts(){return receipts;}
        boolean boundTo(BuildPlanRegistry b,RouteNetwork r,LogicalBuildBook logical){return builds==b&&routes==r&&review.logical==logical;}
        public boolean current(){if(!revoked)revoked=!closure.getAsBoolean()||!review.inspect(profileIdentity,baseline).logicalReceipts().equals(receipts)||!closure.getAsBoolean();return !revoked;}
    }
    private Optional<ProjectionPlan> projectionPlan(LogicalBuildBook logical){
        var section=profile.section();if(!builds.section(section.id()).filter(section::equals).isPresent()||!routesCurrent())return Optional.empty();
        if(!profile.external().entrySet().stream().allMatch(e->dependencySafe(e.getKey(),e.getValue())))return Optional.empty();
        var tasks=new HashMap<CellKey,BuildPlanRegistry.Task>();var pending=new HashMap<CellKey,LogicalBuildBook.Receipt>();
        for(var spec:section.specs()){
            var key=spec.cell();var task=builds.task(section.id(),key).orElseThrow();tasks.put(key,task);
            if(builds.verifiedTaskOwnershipCurrent(task))continue;
            if(variants.containsKey(key))return Optional.empty();
            var receipt=logical.unmaterializedReceipt(task);if(receipt.isEmpty())return Optional.empty();pending.put(key,receipt.orElseThrow());
        }
        return Optional.of(new ProjectionPlan(tasks,pending));
    }
    private ProjectedInspection inspectProjected(ProjectionPlan plan,Map<CellKey,String> baseline){
        var projected=new HashMap<>(baseline);var originals=new HashMap<CellKey,Long>();
        for(var e:expected.entrySet()){
            var key=e.getKey();var receipt=plan.pending().get(key);if(receipt==null)continue;
            if(!receipt.before().equals(baseline.get(key)))return rejectedProjection(Status.FINGERPRINT_CHANGED,key);
            projected.put(key,plan.tasks().get(key).spec().target());originals.put(key,receipt.serial());
        }
        var inspected=inspectKnownShape(projected);return inspected.status()==Status.MATCH?new ProjectedInspection(Status.MATCH,null,originals):rejectedProjection(inspected.status(),inspected.cell());
    }
    private static ProjectedInspection rejectedProjection(Status status,CellKey cell){return new ProjectedInspection(status,cell,Map.of());}
    @Override public boolean current(BuildPlanRegistry.Section section){return check(section).matches();}
    public Result check(BuildPlanRegistry.Section section){return exposed()?check(section,false):result(Status.UNAVAILABLE,null);}
    /** Diagnostic only: a mismatch is reported only after the ENTIRE declared volume was read
     * twice, with current dependencies and observation generations. Unlike the fast current check,
     * an unavailable later cell overrides a known mismatch. Not a historical/offscreen proof. */
    public Result completeCheck(BuildPlanRegistry.Section section){return exposed()?check(section,true):result(Status.UNAVAILABLE,null);}
    /** Internal release diagnostic: complete physical and ledger readback, not a
     * qualification. The existing native barrier uses this before opening exposure. */
    public Result completeCheckBeforeExposure(BuildPlanRegistry.Section section){return check(section,true);}
    private boolean exposed(){return world.roomExposureAllowed(expected.keySet());}
    private Result check(BuildPlanRegistry.Section section,boolean complete){
        if(!profile.section().equals(section)||builds.section(section.id()).filter(section::equals).isEmpty())return result(Status.WRONG_PROFILE,null);
        if(!builds.summary(section.id()).allSpecifiedCellsVerified())return result(Status.BUILD_PENDING,null);
        if(!routesCurrent())return result(Status.ROUTE_CHANGED,null);
        return checkVolume(section,complete,true);
    }
    /** Physical-only immutable sample at the trusted server Post. No ledger access: may run
     * while a journal append is in flight. Ordered ingress and the explicitly bound continuity
     * observer can sample this result; by itself it is not Qualification or operational evidence. */
    public Result capturePhysical(){return exposed()?checkVolume(profile.section(),true,false):result(Status.UNAVAILABLE,null);}
    /** Negative-only ingress from a partial volume: a stable observed contradiction to
     * EVERY permitted state of a required cell/group is sufficient to report a blocker.
     * Missing cells cannot establish function. Keep completeCheck and legacy capture strict. */
    Result capturePhysicalChange(){
        if(!exposed())return result(Status.UNAVAILABLE,null);
        var sample=new LinkedHashMap<CellKey,WorldCellsPort.Observation>();Result missing=null,blocked=null;
        for(var e:expected.entrySet()){
            var o=world.observe(e.getKey());sample.put(e.getKey(),o);var status=compare(e.getKey(),e.getValue(),o);
            if(status==Status.FINGERPRINT_CHANGED&&blocked==null)blocked=result(status,e.getKey());
            if((status==Status.UNAVAILABLE||status==Status.BLOCK_DATA_ONLY)&&missing==null)missing=result(status,e.getKey());
        }
        if(blocked==null)blocked=partialGroupMismatch(sample);
        var verified=verifySample(profile.section(),sample,false);if(!verified.matches())return verified;
        return blocked!=null?blocked:missing!=null?missing:verified;
    }
    private Result partialGroupMismatch(Map<CellKey,WorldCellsPort.Observation> sample){
        for(var group:profile.functionalStates()){
            boolean possible=group.variants().stream().anyMatch(variant->variant.entrySet().stream().allMatch(e->{
                var o=sample.get(e.getKey());return o.availability()!=WorldCellsPort.Availability.ENTITY_TICKING||e.getValue().equals(o.fingerprint());
            }));
            if(!possible)return result(Status.FINGERPRINT_CHANGED,group.cells().stream().min(ORDER).orElseThrow());
        }
        return null;
    }
    private Result checkVolume(BuildPlanRegistry.Section section,boolean complete,boolean logical){
        var sample=new LinkedHashMap<CellKey,WorldCellsPort.Observation>();Result mismatch=null;
        for(var e:expected.entrySet()){
            var o=world.observe(e.getKey());var status=compare(e.getKey(),e.getValue(),o);
            if(status!=Status.MATCH){if(!complete||status!=Status.FINGERPRINT_CHANGED)return result(status,e.getKey());if(mismatch==null)mismatch=result(status,e.getKey());}
            if(logical&&!dependencySafe(e.getKey(),e.getValue()))return result(Status.MANAGED_DEPENDENCY_UNSAFE,e.getKey());
            sample.put(e.getKey(),o);
        }
        var groupMismatch=groupMismatch(sample);
        if(groupMismatch!=null&&!complete)return groupMismatch;
        if(mismatch==null)mismatch=groupMismatch;
        var verified=verifySample(section,sample,logical);
        return verified.matches()&&mismatch!=null?mismatch:verified;
    }
    private Result groupMismatch(Map<CellKey,WorldCellsPort.Observation> sample){
        for(var group:profile.functionalStates())if(!group.coherent(c->sample.get(c).fingerprint()))return result(Status.FINGERPRINT_CHANGED,group.cells().stream().min(ORDER).orElseThrow());
        return null;
    }
    private Result verifySample(BuildPlanRegistry.Section section,Map<CellKey,WorldCellsPort.Observation> sample,boolean logical){
        if(logical&&!builds.verifiedOwnershipCurrent(section.id()))return result(Status.MANAGED_DEPENDENCY_UNSAFE,null);
        for(var e:sample.entrySet())if(!e.getValue().equals(world.observe(e.getKey())))return result(Status.OBSERVATION_CHANGED,e.getKey());
        if(logical&&!routesCurrent())return result(Status.ROUTE_CHANGED,null);
        if(logical&&!builds.verifiedOwnershipCurrent(section.id()))return result(Status.MANAGED_DEPENDENCY_UNSAFE,null);
        return result(Status.MATCH,null);
    }
    /** Current logical preconditions only, including ownership and safety fences on the entire
     * reviewed dependency set. This is NOT a Qualification, physical observation, historical
     * input-closure proof, or certificate. Never use a true result alone to authorize operations.
     * Intended for comparison of candidate occurrence evidence with the actual domain owners. */
    public boolean logicalDependenciesCurrent(BuildPlanRegistry b,RouteNetwork r,WorldMutationGateway g,BuildPlanRegistry.Section section){
        if(builds!=b||routes!=r||gateway!=g)return false;
        if(!profile.section().equals(section)||builds.section(section.id()).filter(section::equals).isEmpty())return false;
        if(!builds.summary(section.id()).allSpecifiedCellsVerified()||!routesCurrent()||!builds.verifiedOwnershipCurrent(section.id()))return false;
        return expected.entrySet().stream().allMatch(e->dependencySafe(e.getKey(),e.getValue()));
    }
    /** Full reviewed volume for the ordinary logical-build REJOIN proof. Unlike current(),
     * other static cells with completed logical work may be at their own canonical pending baseline.
     * Only for final-stage rejoin after logical work is complete, not ordinary staged construction. The
     * selected cell's stable observation is passed unchanged to LogicalBuildBook, including a
     * foreign edit so the original owner can record/recover its conflict. This is not a room
     * qualification, new operation authority, or proof of arbitrary vanilla ingress/body safety.
     * Dynamic grouped cells must already have real build receipts; never split a door pair. */
    public boolean projectionCurrent(LogicalBuildBook logical,LogicalBuildBook.Receipt receipt,BuildPlanRegistry.Task task,WorldCellsPort actualWorld,WorldCellsPort.Observation selected){
        if(world!=actualWorld||!projectionScope(logical,receipt,task)||selected.availability()!=WorldCellsPort.Availability.ENTITY_TICKING)return false;
        var sample=new LinkedHashMap<CellKey,WorldCellsPort.Observation>();
        var specs=new HashSet<CellKey>();profile.section().specs().forEach(s->specs.add(s.cell()));
        for(var e:expected.entrySet()){
            var key=e.getKey();var observed=world.observe(key);sample.put(key,observed);
            if(observed.availability()!=WorldCellsPort.Availability.ENTITY_TICKING)return false;
            if(key.equals(task.spec().cell())){if(!selected.equals(observed))return false;}
            else if(!projectionDependency(logical,specs,key,e.getValue(),observed,receipt.conflict()))return false;
        }
        if(groupMismatch(sample)!=null||!projectionScope(logical,receipt,task))return false;
        return sample.entrySet().stream().allMatch(e->e.getValue().equals(world.observe(e.getKey())));
    }
    private boolean projectionScope(LogicalBuildBook logical,LogicalBuildBook.Receipt receipt,BuildPlanRegistry.Task task){
        var section=profile.section();var key=task.spec().cell();
        return logical.boundTo(builds,gateway)&&section.id().equals(task.section())&&section.tower().equals(task.tower())&&task.state()==BuildPlanRegistry.State.PENDING
            &&!variants.containsKey(key)&&builds.section(section.id()).filter(section::equals).isPresent()&&routesCurrent()
            &&builds.task(section.id(),key).filter(task::equals).isPresent()&&logical.receipt(section.id(),key).filter(receipt::equals).isPresent();
    }
    private boolean projectionDependency(LogicalBuildBook logical,Set<CellKey> specs,CellKey key,String target,WorldCellsPort.Observation observed,boolean recoveryOnly){
        if(!specs.contains(key))return dependencySafe(key,target)&&matchesState(key,target,observed.fingerprint());
        var task=builds.task(profile.section().id(),key).orElseThrow();
        if(task.state()==BuildPlanRegistry.State.VERIFIED)return builds.verifiedTaskOwnershipCurrent(task)&&matchesState(key,target,observed.fingerprint());
        return !variants.containsKey(key)&&logical.projectionBaseline(task,recoveryOnly).filter(observed.fingerprint()::equals).isPresent();
    }
    private boolean routesCurrent(){return profile.nodes().stream().allMatch(n->routes.node(n.id()).filter(n::equals).isPresent())&&profile.edges().stream().allMatch(e->routes.edge(e.id()).filter(e::equals).isPresent());}
    private boolean dependencySafe(CellKey key,String target){
        var c=gateway.cellState(key).orElse(null);
        return !gateway.hasPhysicalFence(key)&&gateway.activeOperation(key).isEmpty()&&(c==null||!c.quarantined()&&c.owner().equals(profile.section().tower())&&c.expected().equals(target));
    }
    private Status compare(CellKey key,String expected,WorldCellsPort.Observation o){
        return switch(o.availability()){
            case UNAVAILABLE->Status.UNAVAILABLE;
            case BLOCK_DATA->Status.BLOCK_DATA_ONLY;
            case ENTITY_TICKING->matchesState(key,expected,o.fingerprint())?Status.MATCH:Status.FINGERPRINT_CHANGED;
        };
    }
    private boolean matchesState(CellKey key,String expected,String state){var group=variants.get(key);return group==null?expected.equals(state):group.allowsCell(key,state);}
    private static Result result(Status status,CellKey cell){return new Result(status,cell);}
}
