package com.simblocktower.foundation.business;

import com.simblocktower.foundation.construction.BuildPlanRegistry;
import com.simblocktower.foundation.core.Ids.TowerId;
import com.simblocktower.foundation.construction.LogicalBuildBook;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.navigation.RouteNetwork;
import com.simblocktower.foundation.world.WorldCellsPort;
import java.util.*;
import java.util.stream.Stream;

/** Durable blueprint-to-room registration. Physical qualification by default; explicitly reviewed candidate logical admission is separate from world receipts. */
public final class RoomCommissioning {
    public enum Kind { RECEPTION, OFFICE, SERVICE, HOTEL, CONDO, TRANSIT }
    public enum Phase { WAITING, COMMISSIONED, CANCELLED }
    public record Intent(UUID section,TowerId tower,UUID room,Kind kind,List<UUID> nodes,UUID operator,ServiceBook.Profile service,HotelBook.Profile hotel){
        public Intent{Objects.requireNonNull(section);Objects.requireNonNull(tower);Objects.requireNonNull(room);Objects.requireNonNull(kind);nodes=List.copyOf(nodes);if(!shape(kind,nodes.size(),operator,service,hotel)||kind==Kind.RECEPTION&&!room.equals(tower.value()))throw new IllegalArgumentException("commission layout shape");}
        private static boolean shape(Kind kind,int n,UUID op,ServiceBook.Profile s,HotelBook.Profile h){
            if((kind==Kind.SERVICE)!=(s!=null)||(kind==Kind.HOTEL)!=(h!=null)||(kind==Kind.HOTEL)!=(op!=null))return false;
            return switch(kind){case RECEPTION->n==6||n==7;case OFFICE->n==1;case SERVICE->n>=4&&n<=19;case HOTEL,CONDO->n==2;case TRANSIT->n>=2&&n<=32;};
        }
        public static Intent reception(ReceptionBook.Layout l){return new Intent(l.section(),l.tower(),l.tower().value(),Kind.RECEPTION,l.nodes(),null,null,null);}
        public static Intent office(OfficeBook.Layout l){return new Intent(l.section(),l.tower(),l.room(),Kind.OFFICE,List.of(l.anchor()),null,null,null);}
        public static Intent service(ServiceBook.Layout l,ServiceBook.Profile p){var n=new ArrayList<>(List.of(l.managerAnchor(),l.corridor(),l.exit()));n.addAll(l.stations());return new Intent(l.section(),l.tower(),l.room(),Kind.SERVICE,n,null,p,null);}
        public static Intent hotel(HotelBook.Layout l,HotelBook.Profile p){return new Intent(l.section(),l.tower(),l.room(),Kind.HOTEL,List.of(l.anchor(),l.exit()),l.operator(),null,p);}
        public static Intent condo(CondoBook.Layout l){return new Intent(l.section(),l.tower(),l.room(),Kind.CONDO,List.of(l.anchor(),l.exit()),null,null,null);}
        /** Reviewed public circulation, not a business room or economic operation. */
        public static Intent transit(UUID section,TowerId tower,UUID room,List<UUID> nodes){return new Intent(section,tower,room,Kind.TRANSIT,nodes,null,null,null);}
        public ReceptionBook.Layout reception(){return new ReceptionBook.Layout(tower,section,nodes.subList(0,4),nodes.get(4),nodes.get(5),nodes.size()==7?nodes.get(6):null);}
        OfficeBook.Layout office(){return new OfficeBook.Layout(room,tower,section,nodes.getFirst());}
        ServiceBook.Layout serviceLayout(){return new ServiceBook.Layout(room,tower,section,nodes.get(0),nodes.get(1),nodes.get(2),nodes.subList(3,nodes.size()));}
        HotelBook.Layout hotelLayout(){return new HotelBook.Layout(room,tower,section,nodes.get(0),nodes.get(1),operator);}
        CondoBook.Layout condo(){return new CondoBook.Layout(room,tower,section,nodes.get(0),nodes.get(1));}
    }
    public record View(Intent intent,Phase phase){}
    public record Step(boolean progressed,String reason){}
    private final JournalEngine journal;private final BuildPlanRegistry builds;private final LogicalBuildBook logical;private final RouteNetwork routes;private final ReceptionBook reception;private final OfficeBook offices;private final ServiceBook services;private final HotelBook hotels;private final CondoBook condos;
    private final Map<UUID,View> entries=new HashMap<>();private final Map<UUID,UUID> roomSections=new HashMap<>();private final Map<TowerId,UUID> receptionSections=new HashMap<>();private final NavigableSet<UUID> active=new TreeSet<>();
    private UUID scope;
    private static final String OPERATIONAL="commission.operational.v1", OPERATIONAL_SNAPSHOT="snapshot.commission.operational.v1";
    /** Historical domain registration receipt, never present-day certificate or physical write. */
    public record OperationalCommissionReceipt(UUID section,String profile,Set<Long> originals){
        public OperationalCommissionReceipt{Objects.requireNonNull(section);originals=Set.copyOf(originals);if(!profile.matches("[0-9a-f]{64}")||originals.isEmpty()||originals.size()>RoomVolumeReadback.MAX_OBSERVED_CELLS||originals.stream().anyMatch(n->n<1))throw new IllegalArgumentException("operational commission receipt");}
    }
    private final Map<UUID,OperationalCommissionReceipt> operational=new HashMap<>();
    private java.util.function.Function<UUID,Optional<RoomVolumeReadback.ProjectedCertificate>> projected;
    public Optional<OperationalCommissionReceipt> operationalReceipt(UUID section){journal.requireHealthy();return Optional.ofNullable(operational.get(section));}
    void installProjectedOffices(java.util.function.Function<UUID,Optional<RoomVolumeReadback.ProjectedCertificate>> authority){
        if(!journal.idle()||reviewedOffices==null||projected!=null)throw new IllegalStateException("projected authority requires explicit reviewed office composition");projected=Objects.requireNonNull(authority);
    }
    /** Single scoped qualification implementation. Existing physical qualification remains the
     * default. Only RoomInputBook and this coordinator can create the logical wrapper. */
    static final class LogicalQualification implements ReceptionBook.Qualification {
        private final BuildPlanRegistry builds;private final ReceptionBook.Qualification physical,logical;
        LogicalQualification(BuildPlanRegistry builds,ReceptionBook.Qualification physical,ReceptionBook.Qualification logical){this.builds=builds;this.physical=physical;this.logical=logical;}
        public boolean current(BuildPlanRegistry.Section s){return builds.summary(s.id()).allSpecifiedCellsVerified()?physical.current(s):logical.current(s);}
    }
    static boolean qualified(BuildPlanRegistry builds,BuildPlanRegistry.Section s,ReceptionBook.Qualification proof){
        return proof instanceof LogicalQualification q&&q.builds==builds?q.current(s):builds.summary(s.id()).allSpecifiedCellsVerified()&&proof.current(s);
    }
    boolean projectedCurrent(BuildPlanRegistry.Section s,String identity){
        var receipt=operational.get(s.id());if(receipt==null||projected==null||!receipt.profile().equals(identity))return false;
        var cert=projected.apply(s.id()).orElse(null);return cert!=null&&cert.profile().profile().section().equals(s)&&cert.profile().profileIdentity().equals(identity)&&Set.copyOf(cert.receipts().values()).equals(receipt.originals())&&cert.boundTo(builds,routes,logical)&&cert.current();
    }

