package com.simblocktower.k3;
import com.simblocktower.foundation.core.Ids.CellKey;
import com.simblocktower.foundation.world.ChunkObservationGate;
import com.simblocktower.foundation.world.WorldCellsPort;
import com.simblocktower.neoforge.NeoForgeCellPort;
import net.minecraft.server.level.ServerLevel;
import java.util.*;

/** Actual port/gate logic against API doubles. No Minecraft TPS or physical coverage claim. */
public final class WatchLeaseAudit {
 static int checks;
 static final String DIM="minecraft:overworld";
 static CellKey cell(int x){return new CellKey(DIM,x*16,64,0);}
 static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
 static void reject(Runnable r,String why){boolean failed=false;try{r.run();}catch(IllegalStateException|IllegalArgumentException ex){failed=true;}ok(failed,why);}
 static void observed(NeoForgeCellPort p){p.post();p.post();}
 public static void main(String[] args){
  var level=new ServerLevel();var gate=new ChunkObservationGate();var port=new NeoForgeCellPort(level,gate,i->false);
  var a=cell(0);var b=cell(1);var c=cell(2);
  try(var first=port.retainAll(List.of(a,b,a));var second=port.retainAll(List.of(b,c))){
   ok(!first.mayReadEntityCells()&&!second.mayReadEntityCells(),"unpublished chunks have no entity-ticking read path");
   ok(port.watchMetrics().chunks()==3&&port.watchMetrics().leases()==2&&port.watchMetrics().gateEntries()==0,"deduplicated lease registration does not publish observations");
   observed(port);var ta=port.currentTicket(a);var tb=port.currentTicket(b);var tc=port.currentTicket(c);
   ok(first.mayReadEntityCells()&&second.mayReadEntityCells(),"published readable chunk requires full scope read");
   ok(ta!=null&&tb!=null&&tc!=null&&port.observe(a).availability()==WorldCellsPort.Availability.ENTITY_TICKING,"later observation grants actual tickets in double");
   level.absent.add(ServerLevel.key(0,0));level.absent.add(ServerLevel.key(1,0));port.signal(level,0,0);port.signal(level,1,0);observed(port);
   ok(!first.mayReadEntityCells()&&second.mayReadEntityCells(),"fully absent scope cheap negative filter; partial scope retains read path");
   level.absent.clear();port.signal(level,0,0);port.signal(level,1,0);observed(port);ta=port.currentTicket(a);tb=port.currentTicket(b);
   first.close();first.close();ok(port.watchMetrics().chunks()==2&&port.watchMetrics().leases()==1,"idempotent shared release");
   ok(port.staleRejected(ta)&&!port.staleRejected(tb)&&!port.staleRejected(tc)&&port.observe(a).availability()==WorldCellsPort.Availability.UNAVAILABLE,"retired only unshared chunk");
   try(var again=port.retainAll(List.of(a))){observed(port);ok(port.currentTicket(a).generation()>ta.generation()&&port.staleRejected(ta),"same key fresh lease never revives old ticket");}
   port.watch(c);ok(port.watchMetrics().pinned()==1,"legacy pin overlaps scoped holder");
  }
  ok(port.watchMetrics().chunks()==1&&port.watchMetrics().leases()==0&&port.watchMetrics().gateEntries()==1,"legacy pin survives but no scoped registrations remain");
  for(int n=3;n<1027;n++){
   try(var lease=port.retainAll(List.of(cell(n)))){observed(port);ok(port.currentTicket(cell(n))!=null,"churn ticket");}
  }
  ok(port.watchMetrics().chunks()==1&&port.watchMetrics().gateEntries()==1&&port.watchMetrics().pending()==0,"1024 distinct scoped chunks leave no per-key history");
  var full=new ArrayList<CellKey>();for(int n=10000;n<10063;n++)full.add(cell(n));
  try(var lease=port.retainAll(full)){
   var m=port.watchMetrics();ok(m.chunks()==64,"64-key scope budget");reject(()->port.retainAll(List.of(cell(20000),cell(20001))),"overflow refused before installing any key");
   ok(port.watchMetrics().equals(m),"no partial registration or allocation on refusal");
  }
  var overlapping=new ArrayList<NeoForgeCellPort.WatchLease>();
  try{for(int i=0;i<256;i++)overlapping.add(port.retainAll(List.of(c)));var m=port.watchMetrics();reject(()->port.retainAll(List.of(c)),"scope cap even when same chunk");ok(port.watchMetrics().equals(m),"holder count unchanged on budget refusal");}
  finally{overlapping.forEach(NeoForgeCellPort.WatchLease::close);}
  ok(port.watchMetrics().chunks()==1&&port.watchMetrics().leases()==0,"all scoped holders released");
  reject(()->port.retainAll(List.of(new CellKey("foreign",0,64,0))),"wrong dimension");
  ok(port.watchMetrics().chunks()==1,"wrong dimension cannot mutate registry");
  System.out.println("WATCH_LEASE_PASS checks="+checks+"; 1024 sequential chunk keys, shared, pin, stale token, bounds; API_DOUBLES_ONLY");
 }
}
