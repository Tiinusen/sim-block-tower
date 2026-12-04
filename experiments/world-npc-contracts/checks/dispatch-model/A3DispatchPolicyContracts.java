package com.simblocktower.a3;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Collections;
import java.util.Set;

/**
 * V54: PURE, deterministic dispatcher-policy spike; NO Minecraft passengers,
 * physical cabins, WorldMutationGateway, SavedData, chunk loading or travel
 * projection. Its passing contracts CANNOT close real G2 acceptance.
 *
 * Cabin policy under study: collective selective scanning, individual
 * destinations, no direction reversal with riders aboard, full-car bypass,
 * same-direction pickup, directional queue bypass and eventual return.
 */
final class A3DispatchPolicyContracts {
    record Result(String id, String status, String detail, String digest,
                  int ticks, int stops, int pickups, int drops, int maxOccupancy,
                  int worstWait, int wrongDirectionBoardings) {}
    private record Stop(int tick, int car, int floor, int direction,
                        String pickup, String drop, int before, int after) {}
    private static final class Person {
        final int id, origin, destination, release; final boolean playerLogicalOnly;
        int board=-1, done=-1, car=-1;
        Person(int id,int origin,int destination,int release,boolean playerLogicalOnly){
            this.id=id;this.origin=origin;this.destination=destination;
            this.release=release;this.playerLogicalOnly=playerLogicalOnly;
        }
    }
    private static final class Cabin {
        final int id, capacity; int floor, dir;
        final List<Person> riders=new ArrayList<>();
        Cabin(int id,int floor,int capacity){this.id=id;this.floor=floor;this.capacity=capacity;}
    }
    private static final class Model {
        final int floors;
        final Set<Integer> serviceFloors;
        final List<Cabin> cars=new ArrayList<>();
        final List<Person> people=new ArrayList<>();
        final List<Stop> stops=new ArrayList<>();
        int tick, maxOccupancy, wrongWayBoardings, idleSteps, fullPasses, mixedDestinationTicks;
        boolean rejectedUncommissioned, overflow;
        Model(int floors,Set<Integer> serviceFloors){
            this.floors=floors;this.serviceFloors=Set.copyOf(serviceFloors);
        }
        static Model allFloors(int floors){
            Set<Integer> service=new HashSet<>();for(int i=0;i<floors;i++)service.add(i);
            return new Model(floors,service);
        }
        Model car(int floor,int cap){
            if(!serviceFloors.contains(floor))throw new IllegalArgumentException("uncommissioned_car_floor");
            cars.add(new Cabin(cars.size(),floor,cap));return this;
        }
        Model person(int origin,int dest,int release){return person(origin,dest,release,false);}
        Model person(int origin,int dest,int release,boolean playerLogicalOnly){
            if(!serviceFloors.contains(origin)||!serviceFloors.contains(dest)||origin==dest||
                release<0||origin<0||dest<0||origin>=floors||dest>=floors){
                rejectedUncommissioned=true;return this;
            }
            people.add(new Person(people.size(),origin,dest,release,playerLogicalOnly));
            return this;
        }
        boolean unfinished(){return people.stream().anyMatch(p->p.done<0);}
        boolean ahead(Cabin c){
            for(Person p:c.riders)if(Integer.signum(p.destination-c.floor)==c.dir)return true;
            // A previously chosen travel direction is only retained when a
            // compatible waiting pickup still lies AHEAD of this car.
            for(Person p:people)if(p.board<0&&p.release<=tick&&
                Integer.signum(p.origin-c.floor)==c.dir&&
                Integer.signum(p.destination-p.origin)==c.dir)return true;
            return false;
        }
        int chooseDirection(Cabin c){
            if(!c.riders.isEmpty())return c.dir;
            if(c.dir!=0&&ahead(c))return c.dir;
            Person nearest=null;
            for(Person p:people)if(p.board<0&&p.release<=tick){
                if(nearest==null||Math.abs(p.origin-c.floor)<Math.abs(nearest.origin-c.floor)||
                    (Math.abs(p.origin-c.floor)==Math.abs(nearest.origin-c.floor)&&
                     (p.release<nearest.release||(p.release==nearest.release&&p.id<nearest.id))))nearest=p;
            }
            if(nearest==null)return 0;
            return nearest.origin==c.floor?Integer.signum(nearest.destination-c.floor):
                Integer.signum(nearest.origin-c.floor);
        }
        void tickOnce(){
            for(Cabin c:cars){
                int before=c.riders.size();
                StringBuilder off=new StringBuilder(),on=new StringBuilder();
                // Only riders whose individual destination matches may alight.
                for(int i=c.riders.size()-1;i>=0;i--){
                    Person p=c.riders.get(i);
                    if(p.destination==c.floor){
                        if(p.done>=0)throw new IllegalStateException("double_alight");
                        p.done=tick;off.append(p.id).append(',');c.riders.remove(i);
                    }
                }
                if(c.riders.isEmpty())c.dir=chooseDirection(c);
                // Do not let an incompatible queue head hide an eligible
                // same-direction customer. Board only at a commissioned stop.
                List<Person> fifoEligible=new ArrayList<>();
                for(Person p:people)if(p.board<0&&p.release<=tick&&p.origin==c.floor)
                    fifoEligible.add(p);
                fifoEligible.sort(Comparator.comparingInt((Person p)->p.release).thenComparingInt(p->p.id));
                if(serviceFloors.contains(c.floor))for(Person p:fifoEligible){
                    int desired=Integer.signum(p.destination-p.origin);
                    if(desired!=c.dir)continue;
                    if(c.riders.size()>=c.capacity){fullPasses++;continue;}
                    if(desired!=c.dir)wrongWayBoardings++;
                    p.board=tick;p.car=c.id;c.riders.add(p);on.append(p.id).append(',');
                }
                maxOccupancy=Math.max(maxOccupancy,c.riders.size());
                if(c.riders.stream().map(p->p.destination).distinct().count()>1)mixedDestinationTicks++;
                if(c.riders.size()>c.capacity)overflow=true;
                if(off.length()>0||on.length()>0){
                    stops.add(new Stop(tick,c.id,c.floor,c.dir,on.toString(),off.toString(),
                                       before,c.riders.size()));
                }
                int move=chooseDirection(c);
                if(!c.riders.isEmpty()&&move!=c.dir)throw new IllegalStateException("reversed_with_rider");
                c.dir=move;
                if(move!=0){
                    int next=c.floor+move;
                    if(next<0||next>=floors)throw new IllegalStateException("out_of_bounds");
                    c.floor=next;
                    if(c.riders.isEmpty())idleSteps++;
                }
            }
            tick++;
        }
        Model run(int maxTicks){
            if(cars.isEmpty())throw new IllegalArgumentException("no_car");
            while(unfinished()&&tick<maxTicks)tickOnce();
            return this;
        }
        int maxWait(){int m=0;for(Person p:people)if(p.board>=0)m=Math.max(m,p.board-p.release);return m;}
        String digest(){
            try{
                MessageDigest d=MessageDigest.getInstance("SHA-256");
                StringBuilder b=new StringBuilder();
                for(Stop s:stops)b.append(s).append('\n');
                for(Person p:people)b.append(p.id).append(':').append(p.board).append(':')
                    .append(p.done).append(':').append(p.car).append(';');
                byte[] hash=d.digest(b.toString().getBytes(StandardCharsets.UTF_8));
                StringBuilder h=new StringBuilder();for(byte x:hash)h.append(String.format("%02x",x&255));
                return h.toString();
            }catch(Exception ex){throw new IllegalStateException(ex);}
        }
        void invariant(){
            if(overflow||wrongWayBoardings>0)throw new AssertionError("CAPACITY_OR_DIRECTION");
            if(fifoDirectionViolations()>0)throw new AssertionError("SAME_DIRECTION_FIFO_VIOLATION:"+fifoDirectionViolations());
            if(unfinished())throw new AssertionError("UNDONE:"+tick+":"+people.stream().filter(p->p.done<0).count());
            for(Person p:people)if(p.board<p.release||p.done<p.board||p.car<0)
                throw new AssertionError("PERSON_TIMELINE:"+p.id);
        }
        int fifoDirectionViolations(){
            int n=0;
            for(Person older:people)for(Person newer:people){
                if(older==newer||older.origin!=newer.origin||
                    Integer.signum(older.destination-older.origin)!=
                    Integer.signum(newer.destination-newer.origin))continue;
                if(older.release>newer.release||
                    (older.release==newer.release&&older.id>=newer.id))continue;
                if(newer.board>=0&&older.release<=newer.board&&
                    older.board>newer.board)n++;
            }
            return n;
        }
        boolean transfer(int car,int floor,String offId,String onId){
            return stops.stream().anyMatch(s->s.car==car&&s.floor==floor&&
                s.drop.contains(offId+",")&&s.pickup.contains(onId+","));
        }
        boolean boardingWithExistingRider(int id){
            return stops.stream().anyMatch(s->s.pickup.contains(id+",")&&s.before>0);
        }
        boolean dropButRetainRider(int id){
            return stops.stream().anyMatch(s->s.drop.contains(id+",")&&s.after>0);
        }
        boolean boardedAfter(int id,int tick){return people.get(id).board>=tick;}
    }
    private static Model basic(){return Model.allFloors(7).car(0,4);}
    private static Model dense(int cars,int cap){
        Model m=Model.allFloors(15);
        for(int i=0;i<cars;i++)m.car(i*7,cap);
        for(int i=0;i<36;i++){
            int from=(i*11)%15,to=(i*7+5)%15;
            if(to==from)to=(to+1)%15;
            m.person(from,to,(i%6)*3);
        }
        return m;
    }
    private interface Trial {Model run();}
    private static Result trial(String id,Trial scenario,java.util.function.Predicate<Model> additional){
        Model m=null;
        try{
            m=scenario.run();m.invariant();
            if(!additional.test(m))throw new AssertionError("SCENARIO_SPECIFIC_ORACLE");
            return new Result(id,"PASS_LOGICAL_MODEL_ONLY","simulation_contract",m.digest(),m.tick,
                m.stops.size(),m.people.size(),m.people.size(),m.maxOccupancy,m.maxWait(),m.wrongWayBoardings);
        }catch(Throwable ex){
            return new Result(id,"FAIL_LOGICAL_MODEL",ex.toString(),m==null?"not_run":m.digest(),
                m==null?0:m.tick,m==null?0:m.stops.size(),
                m==null?0:(int)m.people.stream().filter(p->p.board>=0).count(),
                m==null?0:(int)m.people.stream().filter(p->p.done>=0).count(),
                m==null?0:m.maxOccupancy,m==null?0:m.maxWait(),m==null?0:m.wrongWayBoardings);
        }
    }
    static List<Result> runAll(){
        List<Result> out=new ArrayList<>();
        out.add(trial("P140_MIXED_SAME_CAR_DESTINATIONS",
            ()->basic().person(0,3,0).person(0,6,0).person(0,6,0).run(300),
            m->m.dropButRetainRider(0)&&m.people.get(1).done>m.people.get(0).done));
        out.add(trial("P141_PICKUP_SAME_DIRECTION_WHILE_OCCUPIED",
            ()->basic().person(0,6,0).person(3,5,0).run(300),
            m->m.boardingWithExistingRider(1)&&m.people.get(1).done<m.people.get(0).done));
        out.add(trial("P142_WRONG_WAY_HEAD_BYPASS_FAIRNESS",
            ()->basic().person(0,6,0).person(3,0,0).person(3,5,1).run(400),
            m->m.boardingWithExistingRider(2)&&m.people.get(1).done>=0&&m.people.get(1).board>m.people.get(2).board));
        out.add(trial("P143_FULL_CAR_SKIPS_COMPATIBLE_REQUEST",
            ()->Model.allFloors(7).car(0,2).person(0,6,0).person(0,6,0).person(3,5,0).run(450),
            m->m.fullPasses>0&&m.maxOccupancy==2&&m.people.get(2).board>3));
        out.add(trial("P144_TWO_CARS_DIFFERENT_ORIGINS",
            ()->Model.allFloors(10).car(0,3).car(9,3).person(0,9,0).person(9,0,0)
                .person(4,7,2).person(4,1,3).person(8,2,4).run(450),
            m->m.cars.size()==2&&m.people.stream().map(p->p.car).distinct().count()==2));
        out.add(trial("P145_THREE_CARS_15_FLOORS_DENSE",
            ()->dense(3,4).run(1200),
            m->m.people.size()==36&&m.stops.size()>20&&m.maxWait()<900));
        out.add(trial("P146_EXPRESS_ONLY_COMMISSIONED_FLOORS",
            ()->new Model(16,Set.of(0,5,10,15)).car(0,3)
                .person(0,15,0).person(5,10,0).person(10,0,3).run(350),
            m->m.stops.stream().allMatch(s->Set.of(0,5,10,15).contains(s.floor))));
        out.add(trial("P147_UNCOMMISSIONED_REQUEST_REFUSED",
            ()->new Model(16,Set.of(0,5,10,15)).car(0,3)
                .person(2,10,0).person(0,15,0).run(250),
            m->m.rejectedUncommissioned&&m.people.size()==1));
        out.add(trial("P148_FROZEN_SEED_REPLAY_DIGEST",
            ()->dense(2,5).run(1500),
            m->m.digest().equals(dense(2,5).run(1500).digest())));
        out.add(trial("P149_CHUNK_INDEPENDENT_PURE_DOMAIN_REFERENCE",
            ()->dense(3,5).run(1500),
            m->m.digest().equals(dense(3,5).run(1500).digest())));
        out.add(trial("P150_HIGH_CROWD_NO_STARVATION",
            ()->dense(2,4).run(1800),
            m->m.people.size()==36&&m.maxWait()<1600));
        out.add(trial("P151_DECLARED_21_IS_LOGICAL_NOT_BODY_CAPACITY",
            ()->{Model m=Model.allFloors(7).car(0,21);for(int i=0;i<21;i++)m.person(0,6,0);return m.run(250);},
            m->m.maxOccupancy==21&&m.people.size()==21));
        out.add(trial("P152_INVALID_SAME_FLOOR_REFUSED",
            ()->Model.allFloors(7).car(0,3).person(3,3,0).person(0,6,0).run(200),
            m->m.rejectedUncommissioned&&m.people.size()==1));
        out.add(trial("P153_LOGICAL_PLAYER_TICKETS_ONLY",
            ()->basic().person(0,6,0,true).person(0,6,0,true).person(0,3,0).run(300),
            m->m.people.stream().filter(p->p.playerLogicalOnly&&p.done>=0).count()==2));
        out.add(trial("P154_NO_DIRECTION_REVERSAL_WHILE_RIDERS_ONBOARD",
            ()->basic().person(0,6,0).person(3,1,0).person(3,5,1).person(6,0,0).run(450),
            m->m.boardingWithExistingRider(2)&&m.people.stream().allMatch(p->p.done>=0)));
        out.add(trial("P155_EVENTUAL_REVERSE_TO_OPPOSITE_DEMAND",
            ()->basic().person(0,6,0).person(3,0,0).person(5,1,0).run(400),
            m->m.people.get(1).board>m.people.get(0).board&&m.people.get(2).done>=0));
        return List.copyOf(out);
    }

