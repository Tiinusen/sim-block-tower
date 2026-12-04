package com.simblocktower.foundation;
import com.simblocktower.foundation.construction.*;
import com.simblocktower.foundation.construction.BuildPlanRegistry.*;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.FileJournal;
import com.simblocktower.foundation.navigation.RouteNetwork.*;
import com.simblocktower.foundation.person.PersonRegistry.Depth;
import com.simblocktower.foundation.tower.TowerRegistry.Actor;
import java.nio.file.Path;
import java.util.*;
/** Build against untouched I0.12a sources. */
public final class ExportI12aApplicantCheckpoint {
 private static UUID id(long n){return new UUID(905,n);}
 public static void main(String[] args)throws Exception{
  var file=Path.of(args[0]);var t=new TowerId(id(1));var entrance=id(97001);var reception=id(10104);
  try(var h=new BusinessEconomySuite.H(new FileJournal(file))){
   h.setup(1,4,64);
   h.run(()->h.r.routes.planNode(new Node(entrance,t,new CellKey("world",32,64,2),NodeKind.ENTRANCE)));
   h.run(()->h.r.routes.planEdge(new Edge(id(97101),entrance,reception,Mode.WALK,3,1,true)));
   h.run(()->h.r.routes.planEdge(new Edge(id(97131),reception,entrance,Mode.WALK,3,1,true)));
   h.run(()->h.r.people.planCreateManaged(1,"Previously admitted",Depth.VISITOR,id(10100)));
   var s=new Section(id(98101),t,Kind.ROOM,Policy.STRICT,List.of(new Spec(new CellKey("world",33,65,2),"stone",List.of())));
   var a=new Actor(id(101),false);var o=new CrewOrders.Order(s.id(),t,a.player(),h.r.towers.membership(a.player()).orElseThrow().generation(),id(99101),1000,1,reception);
   h.run(()->h.r.crewOrders.planPurchase(a,o,s,(x,y)->true));
  }
  try(var r=new SimulationRoot(new FileJournal(file))){r.exportCheckpoint(Path.of(args[1]));}
 }
}
