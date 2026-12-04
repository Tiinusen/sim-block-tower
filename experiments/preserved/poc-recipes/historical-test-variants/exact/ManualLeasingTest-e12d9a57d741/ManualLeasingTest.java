import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.RoomTemplate.Kind;
import com.simblocktower.core.TowerWorld.*;
import java.nio.file.*;
import java.util.*;

public class ManualLeasingTest {
    static int checks;
    static void ok(boolean condition,String detail){checks++;if(!condition)throw new AssertionError(detail);}
    static Room office(Tower t,int x){Room r=new Room(UUID.randomUUID(),Kind.OFFICE,x,0);r.status=Status.ACTIVE;r.everActive=true;t.rooms.put(r.id,r);return r;}
    public static void main(String[] args)throws Exception{
        Universe u=new Universe();Tower tower=u.create(UUID.randomUUID(),"Lease Tower",new Pos(5,72,0),-64,1088);
        Room r=office(tower,15);Room second=office(tower,40);
        ManualLeasing.enable(tower);ok(tower.manualLeases.enabled,"opt in");
        ok(TenantMarket.recruit(u,tower,0)==0,"no automatic bypass of office leasing");
        var lease=ManualLeasing.applicant(u,tower,r,0);
        ok(lease!=null&&lease.phase==ManualLeasing.Phase.OFFERED,"first applicant");
        ok(ManualLeasing.applicant(u,tower,r,0).applicant.equals(lease.applicant),"same applicant per room");
        var key=ManualLeasing.issueKey(u,tower,r);
        boolean duplicateRejected=false;
        try{ManualLeasing.issueKey(u,tower,r);}catch(IllegalStateException expected){duplicateRejected=true;}
        ok(duplicateRejected,"only one physical key claim");
        var rejected=ManualLeasing.offer(u,tower,key,1000,0);
        ok(!rejected.accepted()&&lease.nextApplicantDay==1,"overpriced offer refused until next day");
        ok(ManualLeasing.applicant(u,tower,r,0)==null,"no immediate retry after refusal");
        ok(ManualLeasing.applicant(u,tower,r,1)!=null,"new applicant next day");
        var signed=ManualLeasing.offer(u,tower,key,120,1);
        ok(signed.accepted()&&signed.managerId()!=null,"signed by player");
        ok(TenantMarket.occupancy(u,r)==1,"manager registered as unique Person");
        ok(TenantMarket.recruit(u,tower,1)==0,"no additional autopopulation");
        ok(TenantMarket.settle(u,tower,4)==0,"automatic office treasury income disabled");
        long before=tower.money.balance();
        ManualLeasing.accrue(u,tower,4);ok(lease.debt==120&&tower.money.balance()==before,"rent becomes debt, not magic treasury money");
        ManualLeasing.accrue(u,tower,4);ok(lease.debt==120,"same invoice cannot accrue twice");
        ok(ManualLeasing.payAmount(u,tower,signed.managerId(),70,4)==70&&lease.debt==50,"partial sealed rent deposit preserves remaining liability");
        boolean overdrawn=false;try{ManualLeasing.payAmount(u,tower,signed.managerId(),70,4);}catch(IllegalStateException correct){overdrawn=true;}
        ok(overdrawn&&lease.debt==50,"courier cannot overdraw outstanding invoice");
        ok(ManualLeasing.pay(u,tower,signed.managerId(),4)==50,"remaining physical deposit accounting");
        ok(ManualLeasing.pay(u,tower,signed.managerId(),4)==0&&tower.money.balance()==before+120,"no duplicate deposit");
        ManualLeasing.accrue(u,tower,8);ok(lease.debt==120,"next quarter due");
        var freshKey=ManualLeasing.issueKey(u,tower,second);
        ok(ManualLeasing.applicant(u,tower,second,8)!=null&&freshKey!=null,"two separate room identities");
        Path dir=Files.createTempDirectory("manual-leasing");Path file=dir.resolve("world.dat");BinaryStore.save(file,u);
        Universe restored=BinaryStore.load(file);Tower clone=restored.towers.get(tower.id);
        var saved=clone.manualLeases.leases.get(r.id);
        ok(saved!=null&&saved.manager.equals(signed.managerId())&&saved.debt==120&&saved.key.equals(key),"contract and debt survive load");
        ok(clone.manualLeases.leases.get(second.id).issued,"unissued and issued keys remain distinct");
        ok(ManualLeasing.pay(restored,clone,signed.managerId(),8)==120,"debt paid exactly once after restart");
        ok(ManualLeasing.pay(restored,clone,signed.managerId(),8)==0,"restart does not replay payment");
        r.status=Status.INVALID;ManualLeasing.sync(u,tower,9);
        ok(lease.phase==ManualLeasing.Phase.CLOSED,"invalid office removes contract");
        ok(TenantMarket.occupancy(u,r)==0&&lease.debt==0,"damaged office releases manager and unpaid liability");
        ok(ManualLeasing.findByKey(tower,key)==null,"old key invalidated at structural failure");
        r.status=Status.ACTIVE;ManualLeasing.sync(u,tower,10);
        ok(lease.phase==ManualLeasing.Phase.VACANT&&lease.nextApplicantDay>=10,"repaired office is new vacancy");
        ok(!lease.key.equals(key)&&lease.generation==2,"new key generation");
        // A physical applicant death is NOT a free instant replacement. An
        // issued key remains valid and no extra coins appear on the ground.
        var reappeared=ManualLeasing.applicant(u,tower,r,11);
        ok(reappeared!=null,"new room can attract applicant when cooldown expires");
        UUID deceasedApplicant=lease.applicant;ManualLeasing.applicantKilled(lease,11);
        ok(lease.phase==ManualLeasing.Phase.VACANT&&lease.applicant==null&&lease.nextApplicantDay>=12,
            "killed applicant must cool down");
        ok(ManualLeasing.applicant(u,tower,r,11)==null,"no replacement on death day");
        ok(ManualLeasing.applicant(u,tower,r,12)!=null&&!lease.applicant.equals(deceasedApplicant),"different future applicant identity");
        // Grandfathered office staff keep the original quarterly income when
        // the owner opts into manual leasing later in an established world.
        Universe oldWorld=new Universe();Tower oldTower=oldWorld.create(UUID.randomUUID(),"Existing Office",new Pos(150,80,0),-64,1088);
        Room oldRoom=office(oldTower,165);var oldStaff=oldWorld.population.add("Existing staff",null,oldTower.id);oldStaff.workRoom=oldRoom.id;
        ManualLeasing.enable(oldTower);
        long oldMoney=oldTower.money.balance();ok(TenantMarket.settle(oldWorld,oldTower,4)==160&&oldTower.money.balance()==oldMoney+160,
            "enabling manual leasing must not confiscate legacy staff rent");
        ok(ManualLeasing.applicant(oldWorld,oldTower,oldRoom,4)==null,"legacy tenant prevents applicant duplication");
        Files.delete(file);Files.deleteIfExists(dir.resolve("world.dat.bak"));Files.delete(dir);
        System.out.println("PASS "+checks+" manual lease, key uniqueness, price refusal, damage, economics and v16 reload assertions");
    }
}
