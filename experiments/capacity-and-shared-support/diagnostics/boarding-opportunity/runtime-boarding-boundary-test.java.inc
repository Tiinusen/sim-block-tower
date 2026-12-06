private static SimulationDriver noLiftDriver(Harness h){
        // Isolate normal-Post accounting at the real Root/Driver boundary.
        // Fixture commands use the same lane; no autonomous lift evidence here.
        return h.r.driver(new SimulationDriver.Ports(s->false,
            (o,p,t)->com.simblocktower.foundation.business.CashTypes.RevenueProof.UNKNOWN,
            (p,n)->false,(p,t)->false),Set.of(Mode.LIFT),64);
    }
    private static void drainAt(SimulationDriver d,long raw){
        long limit=System.nanoTime()+TimeUnit.SECONDS.toNanos(10);
        while(true){
            var result=d.pump(raw,1000);
            if(result.state()==SimulationDriver.State.CAUGHT_UP)return;
            if(result.state()!=SimulationDriver.State.WORKING||System.nanoTime()>=limit)
                throw new AssertionError("bounded driver drain "+result);
            Thread.yield();
        }
    }
    private static void actualPost(Harness h,SimulationDriver d,long ordinal,long raw){
        ok(!h.lane.metrics().inFlight(),"test begins with unfenced actual Post");
        h.r.runtimePost(ordinal,raw,1000);
        boolean denied=false;
        try{h.r.runtimePost(ordinal,raw,1000);}catch(IllegalArgumentException ex){denied=true;}
        ok(denied,"duplicate ordinal rejected before opportunity accounting");
        drainAt(d,raw); // raw pumps and ACK do not count as additional Posts
    }
    private static void runtimeBoardingBoundary(Path dir)throws Exception{
        try(var h=new Harness(new FoundationSuite.Disk())){
            h.setupTower(1,4);
            h.setupService(1,10,20,Profile.STANDARD,3,0,1,2,3);
            h.setupService(1,11,21,Profile.STANDARD,3,0,1,2,3);
            h.rider(201,10,0,2,OFF);h.rider(202,11,0,3,OFF);
            var fleet=h.r.lifts;var d=noLiftDriver(h);
            actualPost(h,d,0,0);
            h.dispatch(20,OFF);h.open(20,OFF);h.offer(20,OFF);
            // Calendar warp and many direct driver/ACK pumps earn no credit.
            h.clock(1000);drainAt(d,1000);
            ok(!fleet.boardingExpired(h.car(20)),"calendar catch-up does not exhaust live window");
            for(int i=1;i<=10;i++)actualPost(h,d,i*1000L,1000);
            ok(!fleet.boardingExpired(h.car(20)),"10 genuine opportunities, not 10000 ordinals");
            h.dispatch(21,OFF);h.open(21,OFF);h.offer(21,OFF);
            for(int i=11;i<20;i++)actualPost(h,d,i*1000L,1000);
            ok(!fleet.boardingExpired(h.car(20))&&!fleet.boardingExpired(h.car(21)),"independent staggered windows before first expiry");
            actualPost(h,d,20000,1000);
            ok(fleet.boardingExpired(h.car(20))&&!fleet.boardingExpired(h.car(21)),"first car expires; second keeps its own start");
            for(int i=21;i<=30;i++)actualPost(h,d,i*1000L,1000);
            ok(fleet.boardingExpired(h.car(21)),"second car expires after its own 20 opportunities");
        }
        Path store=dir.resolve("runtime-first-post-recovery");Ticket original;
        try(var h=new Harness(new FileJournal(store))){
            h.setupTower(1,4);h.setupService(1,10,20,Profile.STANDARD,3,0,1,2,3);
            original=h.rider(201,10,0,2,OFF);var d=noLiftDriver(h);
            actualPost(h,d,0,0);h.dispatch(20,OFF);h.open(20,OFF);h.offer(20,OFF);
            ok(!h.r.lifts.boardingExpired(h.car(20)),"fresh offered car still within window");
        }
        try(var h=new Harness(new FileJournal(store))){
            var fleet=h.r.lifts;
            ok(!fleet.reconciledCar(id(20)),"replayed car unarmed before runtime Post");
            ok(!fleet.boardingExpired(h.car(20)),"legacy direct policy still sees calendar deadline");
            var d=noLiftDriver(h);
            actualPost(h,d,5000,0);
            ok(fleet.boardingExpired(h.car(20))&&!fleet.reconciledCar(id(20)),
                "first actual runtime Post selects conservative expiry before fixture reconciliation");
            ok(fleet.ticket(original.person()).orElseThrow().state()==TicketState.OFFERED,"old custody retained");
            h.progressed(h.run(()->fleet.planReconcile(h.action(20),OFF)));
            ok(h.offer(20,OFF).isEmpty(),"old window cannot create fresh offers");
            var returns=new com.simblocktower.foundation.lift.LiftStepper.Ports(
                (p,t)->Optional.of(id(10)),ACCESS,
                (check,a,service,car,affected,custody)->check==Check.RETURN_TO_QUEUE?Proof.OFFSCREEN:Proof.DENIED);
            h.progressed(h.run(()->h.r.liftStepper.planCar(id(20),returns)));
            ok(fleet.ticket(original.person()).orElseThrow().equals(original),"same ticket and queue order after safe return");
        }
        pass("actual runtime Post boundary: ordinal and pump separation, staggered cars, first-Post restart and original FIFO return");
    }
