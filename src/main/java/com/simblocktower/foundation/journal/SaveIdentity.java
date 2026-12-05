package com.simblocktower.foundation.journal;

import java.util.*;
import java.util.stream.Stream;

/** One identity and world-session boundary owner. A matching native marker is a provenance
 * prerequisite, never a proof that a particular chunk, body or scheduled input is current. */
public final class SaveIdentity {
    /** Exact journal boundary recorded in the native save, not a path or a wall-clock timestamp. */
    public record WorldBoundary(UUID save,UUID session,long sequence,String evidenceDigest){
        public WorldBoundary{Objects.requireNonNull(save);Objects.requireNonNull(session);if(sequence<1||evidenceDigest==null||!evidenceDigest.matches("[0-9a-f]{64}"))throw new IllegalArgumentException("world boundary sequence/digest");}
    }
    public record WorldStartup(UUID save,Optional<WorldBoundary> marker,boolean fresh){
        public WorldStartup{Objects.requireNonNull(save);Objects.requireNonNull(marker);if(fresh&&marker.isPresent()||marker.filter(b->!b.save().equals(save)).isPresent())throw new IllegalArgumentException("native world marker shape");}
    }
    private static final String OPEN="save.world.open.v1",SEAL="save.world.seal.v1",STATE="snapshot.save.world.v1";
    private final JournalEngine journal;
    private UUID identity,worldSession;
    private WorldBoundary sealed;
    // Immutable for this runtime after start; NOT persisted as current authority.
    private WorldBoundary matchedStartup;
    private boolean worldStarted;
    public SaveIdentity(JournalEngine journal) {
        this.journal=Objects.requireNonNull(journal);
        journal.registerModule(new CheckpointModule("save-identity-v1",
                Map.of("save.bind.v1",this::restore,OPEN,this::open,SEAL,this::seal),
                Map.of("snapshot.save.bind.v1",this::restore,STATE,this::restoreWorld),this::snapshot));
        journal.registerTransactionValidator(this::validateFrame);
    }
    private void restore(Event e){
        if(identity!=null)throw new IllegalStateException("duplicate save binding");
        identity=UUID.fromString(e.fields().getFirst());
    }
    /** Only at startup, before any boot commit. Null is legacy/headless test mode, not a bound save. */
    public void verifyOrBind(UUID expected){
        journal.requireHealthy();
        if(identity!=null){if(!identity.equals(expected))throw new IllegalStateException("save identity mismatch");return;}
        if(expected==null)return;
        if(journal.sequence()!=0)throw new IllegalStateException("unbound existing journal; explicit migration required");
        journal.execute(()->Transition.of(true,Event.of("save.bind.v1",expected)));
    }
    public Optional<UUID> identity(){journal.requireHealthy();return Optional.ofNullable(identity);}
    /** Lifecycle startup, before the ordinary scheduler boot. An old matching marker is
     * consumed by the new durable OPEN. An unsealed, copied, stale or absent marker cannot
     * grant restart provenance. Headless/legacy startup never opens a world session. */
    public void startWorldSession(WorldStartup startup){
        journal.requireHealthy();Objects.requireNonNull(startup);
        if(worldStarted||startup.fresh()!=(identity==null))throw new IllegalStateException("native marker/journal binding missing or already open");
        verifyOrBind(startup.save());
        var previous=startup.marker().filter(b->b.equals(sealed)&&b.sequence()==journal.sequence()).orElse(null);
        var session=UUID.randomUUID();journal.execute(()->Transition.of(true,Event.of(OPEN,identity,session)));
        matchedStartup=previous;worldStarted=true;
    }
    /** Safe owner-thread session metadata even while an unrelated append is in flight. */
    public Optional<WorldBoundary> matchedStartupBoundary(){journal.checkThread();return Optional.ofNullable(matchedStartup);}
    boolean boundTo(JournalEngine candidate){return journal==candidate;}
    /** Last command at shutdown, after normal lane drain. Publish the exact returned boundary
     * only after its ACK. The native save must still persist its own marker and chunks. */
    public Transition<WorldBoundary> planSealWorldSession(String evidenceDigest){
        journal.requirePlanning();if(!worldStarted||sealed!=null)throw new IllegalStateException("no open world session");
        var boundary=new WorldBoundary(identity,worldSession,Math.addExact(journal.sequence(),1),evidenceDigest);
        return Transition.of(boundary,Event.of(SEAL,boundary.save(),boundary.session(),boundary.sequence(),boundary.evidenceDigest()));
    }
    private void validateFrame(List<Event> events){
        for(var e:events){if(!e.kind().equals(OPEN)&&!e.kind().equals(SEAL))continue;
            journal.requireFrameValidation();var f=e.fields();if(events.size()!=1||identity==null||!identity.toString().equals(f.getFirst()))throw new IllegalArgumentException("world boundary save/frame mismatch");
            if(e.kind().equals(OPEN)){if(f.size()!=2||UUID.fromString(f.get(1)).equals(worldSession))throw new IllegalArgumentException("world session reuse");}
            else if(f.size()!=4||!f.get(3).matches("[0-9a-f]{64}")||sealed!=null||worldSession==null||!worldSession.toString().equals(f.get(1))||Long.parseLong(f.get(2))!=Math.addExact(journal.sequence(),1))throw new IllegalArgumentException("world boundary not at exact seal sequence");
        }
    }
    private void open(Event e){worldSession=UUID.fromString(e.fields().get(1));sealed=null;}
    private void seal(Event e){var f=e.fields();sealed=new WorldBoundary(UUID.fromString(f.getFirst()),UUID.fromString(f.get(1)),Long.parseLong(f.get(2)),f.get(3));}
    private void restoreWorld(Event e){
        if(identity==null||worldSession!=null)throw new IllegalStateException("invalid world session snapshot");var f=e.fields();worldSession=UUID.fromString(f.getFirst());long seq=Long.parseLong(f.get(1));
        if(seq<0||seq>journal.sequence())throw new IllegalStateException("invalid world seal snapshot sequence");if(seq>0)sealed=new WorldBoundary(identity,worldSession,seq,f.get(2));else if(!f.get(2).isEmpty())throw new IllegalStateException("digest without world seal");
    }
    private Stream<Event> snapshot(){
        var binding=identity==null?Stream.<Event>empty():Stream.of(Event.of("snapshot.save.bind.v1",identity));
        return worldSession==null?binding:Stream.concat(binding,Stream.of(Event.of(STATE,worldSession,sealed==null?0:sealed.sequence(),sealed==null?"":sealed.evidenceDigest())));
    }
}
