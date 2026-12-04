package com.simblocktower.foundation;
import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.construction.BuildPlanRegistry.Kind;
import com.simblocktower.foundation.core.Ids.TowerId;
import com.simblocktower.foundation.journal.FileJournal;
import com.simblocktower.foundation.navigation.RouteNetwork.Mode;
import com.simblocktower.foundation.person.PersonRegistry.*;
import com.simblocktower.foundation.person.PersonRegistry;
import com.simblocktower.foundation.tower.TowerRegistry.Actor;
import java.nio.file.Path;
import java.util.*;
/** Build against untouched I0.11b production + test sources, not I0.12a. */
public final class ExportI11bServiceCheckpoint {
 private static UUID id(long n){return new UUID(905,n);}
 private static UUID node(int n){return id(10100+n);}
 private static final UUID ROOM=new UUID(906,1),MANAGER=new UUID(906,101),WORKER=new UUID(906,210);
 private static final TowerId TOWER=new TowerId(id(1));
 private static final ReceptionBook.Qualification Q=s->true;
 private static final ReceptionBook.Presence P=(p,n)->true;
 public static void main(String[] args)throws Exception{
  var file=Path.of(args[0]);
  try(var h=new BusinessEconomySuite.H(new FileJournal(file))){
   h.setup(1,4,64);var section=h.section(1,3,Kind.ROOM);h.run(()->h.r.builds.planRegister(section));h.finish(section);
   var layout=new ServiceBook.Layout(ROOM,TOWER,section.id(),node(6),node(5),node(4),List.of(node(7),node(8)));
   var profile=new ServiceBook.Profile(ServiceBook.Kind.FAST_FOOD,0,20,2,4,10,30,1000,"migration-fixture");
   var room=h.run(()->h.r.services.planRegister(layout,profile,Q));
   var m=h.run(()->h.r.people.planCreate(MANAGER,"Manager",Depth.PERSISTENT,node(6)));h.run(()->h.r.people.planEmployment(m.id(),m.revision(),new Job(Employment.TOWER,TOWER,"SERVICE_MANAGER")));
   h.run(()->h.r.services.planActivate(ROOM,room.revision(),new Actor(id(101),false),MANAGER,(a,b,c)->true,Q,P));
   var w=h.run(()->h.r.people.planCreate(WORKER,"Worker",Depth.PERSISTENT,node(7)));h.run(()->h.r.people.planEmployment(w.id(),w.revision(),new Job(Employment.TOWER,TOWER,"SERVICE_WORKER")));h.run(()->h.r.services.planAssign(ROOM,0,WORKER,0));
   UUID visitor=PersonRegistry.managedId(1);h.run(()->h.r.people.planCreateManaged(1,"Old Visitor",Depth.VISITOR,node(5)));
   var v=h.run(()->h.r.visits.planBegin(1,ROOM,visitor,1,Q));var q=h.run(()->h.r.visits.planQueue(1,v.revision(),Q,P));var a=h.run(()->h.r.visits.planAdmit(1,q.revision(),0,Q,P));h.arrive(h.run(()->h.r.visits.planTravel(1,a.revision(),Set.of(Mode.WALK),128)));h.run(()->h.r.visits.planStart(1,a.revision(),Q,P));
   h.run(()->h.r.people.planCreateManaged(2,"Old Applicant",Depth.PERSISTENT,node(4)));
  }
  try(var root=new SimulationRoot(new FileJournal(file))){root.exportCheckpoint(Path.of(args[1]));}
 }
}
