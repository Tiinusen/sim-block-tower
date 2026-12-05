package com.simblocktower.foundation;

import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.calendar.CalendarTimeline;
import com.simblocktower.foundation.construction.*;
import com.simblocktower.foundation.construction.BuildPlanRegistry.*;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.economy.TreasuryRecord.Coins;
import com.simblocktower.foundation.economy.TreasuryRecord.Receipt;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.navigation.RouteNetwork.*;
import com.simblocktower.foundation.person.PersonRegistry.*;
import com.simblocktower.foundation.person.TripCoordinator;
import com.simblocktower.foundation.tower.TowerRegistry.Actor;
import com.simblocktower.foundation.tower.TowerGeometry.*;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.*;
import static com.simblocktower.foundation.business.CashTypes.*;

/** Real production reducers, route/agenda/build/treasury interfaces. Proof ports are explicitly fixtures, not Minecraft evidence. */
public final class BusinessEconomySuite {
    private static int checks,groups;
    static int fixtureChecks(){return checks;}
    private static UUID id(long n){return new UUID(905,n);}
    private static TowerId tower(int t){return new TowerId(id(t));}
    private static Actor member(int t){return new Actor(id(100+t),false);}
    private static final Actor HOST=new Actor(id(0),true);
    private static UUID node(int t,int n){return id(10000+t*100+n);}
    private static UUID room(int t,int n){return id(20000+t*100+n);}
    private static UUID manager(int t,int n){return id(30000+t*100+n);}
    private static final ReceptionBook.Qualification QUAL=s->true;
    private static final ReceptionBook.Presence PRESENT=(p,n)->true;
    private static final OfficeBook.KeyProof KEY=(k,o,a,b)->true;
    private static final CustodyProof PROOF=w->true;
    private static final Set<Mode> WALK=Set.of(Mode.WALK);
    private static void ok(boolean b,String message){checks++;if(!b)throw new AssertionError(message);}
    private static void pass(String s){groups++;System.out.println("PASS_JVM_BUSINESS "+s);}
    static final class H implements AutoCloseable{
        final SimulationRoot r;final AsyncCommandLane lane;final FoundationSuite.World world=new FoundationSuite.World();
        PeriodProof periodProof=(o,p,d)->RevenueProof.QUALIFIED;
        H(JournalStore store)throws Exception{this(new SimulationRoot(store));}
        H(SimulationRoot root){r=root;lane=r.enableRuntime(32);}
        <T>T run(Supplier<Transition<T>> plan)throws Exception{var t=lane.submit(plan).orElseThrow();waitFor(t);ok(t.state()==AsyncCommandLane.State.SUCCEEDED,"command "+t.state()+": "+t.reason());return t.value();}
        void reject(Supplier<Transition<?>> plan)throws Exception{var t=lane.submit(plan::get).orElseThrow();waitFor(t);ok(t.state()==AsyncCommandLane.State.REJECTED,"must reject: "+t.state()+" "+t.reason());}
        void waitFor(AsyncCommandLane.Ticket<?> t)throws Exception{long end=System.nanoTime()+TimeUnit.SECONDS.toNanos(10);while(t.state()==AsyncCommandLane.State.QUEUED||t.state()==AsyncCommandLane.State.PERSISTING){lane.pump();if(System.nanoTime()>end)throw new AssertionError("lane deadline");Thread.yield();}}
        long now(){return r.calendar.state().orElseThrow().cursor();}
        void advance(long target)throws Exception{
            for(int steps=0;steps<10000;steps++){
                var next=r.calendar.next().orElse(null);
                if(next!=null&&next.due().orElseThrow()<=now()){
                    UUID room=UUID.fromString(next.id().substring("office-rent:".length()));run(()->r.cash.planDue(room,next.generation(),QUAL,periodProof));continue;
                }
                if(now()>=target)return;
                run(()->r.calendar.planAdvance(target,100000,false));
            }throw new AssertionError("calendar progress bound");
        }
        void tick(int n){for(int i=0;i<n;i++)r.cash.normalPost();}
        OfficeBook.Office office(int t,int n){return r.offices.office(room(t,n)).orElseThrow();}
        SourceKey key(int t,int n){var o=office(t,n);return new SourceKey(o.layout().room(),o.keyGeneration());}
        Source source(int t,int n){return r.cash.source(key(t,n)).orElseThrow();}
        Lot lot(long serial){return r.cash.lot(serial).orElseThrow();}
        long balance(int t){return r.treasury.account(tower(t)).orElseThrow().contents().value();}
        void setup(int t,int slots,int limit)throws Exception{setup(t,slots,limit,false);}
        void setup(int t,int slots,int limit,boolean distinctApplicant)throws Exception{
            run(()->r.towers.planIssue(HOST,id(t),member(t).player()));
            run(()->r.towers.planPlace(member(t),id(t),0,"Tower "+t,new Placement(new CellKey("world",t*32,64,0),Facing.NORTH,new Template(12,5,5,10),new HeightLimits(-64,320))));
            run(()->r.towers.planStart(HOST,0));
            for(int n=0;n<9;n++){final int i=n;run(()->r.routes.planNode(new Node(node(t,i),tower(t),new CellKey("world",t*32+i,64,0),NodeKind.INTERIOR)));}
            for(int from=0;from<9;from++)for(int to=0;to<9;to++)if(from!=to){final int a=from,b=to;run(()->r.routes.planEdge(new Edge(id(100000+t*10000+a*100+b),node(t,a),node(t,b),Mode.WALK,1,1,true)));}
            var rec=section(t,0,Kind.RECEPTION);var layout=new ReceptionBook.Layout(tower(t),rec.id(),List.of(node(t,0),node(t,1),node(t,2),node(t,3)),node(t,4),node(t,5),distinctApplicant?node(t,8):null);
            run(()->r.builds.planRegister(rec));reject(()->r.reception.planRegister(layout,QUAL));finish(rec);reject(()->r.reception.planRegister(layout,s->false));
            if(distinctApplicant){run(()->r.commissioning.planDeclare(RoomCommissioning.Intent.reception(layout)));ok(run(()->r.commissioning.planStep(rec.id(),world,QUAL)).progressed(),"seven-node reception commissioned through common coordinator");}
            else run(()->r.reception.planRegister(layout,QUAL));
            for(var role:ReceptionBook.Role.values()){
                UUID person=id(40000+t*100+role.ordinal());var p=run(()->r.people.planCreate(person,role.name(),Depth.PERSISTENT,layout.station(role)));
                run(()->r.people.planEmployment(person,p.revision(),new Job(Employment.TOWER,tower(t),role.name())));run(()->r.reception.planAssign(tower(t),role,person,0));
                ok(r.reception.staffedAt(tower(t),role,QUAL,PRESENT),"staff station qualified");
            }
            run(()->r.treasury.planOpen(tower(t),slots,limit));
        }
        Section section(int t,int n,Kind kind){return new Section(id(50000+t*100+n),tower(t),kind,Policy.STRICT,List.of(new Spec(new CellKey("world",t*32+n,65,1),"stone",List.of())));}
        void finish(Section s)throws Exception{
            var cell=s.specs().getFirst().cell();var token=r.buildAssignments.assign(id(99999),s.tower(),s.id(),cell,1000).orElseThrow();
            for(int n=0;n<10;n++){var result=run(()->r.buildExecutor.planStep(token,world,(w,o)->CellWorkDriver.Access.ALLOW));if(result.status()==CellWorkDriver.Status.VERIFIED)return;}
            throw new AssertionError("section not verified");
        }
        void registerRoom(int t,int n)throws Exception{
            var s=section(t,n,Kind.ROOM);var layout=new OfficeBook.Layout(room(t,n),tower(t),s.id(),node(t,5+n));
            run(()->r.builds.planRegister(s));reject(()->r.offices.planRegister(layout,QUAL));finish(s);run(()->r.offices.planRegister(layout,QUAL));
        }
        void lease(int t,int n,long rent,long first,long interval)throws Exception{
            registerRoom(t,n);var o=office(t,n);var loan=run(()->r.offices.planCheckout(o.layout().room(),o.revision(),member(t),QUAL,PRESENT,KEY));
            reject(()->r.offices.planCheckout(o.layout().room(),o.revision(),member(t),QUAL,PRESENT,KEY));
            run(()->r.people.planCreate(manager(t,n),"Manager",Depth.VISITOR,node(t,0)));
            var terms=new OfficeBook.Terms(rent,first,interval,"fixture-v1");
            reject(()->r.offices.planAccept(o.layout().room(),loan.revision(),loan.keyGeneration(),member(t),manager(t,n),terms,QUAL,(office,applicant,offer)->false,KEY));
            var moving=run(()->r.offices.planAccept(o.layout().room(),loan.revision(),loan.keyGeneration(),member(t),manager(t,n),terms,QUAL,(office,applicant,offer)->true,KEY));
            ok(moving.phase()==OfficeBook.Phase.MOVING_IN&&r.people.person(manager(t,n)).orElseThrow().depth()==Depth.PERSISTENT,"lease promotes manager, not active yet");
            reject(()->r.offices.planActivate(o.layout().room(),moving.revision(),QUAL,PRESENT));
            var trip=run(()->r.offices.planMoveIn(o.layout().room(),moving.revision(),WALK,64));arrive(trip);
            run(()->r.offices.planActivate(o.layout().room(),moving.revision(),QUAL,PRESENT));
            ok(r.calendar.series(OfficeBook.rentSeries(o.layout().room())).isPresent(),"agenda registered atomically with activation");
        }
        void arrive(TripCoordinator.Trip trip)throws Exception{advance(trip.due());var result=run(()->r.trips.planOffscreen(trip.person(),trip.serial(),trip.index(),(p,t)->true));ok(result.status()==TripCoordinator.Status.ARRIVED,"fixture arrival");}
        Lot pickup(int t,int n)throws Exception{var s=source(t,n);var assigned=run(()->r.cash.planAssignLot(s.key(),s.revision(),PRESENT));return run(()->r.cash.planConfirmPickup(assigned.serial(),assigned.revision(),PRESENT,PROOF));}
        Lot queue(Lot l)throws Exception{var trip=run(()->r.cash.planTravelToQueue(l.serial(),l.revision(),WALK,64));arrive(trip);return run(()->r.cash.planQueue(l.serial(),l.revision(),QUAL,PRESENT,PROOF));}
        Lot start(Lot l)throws Exception{var trip=run(()->r.cash.planTravelToService(l.serial(),l.revision(),WALK,64));arrive(trip);return run(()->r.cash.planStartService(l.serial(),l.revision(),QUAL,PRESENT,PROOF));}
        void deposit(Lot l)throws Exception{ok(run(()->r.cash.planDeposit(l.serial(),l.revision(),QUAL,PRESENT,PROOF))==Outcome.DEPOSITED,"settlement");}
        void returnKey(int t,int n)throws Exception{var o=office(t,n);var disabled=run(()->r.offices.planDisable(o.layout().room(),o.revision(),member(t)));reject(()->r.offices.planReturn(o.layout().room(),disabled.revision(),disabled.keyGeneration(),disabled.holder(),KEY,PRESENT));var trip=run(()->r.offices.planReturnTrip(o.layout().room(),disabled.revision(),WALK,64));arrive(trip);run(()->r.offices.planReturn(o.layout().room(),disabled.revision(),disabled.keyGeneration(),disabled.holder(),KEY,PRESENT));ok(r.offices.office(o.layout().room()).orElseThrow().phase()==OfficeBook.Phase.DISABLED,"key returned after trip");}
        @Override public void close()throws Exception{lane.stopAccepting();r.close();}
    }
    private static void integration(Path dir)throws Exception{
        Path path=dir.resolve("business-journal"),cp=dir.resolve("business-checkpoint");long dropped,paid;SourceKey a,b;
        try(var h=new H(new FileJournal(path))){
            h.setup(1,4,64);h.setup(2,1,1);h.lease(1,1,999,100,100);h.lease(1,2,100000,100,100);h.lease(2,1,1000,100,100);
            a=h.key(1,1);b=h.key(1,2);h.advance(100);
            ok(h.source(1,1).local()==999&&h.balance(1)==0,"earned rent never spendable");var rest=h.source(1,1);h.reject(()->h.r.cash.planAssignLot(rest.key(),rest.revision(),PRESENT));
            var note=h.pickup(1,2);ok(note.amount().equals(new Coins(0,1)),"100000 one note");
            var other=h.pickup(2,1);
            h.run(()->h.r.treasury.planInbound(new Receipt(id(999),tower(2),com.simblocktower.foundation.economy.TreasuryRecord.Kind.INBOUND,new Coins(1,0),"fixture transfer"),0));
            h.reject(()->h.r.treasury.planLotCredit(note.serial(),tower(1),note.amount()));
            var qnote=h.queue(note);var qother=h.queue(other);var processing=h.start(qnote);var blocked=h.start(qother);
            h.tick(69);h.advance(200);h.reject(()->h.r.cash.planDeposit(processing.serial(),processing.revision(),QUAL,PRESENT,PROOF));
            ok(h.balance(1)==0,"fast-forward cannot shorten service");
            var coin=h.pickup(1,1);ok(coin.amount().equals(new Coins(1,0))&&h.source(1,1).local()==998,"1998 becomes 1000 + local 998");var qcoin=h.queue(coin);
            h.reject(()->h.r.cash.planTravelToService(qcoin.serial(),qcoin.revision(),WALK,64));h.tick(1);
            h.reject(()->h.r.cash.planDeposit(blocked.serial(),blocked.revision(),QUAL,PRESENT,PROOF));ok(h.balance(2)==1000&&h.r.cash.lot(blocked.serial()).isPresent(),"full treasury preserves lot and service");
            h.deposit(processing);paid=processing.serial();ok(h.balance(1)==100000&&h.r.cash.retired(paid)&&h.r.cash.head(tower(1)).orElseThrow().serial()==qcoin.serial(),"one credit, next FIFO head");
            h.reject(()->h.r.cash.planDeposit(paid,processing.revision(),QUAL,PRESENT,PROOF));
            var service=h.start(qcoin);h.tick(70);
            var death=h.run(()->h.r.cash.planDeath(service.serial(),service.revision(),new CellKey("world",33,64,0),PROOF));dropped=death.serial();
            ok(death.phase()==Phase.DROP_PENDING&&h.office(1,1).phase()==OfficeBook.Phase.KEY_RECOVERY_PENDING&&h.balance(1)==100000,"death during processing stops office, no credit");
            var deadOffice=h.office(1,1);h.reject(()->h.r.offices.planReturnTrip(deadOffice.layout().room(),deadOffice.revision(),WALK,64));
            h.reject(()->h.r.offices.planRecoverKey(deadOffice.layout().room(),deadOffice.revision(),deadOffice.keyGeneration(),member(1),(kind,office,actor,recipient)->false));
            h.reject(()->h.r.cash.planReleaseDrop(death.serial(),death.revision(),w->false));
            h.run(()->h.r.cash.planReleaseDrop(death.serial(),death.revision(),PROOF));ok(h.r.cash.retired(dropped)&&h.source(1,1).released()==1000&&h.source(1,1).local()==998,"single released drop, rest stays local");
            h.reject(()->h.r.cash.planReleaseDrop(death.serial(),death.revision(),PROOF));
            h.returnKey(1,2);var closed=h.source(1,2);h.reject(()->h.r.cash.planRetireSource(closed.key(),closed.revision()));
            h.advance(300);ok(h.r.cash.source(a).orElseThrow().earned()==1998&&h.r.cash.source(b).orElseThrow().earned()==200000,"disabled/dead lease no new rent");
            ok(h.r.cash.activeLots()==1&&h.balance(2)==1000,"independent blocked lot retained");
        }
        try(var r=new SimulationRoot(new FileJournal(path))){ok(r.cash.retired(paid)&&r.cash.retired(dropped)&&r.cash.activeLots()==1,"journal preserves closure");r.exportCheckpoint(cp);}
        try(var h=new H(new FileJournal(cp))){ok(h.balance(1)==100000&&h.r.cash.source(a).orElseThrow().released()==1000&&h.r.cash.source(b).orElseThrow().local()==100000,"checkpoint exact custody");var l=h.r.cash.head(tower(2)).orElseThrow();h.tick(1000);h.reject(()->h.r.cash.planDeposit(l.serial(),l.revision(),QUAL,PRESENT,PROOF));var q=h.run(()->h.r.cash.planRequeue(l.serial(),l.revision(),PROOF));ok(q.phase()==Phase.QUEUED,"restart needs no-transfer reconciliation");}
        pass("built reception and Office, player key, actual shared trip/agenda, note, nonspendable rest, two towers, FIFO, full chest, death/drop, normal clock, checkpoint");
    }
    private static void pendingAndChurn(Path dir)throws Exception{
        Path path=dir.resolve("pending"),cp=dir.resolve("pending-cp");SourceKey a;PendingKey key;
        try(var h=new H(new FileJournal(path))){
            h.setup(1,8,64);h.setup(2,8,64);h.lease(1,1,1000,100,100);h.lease(2,1,1000,100,100);a=h.key(1,1);key=new PendingKey(a,0);
            h.periodProof=(o,p,d)->o.layout().tower().equals(tower(1))&&p==0?RevenueProof.UNKNOWN:RevenueProof.QUALIFIED;
            h.advance(100);ok(h.r.cash.pending(key).orElseThrow().due()==100&&h.source(1,1).earned()==0&&h.source(2,1).earned()==1000,"pending period isolated from independent tower");
            h.reject(()->h.r.cash.planResolvePending(key,p->RevenueProof.UNKNOWN));
            h.advance(150);ok(h.now()==150&&h.r.cash.pendingPeriods()==1,"unknown not global clock deadlock");
        }
        try(var r=new SimulationRoot(new FileJournal(path))){r.exportCheckpoint(cp);}
        try(var h=new H(new FileJournal(cp))){
            ok(h.r.cash.pending(key).orElseThrow().amount()==1000,"pending survives checkpoint");
            h.run(()->h.r.cash.planResolvePending(key,p->RevenueProof.QUALIFIED));ok(!h.run(()->h.r.cash.planResolvePending(key,p->RevenueProof.QUALIFIED))&&h.r.cash.source(a).orElseThrow().earned()==1000,"historical resolution once");
            var lot=h.start(h.queue(h.pickup(1,1)));h.tick(70);h.deposit(lot);h.returnKey(1,1);var s=h.r.cash.source(a).orElseThrow();
            h.run(()->h.r.cash.planRetireSource(a,s.revision()));ok(h.r.cash.source(a).isEmpty()&&h.r.cash.retired(lot.serial()),"closed lease and terminal lot retire");
            h.reject(()->h.r.cash.planAssignLot(a,s.revision(),PRESENT));
            var o=h.office(1,1);h.run(()->h.r.offices.planEnable(o.layout().room(),o.revision(),member(1),QUAL));var enabled=h.office(1,1);var loan=h.run(()->h.r.offices.planCheckout(enabled.layout().room(),enabled.revision(),member(1),QUAL,PRESENT,KEY));
            ok(loan.keyGeneration()==a.lease()+1,"old key generation cannot return");h.reject(()->h.r.offices.planReturn(loan.layout().room(),loan.revision(),a.lease(),loan.holder(),KEY,PRESENT));
        }
        pass("unknown revenue becomes explicit pending occurrence, independent calendar progress, historical resolution once, source retirement and stale key fence");
    }
    private static void fault(boolean ambiguous)throws Exception{
        var d=new FoundationSuite.Disk();long serial;SourceKey key;
        try(var h=new H(d)){h.setup(1,2,64);h.lease(1,1,1000,100,1000);h.advance(100);key=h.key(1,1);var l=h.start(h.queue(h.pickup(1,1)));serial=l.serial();h.tick(70);d.failOn=d.calls+1;d.ambiguous=ambiguous;var t=h.lane.submit(()->h.r.cash.planDeposit(l.serial(),l.revision(),QUAL,PRESENT,PROOF)).orElseThrow();h.waitFor(t);ok(t.state()==AsyncCommandLane.State.UNKNOWN&&!h.r.healthy(),"no RAM-only credit");}
        try(var h=new H(d)){ok(h.balance(1)==(ambiguous?1000:0)&&h.r.cash.retired(serial)==ambiguous,"both or neither recovered");var s=h.r.cash.source(key).orElseThrow();ok(s.deposited()==(ambiguous?1000:0)&&s.outstanding()==(ambiguous?0:1000),"conservation");
            if(!ambiguous){var l=h.lot(serial);h.tick(70);h.reject(()->h.r.cash.planDeposit(l.serial(),l.revision(),QUAL,PRESENT,PROOF));var q=h.run(()->h.r.cash.planRequeue(serial,l.revision(),PROOF));var next=h.run(()->h.r.cash.planStartService(serial,q.revision(),QUAL,PRESENT,PROOF));h.tick(70);h.deposit(next);}ok(h.balance(1)==1000,"eventual single deposit");}
        pass("append failure / lost ACK, durable="+ambiguous);
    }
    private static void exactRemaindersAndRetention()throws Exception{
        try(var h=new H(new FoundationSuite.Disk())){
            h.setup(1,8,64);h.lease(1,1,1,100,100); // 100 ticks between 1-unit periods; normal service ticks independent
            for(int period=0;period<999;period++)h.advance(100L*(period+1));
            var s=h.source(1,1);ok(s.local()==999,"999 local");h.reject(()->h.r.cash.planAssignLot(s.key(),s.revision(),PRESENT));
            h.advance(100000);ok(h.source(1,1).local()==1000,"999+1 exact");
            for(int period=1000;period<1999;period++)h.advance(100L*(period+1));
            ok(h.source(1,1).local()==1999,"1999 local");h.advance(200000);ok(h.source(1,1).local()==2000,"1999+1 exact");
            var l=h.start(h.queue(h.pickup(1,1)));ok(l.amount().equals(new Coins(2,0))&&h.source(1,1).local()==0,"two coins, no remainder minted");h.tick(70);h.deposit(l);
            ok(h.r.cash.activeLots()==0&&h.r.cash.retainedSources()==1&&h.r.cash.pendingPeriods()==0&&h.source(1,1).nextPeriod()==2000&&h.balance(1)==2000,"2000 periods one source and no terminal lot history");
        }
        pass("2000 one-unit due periods: 999+1, 1999+1, exactly two coins, one retained source");
    }
    private static void migration(Path dir)throws Exception{
        Path copy=dir.resolve("legacy");Files.copy(Path.of("VERIFIERING/compatibility/i05a-checkpoint.bin"),copy);
        try(var h=new H(new FileJournal(copy))){ok(h.r.towers.activeTowers().size()==1&&h.r.cash.activeLots()==0,"actual old checkpoint opened");h.setup(2,4,64);h.lease(2,1,1000,100,100);h.advance(100);ok(h.source(2,1).local()==1000,"new business suffix");}
        try(var h=new H(new FileJournal(copy))){ok(h.source(2,1).local()==1000&&h.r.towers.activeTowers().size()==2,"legacy plus suffix reopen");}
        pass("actual original I0.5a checkpoint, new modules empty, business suffix");
    }
    private static void withdrawals(Path dir)throws Exception{
        Path path=dir.resolve("withdraw"),cp=dir.resolve("withdraw-cp");TreasuryAccess.Request outsider,memberRequest;var markerCell=new CellKey("world",32,65,1);
        try(var h=new H(new FileJournal(path))){
            h.setup(1,4,2);h.run(()->h.r.treasury.planInbound(new Receipt(id(600),tower(1),com.simblocktower.foundation.economy.TreasuryRecord.Kind.INBOUND,new Coins(3,1),"fixture inbound"),0));
            h.reject(()->h.r.treasuryAccess.planRegister(tower(1),new CellKey("world",33,65,1),QUAL,m->true));
            var marker=h.run(()->h.r.treasuryAccess.planRegister(tower(1),markerCell,QUAL,m->true));
            var selection=List.of(new com.simblocktower.foundation.economy.TreasuryRecord.Slice(1,1));
            memberRequest=new TreasuryAccess.Request(id(601),tower(1),marker.generation(),member(1).player(),1,selection,markerCell);
            h.reject(()->h.r.treasury.planWithdrawal(id(602),tower(1),1,selection,"unpaired"));
            h.reject(()->h.r.treasuryAccess.planWithdraw(memberRequest,m->true,(r,m,a)->false));ok(h.balance(1)==103000&&h.r.treasuryAccess.transfer(memberRequest.id()).isEmpty(),"denied move no debit or receipt");
            var t=h.run(()->h.r.treasuryAccess.planWithdraw(memberRequest,m->true,(r,m,a)->a.equals(new Coins(1,0))));
            var inventory=h.r.treasury.account(tower(1)).orElseThrow().inventory();ok(!t.theft()&&inventory.get(0).count()==2&&inventory.get(1).count()==0&&inventory.get(2).count()==1,"member exact slot; no repack");
            var other=List.of(new com.simblocktower.foundation.economy.TreasuryRecord.Slice(0,1),new com.simblocktower.foundation.economy.TreasuryRecord.Slice(2,1));
            outsider=new TreasuryAccess.Request(id(603),tower(1),marker.generation(),id(999),2,other,markerCell);
            var wrong=new TreasuryAccess.Request(id(604),tower(1),marker.generation(),id(999),1,other,markerCell);h.reject(()->h.r.treasuryAccess.planWithdraw(wrong,m->true,(r,m,a)->true));
            var theft=h.run(()->h.r.treasuryAccess.planWithdraw(outsider,m->true,(r,m,a)->a.value()==101000));
            ok(theft.theft()&&theft.amount().value()==101000&&h.balance(1)==1000,"outsider keeps exact money, no hidden reimbursement");
            var alarms=h.r.outbox.pending(100).stream().filter(e->e.kind().equals("TREASURY_THEFT")).toList();ok(alarms.size()==1&&alarms.getFirst().key().operation().value().equals(outsider.id()),"exactly one alarm");
            long seq=h.r.sequence();ok(h.run(()->h.r.treasuryAccess.planWithdraw(outsider,m->false,(r,m,a)->false)).equals(theft)&&h.r.sequence()==seq,"retry same receipt without new effect");
            var alarm=alarms.getFirst();h.run(()->h.r.inbox.planAccept(alarm,List.of()));h.run(()->h.r.outbox.planAcknowledge(h.r.inbox,alarm.key())); // receiver fixture, not Security implementation
            h.run(()->h.r.treasuryAccess.planQuarantine(tower(1),marker.generation()));ok(h.r.treasuryAccess.available(tower(1))==0&&h.balance(1)==1000,"quarantined contents not available");
            h.reject(()->h.r.treasury.planInbound(new Receipt(id(605),tower(1),com.simblocktower.foundation.economy.TreasuryRecord.Kind.INBOUND,new Coins(1,0),"blocked"),3));
            var later=new TreasuryAccess.Request(id(606),tower(1),marker.generation(),member(1).player(),3,List.of(new com.simblocktower.foundation.economy.TreasuryRecord.Slice(0,1)),markerCell);h.reject(()->h.r.treasuryAccess.planWithdraw(later,m->true,(r,m,a)->true));
        }
        try(var r=new SimulationRoot(new FileJournal(path))){ok(r.treasuryAccess.transfer(outsider.id()).orElseThrow().theft()&&r.treasuryAccess.available(tower(1))==0,"replay quarantine and historical alert");r.exportCheckpoint(cp);}
        try(var h=new H(new FileJournal(cp))){long seq=h.r.sequence();ok(!h.run(()->h.r.treasuryAccess.planWithdraw(memberRequest,m->false,(r,m,a)->false)).theft()&&h.r.sequence()==seq,"checkpoint member receipt");ok(h.run(()->h.r.treasuryAccess.planWithdraw(outsider,m->false,(r,m,a)->false)).theft()&&h.r.sequence()==seq&&h.balance(1)==1000,"checkpoint theft dedupe after acknowledged alert");}
        pass("exact controlled treasury slots, member/no alert, outsider/exact durable alert, denied/stale/duplicate, quarantine and checkpoint");
    }
    private static final class HeldFile implements JournalStore{
        final FileJournal real;volatile CountDownLatch entered,release;
        HeldFile(Path path)throws IOException{real=new FileJournal(path);}
        void hold(){entered=new CountDownLatch(1);release=new CountDownLatch(1);}
        public List<Transaction> readAll()throws IOException{return real.readAll();}
        public void replayState(LongConsumer base,Consumer<Event> restore,Consumer<Transaction> receiver)throws IOException{real.replayState(base,restore,receiver);}
        public void append(Transaction tx)throws IOException{var gate=entered;if(gate!=null){gate.countDown();try{if(!release.await(10,TimeUnit.SECONDS))throw new IOException("fixture hold deadline");}catch(InterruptedException e){Thread.currentThread().interrupt();throw new IOException(e);}entered=null;}real.append(tx);}
        public void close()throws IOException{real.close();}
    }
    private static void serviceObservation(Path dir)throws Exception{
        var store=new HeldFile(dir.resolve("held-service"));try(var h=new H(store)){
            h.setup(1,4,64);h.lease(1,1,1000,100,1000);h.advance(100);var q=h.queue(h.pickup(1,1));h.arrive(h.run(()->h.r.cash.planTravelToService(q.serial(),q.revision(),WALK,64)));
            store.hold();var t=h.lane.submit(()->h.r.cash.planStartService(q.serial(),q.revision(),QUAL,PRESENT,PROOF)).orElseThrow();h.lane.pump();ok(store.entered.await(3,TimeUnit.SECONDS),"real disk held");
            h.tick(700);h.r.cash.invalidateService(tower(1));store.release.countDown();h.waitFor(t);ok(t.state()==AsyncCommandLane.State.SUCCEEDED,"historical service start durable");var p=t.value();h.tick(700);
            h.reject(()->h.r.cash.planDeposit(p.serial(),p.revision(),QUAL,PRESENT,PROOF));ok(h.balance(1)==0,"late ACK cannot reactivate old window");
            var again=h.run(()->h.r.cash.planRequeue(p.serial(),p.revision(),PROOF));var current=h.run(()->h.r.cash.planStartService(p.serial(),again.revision(),QUAL,PRESENT,PROOF));
            var post=h.r.reception.post(tower(1),ReceptionBook.Role.CASHIER).orElseThrow();h.r.people.invalidateBodyObservation(post.person());h.tick(70);
            h.reject(()->h.r.cash.planDeposit(current.serial(),current.revision(),QUAL,PRESENT,PROOF));
            var queued=h.run(()->h.r.cash.planRequeue(current.serial(),current.revision(),PROOF));var fresh=h.run(()->h.r.cash.planStartService(queued.serial(),queued.revision(),QUAL,PRESENT,PROOF));h.tick(70);h.deposit(fresh);
            h.run(()->h.r.cash.planDeathWithoutLot(manager(1,1),new CellKey("world",33,64,0),(person,pos)->true));ok(h.balance(1)==1000&&h.r.cash.activeLots()==0&&h.office(1,1).phase()==OfficeBook.Phase.KEY_RECOVERY_PENDING,"death after deposit no duplicate drop");
        }
        pass("held real FileJournal start ACK, invalidated service/body generation, safe requeue, post-credit death");
    }
    private static void lotChurn(Path dir)throws Exception{
        Path path=dir.resolve("lot-churn"),cp=dir.resolve("lot-churn-cp");long finalSerial=0;
        try(var h=new H(new FileJournal(path))){h.setup(1,4,64);h.lease(1,1,1000,100,100);for(int period=1;period<=64;period++){
                h.advance(period*100L);var l=h.start(h.queue(h.pickup(1,1)));h.tick(70);h.deposit(l);finalSerial=l.serial();ok(h.r.cash.activeLots()==0&&h.r.cash.retainedSources()==1,"no terminal lot retained");
                if(period<64){var p=h.r.people.person(manager(1,1)).orElseThrow();h.arrive(h.run(()->h.r.trips.planStart(p.id(),p.revision(),node(1,6),WALK,64)));}
            }
            ok(h.balance(1)==64000&&h.source(1,1).deposited()==64000,"64 deposits exactly once");
        }
        try(var r=new SimulationRoot(new FileJournal(path))){r.exportCheckpoint(cp);}
        try(var h=new H(new FileJournal(cp))){for(long n=1;n<=finalSerial;n++)ok(h.r.cash.retired(n),"retired serial stays fenced");ok(h.balance(1)==64000&&h.r.cash.activeLots()==0&&h.r.cash.retainedSources()==1,"compact current state");}
        pass("64 complete manager trips/deposits using real FileJournal; one source, zero terminal lots; checkpoint serial fence");
    }
    private static void assignmentRecovery(Path dir)throws Exception{
        Path path=dir.resolve("assignment");long serial;SourceKey key;
        try(var h=new H(new FileJournal(path))){h.setup(1,4,64);h.lease(1,1,2000,100,1000);h.advance(100);key=h.key(1,1);var source=h.source(1,1);
            var assigned=h.run(()->h.r.cash.planAssignLot(key,source.revision(),PRESENT));serial=assigned.serial();ok(assigned.phase()==Phase.ASSIGNED&&h.balance(1)==0,"reservation is not materialized cash");
            h.reject(()->h.r.cash.planTravelToQueue(serial,assigned.revision(),WALK,64));h.reject(()->h.r.cash.planConfirmPickup(serial,assigned.revision(),PRESENT,w->false));
            h.reject(()->h.r.cash.planDeath(serial,assigned.revision(),new CellKey("world",38,64,0),PROOF));
        }
        try(var h=new H(new FileJournal(path))){var l=h.lot(serial);ok(l.phase()==Phase.ASSIGNED,"durable assigned mandate survives normal reopen");
            h.reject(()->h.r.cash.planCancelAssignment(serial,l.revision(),w->false));
            var unresolved=h.run(()->h.r.cash.planReconcile(serial,l.revision()));h.reject(()->h.r.cash.planResolveLocal(serial,unresolved.revision(),w->false));
            h.run(()->h.r.cash.planResolveLocal(serial,unresolved.revision(),PROOF));ok(h.r.cash.retired(serial)&&h.r.cash.source(key).orElseThrow().local()==2000,"proven local custody restores same source once");
            var source=h.source(1,1);var next=h.run(()->h.r.cash.planAssignLot(key,source.revision(),PRESENT));ok(next.serial()>serial,"old mandate never reused");
            h.run(()->h.r.cash.planAssignmentDeath(next.serial(),next.revision(),new CellKey("world",38,64,0),PROOF));ok(h.r.cash.source(key).orElseThrow().local()==2000&&h.r.cash.source(key).orElseThrow().released()==0&&h.office(1,1).phase()==OfficeBook.Phase.KEY_RECOVERY_PENDING,"death before pickup returns local, no drop");
        }
        pass("durable pre-pickup assignment, restart/reconciliation, old serial fenced, death before pickup never drops local value");
    }
    private static void withdrawalFault(boolean ambiguous)throws Exception{
        var d=new FoundationSuite.Disk();TreasuryAccess.Request req;
        try(var h=new H(d)){h.setup(1,2,64);h.run(()->h.r.treasury.planInbound(new Receipt(id(650),tower(1),com.simblocktower.foundation.economy.TreasuryRecord.Kind.INBOUND,new Coins(2,0),"fixture"),0));var cell=new CellKey("world",32,65,1);var marker=h.run(()->h.r.treasuryAccess.planRegister(tower(1),cell,QUAL,m->true));
            req=new TreasuryAccess.Request(id(651),tower(1),marker.generation(),id(999),1,List.of(new com.simblocktower.foundation.economy.TreasuryRecord.Slice(0,1)),cell);
            d.failOn=d.calls+1;d.ambiguous=ambiguous;var ticket=h.lane.submit(()->h.r.treasuryAccess.planWithdraw(req,m->true,(r,m,a)->true)).orElseThrow();h.waitFor(ticket);ok(ticket.state()==AsyncCommandLane.State.UNKNOWN,"withdrawal commit unknown");
        }
        try(var h=new H(d)){ok(h.balance(1)==(ambiguous?1000:2000)&&h.r.treasuryAccess.transfer(req.id()).isPresent()==ambiguous,"withdrawal receipt and slots atomic");ok(h.r.outbox.pending(100).stream().filter(e->e.kind().equals("TREASURY_THEFT")).count()==(ambiguous?1:0),"alarm atomic too");h.run(()->h.r.treasuryAccess.planWithdraw(req,m->true,(r,m,a)->true));ok(h.balance(1)==1000&&h.r.outbox.pending(100).stream().filter(e->e.kind().equals("TREASURY_THEFT")).count()==1,"retry single withdrawal and alarm");}
        pass("withdrawal+alarm lost ACK, durable="+ambiguous);
    }
    public static void main(String[] args)throws Exception{Path dir=Files.createTempDirectory("sbt-business-");try{integration(dir);pendingAndChurn(dir);fault(false);fault(true);exactRemaindersAndRetention();migration(dir);withdrawals(dir);serviceObservation(dir);lotChurn(dir);assignmentRecovery(dir);withdrawalFault(false);withdrawalFault(true);}finally{try(var files=Files.walk(dir)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(p);}}System.out.printf("BUSINESS_ECONOMY_JVM_PASS %d checks / %d groups%n",checks,groups);}
}
