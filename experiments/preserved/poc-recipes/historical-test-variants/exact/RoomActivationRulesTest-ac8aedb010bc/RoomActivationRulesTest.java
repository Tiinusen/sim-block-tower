import com.simblocktower.core.*;
import com.simblocktower.core.RoomTemplate.Kind;
public final class RoomActivationRulesTest {
 static int checks;
 static void ok(boolean b,String detail){checks++;if(!b)throw new AssertionError(detail);}
 public static void main(String[] args){
   var empty=new RoomActivationRules.Equipment(0,0,0,0,0);
   for(Kind k:Kind.values()){
     var req=RoomActivationRules.minimum(k);
     ok(req.registers()>=0&&req.beds()>=0&&req.workstations()>=0&&req.seats()>=0,"nonnegative requirements "+k);
     if(k.isElevator()){ok(RoomActivationRules.missing(k,empty).contains("strict"),"elevator requirements never softened");continue;}
     var complete=new RoomActivationRules.Equipment(req.registers(),req.registers(),req.workstations(),req.beds(),req.seats());
     ok(RoomActivationRules.missing(k,complete)==null,"minimal furnished room "+k);
     if(req.registers()>0){
       ok(RoomActivationRules.missing(k,new RoomActivationRules.Equipment(req.registers(),0,req.workstations(),req.beds(),req.seats())).contains("sides"),"register accessibility "+k);
     }
   }
   ok(RoomActivationRules.minimum(Kind.FAST_FOOD).registers()==4,"fast food four counters");
   ok(RoomActivationRules.minimum(Kind.RESTAURANT).registers()==1,"restaurant one counter");
   ok(RoomActivationRules.minimum(Kind.HOTEL_DOUBLE).beds()==2,"hotel double two real beds");
   System.out.println("PASS "+checks+" room function minimum/strict elevator checks");
 }
}
