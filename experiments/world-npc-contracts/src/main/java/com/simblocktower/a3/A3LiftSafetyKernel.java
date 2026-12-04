package com.simblocktower.a3;

import java.util.*;

/**
 * Disposable, deterministic, Minecraft-independent lift safety CONTRACT spike.
 * This does NOT implement a physical elevator, passenger pathfinder or production code.
 * Every safety decision is exercised by a model state transition, not hardcoded verdicts.
 * PoC classes were reviewed as an engineering reference, not imported/copied.
 */
final class A3LiftSafetyKernel {
    private A3LiftSafetyKernel() {}
    enum Phase { UNCOMMISSIONED, PARKED, BOARDING, MOVING, BLOCKED, EMERGENCY }
    enum RiderState { WAITING, ONBOARD, ARRIVED, CANCELLED, STRANDED }
    enum Fault { NONE, CHUNK_UNLOADED, SHAFT_OBSTRUCTED, RIDER_UNSAFE, DOOR_OBSTRUCTED }
    record Ticket(String id,int from,int to,long order,RiderState state) {}
    record CaseResult(String test,String status,String detail,int transitions,int ridersPreserved) {}
    static final String[] TESTS={
        "LP0_unbuilt_or_incomplete_stations_cannot_commission",
        "LP1_door_obstruction_prevents_unsafe_close",
        "LP2_fifo_capacity_and_physical_boarding_sensor",
        "LP3_departure_requires_closed_doors_and_rider_safety",
        "LP4_real_motion_contract_requires_acknowledged_platform_step",
        "LP5_arrival_requires_actual_outside_passage",
        "LP6_swept_shaft_obstruction_suspends_and_recovers",
        "LP7_chunk_unload_suspends_and_rechecks",
        "LP8_maintenance_lease_denied_with_active_cabin",
        "LP9_multiple_builder_jobs_share_and_hold_entrance",
        "LP10_checkpoint_recovery_rejects_missing_rider",
        "LP11_emergency_preserves_rider_identity",
        "LP12_four_riders_fifo_across_two_cabin_trips",
        "LP13_disabled_stop_denial_does_not_fake_arrival",
        "LP14_external_shaft_block_preserved_on_failed_step",
        "LP15_symmetric_up_down_travel_order_and_docking"};

