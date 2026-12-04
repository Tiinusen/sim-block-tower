import java.nio.file.*;
import java.util.*;
import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.*;
import com.simblocktower.core.RoomTemplate.*;
import com.simblocktower.core.TowerWorld.*;

/** Economics cannot rely on room construction alone or loaded Minecraft entities. */
public class TenantMarketTest {
    static int n;
    static void ok(boolean b,String m){n++;if(!b)throw new AssertionError(m);}
    static Room add(Tower t,Kind kind,int floor,int x){
        Room r=new Room(UUID.randomUUID(),kind,x,floor);r.status=Status.ACTIVE;r.everActive=true;t.rooms.put(r.id,r);return r;
    }
    public static void main(String[] args)throws Exception{
        Universe u=new Universe();Tower home=u.create(UUID.randomUUID(),"Home",new Pos(0,80,0),-64,1088);
        Tower work=u.create(UUID.randomUUID(),"Office",new Pos(100,80,0),-64,1088);
        Room condo=add(home,Kind.CONDO,0,5),office=add(work,Kind.OFFICE,0,105);
        ok(TenantMarket.settle(u,work,0)==0,"empty office must not receive rent");
        ok(TenantMarket.settle(u,home,0)==0,"unsold condo must not receive money");
        long initial=home.money.balance();
        int added=TenantMarket.recruit(u,home,0);
        ok(added==3,"condo must register 3 occupants");
        ok(TenantMarket.occupancy(u,condo)==3,"three people in condo");
        ok(condo.condoSalePrice==1500,"condo recorded price");
        ok(home.money.balance()==initial+1500,"immediate sale credited exactly once");
        ok(TenantMarket.recruit(u,home,0)==0,"sold condo cannot resell while occupied");
        ok(TenantMarket.settle(u,home,0)==0,"sold condo has zero recurring rent");
        ok(TenantMarket.recruit(u,work,0)==6,"office recruits six workers");
        ok(TenantMarket.occupancy(u,office)==6,"office occupied");
        long joint=u.population.people.values().stream().filter(p->home.id.equals(p.homeTower)&&work.id.equals(p.workTower)).count();
        ok(joint>=3,"workers can live in a different tower");
        long income=TenantMarket.settle(u,work,0);ok(income==160,"office paid for occupied quarter");
        ok(TenantMarket.settle(u,work,1)==0,"office not paid on ordinary day");
        ok(TenantMarket.settle(u,work,4)==160,"new quarter office rent");
        for(var p:u.population.people.values())if(office.id.equals(p.workRoom)){p.workRoom=null;p.workTower=null;}
        ok(TenantMarket.occupancy(u,office)==0,"workers removed");
        ok(TenantMarket.settle(u,work,8)==0,"empty office stops paying");
        // A shop with staff but nobody else needs real visitor demand.
        Room isolated=add(work,Kind.SHOP,0,140);u.population.people.clear();
        var staff=u.population.add("Shop worker",null,work.id);staff.workRoom=isolated.id;
        ok(TenantMarket.settle(u,work,9)==0,"shop without customers pays zero");
        var visitor=u.population.add("Visitor",home.id,null);visitor.homeRoom=condo.id;
        ok(TenantMarket.settle(u,work,10)==0,"foreign tower resident not automatically a shop customer");
        visitor.workTower=work.id;visitor.workRoom=office.id;
        ok(TenantMarket.settle(u,work,10)==10,"shop earns from actual registered local customer");
        // Repurchase and penalty: after eviction condo becomes vacant, debt is legal.
        home.money.load(10,home.money.sequence(),home.money.journal());
        u.population.people.clear();
        var buyer=u.population.add("Buyer",home.id,null);buyer.homeRoom=condo.id;
        ok(TenantMarket.evict(u,home,condo.id,11),"owner can evict");
        ok(home.money.balance()==10-1500-50,"full buyback plus eviction fee can create debt");
        ok(condo.condoSalePrice==0,"condo is vacant after eviction");
        ok(buyer.homeRoom==null,"evicted person's allocation removed");
        ok(!home.money.debit(1,11,"no spending in debt"),"negative treasury cannot make new purchases");
        ok(!TenantMarket.evict(u,home,condo.id,11),"empty condo cannot be fined again");
        // Death penalty once, employment released; physical unload does not kill person.
        var worker=u.population.add("Worker",null,work.id);worker.workRoom=office.id;
        UUID entity=UUID.randomUUID();u.population.bindPhysical(worker.id,entity);
        u.population.unload(entity);ok(worker.life==PopulationSystem.Life.ALIVE,"unload is not death");
        u.population.bindPhysical(worker.id,entity);
        long money=work.money.balance();ok(u.killByEntity(entity),"death recognized");
        ok(worker.workRoom==null,"dead person unallocated");
        ok(work.money.balance()==money-TenantMarket.FATALITY_FINE,"fatality fine once");
        ok(!u.killByEntity(entity),"no repeated fine after death");
        // Condos must also buy back if their LAST registered owner dies.
        home.money.load(100,home.money.sequence(),home.money.journal());
        condo.condoSalePrice=1500;
        var dyingOwner=u.population.add("Last Owner",home.id,null);dyingOwner.homeRoom=condo.id;
        UUID deathEntity=UUID.randomUUID();u.population.bindPhysical(dyingOwner.id,deathEntity);
        ok(u.killByEntity(deathEntity),"owner died");
        ok(home.money.balance()==100-1500-TenantMarket.FATALITY_FINE,"condo mandatory repurchase and fine");
        ok(condo.condoSalePrice==0,"death repurchase happens once");
        // Invalid or physically damaged rooms keep tenants registered but earn zero
        // until the shell/room structure becomes valid again (no automatic repair).
        Universe hotelWorld=new Universe();
        Tower hospitality=hotelWorld.create(UUID.randomUUID(),"Hotel",new Pos(400,80,0),-64,1088);
        Room hotel=add(hospitality,Kind.HOTEL_DOUBLE,0,408);
        ok(TenantMarket.settle(hotelWorld,hospitality,0)==0,"empty hotel cannot earn revenue");
        ok(TenantMarket.recruit(hotelWorld,hospitality,0)==2,"double hotel receives two guests");
        ok(TenantMarket.occupancy(hotelWorld,hotel)==2,"hotel room knows both guests");
        ok(TenantMarket.settle(hotelWorld,hospitality,0)==25,"occupied double hotel earns daily income");
        hotel.status=Status.INVALID;
        ok(!TenantMarket.operational(hotelWorld,hotel),"structural damage immediately disables hotel");
        ok(TenantMarket.settle(hotelWorld,hospitality,1)==0,"invalid hotel earns nothing");
        ok(TenantMarket.recruit(hotelWorld,hospitality,1)==0,"invalid hotel is not automatically repopulated");
        hotel.status=Status.ACTIVE;
        ok(TenantMarket.recruit(hotelWorld,hospitality,1)==2,"restored hotel can accept fresh guests");
        ok(TenantMarket.settle(hotelWorld,hospitality,1)==25,"repaired room earns again");
        long beforeClosed=hospitality.money.balance();
        hotelWorld.tick=18000;
        hotelWorld.closeMidnight();
        hotelWorld.closeMidnight();
        ok(hospitality.lastClosedDay==0,"nightly accounting runs once for given day");
        ok(hospitality.money.balance()==beforeClosed+25-8,"duplicate midnight event cannot pay twice");
        Path dir=Files.createTempDirectory("sbt-market");Path file=dir.resolve("market.dat");
        BinaryStore.save(file,u);var copy=BinaryStore.load(file);
        var restored=copy.towers.get(home.id);
        ok(restored.money.balance()==home.money.balance(),"negative debt persists");
        ok(restored.rooms.get(condo.id).condoSalePrice==0,"vacant condo persisted");
        ok(copy.population.people.get(dyingOwner.id).life==PopulationSystem.Life.DEAD,"death persists");
        ok(copy.population.people.get(dyingOwner.id).homeRoom==null,"freed owner link persists");
        Files.delete(file);Files.deleteIfExists(dir.resolve("market.dat.bak"));Files.delete(dir);
        System.out.println("PASS "+n+" tenant/ownership/penalty assertions.");
    }
}