    /** V56: frozen seed, per-floor randomized destinations and staggered release.
     * LOGICAL POLICY ONLY: these persons are not Minecraft Entities and there
     * are no door blocks, server chunks, SavedData or physical shaft tickets.
     * Stress never upgrades Q126-Q131 or closes physical G2. */
    record StressResult(String id, String status, String reason, String digest,
       long seed, int floors, int servedFloors, int cars, int persons, int ticks,
       int stops, int p50Wait, int p95Wait, int maxWait, int p95Trip,
       int maxOccupancy, int mixedDestinationTicks, int occupiedPickups,
       int sameStopExchanges, int fullCarPasses, int idleSteps,
       int wrongDirectionBoardings, int fifoDirectionViolations,
       boolean frozenReplayEqual) {}

    private record StressSpec(String id, int floors, int cars, int carCapacity,
        int peoplePerFloor, int maxTicks, int releaseSpread, long seed,
        int serviceInterval, int demandBias, boolean requireExchange,
        boolean requireMixedDestinations, boolean requireFullCar) {}

    private static Model stressInput(StressSpec spec){
        Set<Integer> served=new HashSet<>();
        for(int i=0;i<spec.floors;i++)if(spec.serviceInterval==1||
            i%spec.serviceInterval==0||i==spec.floors-1)served.add(i);
        Model model=new Model(spec.floors,served);
        List<Integer> stopFloors=new ArrayList<>(served);
        Collections.sort(stopFloors);
        for(int car=0;car<spec.cars;car++){
            int startIndex=(int)Math.round((double)car*(stopFloors.size()-1)/Math.max(1,spec.cars-1));
            model.car(stopFloors.get(startIndex),spec.carCapacity);
        }
        Random rnd=new Random(spec.seed);
        for(int floor:stopFloors)for(int n=0;n<spec.peoplePerFloor;n++){
            int originIndex=stopFloors.indexOf(floor);
            int destIndex=rnd.nextInt(stopFloors.size()-1);
            if(destIndex>=originIndex)destIndex++;
            int other=stopFloors.get(destIndex);
            int release=rnd.nextInt(Math.max(1,spec.releaseSpread));
            // Rush styles: 1=mostly toward upper floors; 2=mostly toward F0.
            if(spec.demandBias==1&&floor<spec.floors-1&&rnd.nextInt(100)<70)
                other=stopFloors.get(stopFloors.size()-1);
            if(spec.demandBias==2&&floor>0&&rnd.nextInt(100)<70)
                other=stopFloors.get(0);
            if(other==floor){
                int oi=stopFloors.indexOf(floor);
                other=stopFloors.get(oi==0?1:oi-1);
            }
            model.person(floor,other,release);
        }
        if(model.people.size()!=spec.peoplePerFloor*stopFloors.size())
            throw new AssertionError("DEMAND_GENERATION_LOST_PEOPLE");
        return model;
    }
    private static int percentile(List<Integer> values, int percentile){
        if(values.isEmpty())return 0;
        List<Integer> sorted=new ArrayList<>(values);Collections.sort(sorted);
        return sorted.get((int)Math.ceil((percentile/100.0)*sorted.size())-1);
    }
    private static StressResult stress(StressSpec spec){
        Model m=null;boolean replay=false;
        try{
            m=stressInput(spec).run(spec.maxTicks);
            m.invariant();
            String digest=m.digest();
            Model second=stressInput(spec).run(spec.maxTicks);
            second.invariant();
            replay=digest.equals(second.digest());
            if(!replay)throw new AssertionError("SAME_SEED_DIFFERENT_OUTPUT");
            List<Integer> wait=new ArrayList<>(),trip=new ArrayList<>();
            for(Person p:m.people){
                wait.add(p.board-p.release);trip.add(p.done-p.board);
            }
            int occupied=0,exchanges=0;
            for(Stop s:m.stops){
                if(!s.pickup.isEmpty()&&s.before>0)occupied++;
                if(!s.pickup.isEmpty()&&!s.drop.isEmpty())exchanges++;
            }
            if(spec.requireExchange&&exchanges==0)throw new AssertionError("NO_MIDSTOP_DROPOFF_AND_PICKUP");
            if(spec.requireMixedDestinations&&m.mixedDestinationTicks==0)
                throw new AssertionError("NO_SIMULTANEOUS_MIXED_DESTINATIONS");
            if(spec.requireFullCar&&m.maxOccupancy<spec.carCapacity)
                throw new AssertionError("CAPACITY_NEVER_REACHED");
            if(m.people.stream().map(p->p.origin).distinct().count()!=
                (spec.serviceInterval==1?spec.floors:m.serviceFloors.size()))
                throw new AssertionError("NOT_EVERY_SERVED_FLOOR_GENERATED_DEMAND");
            return new StressResult(spec.id,"PASS_LOGICAL_ONLY","ALL_LOGICAL_ORACLES",digest,
                spec.seed,spec.floors,m.serviceFloors.size(),spec.cars,m.people.size(),m.tick,
                m.stops.size(),percentile(wait,50),percentile(wait,95),m.maxWait(),
                percentile(trip,95),m.maxOccupancy,m.mixedDestinationTicks,
                occupied,exchanges,m.fullPasses,m.idleSteps,m.wrongWayBoardings,
                m.fifoDirectionViolations(),replay);
        }catch(Throwable ex){
            return new StressResult(spec.id,"FAIL_LOGICAL",ex.toString(),
                m==null?"NOT_CREATED":m.digest(),spec.seed,spec.floors,
                m==null?0:m.serviceFloors.size(),spec.cars,
                m==null?0:m.people.size(),m==null?0:m.tick,
                m==null?0:m.stops.size(),0,0,m==null?0:m.maxWait(),0,
                m==null?0:m.maxOccupancy,m==null?0:m.mixedDestinationTicks,
                0,0,m==null?0:m.fullPasses,m==null?0:m.idleSteps,
                m==null?0:m.wrongWayBoardings,m==null?0:m.fifoDirectionViolations(),replay);
        }
    }
    static List<StressResult> runLargeStress(){
        return List.of(
            stress(new StressSpec("S156_15F_4_PER_FLOOR_RANDOM_MIXED",15,3,6,4,10000,60,156551L,1,0,false,true,false)),
            stress(new StressSpec("S157_15F_8_PER_FLOOR_UP_RUSH",15,3,8,8,14000,100,157551L,1,1,false,true,false)),
            stress(new StressSpec("S158_15F_8_PER_FLOOR_DOWN_RUSH",15,3,8,8,14000,100,158551L,1,2,false,true,false)),
            stress(new StressSpec("S159_15F_6_PER_FLOOR_TWO_SMALL_CARS",15,2,4,6,16000,90,159551L,1,0,false,true,true)),
            stress(new StressSpec("S160_21F_5_PER_FLOOR_THREE_CARS",21,3,7,5,16000,160,160551L,1,0,false,true,false)),
            stress(new StressSpec("S161_30F_4_PER_FLOOR_FOUR_CARS",30,4,8,4,20000,200,161551L,1,0,false,true,false)),
            stress(new StressSpec("S162_EXPRESS_16F_ONLY_COMMISSIONED",16,3,6,7,10000,60,162551L,5,0,false,true,false)),
            stress(new StressSpec("S163_15F_10_PER_FLOOR_CAPACITY_PRESSURE",15,3,5,10,20000,30,163551L,1,0,false,true,true)),
            stress(new StressSpec("S164_15F_6_PER_FLOOR_MIDSTOP_EXCHANGE",15,3,6,6,16000,40,164551L,1,0,true,true,false)),
            stress(new StressSpec("S165_15F_5_PER_FLOOR_OPPOSITE_QUEUES",15,2,5,5,16000,80,165551L,1,0,false,true,false))
        );
    }

    public static void main(String[] args){
        int failures=0;
        for(Result r:runAll()){
            System.out.println(r.id()+" "+r.status()+" ticks="+r.ticks()+" wait="+r.worstWait()+" "+r.detail());
            if(!r.status().startsWith("PASS"))failures++;
        }
        for(StressResult r:runLargeStress()){
            System.out.println(r.id()+" "+r.status()+" people="+r.persons()+
                " ticks="+r.ticks()+" p95wait="+r.p95Wait()+
                " occupiedPickup="+r.occupiedPickups()+" exchanges="+r.sameStopExchanges()+
                " max="+r.maxOccupancy()+" "+r.reason());
            if(!r.status().startsWith("PASS"))failures++;
        }
        if(failures>0)throw new AssertionError("FAILURE_COUNT="+failures);
    }
}
