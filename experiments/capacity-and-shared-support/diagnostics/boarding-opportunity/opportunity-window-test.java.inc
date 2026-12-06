    private static void opportunityWindow(Path dir)throws Exception{
        Path journal=dir.resolve("opportunity"),checkpoint=dir.resolve("opportunity-cp");
        Ticket one,two;long due;
        try(var h=new Harness(new FileJournal(journal))){
            h.setupTower(1,4);h.setupService(1,10,20,Profile.STANDARD,3,0,1,2,3);
            one=h.rider(201,10,0,2,OFF);two=h.rider(202,10,0,3,OFF);
            var fleet=h.r.lifts;
            var ports=new com.simblocktower.foundation.lift.LiftStepper.Ports((p,t)->Optional.of(id(10)),ACCESS,OFF);
            var denied=new com.simblocktower.foundation.lift.LiftStepper.Ports((p,t)->Optional.of(id(10)),ACCESS,DENY);
            fleet.normalBoardingPost(true);
            h.dispatch(20,OFF);h.open(20,OFF);due=h.car(20).due();
            var offers=h.offer(20,OFF);ok(offers.size()==2,"two original offers");
            for(int i=0;i<120;i++)fleet.normalBoardingPost(false);
            h.clock(due+200);
            ok(!fleet.boardingExpired(h.car(20)),"calendar catch-up and 120 fenced Posts do not expire an active runtime window");
            long seq=h.r.sequence();
            ok(h.run(()->h.r.liftStepper.planCar(id(20),denied)).outcome()==Outcome.BLOCKED&&h.r.sequence()==seq,"no proof, no transition while window available");
            for(int i=0;i<19;i++)fleet.normalBoardingPost(true);
            ok(!fleet.boardingExpired(h.car(20)),"19 available Posts, configured 20");
            // A successful board revises the car but must not reset its window.
            h.board(20,List.of(offers.getFirst()),OFF);
            fleet.normalBoardingPost(true);
            ok(fleet.boardingExpired(h.car(20)),"20th available Post expires after intervening ticket revision");
            ok(h.run(()->fleet.planClose(h.action(20))).outcome()==Outcome.BLOCKED,"still offered cannot close");
            ok(h.run(()->h.r.liftStepper.planCar(id(20),denied)).outcome()==Outcome.BLOCKED,"expiry without safe return proof cannot erase custody");
            EvidencePort returnOnly=(check,a,service,car,affected,custody)->check==Check.RETURN_TO_QUEUE?Proof.OFFSCREEN:Proof.DENIED;
            var returns=new com.simblocktower.foundation.lift.LiftStepper.Ports((p,t)->Optional.of(id(10)),ACCESS,returnOnly);
            h.progressed(h.run(()->h.r.liftStepper.planCar(id(20),returns)));
            ok(fleet.ticket(two.person()).orElseThrow().equals(two),"return preserves original FIFO identity");
            ok(fleet.ticket(one.person()).orElseThrow().state()==TicketState.RIDING,"original boarded remains");
            h.progressed(h.run(()->h.r.liftStepper.planCar(id(20),ports)));
            ok(h.car(20).phase()==Phase.CLOSING,"partial demand may depart after safe return");
        }
        try(var h=new Harness(new FoundationSuite.Disk())){
            h.setupTower(1,4);h.setupService(1,10,20,Profile.STANDARD,3,0,1,2,3);
            h.rider(201,10,0,2,OFF);
            h.r.lifts.normalBoardingPost(true);h.dispatch(20,OFF);h.open(20,OFF);
            h.board(20,h.offer(20,OFF),OFF);
            ok(!h.r.lifts.boardingExpired(h.car(20)),"low demand still has unused window");
            var ports=new com.simblocktower.foundation.lift.LiftStepper.Ports((p,t)->Optional.of(id(10)),ACCESS,OFF);
            h.progressed(h.run(()->h.r.liftStepper.planCar(id(20),ports)));
            ok(h.car(20).phase()==Phase.CLOSING,"low demand closes immediately");
        }
        Path recovery=dir.resolve("opportunity-recovery");
        Ticket recovered;
        try(var h=new Harness(new FileJournal(recovery))){
            h.setupTower(1,4);h.setupService(1,10,20,Profile.STANDARD,3,0,1,2,3);
            recovered=h.rider(201,10,0,2,OFF);
            h.r.lifts.normalBoardingPost(true);h.dispatch(20,OFF);h.open(20,OFF);h.offer(20,OFF);
            ok(!h.r.lifts.boardingExpired(h.car(20)),"new live window");
        }
        try(var r=new SimulationRoot(new FileJournal(recovery))){r.exportCheckpoint(checkpoint);}
        try(var h=new Harness(new FileJournal(checkpoint))){
            var fleet=h.r.lifts;
            fleet.normalBoardingPost(false);
            ok(fleet.boardingExpired(h.car(20)),"recovered window has no fresh credit");
            ok(fleet.ticket(recovered.person()).orElseThrow().state()==TicketState.OFFERED,"replay retains custody");
            h.progressed(h.run(()->fleet.planReconcile(h.action(20),OFF)));
            ok(h.offer(20,OFF).isEmpty(),"no new offers to old expired window");
            EvidencePort returnOnly=(check,a,service,car,affected,custody)->check==Check.RETURN_TO_QUEUE?Proof.OFFSCREEN:Proof.DENIED;
            var ports=new com.simblocktower.foundation.lift.LiftStepper.Ports((p,t)->Optional.of(id(10)),ACCESS,returnOnly);
            h.progressed(h.run(()->h.r.liftStepper.planCar(id(20),ports)));
            ok(fleet.ticket(recovered.person()).orElseThrow().equals(recovered),"recovered offer safely returned, same age");
        }
        pass("candidate available-Post expiry, real block, no reset by revision, low demand, replay/checkpoint safe return");
    }
