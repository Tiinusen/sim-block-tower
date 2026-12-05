package com.simblocktower.foundation;

import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.business.CashTypes.*;
import com.simblocktower.foundation.navigation.RouteNetwork.Mode;
import java.util.Set;

/** JVM-only integration seam: one normal Post per invocation, separate from calendar catch-up. */
public final class RuntimePostSuite {
    private static int checks;
    private static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
    private static void rejected(Runnable action){boolean rejected=false;try{action.run();}catch(IllegalArgumentException ex){rejected=true;}ok(rejected,"invalid runtime Post denied");}
    public static void main(String[] args)throws Exception{
        try(var h=new BusinessEconomySuite.H(new FoundationSuite.Disk())){
            ok(!h.r.hasRuntimeDriver(),"FND default does not install a driver");rejected(()->h.r.runtimePost(0,0,1));
            h.setup(1,4,64);h.lease(1,1,1000,100,10000);h.advance(100);
            var lot=h.start(h.queue(h.pickup(1,1)));
            var d=h.r.driver(new SimulationDriver.Ports(s->true,(o,p,t)->RevenueProof.UNKNOWN,(p,n)->false,(p,t)->false),Set.of(Mode.WALK),128);
            ok(h.r.hasRuntimeDriver(),"root owns one installed driver");
            var before=h.r.cash.serviceWindow(lot);ok(before==ManagerCash.WindowState.IN_PROGRESS,"real service window created by durable start");
            long target=5000;
            // Deliberately raw pump calls: settle the ordinary calendar catch-up, without claiming normal Posts.
            long deadline=System.nanoTime()+10_000_000_000L;
            while(true){var result=d.pump(target,10000);if(result.state()==SimulationDriver.State.CAUGHT_UP)break;if(result.state()!=SimulationDriver.State.WORKING||System.nanoTime()>=deadline)throw new AssertionError("bounded calendar catch-up");Thread.yield();}
            ok(h.r.cash.serviceWindow(lot)==ManagerCash.WindowState.IN_PROGRESS,"calendar jump and repeated pumps do not earn real service time");
            rejected(()->h.r.runtimePost(0,target,0));
            for(int i=0;i<69;i++){long ordinal=i*2L;h.r.runtimePost(ordinal,target,10000);rejected(()->h.r.runtimePost(ordinal,target,10000));}
            ok(h.r.cash.serviceWindow(lot)==ManagerCash.WindowState.IN_PROGRESS,"69 observations, not 137 or duplicate Posts");
            rejected(()->h.r.runtimePost(1,target,10000));
            h.r.runtimePost(200,target,10000);
            ok(h.r.cash.serviceWindow(lot)==ManagerCash.WindowState.ELAPSED,"70th accepted normal Post establishes readiness");
            h.deposit(lot);ok(h.balance(1)==1000,"existing exclusive transfer proof and ledger settle once");
        }
        System.out.printf("RUNTIME_POST_JVM_PASS %d explicit checks / 1 group (plus %d shared fixture assertions)%n",checks,BusinessEconomySuite.fixtureChecks());
    }
}
