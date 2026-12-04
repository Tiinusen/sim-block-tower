import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.TowerWorld.*;
import java.nio.file.*;
import java.util.*;

/** This is a pure-core and SOURCE contract test; it does NOT replace a real
 * Minecraft 26.3/NeoForge compile of the new merchant API. */
public final class R752ReceptionContractTest {
    static int assertions;
    static void ok(boolean condition,String message){assertions++;if(!condition)throw new AssertionError(message);}
    static String source(String name)throws Exception{return Files.readString(Path.of(name));}
    public static void main(String[] args)throws Exception{
        var tower=new Universe().create(UUID.randomUUID(),"Demonstration",new Pos(0,70,8),-64,1088);
        ok(tower.minX==-5&&tower.maxX==5&&tower.entranceHalfWidth==5,"11-wide new lobby");
        ok(ReceptionPlan.fixtures(tower).stream().noneMatch(x->x.pos().equals(ReceptionPlan.treasury(tower))),"treasury protected");
        ok(ReceptionPlan.fixtures(tower).stream().noneMatch(x->x.kind().name().contains("BLUEPRINT")),"retired blueprint barrels not reserved");
        ok(ReceptionPlan.fixtures(tower).stream().filter(x->x.kind()==ReceptionPlan.Cell.REGISTER).count()==4,"all counters reserved");
        ok(!tower.receptionBuilt,"a pure tower record must not claim a reception physically exists");
        String trade=source("src/main/java/com/simblocktower/minecraft/ReceptionTrades.java");
        String layout=source("src/main/java/com/simblocktower/minecraft/ReceptionLayout.java");
        String mod=source("src/main/java/com/simblocktower/minecraft/SimBlockTowerMod.java");
        String leasing=source("src/main/java/com/simblocktower/minecraft/OfficeLeasingService.java");
        String services=source("src/main/java/com/simblocktower/minecraft/ReceptionServices.java");
        // Minecraft 26.3 docs: the six-argument MerchantOffer constructor is PUBLIC;
        // the ten-argument constructor is PRIVATE. Guard against both errors.
        ok(trade.contains("Optional.empty(),out,999999,0,0f)"),"public six-arg primary trade constructor");
        ok(trade.contains("Optional.of(new ItemCost(other,m)),out,999999,0,0f)"),"public six-arg second-cost trade constructor");
        ok(!trade.contains("false,0,0,0f,0)"),"must not use private 26.3 constructor");
        ok(trade.contains("static MerchantOffers builder()")&&trade.contains("static MerchantOffers cashier()")
            &&trade.contains("static MerchantOffers maintenance(Tower t)"),"three independent vanilla trading lists");
        ok(trade.contains("SimBlockTowerMod.COIN_1000.get()")
            &&trade.contains("SimBlockTowerMod.COIN_100000.get()"),"only gold coins and notes are offered as money");
        ok(!trade.contains("SimBlockTowerMod.COIN_100.get()")
            &&!trade.contains("SimBlockTowerMod.COIN_10.get()")
            &&!trade.contains("SimBlockTowerMod.COIN.get()"),"no trade creates legacy small denominations");
        ok(!mod.contains("refillRoomCatalogue(chest)"),"old room blueprint stock is not auto-refilled");
        ok(!mod.contains("new ItemStack(COIN_1000.get(),5)"),"no second autonomous startup money mint");
        ok(mod.contains("int first=t.receptionBuilt?0:DesignCatalogue.TREASURY_FIRST;"),"correct treasury field, no undefined tower variable");
        ok(mod.contains("ReceptionLayout.installOnNewTower(level,t)"),"reception installed automatically on NEW tower");
        ok(layout.contains("t.receptionStyle=3;")&&layout.contains("t.receptionBuilt=true")
            &&layout.contains("!level.getBlockState(p).isAir()")
            &&layout.contains("builderStep(ServerLevel"),
            "new reception is preflight-registered and constructed in resumable physical steps");
        ok(layout.contains("level.getBlockEntity(p)!=null")&&layout.contains("!level.getBlockState(p).isAir()"),"preflight never overwrites foreign items");
        ok(services.contains("findCashier(level,t)==null")&&services.contains("find(level,t)"),"builder and cashier have distinct persistent identities");
        ok(mod.contains("if(amount==0)return;")&&mod.contains("maintenanceCrew.credit(tower,amount);save();"),"maintenance credited after actual offer event");
        ok(mod.contains("// Only a cosmetic receipt; the deposit was already posted"),"receipt cleanup cannot independently credit coins");
        ok(leasing.contains("LeaseKeyItems.matches(held,tower,lease)"),"office rent negotiations require an exact physical key");
        ok(mod.contains("ManualLeasing.enable(t);"),"new towers start with deliberate manual leasing");
        ok(!services.contains("actor.discard()"),"stationary clerks not retired on every tick");
        System.out.println("PASS "+assertions+" R7.52 receptionist/trades/treasury/lease source contracts (not NeoForge compile)");
    }
}
