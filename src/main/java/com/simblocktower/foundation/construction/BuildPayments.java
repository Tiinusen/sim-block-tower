package com.simblocktower.foundation.construction;

import com.simblocktower.foundation.construction.BuildPlanRegistry.*;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.economy.TreasuryRecord.Coins;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.tower.TowerRegistry;
import java.nio.charset.StandardCharsets;
import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import java.util.stream.Stream;

/** Player-marker payment protocol. Not a second inventory or a tower treasury debit.
 * Only ARMED admits an external transfer. The port must use the same operation ID, reconcile
 * unknown outcomes and prove exclusive custody of exact tender. No external mutation in a planner. */
public final class BuildPayments {
    public enum Phase { QUOTED, ARMED, DEBITED, CONSUMED, CANCELLED }
    public enum Outcome { UNKNOWN, EXCLUSIVE_DEBIT, TERMINAL_NOT_TAKEN }
    public record Quote(CrewOrders.Order order,Section section,CellKey marker,Coins tender,String pricingVersion){
        public Quote{Objects.requireNonNull(order);Objects.requireNonNull(section);Objects.requireNonNull(marker);Objects.requireNonNull(tender);com.simblocktower.foundation.core.Ids.text(pricingVersion);
            if(order.bootstrap()||!order.section().equals(section.id())||!order.tower().equals(section.tower())||tender.value()!=order.price())throw new IllegalArgumentException("quote identity/tender");}
    }
    public record View(Quote quote,Phase phase,String planDigest){}
    public record Step(boolean progressed,Phase phase,String reason){}
    /** Current server-side marker, authority, desired delta and configured price; no client-supplied price authority. */
    @FunctionalInterface public interface QuoteProof {boolean current(Quote quote);}
    /** Fresh evidence for the exact payment ID, buyer, marker and tender. UNKNOWN is never retry permission. */
    @FunctionalInterface public interface DebitProof {Outcome observe(Quote quote);}
    private static final class Entry {
        final CrewOrders.Order order;final CellKey marker;final Coins tender;final String pricing,digest;final Kind kind;final Policy policy;final int size;
        List<Spec> specs=new ArrayList<>();String sectionDigest;Phase phase;
        Entry(Quote q,Phase p,String digest){this(q.order(),q.marker(),q.tender(),q.pricingVersion(),digest,q.section().kind(),q.section().policy(),q.section().specs().size(),p);specs.addAll(q.section().specs());}
        Entry(CrewOrders.Order o,CellKey m,Coins t,String v,String d,Kind k,Policy p,int n,Phase phase){order=o;marker=m;tender=t;pricing=v;digest=d;kind=k;policy=p;size=n;this.phase=phase;if(n<1||n>BuildPlanRegistry.MAX_SECTION_CELLS)throw new IllegalArgumentException("quote size");}
        Quote quote(){if(specs.size()!=size)throw new IllegalStateException("incomplete quote");return new Quote(order,new Section(order.section(),order.tower(),kind,policy,specs),marker,tender,pricing);}
    }
    private final JournalEngine journal;private final CrewOrders orders;private final BuildPlanRegistry builds;private final TowerRegistry towers;
    private final Map<UUID,Entry> entries=new HashMap<>();private final Map<UUID,UUID> sections=new HashMap<>();
    private final NavigableSet<UUID> unresolved=new TreeSet<>();private UUID scope;
    public BuildPayments(JournalEngine j,CrewOrders orders,BuildPlanRegistry builds,TowerRegistry towers){
        journal=j;this.orders=orders;this.builds=builds;this.towers=towers;
        j.registerModule(new CheckpointModule("build-payments-v1",Map.of("build.quote.v1",this::install,"build.quote.spec.v1",this::addSpec,"build.payment.phase.v1",this::phase),Map.of("snapshot.build.quote.v1",this::install,"snapshot.build.quote.spec.v1",this::addSpec,"snapshot.build.quote.compact.v1",this::installCompact),this::snapshot));
        j.registerTransactionValidator(this::validateFrame);
        orders.installPaymentGuard(o->!entries.containsKey(o.payment())&&!sections.containsKey(o.section())||o.payment().equals(scope));
        builds.installRegistrationGuard(s->!sections.containsKey(s)||sections.get(s).equals(scope));
    }
    public Optional<View> view(UUID payment){journal.requireHealthy();return Optional.ofNullable(entries.get(payment)).map(this::view);}
    /** Durable debit admission, not physical currency custody. Exact section index. */
    public Optional<UUID> consumedPayment(UUID section,TowerId tower){journal.requireHealthy();return consumed(section,tower);}
    public Optional<UUID> consumedPaymentForFrame(UUID section,TowerId tower){journal.requireFrameValidation();return consumed(section,tower);}
    private Optional<UUID> consumed(UUID section,TowerId tower){var id=sections.get(section);var e=entries.get(id);return e!=null&&e.phase==Phase.CONSUMED&&e.order.section().equals(section)&&e.order.tower().equals(tower)?Optional.of(id):Optional.empty();}
    public long retainedQuoteSpecs(){journal.requireHealthy();return entries.values().stream().mapToLong(e->e.specs.size()).sum();}
    private Quote quote(Entry e){
        if(e.sectionDigest==null)return e.quote();
        var section=builds.section(e.order.section()).orElseThrow(()->new IllegalStateException("missing consumed section"));
        if(section.kind()!=e.kind||section.policy()!=e.policy||section.specs().size()!=e.size||!specDigest(e,section.specs()).equals(e.sectionDigest))throw new IllegalStateException("consumed quote section mismatch");
        return new Quote(e.order,section,e.marker,e.tender,e.pricing);
    }
    private View view(Entry e){return new View(quote(e),e.phase,e.digest);}
    private static void compact(Entry e){
        if(e.phase!=Phase.CONSUMED||e.sectionDigest!=null||e.specs.size()!=e.size)throw new IllegalStateException("invalid quote compaction");
        e.sectionDigest=specDigest(e,e.specs);e.specs=List.of();
    }
    public int unresolvedCount(){journal.requireHealthy();return unresolved.size();}
    public Optional<UUID> nextUnresolved(UUID after){journal.requireHealthy();if(unresolved.isEmpty())return Optional.empty();var n=after==null?unresolved.first():unresolved.higher(after);return Optional.of(n==null?unresolved.first():n);}
    public Transition<View> planQuote(TowerRegistry.Actor actor,Quote q,QuoteProof proof){
        journal.requirePlanning();requireBuyer(actor,q);var old=entries.get(q.order().payment());if(old!=null){if(!quote(old).equals(q))throw new IllegalArgumentException("payment ID reuse");return Transition.done(view(old));}
        if(sections.containsKey(q.section().id())||orders.paymentUsed(q.order().payment())||!proof.current(q))throw new IllegalArgumentException("quote unavailable or stale");
        var plan=preflight(actor,q);var e=new Entry(q,Phase.QUOTED,digest(plan.events()));return Transition.of(view(e),events(e,false).toList());
    }
    public Transition<View> planArm(TowerRegistry.Actor actor,UUID payment,QuoteProof proof){
        journal.requirePlanning();var e=require(payment);var q=quote(e);requireBuyer(actor,q);
        if(e.phase!=Phase.QUOTED)return Transition.done(view(e));
        if(!proof.current(q)||!digest(preflight(actor,q).events()).equals(e.digest))throw new IllegalArgumentException("stale quote; no debit authorized");
        return advance(e,Phase.ARMED);
    }
    /** Only records a completed exclusive debit, or a terminal proof that no transfer can occur. */
    public Transition<View> planObserve(UUID payment,DebitProof proof){
        journal.requirePlanning();var e=require(payment);if(e.phase!=Phase.ARMED)return Transition.done(view(e));
        return switch(Objects.requireNonNull(proof.observe(quote(e)))){case UNKNOWN->Transition.done(view(e));case EXCLUSIVE_DEBIT->advance(e,Phase.DEBITED);case TERMINAL_NOT_TAKEN->advance(e,Phase.CANCELLED);};
    }
    public Transition<View> planCancel(TowerRegistry.Actor actor,UUID payment){
        journal.requirePlanning();var e=require(payment);requireBuyer(actor,quote(e));
        if(e.phase==Phase.CANCELLED)return Transition.done(view(e));
        if(e.phase!=Phase.QUOTED)throw new IllegalArgumentException("armed or debited payment requires reconciliation");return advance(e,Phase.CANCELLED);
    }
    /** Same frame consumes the receipt, registers desired cells and creates the dedicated order.
     * A stale plan leaves DEBITED visible for reconciliation, never invents a refund or another debit. */
    public Transition<View> planConsume(UUID payment){
        journal.requirePlanning();var e=require(payment);if(e.phase==Phase.CONSUMED)return Transition.done(view(e));
        if(e.phase!=Phase.DEBITED)throw new IllegalArgumentException("no exclusive debit receipt");var q=quote(e);
        var plan=preflight(new TowerRegistry.Actor(q.order().buyer(),false),q);if(!digest(plan.events()).equals(e.digest))throw new IllegalArgumentException("debited quote changed; reconciliation required");
        var events=new ArrayList<>(plan.events());events.add(phaseEvent(e,Phase.CONSUMED));return new Transition<>(events,new View(q,Phase.CONSUMED,e.digest),plan.afterInstall());
    }
    /** Bounded driver selection. Only local expected admission rejection becomes a wait; journal faults still fence. */
    public Transition<Step> planStep(UUID payment,DebitProof proof){
        journal.requirePlanning();var e=require(payment);
        if(e.phase==Phase.ARMED){var t=planObserve(payment,proof);return new Transition<>(t.events(),new Step(!t.events().isEmpty(),t.value().phase(),t.events().isEmpty()?"PAYMENT_OUTCOME_UNKNOWN":t.value().phase().name()),t.afterInstall());}
        if(e.phase!=Phase.DEBITED)return Transition.done(new Step(false,e.phase,"PAYMENT_NOT_PENDING"));
        try{var t=planConsume(payment);return new Transition<>(t.events(),new Step(true,Phase.CONSUMED,"ORDER_ADMITTED"),t.afterInstall());}
        catch(IllegalArgumentException ex){return Transition.done(new Step(false,Phase.DEBITED,"PAYMENT_RECONCILIATION_REQUIRED: "+ex.getMessage()));}
    }
    private Transition<CrewOrders.View> preflight(TowerRegistry.Actor actor,Quote q){
        if(builds.section(q.section().id()).isPresent())throw new IllegalArgumentException("section already registered");
        if(towers.ownerAt(q.marker()).filter(q.order().tower()::equals).isEmpty())throw new IllegalArgumentException("foreign marker");
        scope=q.order().payment();try{return orders.planOrder(actor,q.order(),q.section());}finally{scope=null;}
    }
    private static void requireBuyer(TowerRegistry.Actor actor,Quote q){if(!actor.player().equals(q.order().buyer()))throw new IllegalArgumentException("wrong buyer");}
    private Entry require(UUID payment){var e=entries.get(payment);if(e==null)throw new IllegalArgumentException("unknown payment");return e;}
    private static Event phaseEvent(Entry e,Phase p){return Event.of("build.payment.phase.v1",e.order.payment(),p);}
    private static Transition<View> advance(Entry e,Phase p){return Transition.of(new View(e.quote(),p,e.digest),phaseEvent(e,p));}
    private static Entry decodeHeader(Event event){var f=event.fields();var o=CrewOrders.decode(new Event("crew.order.v1",f.subList(0,9)));var e=new Entry(o,new CellKey(f.get(9),Integer.parseInt(f.get(10)),Integer.parseInt(f.get(11)),Integer.parseInt(f.get(12))),new Coins(Long.parseLong(f.get(13)),Long.parseLong(f.get(14))),f.get(15),f.get(16),Kind.valueOf(f.get(17)),Policy.valueOf(f.get(18)),Integer.parseInt(f.get(19)),Phase.valueOf(f.get(20)));
        return e;}
    private void install(Event event){installEntry(decodeHeader(event));}
    private void installCompact(Event event){
        if(event.fields().size()!=22)throw new IllegalStateException("invalid compact quote fields");
        var e=decodeHeader(event);e.sectionDigest=event.fields().get(21);
        if(e.phase!=Phase.CONSUMED||!e.sectionDigest.matches("[0-9a-f]{64}"))throw new IllegalStateException("invalid compact quote");
        e.specs=List.of();installEntry(e);
    }
    private void installEntry(Entry e){var o=e.order;if(entries.putIfAbsent(o.payment(),e)!=null||sections.putIfAbsent(o.section(),o.payment())!=null)throw new IllegalStateException("duplicate quote");index(e);}
    private void addSpec(Event event){var e=require(sections.get(UUID.fromString(event.fields().getFirst())));if(e.sectionDigest!=null||e.specs.size()>=e.size)throw new IllegalStateException("extra quote cell");e.specs.add(BuildPlanRegistry.decodeSpec(event));}
    private void phase(Event event){var e=require(UUID.fromString(event.fields().getFirst()));var next=Phase.valueOf(event.fields().get(1));if(!legal(e.phase,next))throw new IllegalStateException("illegal payment transition");e.phase=next;if(next==Phase.CONSUMED)compact(e);index(e);}
    private static boolean legal(Phase old,Phase next){return switch(old){case QUOTED->next==Phase.ARMED||next==Phase.CANCELLED;case ARMED->next==Phase.DEBITED||next==Phase.CANCELLED;case DEBITED->next==Phase.CONSUMED;default->false;};}
    private void index(Entry e){if(e.phase==Phase.ARMED||e.phase==Phase.DEBITED)unresolved.add(e.order.payment());else unresolved.remove(e.order.payment());}
    private void validateFrame(List<Event> frame){
        validateQuoteFrame(frame);
        var consumed=new HashSet<UUID>();var phases=new HashSet<UUID>();
        for(var f:frame)if(f.kind().equals("build.payment.phase.v1")){
            UUID id=UUID.fromString(f.fields().getFirst());var e=require(id);var next=Phase.valueOf(f.fields().get(1));if(!phases.add(id)||!legal(e.phase,next))throw new IllegalArgumentException("invalid payment phase");
            if(next==Phase.CONSUMED){consumed.add(id);if(!digest(frame.stream().filter(x->x!=f).toList()).equals(e.digest))throw new IllegalArgumentException("consume requires exact quoted order frame");}
        }
        for(var f:frame){if(f.kind().equals("crew.order.v1")){var o=CrewOrders.decode(f);if((entries.containsKey(o.payment())||sections.containsKey(o.section()))&&!consumed.contains(o.payment()))throw new IllegalArgumentException("reserved payment must be consumed atomically");}
            if(f.kind().equals("build.section.v1")){var id=sections.get(UUID.fromString(f.fields().getFirst()));if(id!=null&&!consumed.contains(id))throw new IllegalArgumentException("reserved section must be consumed atomically");}}
    }
    private void validateQuoteFrame(List<Event> frame){
        var headers=frame.stream().filter(f->f.kind().equals("build.quote.v1")).toList();
        var specs=frame.stream().filter(f->f.kind().equals("build.quote.spec.v1")).toList();
        if(headers.isEmpty()&&specs.isEmpty())return;
        if(headers.size()!=1||frame.size()!=1+specs.size()||frame.getFirst()!=headers.getFirst())throw new IllegalArgumentException("quote must be one complete frame");
        var e=decodeHeader(headers.getFirst());
        if(e.phase!=Phase.QUOTED||entries.containsKey(e.order.payment())||sections.containsKey(e.order.section())||!e.digest.matches("[0-9a-f]{64}"))throw new IllegalArgumentException("invalid quote admission");
        for(var f:specs){if(!f.fields().getFirst().equals(e.order.section().toString()))throw new IllegalArgumentException("foreign quote spec");e.specs.add(BuildPlanRegistry.decodeSpec(f));}
        e.quote();
    }
    public void validateRestored(){journal.requireHealthy();for(var e:entries.values()){
        var q=quote(e);if(!e.digest.matches("[0-9a-f]{64}"))throw new IllegalStateException("invalid quote digest");var order=orders.view(q.section().id());if(e.phase==Phase.CONSUMED){if(order.isEmpty()||!order.get().order().equals(q.order())||!builds.section(q.section().id()).filter(q.section()::equals).isPresent())throw new IllegalStateException("orphan payment consumption");if(e.sectionDigest==null)compact(e);}
        else if(order.isPresent()||builds.section(q.section().id()).isPresent()||orders.paymentUsed(q.order().payment()))throw new IllegalStateException("unconsumed payment reused");
    }}
    private static Stream<Event> events(Entry e,boolean snapshot){var m=e.marker;var f=new ArrayList<>(CrewOrders.orderEvent("crew.order.v1",e.order,false).fields());for(var v:List.of(m.dimension(),m.x(),m.y(),m.z(),e.tender.coins(),e.tender.notes(),e.pricing,e.digest,e.kind,e.policy,e.size,e.phase))f.add(v.toString());
        if(e.sectionDigest!=null){if(!snapshot)throw new IllegalStateException("compact quote is snapshot only");f.add(e.sectionDigest);return Stream.of(new Event("snapshot.build.quote.compact.v1",f));}
        e.quote();return Stream.concat(Stream.of(new Event(snapshot?"snapshot.build.quote.v1":"build.quote.v1",f)),specEvents(e,e.specs,snapshot?"snapshot.build.quote.spec.v1":"build.quote.spec.v1"));}
    private static Stream<Event> specEvents(Entry e,List<Spec> specs,String kind){return specs.stream().map(s->BuildPlanRegistry.taskEvent(kind,new Task(e.order.section(),e.order.tower(),e.kind,s,State.PENDING)));}
    private static String specDigest(Entry e,List<Spec> specs){return digest(specEvents(e,specs,"build.quote.spec.v1").toList());}
    private Stream<Event> snapshot(){return entries.values().stream().flatMap(e->events(e,true));}
    private static String digest(List<Event> events){try{var d=MessageDigest.getInstance("SHA-256");for(var e:events){update(d,e.kind());update(d,Integer.toString(e.fields().size()));for(var f:e.fields())update(d,f);}return HexFormat.of().formatHex(d.digest());}catch(NoSuchAlgorithmException ex){throw new AssertionError(ex);}}
    private static void update(MessageDigest d,String value){var bytes=value.getBytes(StandardCharsets.UTF_8);d.update(ByteBuffer.allocate(4).putInt(bytes.length).array());d.update(bytes);}
}
