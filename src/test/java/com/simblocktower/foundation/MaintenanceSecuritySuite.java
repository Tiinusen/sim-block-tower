package com.simblocktower.foundation;

import com.simblocktower.foundation.application.EffectOutbox;
import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.construction.BuildPlanRegistry.Kind;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.economy.TreasuryRecord.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.maintenance.RepairBook;
import com.simblocktower.foundation.maintenance.RepairBook.Outcome;
import com.simblocktower.foundation.security.SecurityIncidents;
import java.nio.file.*;
import java.util.*;

/** Exercises real production reducers and journal; world/custody proof ports are fixtures. */
public final class MaintenanceSecuritySuite {
    private static int checks,groups;
    private static UUID id(long n){return new UUID(905,n);}
    private static TowerId tower(int n){return new TowerId(id(n));}
    private static OperationId op(long n){return new OperationId(id(n));}
    private static void ok(boolean b,String m){checks++;if(!b)throw new AssertionError(m);}
    private static void pass(String m){groups++;System.out.println("PASS_JVM_MAINTENANCE_SECURITY "+m);}
    private static final RepairBook.DamageProof DAMAGE=(d,o)->true;
    private static final RepairBook.WorkProof WORK=(p,d)->true;
    private static Outcome step(BusinessEconomySuite.H h,CellKey c,OperationId id,int t)throws Exception{
        var worker=h.r.reception.post(tower(t),ReceptionBook.Role.MAINTENANCE).orElseThrow();
        return h.run(()->h.r.repairs.planStep(c,id,worker.person(),worker.jobGeneration(),h.world,DAMAGE,WORK));
    }
    private static void finish(BusinessEconomySuite.H h,CellKey c,OperationId id,int t)throws Exception{
        for(int i=0;i<8;i++){if(step(h,c,id,t)==Outcome.REPAIRED)return;}
        throw new AssertionError("repair did not finish");
    }
    private static void report(BusinessEconomySuite.H h,CellKey c,OperationId id,long cost)throws Exception{
        h.world.blocks.put(c,"air");h.run(()->h.r.repairs.planReport(id,c,cost,h.world,DAMAGE));
    }
    private static void repairs(Path dir)throws Exception{
        Path path=dir.resolve("repair"),cp=dir.resolve("repair-cp");var c=new CellKey("world",32,65,1);var other=new CellKey("world",64,65,1);var room=new CellKey("world",33,65,1);
        try(var h=new BusinessEconomySuite.H(new FileJournal(path))){
            h.setup(1,4,64);h.setup(2,4,64);var s=h.section(1,1,Kind.ROOM);h.run(()->h.r.builds.planRegister(s));h.finish(s);
            h.world.blocks.put(c,"air");h.reject(()->h.r.repairs.planReport(op(800),c,3000,h.world,(d,o)->false));ok(!h.r.world.cellState(c).orElseThrow().quarantined(),"denied report leaves cell alone");
            report(h,c,op(800),3000);h.world.blocks.put(other,"air");h.reject(()->h.r.repairs.planReport(op(800),other,1000,h.world,DAMAGE));report(h,other,op(801),1000);report(h,room,op(802),1000);
            ok(h.r.repairs.damage(c).orElseThrow().credit()&&!h.r.repairs.damage(room).orElseThrow().credit(),"only registered reception credit");
            ok(step(h,room,op(802),1)==Outcome.WAIT_BUDGET,"ordinary repair waits");
            h.reject(()->h.r.maintenanceBudget.planReserve(tower(1),1000,true));h.reject(()->h.r.repairs.planFund(tower(1),1,3,(t,n,v)->false));
            ok(step(h,c,op(800),1)==Outcome.PROGRESS&&h.r.maintenanceBudget.account(tower(1)).reserved()==3000,"credit reservation, no charge");
            h.world.unloaded.add(c);ok(step(h,c,op(800),1)==Outcome.WAIT_UNLOADED,"absent repair waits");
            finish(h,other,op(801),2);ok(h.r.maintenanceBudget.account(tower(2)).balance()==-1000&&h.r.maintenanceBudget.account(tower(1)).balance()==0,"independent tower repaired");
            h.world.unloaded.remove(c);finish(h,c,op(800),1);ok(h.r.maintenanceBudget.account(tower(1)).balance()==-3000&&h.r.maintenanceBudget.account(tower(1)).reserved()==0,"once charged on actual receipt");
            ok(h.world.blocks.get(c).equals("stone")&&h.r.builds.claimAt(c).orElseThrow().spec().target().equals("stone"),"design preserved");
            ok(step(h,c,op(800),1)==Outcome.ABSENT,"retry no charge");
            h.run(()->h.r.repairs.planFund(tower(1),1,2,(t,n,v)->true));ok(h.r.maintenanceBudget.account(tower(1)).balance()==-1000&&step(h,room,op(802),1)==Outcome.WAIT_BUDGET,"debt before funds");
            h.run(()->h.r.repairs.planFund(tower(1),2,3,(t,n,v)->true));ok(!h.run(()->h.r.repairs.planFund(tower(1),2,3,(t,n,v)->false)),"funding replay no mint");
            ok(step(h,room,op(802),1)==Outcome.PROGRESS,"ordinary reserve from net available");
            h.world.blocks.put(room,"foreign");ok(step(h,room,op(802),1)==Outcome.BLOCKED&&h.world.blocks.get(room).equals("foreign"),"new foreign edit preserved");
            ok(h.r.maintenanceBudget.account(tower(1)).balance()==2000&&h.r.maintenanceBudget.account(tower(1)).reserved()==1000,"blocked reservation not charge");
        }
        try(var r=new SimulationRoot(new FileJournal(path))){ok(r.maintenanceBudget.account(tower(1)).balance()==2000&&r.repairs.damage(room).isPresent(),"disk recovery");r.exportCheckpoint(cp);}
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){ok(h.r.maintenanceBudget.account(tower(1)).reserved()==1000&&h.r.repairs.activeCount()==1,"checkpoint retains unfinished work and reserve");h.world.blocks.put(room,"air");finish(h,room,op(802),1);ok(h.r.maintenanceBudget.account(tower(1)).balance()==1000&&h.r.repairs.activeCount()==0,"same repair after verified fresh observation");}
        pass("registered credit, normal budget, rejected funding, no-write wait, independent towers, exact cost, foreign edit and checkpoint");
    }
    private static TreasuryAccess.Request withdrawal(BusinessEconomySuite.H h,long n,UUID player,long revision,CellKey last)throws Exception{
        var m=h.r.treasuryAccess.marker(tower(1)).orElseThrow();var req=new TreasuryAccess.Request(id(n),tower(1),m.generation(),player,revision,List.of(new Slice(0,1)),last);h.run(()->h.r.treasuryAccess.planWithdraw(req,x->true,(r,x,a)->true));return req;
    }
    private static void setupCash(BusinessEconomySuite.H h)throws Exception{
        h.setup(1,4,64);h.run(()->h.r.treasury.planInbound(new Receipt(id(810),tower(1),com.simblocktower.foundation.economy.TreasuryRecord.Kind.INBOUND,new Coins(6,0),"fixture"),0));h.run(()->h.r.treasuryAccess.planRegister(tower(1),new CellKey("world",32,65,1),s->true,m->true));
    }
    private static void security(Path dir)throws Exception{
        Path path=dir.resolve("security"),cp=dir.resolve("security-cp");var suspect=id(999);var key=new SecurityIncidents.Key(tower(1),suspect);var old=new CellKey("world",32,65,1);var newer=new CellKey("world",35,65,1);EffectOutbox.Effect first,last;
        try(var h=new BusinessEconomySuite.H(new FileJournal(path))){
            setupCash(h);var member=withdrawal(h,811,id(101),1,old);h.reject(()->h.r.security.planReceive(TreasuryAccess.alarm(h.r.treasuryAccess.transfer(member.id()).orElseThrow())));
            var a=withdrawal(h,812,suspect,2,old);var b=withdrawal(h,813,suspect,3,newer);
            first=TreasuryAccess.alarm(h.r.treasuryAccess.transfer(a.id()).orElseThrow());last=TreasuryAccess.alarm(h.r.treasuryAccess.transfer(b.id()).orElseThrow());
            h.reject(()->h.r.security.planReceive(new EffectOutbox.Effect(first.key(),first.kind(),"forged payload")));
            ok(!h.run(()->h.r.security.planAcknowledge(first)),"ack before receiving refused");
            ok(h.run(()->h.r.security.planReceive(last)),"newer receipt first");ok(h.run(()->h.r.security.planReceive(first)),"older receipt accepted once");
            var c=h.r.security.active(key).orElseThrow();ok(c.amount()==2000&&c.revision()==2&&c.lastPosition().equals(newer)&&h.r.security.activeCount()==1,"one yellow case; latest known position retained");
            ok(!h.run(()->h.r.security.planReceive(first))&&h.run(()->h.r.security.planAcknowledge(first)),"dedupe and ack");
        }
        try(var r=new SimulationRoot(new FileJournal(path))){ok(r.security.active(key).orElseThrow().amount()==2000,"case persists");r.exportCheckpoint(cp);}
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){ok(!h.run(()->h.r.security.planReceive(last))&&h.run(()->h.r.security.planAcknowledge(last)),"pending ACK after checkpoint no duplicate");ok(h.r.security.active(key).orElseThrow().lastPosition().equals(newer),"position retained");}
        pass("actual withdrawal outbox, member/no alarm, forged payload, reverse delivery, merge, durable dedupe and ACK");
    }
    private static void securityFault(boolean durable)throws Exception{
        var disk=new FoundationSuite.Disk();var suspect=id(999);var key=new SecurityIncidents.Key(tower(1),suspect);EffectOutbox.Effect effect;
        try(var h=new BusinessEconomySuite.H(disk)){setupCash(h);var req=withdrawal(h,815,suspect,1,new CellKey("world",32,65,1));effect=TreasuryAccess.alarm(h.r.treasuryAccess.transfer(req.id()).orElseThrow());disk.failOn=disk.calls+1;disk.ambiguous=durable;var t=h.lane.submit(()->h.r.security.planReceive(effect)).orElseThrow();h.waitFor(t);ok(t.state()==AsyncCommandLane.State.UNKNOWN,"failed receive no success");}
        try(var h=new BusinessEconomySuite.H(disk)){ok(h.r.security.active(key).isPresent()==durable&&h.r.inbox.accepted(effect)==durable,"case and dedupe atomic");ok(h.run(()->h.r.security.planReceive(effect))!=durable,"retry only if not committed");ok(h.r.security.active(key).orElseThrow().amount()==1000,"one amount");}
        pass("security receive lost ACK, durable="+durable);
    }
    private static void repairFault(boolean durable)throws Exception{
        var disk=new FoundationSuite.Disk();var cell=new CellKey("world",32,65,1);var id=op(820);
        try(var h=new BusinessEconomySuite.H(disk)){
            h.setup(1,4,64);report(h,cell,id,1000);
            for(int i=0;i<4;i++)ok(step(h,cell,id,1)==Outcome.PROGRESS,"reserve, reconcile, stage, attempt");
            int writes=h.world.writes;ok(h.run(()->h.r.world.planAdvance(id,h.world)).reason().equals("DOMAIN_COORDINATOR_REQUIRED")&&h.world.writes==writes,"raw gateway cannot bypass maintenance settlement");disk.failOn=disk.calls+1;disk.ambiguous=durable;
            var worker=h.r.reception.post(tower(1),ReceptionBook.Role.MAINTENANCE).orElseThrow();
            var ticket=h.lane.submit(()->h.r.repairs.planStep(cell,id,worker.person(),worker.jobGeneration(),h.world,DAMAGE,WORK)).orElseThrow();h.waitFor(ticket);
            ok(ticket.state()==AsyncCommandLane.State.UNKNOWN&&h.world.writes==writes+1&&h.world.blocks.get(cell).equals("stone"),"physical write, lost journal acknowledgement");
        }
        try(var h=new BusinessEconomySuite.H(disk)){
            h.world.blocks.put(cell,"stone");int writes=h.world.writes;
            if(durable){ok(h.r.maintenanceBudget.account(tower(1)).balance()==-1000&&h.r.repairs.damage(cell).isEmpty(),"durable receipt and cost recover together");ok(step(h,cell,id,1)==Outcome.ABSENT,"no second repair");}
            else{ok(h.r.maintenanceBudget.account(tower(1)).balance()==0&&h.r.maintenanceBudget.account(tower(1)).reserved()==1000,"unconfirmed cost stays reserved");step(h,cell,id,1);ok(h.r.world.cellState(cell).orElseThrow().quarantined(),"orphan attempt quarantined, not charged");}
            ok(h.world.writes==writes,"no repeated physical write after restart");
        }
        pass("repair receipt failure after physical write, durable="+durable);
    }
    private static void resolution()throws Exception{
        var disk=new FoundationSuite.Disk();var suspect=id(999);var key=new SecurityIncidents.Key(tower(1),suspect);
        var location=new CellKey("world",32,65,1);EffectOutbox.Effect first,second,third;
        try(var h=new BusinessEconomySuite.H(disk)){
            setupCash(h);var a=withdrawal(h,831,suspect,1,location);var b=withdrawal(h,832,suspect,2,location);var c=withdrawal(h,833,suspect,3,location);
            first=TreasuryAccess.alarm(h.r.treasuryAccess.transfer(a.id()).orElseThrow());second=TreasuryAccess.alarm(h.r.treasuryAccess.transfer(b.id()).orElseThrow());third=TreasuryAccess.alarm(h.r.treasuryAccess.transfer(c.id()).orElseThrow());
            h.run(()->h.r.security.planReceive(first));var old=h.r.security.active(key).orElseThrow();
            h.run(()->h.r.security.planReceive(second));var current=h.r.security.active(key).orElseThrow();
            ok(!h.run(()->h.r.security.planResolve(old,x->true)),"stale revision cannot close current case");
            ok(!h.run(()->h.r.security.planResolve(current,x->false)),"unverified resolution denied");
            ok(h.run(()->h.r.security.planResolve(current,x->true))&&h.r.security.active(key).isEmpty(),"verified closure");
            ok(!h.run(()->h.r.security.planReceive(first)),"accepted old alarm cannot reopen case");
        }
        try(var h=new BusinessEconomySuite.H(disk)){
            ok(h.r.security.active(key).isEmpty(),"closure durable");ok(!h.run(()->h.r.security.planReceive(second)),"old receipt stays accepted");
            ok(h.run(()->h.r.security.planReceive(third))&&h.r.security.active(key).orElseThrow().amount()==1000,"unhandled later theft remains actionable");
        }
        pass("targeted case closure, stale revision, durable dedupe and late unseen theft");
    }
    private static void migration(Path dir)throws Exception{
        var path=dir.resolve("i06b-old");Files.copy(Path.of("VERIFIERING/compatibility/i06b-checkpoint.bin"),path);
        try(var r=new SimulationRoot(new FileJournal(path))){ok(r.towers.activeTowers().size()==1&&r.treasury.account(tower(1)).orElseThrow().slots()==4,"actual I0.6b state preserved");ok(r.repairs.activeCount()==0&&r.security.activeCount()==0&&r.maintenanceBudget.account(tower(1)).balance()==0,"new modules initially empty");}
        pass("actual unmodified I0.6b checkpoint migration");
    }
    public static void main(String[] args)throws Exception{Path dir=Files.createTempDirectory("sbt-maintenance-security-");try{repairs(dir);security(dir);securityFault(false);securityFault(true);repairFault(false);repairFault(true);migration(dir);resolution();}finally{try(var files=Files.walk(dir)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}System.out.printf("MAINTENANCE_SECURITY_JVM_PASS %d checks / %d groups (includes %d shared fixture assertions)%n",checks+BusinessEconomySuite.fixtureChecks(),groups,BusinessEconomySuite.fixtureChecks());}
}