    public boolean permitsRegistration(UUID room,UUID section){var byRoom=roomSections.get(room);return permits(section)&&(byRoom==null||byRoom.equals(section)&&permits(byRoom));}
    public boolean permitsReception(TowerId tower,UUID section){var byTower=receptionSections.get(tower);return permits(section)&&(byTower==null||byTower.equals(section)&&permits(byTower));}
    private boolean permits(UUID section){var v=entries.get(section);return v==null||v.intent().kind()!=Kind.TRANSIT&&(v.phase()!=Phase.WAITING||section.equals(scope));}
    public RoomCommissioning(JournalEngine j,BuildPlanRegistry builds,LogicalBuildBook logical,RouteNetwork routes,ReceptionBook reception,OfficeBook offices,ServiceBook services,HotelBook hotels,CondoBook condos){
        journal=j;this.builds=builds;this.logical=logical;this.routes=routes;this.reception=reception;this.offices=offices;this.services=services;this.hotels=hotels;this.condos=condos;
        j.registerModule(new CheckpointModule("room-commissioning-v1",Map.of("commission.declare.v1",this::install,"commission.declare.new.v1",this::install,"commission.phase.v1",this::phase,OPERATIONAL,this::installOperational),Map.of("snapshot.commission.v1",this::install,OPERATIONAL_SNAPSHOT,this::installOperational),this::snapshot));
        j.registerTransactionValidator(this::validateFrame);
    }
    private java.util.function.Predicate<UUID> cancellationGuard=s->true;
    private java.util.function.Predicate<UUID> specialRoomGuard=s->false;
    public void installSpecialRoomGuard(java.util.function.Predicate<UUID> guard){journal.checkThread();specialRoomGuard=Objects.requireNonNull(guard);}
    public void installCancellationGuard(java.util.function.Predicate<UUID> guard){journal.checkThread();cancellationGuard=Objects.requireNonNull(guard);}
    public Optional<View> view(UUID section){journal.requireHealthy();return Optional.ofNullable(entries.get(section));}
    boolean matchesCommittedInputScope(UUID section,UUID room,TowerId tower){journal.requireFrameValidation();var v=entries.get(section);return v!=null&&v.phase()==Phase.COMMISSIONED&&v.intent().room().equals(room)&&v.intent().tower().equals(tower);}
    boolean matchesPendingOfficeInputFrame(UUID section,UUID room,TowerId tower,List<Event> frame){
        journal.requireFrameValidation();var v=entries.get(section);
        if(v==null||v.phase()!=Phase.WAITING||v.intent().kind()!=Kind.OFFICE||!v.intent().room().equals(room)||!v.intent().tower().equals(tower))return false;
        return (frame.size()==3||frame.size()==4&&frame.stream().filter(e->e.kind().equals(OPERATIONAL)).count()==1)&&frame.stream().filter(e->registrationEvent(v.intent(),e)).count()==1&&frame.contains(Event.of("commission.phase.v1",section,Phase.COMMISSIONED));
    }
    Optional<Intent> transitIntentForFrame(UUID section){journal.requireFrameValidation();var v=entries.get(section);return v==null||v.phase()==Phase.CANCELLED||v.intent().kind()!=Kind.TRANSIT?Optional.empty():Optional.of(v.intent());}
    List<Intent> committedTransit(){journal.requireHealthy();return entries.values().stream().filter(v->v.phase()==Phase.COMMISSIONED&&v.intent().kind()==Kind.TRANSIT).map(View::intent).toList();}
    boolean matchesPendingTransitInputFrame(RoomProfileBindings.Binding b,List<Event> frame){
        journal.requireFrameValidation();var v=entries.get(b.section());
        return v!=null&&v.phase()==Phase.WAITING&&v.intent().kind()==Kind.TRANSIT&&v.intent().tower().equals(b.tower())&&v.intent().room().equals(b.room())&&frame.size()==2&&frame.contains(Event.of("commission.phase.v1",b.section(),Phase.COMMISSIONED))&&frame.contains(RoomProfileBindings.event(RoomProfileBindings.COMMISSION_BIND,b));
    }
    /** Only the existing reviewed-input owner can compose this with its exact profile binding. */
    Event transitPhase(Intent i){
        journal.requirePlanning();var v=entries.get(i.section());if(v==null||v.phase()!=Phase.WAITING||!v.intent().equals(i)||i.kind()!=Kind.TRANSIT)throw new IllegalArgumentException("pending transit commission required");
        return Event.of("commission.phase.v1",i.section(),Phase.COMMISSIONED);
    }
    private java.util.function.Function<UUID,Optional<RoomVolumeReadback>> reviewedOffices;
    @FunctionalInterface interface ReviewedBinding {Event bind(Intent intent,RoomVolumeReadback profile,boolean projected);}
    private ReviewedBinding reviewedBinding;
    /** Opt-in composition for the regular commission sweep, never a second room owner. */
    void installReviewedOffices(java.util.function.Function<UUID,Optional<RoomVolumeReadback>> resolver,ReviewedBinding binding){
        if(!journal.idle()||reviewedOffices!=null)throw new IllegalStateException("reviewed commission composition requires idle and single install");
        reviewedOffices=Objects.requireNonNull(resolver);reviewedBinding=Objects.requireNonNull(binding);
    }
    public int activeCount(){journal.requireHealthy();return active.size();}
    public Optional<UUID> next(UUID after){journal.requireHealthy();if(active.isEmpty())return Optional.empty();var n=after==null?active.first():active.higher(after);return Optional.of(n==null?active.first():n);}
    /** Trusted server blueprint declaration, not itself a purchase or a room registration. */
    public Transition<View> planDeclare(Intent i){
        journal.requirePlanning();var old=entries.get(i.section());if(old!=null){if(!old.intent().equals(i))throw new IllegalArgumentException("commission ID reuse");return Transition.done(old);}
        validateSection(i);return declare(i,"commission.declare.v1");
    }
    /** Composed with initial section admission; validator requires the actual build section in the same frame. */
    public Transition<View> planDeclareNewReception(Intent i,BuildPlanRegistry.Section section){
        journal.requirePlanning();if(i.kind()!=Kind.RECEPTION||entries.containsKey(i.section())||builds.section(i.section()).isPresent()||!section.id().equals(i.section()))throw new IllegalArgumentException("new reception declaration required");
        validateSectionShape(i,section);return declare(i,"commission.declare.new.v1");
    }
    private Transition<View> declare(Intent i,String eventKind){
        validateLayout(i);
        if(i.kind()==Kind.RECEPTION?receptionSections.containsKey(i.tower())||reception.layout(i.tower()).isPresent():roomSections.containsKey(i.room())||domainOwns(i))throw new IllegalArgumentException("room already declared/registered");
        var v=new View(i,Phase.WAITING);return Transition.of(v,event(eventKind,v));
    }
    private boolean domainOwns(Intent i){return specialRoomGuard.test(i.section())||offices.office(i.room()).isPresent()||services.room(i.room()).isPresent()||hotels.room(i.room()).isPresent()||condos.unit(i.room()).isPresent()||offices.ownsSection(i.section())||services.ownsSection(i.section())||hotels.ownsSection(i.section())||condos.ownsSection(i.section());}
    private void validateSection(Intent i){validateSectionShape(i,builds.section(i.section()).orElseThrow(()->new IllegalArgumentException("unknown commission section")));}
    private static void validateSectionShape(Intent i,BuildPlanRegistry.Section s){if(!s.tower().equals(i.tower())||s.kind()!=sectionKind(i.kind())||i.kind()==Kind.TRANSIT&&s.policy()!=BuildPlanRegistry.Policy.STRICT)throw new IllegalArgumentException("wrong commission section");}
    private static BuildPlanRegistry.Kind sectionKind(Kind kind){return switch(kind){case RECEPTION->BuildPlanRegistry.Kind.RECEPTION;case TRANSIT->BuildPlanRegistry.Kind.TRANSIT;default->BuildPlanRegistry.Kind.ROOM;};}
    private static void validateLayout(Intent i){switch(i.kind()){case RECEPTION->i.reception();case OFFICE->i.office();case SERVICE->i.serviceLayout();case HOTEL->i.hotelLayout();case CONDO->i.condo();case TRANSIT->{if(new HashSet<>(i.nodes()).size()!=i.nodes().size())throw new IllegalArgumentException("duplicate transit anchor");}}}
    public Transition<Step> planStep(UUID section,WorldCellsPort world,ReceptionBook.Qualification proof){
        journal.requirePlanning();var v=entries.get(section);if(v==null||v.phase()!=Phase.WAITING)return waitFor("COMMISSION_NOT_WAITING");var i=v.intent();
        if(i.kind()==Kind.TRANSIT)return waitFor("REVIEWED_TRANSIT_PROFILE_REQUIRED");
        var summary=builds.summary(section);if(summary.superseded()>0||summary.skipped()>0)return waitFor("DESIGN_SUPERSEDED_OR_INCOMPLETE");

        if(i.nodes().stream().anyMatch(n->routes.node(n).filter(x->x.tower().equals(i.tower())).isEmpty()))return waitFor("ROUTE_ANCHOR_PENDING");
        if(i.kind()==Kind.HOTEL&&services.room(i.operator()).isEmpty())return waitFor("HOTEL_OPERATOR_PENDING");
        if(!summary.allSpecifiedCellsVerified())return registerProjected(i,world);
        return qualifyAndRegister(i,world,proof);
    }
    private Transition<Step> qualifyAndRegister(Intent i,WorldCellsPort world,ReceptionBook.Qualification proof){
        if(reviewedOffices==null||i.kind()!=Kind.OFFICE)return registerCurrent(i,world,proof);
        var profile=reviewedOffices.apply(i.section()).orElse(null);
        if(profile==null)return waitFor("REVIEWED_OFFICE_PROFILE_MISSING");
        Event binding;
        try{binding=reviewedBinding.bind(i,profile,false);}catch(IllegalArgumentException ex){return waitFor("REVIEWED_OFFICE_PROFILE_REJECTED: "+ex.getMessage());}
        var registration=registerCurrent(i,world,profile);if(!registration.value().progressed())return registration;
        var events=new ArrayList<>(registration.events());events.add(binding);
        return new Transition<>(events,registration.value(),registration.afterInstall());
    }
    private Transition<Step> registerProjected(Intent i,WorldCellsPort world){
        if(projected==null||i.kind()!=Kind.OFFICE)return waitFor("PHYSICAL_BUILD_PENDING");
        var profile=reviewedOffices.apply(i.section()).orElse(null);var cert=projected.apply(i.section()).orElse(null);
        if(profile==null||cert==null||cert.profile()!=profile||!profile.boundTo(builds,routes,world)||!cert.boundTo(builds,routes,logical)||!cert.current())return waitFor("PROJECTED_AUTHORITY_MISSING");
        Event binding;try{binding=reviewedBinding.bind(i,profile,true);}catch(IllegalArgumentException ex){return waitFor("PROJECTED_PROFILE_REJECTED: "+ex.getMessage());}
        var qualification=new LogicalQualification(builds,s->false,s->s.equals(profile.profile().section())&&cert.current());
        var registration=register(i,qualification);if(!registration.value().progressed()||!cert.current())return waitFor("PROJECTED_AUTHORITY_CHANGED");
        var events=new ArrayList<>(registration.events());events.add(binding);events.add(operationalEvent(OPERATIONAL,new OperationalCommissionReceipt(i.section(),profile.profileIdentity(),Set.copyOf(cert.receipts().values()))));
        return new Transition<>(events,new Step(true,"ROOM_LOGICALLY_COMMISSIONED"),registration.afterInstall());
    }
    private Transition<Step> registerCurrent(Intent i,WorldCellsPort world,ReceptionBook.Qualification proof){
        ReceptionBook.Qualification qualified=s->currentQualification(s,world,proof);
        var s=builds.section(i.section()).orElseThrow();if(!qualified.current(s))return waitFor("CURRENT_FULL_ROOM_PROOF_MISSING");
        return register(i,qualified);
    }
    private boolean currentQualification(BuildPlanRegistry.Section section,WorldCellsPort world,ReceptionBook.Qualification proof){
        if(proof instanceof RoomVolumeReadback volume)return volume.boundTo(builds,routes,world)&&volume.current(section);
        return builds.physicallyCurrent(section.id(),world)&&proof.current(section)&&builds.physicallyCurrent(section.id(),world);
    }
    private Transition<Step> register(Intent i,ReceptionBook.Qualification proof){
        Transition<?> t;
        scope=i.section();try{t=switch(i.kind()){case RECEPTION->reception.planRegister(i.reception(),proof);case OFFICE->offices.planRegister(i.office(),proof);case SERVICE->services.planRegister(i.serviceLayout(),i.service(),proof);case HOTEL->hotels.planRegister(i.hotelLayout(),i.hotel(),proof);case CONDO->condos.planRegister(i.condo(),proof);case TRANSIT->throw new IllegalArgumentException("explicit reviewed transit profile required");};}
        catch(IllegalArgumentException e){return waitFor("ROOM_DOMAIN_REJECTED: "+e.getMessage());}finally{scope=null;}
        if(t.events().isEmpty())return waitFor("REGISTRATION_ALREADY_OWNED_RECONCILE");
        var events=new ArrayList<>(t.events());events.add(Event.of("commission.phase.v1",i.section(),Phase.COMMISSIONED));return new Transition<>(events,new Step(true,"ROOM_COMMISSIONED"),t.afterInstall());
    }
    public Transition<Boolean> planCancel(UUID section){journal.requirePlanning();if(!cancellationGuard.test(section))throw new IllegalArgumentException("initial reception requires explicit recovery, not cancellation");var v=entries.get(section);if(v==null||v.phase()!=Phase.WAITING)return Transition.done(false);return Transition.of(true,Event.of("commission.phase.v1",section,Phase.CANCELLED));}
    private static Transition<Step> waitFor(String r){return Transition.done(new Step(false,r));}
    private void install(Event e){var v=decode(e);var i=v.intent();if(entries.putIfAbsent(i.section(),v)!=null)throw new IllegalStateException("duplicate commission");if(v.phase()!=Phase.CANCELLED)index(i);if(v.phase()==Phase.WAITING)active.add(i.section());}
    private void index(Intent i){if(i.kind()==Kind.RECEPTION?receptionSections.putIfAbsent(i.tower(),i.section())!=null:roomSections.putIfAbsent(i.room(),i.section())!=null)throw new IllegalStateException("duplicate room declaration");}
    private void phase(Event e){var id=UUID.fromString(e.fields().getFirst());var v=entries.get(id);var p=Phase.valueOf(e.fields().get(1));if(v==null||v.phase()!=Phase.WAITING||p==Phase.WAITING)throw new IllegalStateException("commission phase");entries.put(id,new View(v.intent(),p));active.remove(id);if(p==Phase.CANCELLED){var i=v.intent();if(i.kind()==Kind.RECEPTION)receptionSections.remove(i.tower(),id);else roomSections.remove(i.room(),id);}}
    private void validateFrame(List<Event> frame){for(var e:frame){
        if(e.kind().equals(OPERATIONAL))validateOperationalFrame(frame,e);
        if(e.kind().equals("commission.phase.v1")&&e.fields().get(1).equals("COMMISSIONED")){var v=entries.get(UUID.fromString(e.fields().getFirst()));if(v==null||!commissionRegistrationFrame(v.intent(),frame))throw new IllegalArgumentException("commission requires same-frame room registration");}
        if(e.kind().equals("commission.declare.new.v1")){var v=decode(e);var i=v.intent();if(i.kind()!=Kind.RECEPTION||v.phase()!=Phase.WAITING||frame.stream().noneMatch(f->f.kind().equals("build.section.v1")&&f.fields().get(0).equals(i.section().toString())&&f.fields().get(1).equals(i.tower().value().toString())&&f.fields().get(2).equals("RECEPTION")))throw new IllegalArgumentException("new reception declaration requires same-frame section");}
    }}
    private boolean commissionRegistrationFrame(Intent i,List<Event> frame){
        if(i.kind()!=Kind.TRANSIT)return frame.stream().anyMatch(f->registrationEvent(i,f));
        return frame.stream().filter(f->f.kind().equals(RoomProfileBindings.COMMISSION_BIND)).map(RoomProfileBindings::decode).anyMatch(b->b.section().equals(i.section())&&matchesPendingTransitInputFrame(b,frame));
    }
    private void validateOperationalFrame(List<Event> frame,Event e){
        var r=decodeOperational(e);var v=entries.get(r.section());if(v==null||v.phase()!=Phase.WAITING||v.intent().kind()!=Kind.OFFICE||operational.containsKey(r.section())||frame.size()!=4||!matchesPendingOfficeInputFrame(r.section(),v.intent().room(),v.intent().tower(),frame))throw new IllegalArgumentException("operational receipt requires same-frame pending commission");
        if(frame.stream().filter(f->f.kind().equals(RoomProfileBindings.COMMISSION_BIND)).map(RoomProfileBindings::decode).filter(b->b.section().equals(r.section())&&b.digest().equals(r.profile())).count()!=1)throw new IllegalArgumentException("operational receipt requires matching reviewed profile");
        if(!logical.matchesCommissionOriginals(r.section(),v.intent().tower(),r.originals()))throw new IllegalArgumentException("operational receipt requires exact pending logical originals");
    }
    private void installOperational(Event e){var r=decodeOperational(e);if(operational.putIfAbsent(r.section(),r)!=null)throw new IllegalStateException("duplicate operational commission");}
    private static Event operationalEvent(String kind,OperationalCommissionReceipt r){return Event.of(kind,r.section(),r.profile(),r.originals().stream().sorted().map(Object::toString).collect(java.util.stream.Collectors.joining(",")));}
    private static OperationalCommissionReceipt decodeOperational(Event e){
        var f=e.fields();if(f.size()!=3||f.get(2).length()>11000)throw new IllegalArgumentException("operational receipt shape");
        var originals=new HashSet<Long>();for(var part:f.get(2).split(",",-1))if(!originals.add(Long.parseLong(part)))throw new IllegalArgumentException("duplicate original receipt");
        var r=new OperationalCommissionReceipt(UUID.fromString(f.getFirst()),f.get(1),originals);if(!operationalEvent(e.kind(),r).equals(e))throw new IllegalArgumentException("noncanonical operational receipt");return r;
    }
    private static boolean registrationEvent(Intent i,Event e){String kind=switch(i.kind()){case RECEPTION->i.nodes().size()==7?"reception.layout.v2":"reception.layout.v1";case OFFICE->"office.create.v1";case SERVICE->"service.room.create.v1";case HOTEL->"hotel.create.v1";case CONDO->"condo.unit.v1";case TRANSIT->throw new IllegalArgumentException("transit has no business registration event");};if(!e.kind().equals(kind)||!e.fields().getFirst().equals(i.room().toString()))return false;
        if(i.kind()==Kind.RECEPTION){var f=e.fields();return f.size()==2+i.nodes().size()&&f.get(1).equals(i.section().toString())&&f.subList(2,f.size()).equals(i.nodes().stream().map(UUID::toString).toList());}
        return e.fields().get(1).equals(i.tower().value().toString())&&e.fields().get(2).equals(i.section().toString());}
    public void validateRestored(){journal.requireHealthy();for(var v:entries.values()){var i=v.intent();validateSection(i);validateLayout(i);if(v.phase()==Phase.COMMISSIONED&&!registered(i))throw new IllegalStateException("commission without registered room");}for(var r:operational.values()){var v=entries.get(r.section());if(v==null||v.phase()!=Phase.COMMISSIONED||v.intent().kind()!=Kind.OFFICE||r.originals().size()>builds.section(r.section()).orElseThrow().specs().size())throw new IllegalStateException("invalid restored operational receipt");}}
    private boolean registered(Intent i){return switch(i.kind()){case RECEPTION->reception.layout(i.tower()).filter(i.reception()::equals).isPresent();case OFFICE->offices.office(i.room()).filter(r->r.layout().equals(i.office())).isPresent();case SERVICE->services.room(i.room()).filter(r->r.layout().equals(i.serviceLayout())&&r.profile().equals(i.service())).isPresent();case HOTEL->hotels.room(i.room()).filter(r->r.layout().equals(i.hotelLayout())&&r.profile().equals(i.hotel())).isPresent();case CONDO->condos.unit(i.room()).filter(r->r.layout().equals(i.condo())).isPresent();case TRANSIT->true; /* RoomInputBook validates the required durable guard after restore. */};}
    private static Event event(String kind,View v){var i=v.intent();var f=new ArrayList<String>();for(var o:List.of(i.section(),i.tower().value(),i.room(),i.kind(),v.phase(),i.nodes().size()))f.add(o.toString());i.nodes().forEach(n->f.add(n.toString()));f.add(i.operator()==null?"":i.operator().toString());if(i.service()!=null){var p=i.service();for(var o:List.of(p.kind(),p.open(),p.close(),p.internalCapacity(),p.corridorCapacity(),p.serviceTicks(),p.patience(),p.fee(),p.version()))f.add(o.toString());}if(i.hotel()!=null){var p=i.hotel();for(var o:List.of(p.kind(),p.stayTicks(),p.cleaningTicks(),p.infestationTicks(),p.fee(),p.version()))f.add(o.toString());}return new Event(kind,f);}
    private static View decode(Event e){var f=e.fields();var k=Kind.valueOf(f.get(3));int n=Integer.parseInt(f.get(5)),p=6+n;var nodes=f.subList(6,p).stream().map(UUID::fromString).toList();UUID op=f.get(p).isEmpty()?null:UUID.fromString(f.get(p));p++;ServiceBook.Profile s=k==Kind.SERVICE?new ServiceBook.Profile(ServiceBook.Kind.valueOf(f.get(p)),num(f,p+1),num(f,p+2),Integer.parseInt(f.get(p+3)),Integer.parseInt(f.get(p+4)),num(f,p+5),num(f,p+6),num(f,p+7),f.get(p+8)):null;HotelBook.Profile h=k==Kind.HOTEL?new HotelBook.Profile(HotelBook.Kind.valueOf(f.get(p)),num(f,p+1),num(f,p+2),num(f,p+3),num(f,p+4),f.get(p+5)):null;return new View(new Intent(UUID.fromString(f.get(0)),new TowerId(UUID.fromString(f.get(1))),UUID.fromString(f.get(2)),k,nodes,op,s,h),Phase.valueOf(f.get(4)));}
    private static long num(List<String> f,int i){return Long.parseLong(f.get(i));}
    private Stream<Event> snapshot(){return Stream.concat(entries.values().stream().map(v->event("snapshot.commission.v1",v)),operational.values().stream().map(r->operationalEvent(OPERATIONAL_SNAPSHOT,r)));}
}
