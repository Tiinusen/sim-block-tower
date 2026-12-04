import com.simblocktower.core.RecoveryNudgePolicy;
public final class RecoveryNudgePolicyTest {
  static int count;
  static void check(boolean pass,String why){count++;if(!pass)throw new AssertionError(why);}
  public static void main(String[] a){
    for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)
      check(!RecoveryNudgePolicy.cardinalDisplacement(8,20,8+dx,20+dz),"sub-two-block twitch forbidden");
    check(RecoveryNudgePolicy.cardinalDisplacement(8,20,10,20),"two blocks east");
    check(RecoveryNudgePolicy.cardinalDisplacement(8,20,6,20),"two blocks west");
    check(RecoveryNudgePolicy.cardinalDisplacement(8,20,8,18),"two blocks north");
    check(RecoveryNudgePolicy.cardinalDisplacement(8,20,8,22),"two blocks south");
    check(!RecoveryNudgePolicy.cardinalDisplacement(8,20,10,21),"diagonal not a valid nudge");
    System.out.println("PASS "+count+" two-block cardinal soft recovery checks");
  }
}
