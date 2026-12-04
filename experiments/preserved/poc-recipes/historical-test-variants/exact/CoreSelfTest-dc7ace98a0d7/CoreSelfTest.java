import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.*;
import com.simblocktower.core.RoomTemplate.*;
import com.simblocktower.core.TowerWorld.*;
import com.simblocktower.core.ElevatorSystem.*;
import java.util.*;
import java.nio.file.*;

public class CoreSelfTest {
    private static int checks;
    static void ok(boolean condition,String message){checks++;if(!condition)throw new AssertionError(message);}
    static final class FakeWorld implements WorldView {
        final Map<Pos,Material> blocks=new HashMap<>();
        public Material read(Pos p){return blocks.getOrDefault(p,Material.AIR);}
        public boolean canPlace(Pos p,Material m){return read(p)==Material.AIR;}
        public void put(Pos p,Material m){if(m==Material.AIR)blocks.remove(p);else blocks.put(p,m);}
    }
    public static void main(String[] args){
        ok(Geometry.DEPTH==17,"depth");ok(Geometry.FLOOR_PITCH==5,"floor pitch");
        for(Kind k:Kind.values()){
            var layout=RoomTemplate.layout(k,10,90,0);
            ok(!layout.isEmpty(),k+" empty layout");
            for(Pos p:layout.keySet())ok(p.z()>=0&&p.z()<17,"out-of-range cell "+k+" "+p);
        }
        UUID owner=UUID.randomUUID();Universe u=new Universe();Tower t=u.create(owner,"Blue",new Pos(0,80,0),-64,1088);
        ok(t.money.balance()==200_000,"starting budget");
        try{t.blueprint(Kind.OFFICE,0,15,true);
            throw new AssertionError("ghost should not be accepted outside purchased land");}
        catch(IllegalStateException expected){checks++;}
        // Unit-test helper purchase from the abstract ledger. Minecraft uses physical coins in hand.
        ok(t.expandTo(15,23,12,0),"land must be claimed separately");
        Room office=t.blueprint(Kind.OFFICE,0,15,true);
        ok(office.leftX==15&&office.rightX()==23,"paid land can hold a blueprint");
        ok(office.status==Status.BLUEPRINT,"blueprint initial state");
        FakeWorld world=new FakeWorld();
        ok(Builder.validate(t,office,world)==Status.INVALID,"unregistered shell invalidates construction");
        ok(!Builder.construct(t,office,world,true,false,0),"room cannot build without registered shell");
        var firstDeck=ShellSystem.build(t,0,office.leftX,office.rightX(),world,0,true);
        ok(firstDeck.columns()==Kind.OFFICE.width,"first structural shell installed");
        ok(Builder.validate(t,office,world)==Status.PARTIAL,"first shell starts a partial office");
        ok(Builder.construct(t,office,world,true,false,0),"room shell build");
        ok(office.status==Status.PARTIAL,"shell does not activate full room");
        ok(Builder.construct(t,office,world,false,true,0),"complete missing blocks");
        ok(office.status==Status.ACTIVE,"office active");
        var pos=t.plan(office).entrySet().stream().filter(e->e.getValue()==Material.FREE&&e.getKey().z()==t.frontZ()+Geometry.CORRIDOR_START_Z).findFirst().orElseThrow().getKey();
        world.put(pos,Material.WALL);ok(Builder.validate(t,office,world)==Status.INVALID,"block in mandatory air invalidates room");
        world.put(pos,Material.AIR);ok(Builder.validate(t,office,world)==Status.ACTIVE,"repair restores operation");
        ok(t.expandTo(office.rightX(),office.rightX()+3,12,0),"paid adjoining hotel land");
        Room second=t.blueprint(Kind.HOTEL_SINGLE,0,office.rightX(),true);
        ok(second.leftX==office.rightX(),"shared wall chosen");
        ok(t.plan(office).get(new Pos(office.rightX(),80,0))==Material.FLOOR,"shared boundary floor");
        int before=world.blocks.size();t.removeBlueprint(second.id);ok(world.blocks.size()==before,"deleting ghost doesn't touch world");
        PopulationSystem.Registry registry=u.population;
        var alice=registry.add("Alice",t.id,UUID.randomUUID());
        UUID entity=UUID.randomUUID();registry.bindPhysical(alice.id,entity);
        ok(registry.indexConsistent(),"index consistent");
        registry.unload(entity);ok(alice.physicalEntity==null&&alice.life==PopulationSystem.Life.ALIVE,"despawn preserves identity");
        registry.travel(alice.id,alice.workTower,0,42);registry.tick(41);ok(alice.location==PopulationSystem.Location.TRAVELLING,"travel timing");
        registry.tick(42);ok(alice.location==PopulationSystem.Location.WORK,"cross tower work");
        UUID entity2=UUID.randomUUID();registry.bindPhysical(alice.id,entity2);registry.dieByEntity(entity2);
        ok(alice.life==PopulationSystem.Life.DEAD,"death persistent");
        try{registry.bindPhysical(alice.id,UUID.randomUUID());throw new AssertionError("dead respawned");}catch(IllegalStateException expected){}
        // Eight-car stress: repeated simultaneous calls, must finish eventually.
        Shaft shaft=new Shaft(UUID.randomUUID(),Kind.ELEVATOR_STANDARD,0,30,8);
        for(int i=0;i<100;i++)shaft.request(UUID.randomUUID(),i%30,(i*7+5)%30==i%30?29:(i*7+5)%30);
        int at=0;
        while(shaft.arrivedCount()<100&&at<300_000){shaft.tick();at++;ok(shaft.noDoubleDock(),"dock collision");}
        ok(shaft.arrivedCount()==100,"some elevator trips starved; arrived "+shaft.arrivedCount()+" of 100 in "+at);
        ok(shaft.cars.size()==8,"eight cars");
        for(Car car:shaft.cars)ok(car.passengers.isEmpty(),"residual passengers");
        try{shaft.addCar();throw new AssertionError("accepted nine cars");}catch(IllegalStateException expected){}
        Shaft one=new Shaft(UUID.randomUUID(),Kind.ELEVATOR_SERVICE,0,5,1);
        one.request(UUID.randomUUID(),0,5);one.tick(500);ok(one.arrivedCount()==1,"single service lift");
        // Coin balance survives many transactions and never goes below zero.
        Economy coins=new Economy(200);
        ok(!coins.debit(201,0,"overdraft"),"overdraft allowed");
        ok(coins.debit(100,0,"shop"),"normal debit");coins.credit(40,0,"rent");
        ok(coins.balance()==140,"ledger mismatch");
        try {
            Path dir=Files.createTempDirectory("tower-core-test"); Path save=dir.resolve("state.dat");
            // Exercise persistence with active trips, residents, rooms and balances.
            t.shafts.put(shaft.id,shaft);
            var bob=registry.add("Bob",t.id,UUID.randomUUID());
            UUID bobEntity=UUID.randomUUID();registry.bindPhysical(bob.id,bobEntity);
            shaft.request(UUID.randomUUID(),1,20);shaft.tick(100);
            u.tick=50222;
            BinaryStore.save(save,u);
            Universe loaded=BinaryStore.load(save);
            ok(loaded.towers.size()==1,"tower count after restore");
            Tower restored=loaded.towers.values().iterator().next();
            ok(restored.rooms.size()==1,"only constructed blueprint retained");
            ok(ShellSystem.builtColumns(restored,0)==Kind.OFFICE.width,"structural shell coverage survives restart");
            ok(restored.rooms.values().iterator().next().everActive,"commissioning state survives restart");
            ok(restored.money.balance()==t.money.balance(),"ledger after restore");
            ok(restored.shafts.size()==1,"shafts after restore");
            ok(loaded.population.people.get(bob.id).physicalEntity.equals(bobEntity),"entity identity persisted");
            ok(loaded.population.indexConsistent(),"entity index rebuilt");
            loaded.population.dieByEntity(bobEntity);
            ok(loaded.population.people.get(bob.id).life==PopulationSystem.Life.DEAD,"death after restart");
            var restoredShaft=restored.shafts.values().iterator().next();
            for(int i=0;i<6000&&restoredShaft.waitingCount()+restoredShaft.ridingCount()>0;i++)restoredShaft.tick();
            ok(restoredShaft.waitingCount()+restoredShaft.ridingCount()==0,"pending trip recovered after restart");
            byte[] broken=Files.readAllBytes(save);broken[10]^=0x5F;Files.write(save,broken);
            try { BinaryStore.load(save);throw new AssertionError("accepted corrupt save"); }
            catch(java.io.IOException expected) { checks++; }
            Files.deleteIfExists(save);Files.deleteIfExists(dir.resolve("state.dat.bak"));Files.deleteIfExists(dir);
        }catch(java.io.IOException ex){throw new RuntimeException(ex);}
        System.out.println("PASS "+checks+" assertions. Elevator 100 trips completed in "+at+" ticks.");
    }
}
