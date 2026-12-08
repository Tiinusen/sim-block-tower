package com.simblocktower.foundation;

import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.lift.*;
import com.simblocktower.foundation.lift.LiftFleet.*;
import com.simblocktower.foundation.lift.LiftTypes.*;
import com.simblocktower.foundation.world.*;
import java.nio.file.*;
import java.util.*;
import java.util.random.RandomGenerator;

/** Actual sealed native-return journal on disposable copy. Native physical proof
 * is deliberately denied or supplied by a synthetic test port, never inferred
 * from a persisted receipt. */
public final class OpenDockRecoveryCheck {
    private static int checks;
    private static void ok(boolean b,String why){if(!b)throw new AssertionError(why);checks++;System.out.println("PASS "+why);}
    private static UUID id(String s){return UUID.fromString(s);}
    private static final UUID SERVICE=id("00000000-0000-07ef-0000-000000000004"),CAR=id("cf644441-5ab5-34c6-9f13-9acec76247a0"),PLAYER=id("380df991-f603-344c-a090-369bad2a924a");
    private static final UUID SAVE=id("2db18295-4b0b-4ca3-b0f6-10c37da3383b"),SESSION=id("049c1b94-045f-46f3-a26c-33a0ba8e1b84");
    private static final SaveIdentity.WorldBoundary SEAL=new SaveIdentity.WorldBoundary(SAVE,SESSION,7307,"e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855");
    private static final EvidencePort DENIED=(check,a,s,c,affected,custody)->Proof.DENIED;
    private static final EvidencePort SYNTHETIC=(check,a,s,c,affected,custody)->Proof.PHYSICAL;
    private static Action action(BusinessEconomySuite.H h){return h.r.lifts.action(CAR).orElseThrow();}
    private static SimulationRoot reopen(Path path,SaveIdentity.WorldBoundary seal)throws Exception{return new SimulationRoot(new FileJournal(path),RandomGenerator.getDefault(),null,new SaveIdentity.WorldStartup(SAVE,Optional.of(seal),false));}
    private static Car phase(Car c,Phase phase){return new Car(c.id(),c.service(),c.station(),phase==Phase.MOVING?UUID.randomUUID():null,c.direction(),phase,c.revision(),c.due(),phase==Phase.PARKING?UUID.randomUUID():null);}
    private static Ticket ticket(Ticket t,UUID car,UUID service,UUID from,UUID to,TicketState state){return new Ticket(t.person(),t.trip(),t.leg(),service,from,to,t.order(),state,car,t.kind());}
    private static void roles(Car c,Ticket t){
        var exiting=OpenDockRecovery.role(c,t).orElseThrow();ok(exiting==OpenDockRecovery.Role.EXITING,"actual destination RIDING role is EXITING");
        ok(OpenDockRecovery.arm(exiting,false).orElseThrow()==false&&OpenDockRecovery.arm(exiting,true).orElseThrow()==false,"exiting rider remains disarmed inside or outside deep cabin");
        var retained=ticket(t,CAR,SERVICE,c.station(),t.from(),TicketState.RIDING);
        var retain=OpenDockRecovery.role(c,retained).orElseThrow();ok(retain==OpenDockRecovery.Role.RETAINED,"other destination rider retains custody");
        ok(OpenDockRecovery.arm(retain,false).isEmpty()&&OpenDockRecovery.arm(retain,true).orElseThrow(),"retained rider must be deep and armed");
        var offered=ticket(t,CAR,SERVICE,c.station(),t.from(),TicketState.OFFERED);
        var board=phase(c,Phase.BOARD);ok(OpenDockRecovery.role(c,offered).isEmpty(),"no offered role during ALIGHT");
        ok(OpenDockRecovery.role(board,offered).orElseThrow()==OpenDockRecovery.Role.BOARDING,"boarding offer at current origin");
        ok(!OpenDockRecovery.arm(OpenDockRecovery.Role.BOARDING,false).orElseThrow()&&OpenDockRecovery.arm(OpenDockRecovery.Role.BOARDING,true).orElseThrow(),"boarding role arms only deep");
        ok(OpenDockRecovery.role(board,t).isEmpty(),"arrived rider not treated as BOARD custody");
        ok(OpenDockRecovery.role(board,retained).orElseThrow()==OpenDockRecovery.Role.RETAINED,"BOARD retains through rider");
        ok(OpenDockRecovery.role(board,t.withState(TicketState.OFFERED)).isEmpty(),"offer from different origin rejected");
        ok(OpenDockRecovery.role(c,t.withState(TicketState.WAITING)).isEmpty(),"waiting ticket is not custody");
        ok(OpenDockRecovery.role(c,ticket(t,UUID.randomUUID(),SERVICE,t.from(),t.to(),TicketState.RIDING)).isEmpty(),"wrong car rejected");
        ok(OpenDockRecovery.role(c,ticket(t,CAR,UUID.randomUUID(),t.from(),t.to(),TicketState.RIDING)).isEmpty(),"wrong service rejected");
        for(var p:Phase.values())if(p!=Phase.ALIGHT&&p!=Phase.BOARD)ok(!OpenDockRecovery.supported(p)&&OpenDockRecovery.role(phase(c,p),t).isEmpty(),"no open-dock recovery in "+p);
    }
    private static CellGroup group(CellGroup g,OperationId id,TowerId owner,UUID subject,long revision,String command,List<CellGroup.Delta> deltas){return new CellGroup(id,owner,subject,revision,g.session(),g.epoch(),command,deltas);}
    private static CellGroup replace(CellGroup g,int i,CellGroup.Delta d){var list=new ArrayList<>(g.cells());list.set(i,d);return group(g,g.id(),g.tower(),g.subject(),g.revision(),g.command(),list);}
    private static WorldMutationGateway.GroupEntry verified(CellGroup g){return new WorldMutationGateway.GroupEntry(g,WorldMutationGateway.Phase.VERIFIED,"test receipt");}
    private static void receipts(SimulationRoot r,Car c,Action a,CellGroup g){
        var s=r.lifts.service(SERVICE).orElseThrow();var l=r.lifts.layout(SERVICE).orElseThrow();
        var opening=new Action(CAR,g.revision(),a.session(),a.observationEpoch(),Phase.OPENING);
        java.util.function.Predicate<CellGroup> valid=x->OpenDockRecovery.matches(s,l,c.station(),opening,verified(x),d->true);
        ok(valid.test(g),"actual original receipt has exact closed/open geometry and support");
        ok(!OpenDockRecovery.matches(s,l,c.station(),opening,verified(g),d->false),"changed current baseline denies receipt");
        for(var p:WorldMutationGateway.Phase.values())if(p!=WorldMutationGateway.Phase.VERIFIED)ok(!OpenDockRecovery.matches(s,l,c.station(),opening,new WorldMutationGateway.GroupEntry(g,p,"test"),d->true),"nonverified phase rejected: "+p);
        ok(!valid.test(group(g,new OperationId(UUID.randomUUID()),g.tower(),g.subject(),g.revision(),g.command(),g.cells())),"wrong operation id rejected");
        ok(!valid.test(group(g,g.id(),new TowerId(UUID.randomUUID()),g.subject(),g.revision(),g.command(),g.cells())),"wrong tower rejected");
        ok(!valid.test(group(g,g.id(),g.tower(),UUID.randomUUID(),g.revision(),g.command(),g.cells())),"wrong car subject rejected");
        ok(!valid.test(group(g,g.id(),g.tower(),g.subject(),g.revision()+1,g.command(),g.cells())),"wrong opening revision rejected");
        ok(!valid.test(group(g,g.id(),g.tower(),g.subject(),g.revision(),"other",g.cells())),"wrong effect command rejected");
        ok(!OpenDockRecovery.matches(s,l,s.stations().getFirst().node(),opening,verified(g),d->true),"wrong station rejected");
        ok(!OpenDockRecovery.matches(s,l,c.station(),new Action(CAR,g.revision(),a.session(),a.observationEpoch(),Phase.CLOSING),verified(g),d->true),"closing action rejected");
        int leaf=-1,support=-1;for(int i=0;i<g.cells().size();i++)if(g.cells().get(i).changes())leaf=i;else support=i;
        var d=g.cells().get(leaf);var u=g.cells().get(support);
        ok(!valid.test(replace(g,leaf,new CellGroup.Delta(d.key(),d.revision(),d.after(),d.before()))),"reversed leaf effect rejected");
        ok(!valid.test(replace(g,leaf,new CellGroup.Delta(d.key(),d.revision(),"air",d.after()))),"incorrect original leaf rejected");
        ok(!valid.test(replace(g,support,new CellGroup.Delta(u.key(),u.revision(),"air","air"))),"missing support material rejected");
        var missing=new ArrayList<>(g.cells());missing.remove(support);ok(!valid.test(group(g,g.id(),g.tower(),g.subject(),g.revision(),g.command(),missing)),"incomplete support scope rejected");
        ok(!valid.test(replace(g,support,new CellGroup.Delta(new CellKey(u.key().dimension(),u.key().x()+100,u.key().y(),u.key().z()),u.revision(),u.before(),u.after()))),"extra/foreign cell scope rejected");
    }
    public static void main(String[] args)throws Exception{
        Path source=Path.of(args[0]),copy=Path.of(args[1]);byte[] original=Files.readAllBytes(source);Files.copy(source,copy);
        SaveIdentity.WorldBoundary next;
        try(var h=new BusinessEconomySuite.H(reopen(copy,SEAL))){
            var r=h.r;var a=action(h);var c=r.lifts.car(CAR).orElseThrow();var t=r.lifts.ticket(PLAYER).orElseThrow();long seq=r.sequence();
            ok(r.saveIdentity.matchedStartupBoundary().orElseThrow().equals(SEAL),"exact actual native seal matched on copied journal");
            ok(c.phase()==Phase.ALIGHT&&c.revision()==38&&t.state()==TicketState.RIDING&&t.order()==3&&r.lifts.manifest(CAR).equals(List.of(t)),"actual unfinished exit custody restored unchanged");
            ok(!r.lifts.reconciledCar(CAR),"actual replay is not physical authority");
            var g=OpenDockRecovery.reviewed(r,a).orElseThrow();ok(g.revision()==37&&g.cells().size()==6,"actual original opening group 37 recovered with all six cells");
            ok(r.sequence()==seq&&!r.lifts.reconciledCar(CAR),"receipt review neither writes nor arms");
            ok(OpenDockRecovery.reviewed(r,new Action(CAR,a.revision()-1,a.session(),a.observationEpoch(),a.phase())).isEmpty(),"stale revision denied");
            ok(OpenDockRecovery.reviewed(r,new Action(CAR,a.revision(),UUID.randomUUID(),a.observationEpoch(),a.phase())).isEmpty(),"stale session denied");
            ok(OpenDockRecovery.reviewed(r,new Action(CAR,a.revision(),a.session(),a.observationEpoch()+1,a.phase())).isEmpty(),"stale observation epoch denied");
            roles(c,t);receipts(r,c,a,g);
            ok(h.run(()->r.lifts.planExit(a,SYNTHETIC)).outcome()==Outcome.STALE,"even synthetic EXIT cannot advance unarmed car");
            ok(h.run(()->r.lifts.planReconcile(a,DENIED)).outcome()==Outcome.BLOCKED&&!r.lifts.reconciledCar(CAR)&&r.sequence()==seq,"receipt alone and denied physical sample leave car unarmed");
            ok(h.run(()->r.lifts.planReconcile(a,(check,x,s,v,f,m)->Proof.OFFSCREEN)).outcome()==Outcome.BLOCKED,"offscreen proof cannot rejoin player custody");
            ok(h.run(()->r.lifts.planReconcile(a,SYNTHETIC)).outcome()==Outcome.PROGRESSED&&r.lifts.reconciledCar(CAR)&&r.sequence()==seq,"explicit synthetic fresh physical port arms without durable phase or ticket event");
            ok(OpenDockRecovery.reviewed(r,a).isEmpty(),"reconciled car no longer enters recovery review");
            ok(h.run(()->r.lifts.planExit(a,DENIED)).outcome()==Outcome.BLOCKED&&r.lifts.ticket(PLAYER).orElseThrow().equals(t)&&r.sequence()==seq,"rejoin does not complete EXIT; independently denied exit retains custody");
            ok(h.run(()->r.lifts.planExit(a,SYNTHETIC)).reason().equals("ALIGHT_COMPLETE"),"ordinary EXIT command only after separately supplied synthetic proof");
            ok(r.lifts.ticket(PLAYER).isEmpty()&&r.lifts.car(CAR).orElseThrow().phase()==Phase.BOARD&&r.sequence()==seq+1,"exact one exit transition removes original ticket and advances BOARD");
            ok(h.run(()->r.lifts.planExit(a,SYNTHETIC)).outcome()==Outcome.STALE&&r.sequence()==seq+1,"old exit action cannot complete twice");
            next=h.run(()->r.saveIdentity.planSealWorldSession(SEAL.evidenceDigest()));
        }
        try(var h=new BusinessEconomySuite.H(reopen(copy,next))){
            var r=h.r;var a=action(h);long seq=r.sequence();ok(r.lifts.car(CAR).orElseThrow().phase()==Phase.BOARD&&!r.lifts.reconciledCar(CAR)&&r.lifts.ticket(PLAYER).isEmpty(),"synthetically completed exit replays once without rearming");
            var g=OpenDockRecovery.reviewed(r,a).orElseThrow();ok(g.revision()==37&&r.sequence()==seq,"BOARD keeps same original opening receipt after exit revision advance");
        }
        ok(Arrays.equals(original,Files.readAllBytes(source)),"actual original native-return journal unchanged byte for byte");
        System.out.println("OPEN_DOCK_RECOVERY_CHECKS="+checks+"; NATIVE_REJOIN_NOT_RUN; SYNTHETIC_EXIT_NOT_NATIVE_EVIDENCE");
    }
}
