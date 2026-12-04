import com.simblocktower.core.CrewRecoveryClock;
import com.simblocktower.core.CrewRecoveryClock.Step;

/** Recovery is based on ACTIVE construction seconds, never a purchase,
 * spawn, queue, flight, or ordinary travel to an unfinished upper floor. */
public final class CrewRecoveryClockTest {
    private static int checks;
    static void check(boolean value,String text){checks++;if(!value)throw new AssertionError(text);}
    public static void main(String[] args){
        CrewRecoveryClock c=new CrewRecoveryClock();
        check(c.advance(20000,false)==Step.NONE&&!c.started(),
            "travel and 1000 seconds before work do not arm a timeout");
        c.startAtWorksite(20000);
        check(c.advance(24000,false)==Step.NONE&&c.idleActiveTicks()==0,
            "long service lift or stair ride is paused entirely");
        check(c.advance(24299,true)==Step.NONE&&c.nudges()==0,
            "no early recovery during first 14.95s of ACTIVE work drought");
        check(c.advance(24300,true)==Step.NUDGE&&c.nudges()==1,
            "first nudge after 15 seconds of genuine construction stall");
        check(c.advance(24600,true)==Step.NUDGE&&c.nudges()==2,
            "second nudge after 30 active seconds");
        check(c.advance(25199,true)==Step.NONE&&c.nudges()==2,
            "no third nudge and no rescue before 60 active seconds");
        check(c.advance(25200,true)==Step.LAST_RESORT,
            "last-resort after 60 active seconds and two nudges given real grace");
        c.blockPlaced(25300);
        check(c.advance(26500,false)==Step.NONE&&c.idleActiveTicks()==0&&c.nudges()==0,
            "new installed block resets whole recovery and travel remains free");
        check(c.advance(26699,true)==Step.NONE&&c.nudges()==0,
            "no stale timeout after progress");
        check(c.advance(26800,true)==Step.NUDGE,
            "next 15-second stall gets new first nudge");
        CrewRecoveryClock d=new CrewRecoveryClock();d.startAtWorksite(0);
        check(d.advance(299,true)==Step.NONE,"preliminary assembly not rescued");
        check(d.advance(300,true)==Step.NUDGE,"15-second upper-floor nudge");
        check(d.advance(10000,false)==Step.NONE&&d.idleActiveTicks()==300,
            "ten minutes in a cabin never add construction stall time");
        check(d.advance(10300,true)==Step.NUDGE&&d.nudges()==2,
            "resume active clock after actual floor arrival");
        System.out.println("PASS "+checks+" active-work 15s/30s nudges / 60s fallback / travel pause checks");
    }
}