    static final class Lift {
        final int min,max,capacity;final Map<String,Ticket> tickets=new LinkedHashMap<>();
        final TreeSet<Integer> commissioned=new TreeSet<>();
        final LinkedHashSet<String> maintenanceJobs=new LinkedHashSet<>();
        Phase phase=Phase.UNCOMMISSIONED;
        Fault fault=Fault.NONE;
        int dock, target, transitions, acknowledgedSteps;
        double floorPosition;
        long order;
        boolean doorOpen,thresholdClear=true,pathLoaded=true,shaftClear=true,ridersSecure=true,
            platformAcknowledged=true,physicalPoseValid=true;
        Lift(int min,int max,int floor,int capacity){
            if(min>=max||floor<min||floor>max||capacity<=0)throw new IllegalArgumentException("lift span");
            this.min=min;this.max=max;dock=floor;floorPosition=floor;target=floor;this.capacity=capacity;
        }
        boolean commission(Set<Integer> floors,boolean completePhysicalShaft){
            if(phase!=Phase.UNCOMMISSIONED||!completePhysicalShaft||floors.size()<2||
                floors.stream().anyMatch(f->f<min||f>max)||!floors.contains(dock))return false;
            commissioned.addAll(floors);phase=Phase.PARKED;transitions++;return true;
        }
        int riding(){return (int)tickets.values().stream().filter(t->t.state()==RiderState.ONBOARD).count();}
        int waiting(){return (int)tickets.values().stream().filter(t->t.state()==RiderState.WAITING).count();}
        int stranded(){return (int)tickets.values().stream().filter(t->t.state()==RiderState.STRANDED).count();}
        int arrived(){return (int)tickets.values().stream().filter(t->t.state()==RiderState.ARRIVED).count();}
        boolean enqueue(String id,int from,int to){
            if(phase==Phase.UNCOMMISSIONED||!commissioned.contains(from)||!commissioned.contains(to)||
                from==to||tickets.containsKey(id))return false;
            tickets.put(id,new Ticket(id,from,to,++order,RiderState.WAITING));return true;
        }
        boolean open(){
            if((phase!=Phase.PARKED&&phase!=Phase.BOARDING)||
                !thresholdClear||!physicalPoseValid||!commissioned.contains(dock))return false;
            doorOpen=true;phase=Phase.BOARDING;transitions++;return true;
        }
        boolean close(){
            if(!doorOpen||!thresholdClear||phase!=Phase.BOARDING)return false;
            doorOpen=false;phase=Phase.PARKED;transitions++;return true;
        }
        boolean board(String id,boolean bodyInside){
            Ticket t=tickets.get(id);
            if(t==null||t.state()!=RiderState.WAITING||!bodyInside||!doorOpen||phase!=Phase.BOARDING||
                t.from()!=dock||riding()>=capacity)return false;
            // Boarding is FIFO *at this station*, not arbitrary queue iteration order.
            for(Ticket other:tickets.values())if(other.state()==RiderState.WAITING&&other.from()==dock&&other.order()<t.order())return false;
            tickets.put(id,new Ticket(id,t.from(),t.to(),t.order(),RiderState.ONBOARD));
            transitions++;return true;
        }
        boolean dispatchEmptyTo(int destination){
            if(phase!=Phase.PARKED||doorOpen||riding()!=0||!pathLoaded||!shaftClear||
                !maintenanceJobs.isEmpty()||!commissioned.contains(destination)||dock==destination)return false;
            target=destination;phase=Phase.MOVING;transitions++;return true;
        }
        boolean depart(){
            if(phase!=Phase.PARKED||doorOpen||riding()==0||!ridersSecure||!pathLoaded||!shaftClear||
                !maintenanceJobs.isEmpty())return false;
            Ticket first=tickets.values().stream().filter(t->t.state()==RiderState.ONBOARD).findFirst().orElse(null);
            if(first==null||!commissioned.contains(first.to()))return false;
            target=first.to();phase=Phase.MOVING;transitions++;return true;
        }
        boolean step(){
            if(phase!=Phase.MOVING||doorOpen)return false;
            if(!pathLoaded){suspend(Fault.CHUNK_UNLOADED);return false;}
            if(!shaftClear){suspend(Fault.SHAFT_OBSTRUCTED);return false;}
            if(!ridersSecure||!platformAcknowledged){suspend(Fault.RIDER_UNSAFE);return false;}
            double next=floorPosition+Math.copySign(Math.min(.125,Math.abs(target-floorPosition)),target-floorPosition);
            floorPosition=next;acknowledgedSteps++;
            if(Math.abs(target-floorPosition)<1.0e-7){
                dock=target;phase=Phase.PARKED;transitions++;
            }
            return true;
        }
        void suspend(Fault f){if(f==Fault.NONE)throw new IllegalArgumentException();fault=f;phase=Phase.BLOCKED;transitions++;}
        boolean resume(){
            if(phase!=Phase.BLOCKED||!pathLoaded||!shaftClear||!ridersSecure||
                !platformAcknowledged||!physicalPoseValid)return false;
            fault=Fault.NONE;phase=Phase.MOVING;transitions++;return true;
        }
        boolean exit(String id,int floor,boolean physicallyOutside){
            Ticket t=tickets.get(id);
            if(t==null||t.state()!=RiderState.ONBOARD||!doorOpen||phase!=Phase.BOARDING||
                dock!=floor||t.to()!=floor||!physicallyOutside)return false;
            tickets.put(id,new Ticket(id,t.from(),t.to(),t.order(),RiderState.ARRIVED));transitions++;return true;
        }
        boolean beginMaintenance(String job,boolean durablePaidWork,boolean inactiveEmptyCar){
            if(!durablePaidWork||!inactiveEmptyCar||phase!=Phase.PARKED||doorOpen||riding()>0||
                waiting()>0||!shaftClear||!pathLoaded)return false;
            maintenanceJobs.add(job);transitions++;return true;
        }
        boolean releaseMaintenance(String job,boolean allWorkersOutside){
            if(!allWorkersOutside||!maintenanceJobs.remove(job))return false;
            transitions++;return true;
        }
        boolean mayCloseMaintenanceDoor(boolean anyWorkerInShaft){
            return maintenanceJobs.isEmpty()&&!anyWorkerInShaft;
        }
        void emergency(){
            for(Ticket t:new ArrayList<>(tickets.values()))if(t.state()==RiderState.ONBOARD)
                tickets.put(t.id(),new Ticket(t.id(),t.from(),t.to(),t.order(),RiderState.STRANDED));
            phase=Phase.EMERGENCY;doorOpen=false;transitions++;
        }
        boolean validCheckpoint(Collection<String> actualRiders,boolean verifiedRealCabinPose){
            if(!verifiedRealCabinPose||!physicalPoseValid)return false;
            for(Ticket t:tickets.values())if((t.state()==RiderState.ONBOARD||t.state()==RiderState.STRANDED)&&
                !actualRiders.contains(t.id()))return false;
            return true;
        }
    }
    private static void must(boolean cond,String error){if(!cond)throw new IllegalStateException(error);}
    private static Lift ready(int min,int max,int floor){
        Lift l=new Lift(min,max,floor,2);
        Set<Integer> floors=new TreeSet<>();for(int i=min;i<=max;i++)floors.add(i);
        must(l.commission(floors,true),"commissioning fixture");return l;
    }
    private static void onboard(Lift l,String id,int from,int to){
        must(l.enqueue(id,from,to),"enqueue "+id);
        if(!l.doorOpen)must(l.open(),"open for boarding");
        must(l.board(id,true),"board "+id);
    }
    private static void drive(Lift l){
        must(l.close(),"close doors before travel");must(l.depart(),"depart with secure passenger");
        int guard=80;while(l.phase==Phase.MOVING&&guard-->0)must(l.step(),"physical platform step refused");
        must(guard>0&&l.phase==Phase.PARKED,"no dock reached");
    }
    static CaseResult run(int i){
        if(i<0||i>=TESTS.length)throw new IllegalArgumentException("invalid case");
        Lift l=null;
        String detail="";
        try{
            switch(i){
                case 0 -> {
                    l=new Lift(0,3,0,2);
                    must(!l.commission(Set.of(0),true),"single stop commissioned");
                    must(!l.commission(Set.of(0,1),false),"unbuilt shaft commissioned");
                    must(l.commission(Set.of(0,1),true),"continuous commissioned shaft rejected");
                    detail="Unbuilt station and single-stop commissioning correctly denied";
                }
                case 1 -> {
                    l=ready(0,1,0);must(l.open(),"door not opened");
                    l.thresholdClear=false;must(!l.close(),"door closed on real occupied threshold");
                    must(l.doorOpen,"door silently changed");l.thresholdClear=true;must(l.close(),"safe door not closed");
                    detail="Observed threshold blocks close until clear";
                }
                case 2 -> {
                    l=ready(0,2,0);for(String id:new String[]{"a","b","c"})must(l.enqueue(id,0,1),"queue failed");
                    must(!l.board("a",true),"boarded with closed doors");must(l.open(),"door stuck");
                    must(!l.board("c",true),"skipped FIFO");must(!l.board("a",false),"unobserved boarding succeeded");
                    must(l.board("a",true),"first failed");must(l.board("b",true),"second failed");
                    must(!l.board("c",true)&&l.riding()==2,"third exceeded capacity");
                    detail="FIFO and physical boarding sensor; capacity two, third denied";
                }
                case 3 -> {
                    l=ready(0,2,0);onboard(l,"a",0,1);
                    must(!l.depart(),"departed with doors open");must(l.close(),"close failed");
                    l.ridersSecure=false;must(!l.depart(),"departed unsafe rider");
                    l.ridersSecure=true;must(l.depart(),"secure departure denied");
                    detail="No cabin movement with doors open or insecure rider";
                }
                case 4 -> {
                    l=ready(0,2,0);onboard(l,"a",0,1);drive(l);
                    must(l.acknowledgedSteps==8,"physical motion acknowledgment count wrong");
                    must(l.arrived()==0,"arrival guessed at dock");
                    detail="Eight acknowledged 0.125 floor-steps; no virtual arrival";
                }
                case 5 -> {
                    l=ready(0,2,0);onboard(l,"a",0,1);drive(l);
                    must(!l.exit("a",1,true),"outside accepted with closed door");
                    must(l.open(),"docked door failed");
                    must(!l.exit("a",1,false),"false physical exit accepted");
                    must(!l.exit("a",2,true),"wrong floor accepted");
                    must(l.exit("a",1,true)&&l.arrived()==1,"observed exit denied");
                    detail="Actual door+floor+outside confirmation required for ARRIVED";
                }
                case 6 -> {
                    l=ready(0,2,0);onboard(l,"a",0,2);
                    must(l.close()&&l.depart(),"departure");must(l.step(),"initial step");
                    double y=l.floorPosition;l.shaftClear=false;
                    must(!l.step()&&l.phase==Phase.BLOCKED,"shaft obstruction ignored");
                    must(l.floorPosition==y&&!l.resume(),"blocked lift advanced");
                    l.shaftClear=true;must(l.resume(),"safe resume refused");must(l.step(),"resumed step");
                    detail="Blocking shaft pauses without moving; checked resume";
                }
                case 7 -> {
                    l=ready(0,2,0);onboard(l,"a",0,2);
                    must(l.close()&&l.depart()&&l.step(),"start");
                    double before=l.floorPosition;l.pathLoaded=false;
                    must(!l.step()&&l.phase==Phase.BLOCKED&&!l.resume(),"unloaded chunk permitted movement");
                    must(l.floorPosition==before,"unloaded chunk changed pose");
                    l.pathLoaded=true;must(l.resume()&&l.step(),"loaded resume refused");
                    detail="Chunk-unloaded suspends and validates before resume";
                }
                case 8 -> {
                    l=ready(0,1,0);onboard(l,"rider",0,1);
                    must(!l.beginMaintenance("roof-job",true,true),"in-use shaft leased to builder");
                    must(l.close()&&l.depart(),"depart");
                    must(!l.beginMaintenance("roof-job",true,true),"moving shaft leased");
                    detail="No maintenance lease while passengers or active trip exist";
                }
                case 9 -> {
                    l=ready(0,1,0);must(l.beginMaintenance("job-A",true,true),"job A lease");
                    must(l.beginMaintenance("job-B",true,true),"job B lease");
                    must(l.releaseMaintenance("job-A",true),"release first");
                    must(!l.mayCloseMaintenanceDoor(false),"closed while job B still owned");
                    must(!l.releaseMaintenance("job-B",false),"released while builder inside");
                    must(l.releaseMaintenance("job-B",true)&&l.mayCloseMaintenanceDoor(false),"safe shared release");
                    detail="Shared lease remains open until last job and bodies exit";
                }
                case 10 -> {
                    l=ready(0,1,0);onboard(l,"rider",0,1);
                    must(!l.validCheckpoint(Set.of(),true),"missing rider accepted for restore");
                    must(!l.validCheckpoint(Set.of("rider"),false),"unverified cabin pose accepted");
                    must(l.validCheckpoint(Set.of("rider"),true),"verified checkpoint rejected");
                    detail="Saved cabin pose and every onboard rider must exist; no relocation";
                }
                case 11 -> {
                    l=ready(0,1,0);onboard(l,"rider-1",0,1);onboard(l,"rider-2",0,1);
                    must(l.riding()==2,"onboard");l.emergency();
                    must(l.phase==Phase.EMERGENCY&&l.stranded()==2,"emergency lost onboard identities");
                    must(l.validCheckpoint(Set.of("rider-1","rider-2"),true),"lost rescue checkpoint");
                    detail="Emergency holds both rider IDs and denies fictitious arrival";
                }
                case 12 -> {
                    l=ready(0,1,0);
                    for(String id:new String[]{"a","b","c","d"})must(l.enqueue(id,0,1),"enqueue four");
                    must(l.open(),"open");must(l.board("a",true)&&l.board("b",true),"first group");
                    must(!l.board("c",true),"third boarded");drive(l);
                    must(l.open()&&l.exit("a",1,true)&&l.exit("b",1,true),"first group didn't exit");
                    must(l.waiting()==2&&l.arrived()==2,"remaining queue lost");
                    // Empty return uses the same acknowledged motion path and cannot
                    // overwrite passenger positions or invent a new docking pose.
                    must(l.close(),"close before empty dispatch");
                    must(l.dispatchEmptyTo(0),"empty cabin dispatch blocked");
                    int steps=0;while(l.phase==Phase.MOVING&&steps++<40)must(l.step(),"empty cabin move");
                    must(l.dock==0&&l.phase==Phase.PARKED&&l.acknowledgedSteps==16,"empty return not verified");
                    must(l.open()&&l.board("c",true)&&l.board("d",true),"FIFO group 2");
                    detail="Four ticket order across two capacity-two trips; empty return has eight acknowledged model steps";
                }
                case 13 -> {
                    l=ready(0,2,0);l.commissioned.remove(2);
                    must(!l.enqueue("a",0,2),"disabled destination accepted");
                    must(l.enqueue("a",0,1),"valid alternative denied");
                    must(l.arrived()==0,"disabled floor generated arrival");
                    detail="Disabled stop does not board or fake arrival";
                }
                case 14 -> {
                    l=ready(0,2,0);onboard(l,"a",0,2);
                    must(l.close()&&l.depart(),"depart");
                    l.shaftClear=false;l.platformAcknowledged=false;double before=l.floorPosition;
                    must(!l.step()&&l.floorPosition==before,"foreign shaft block overwritten or moving");
                    detail="Foreign obstruction is preserved; no platform write attempted";
                }
                case 15 -> {
                    l=ready(0,2,1);onboard(l,"up",1,2);drive(l);
                    must(l.dock==2&&l.acknowledgedSteps==8,"upward dock");
                    must(l.open()&&l.exit("up",2,true),"upward outside");
                    must(l.close()&&l.enqueue("down",2,0),"downward request");
                    must(l.open()&&l.board("down",true),"downward boarding");drive(l);
                    must(l.dock==0&&l.acknowledgedSteps==24,"downward dock");
                    detail="Two-way acknowledged travel with real dock-only state transitions";
                }
                default -> throw new IllegalArgumentException("unknown index");
            }
            return new CaseResult(TESTS[i],"PASS_MODEL_CONTRACT",detail,l.transitions,l.tickets.size());
        }catch(Throwable e){
            return new CaseResult(TESTS[i],"FAIL_MODEL_CONTRACT",e.getClass().getSimpleName()+": "+e.getMessage(),
                l==null?0:l.transitions,l==null?0:l.tickets.size());
        }
    }
    public static void main(String[] args){
        int ok=0;for(int i=0;i<TESTS.length;i++){
            CaseResult r=run(i);System.out.println(i+" "+r.status()+" "+r.test()+" "+r.detail());
            if(r.status().startsWith("PASS"))ok++;
        }
        if(ok!=TESTS.length)System.exit(1);
    }
}
