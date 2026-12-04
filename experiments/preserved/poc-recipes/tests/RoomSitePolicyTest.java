import com.simblocktower.core.RoomSitePolicy;
import static com.simblocktower.core.RoomSitePolicy.Condition.*;
public final class RoomSitePolicyTest {
    public static void main(String[] args){
        int assertions=0;
        for(boolean isAir:new boolean[]{false,true})
          for(boolean compatible:new boolean[]{false,true})
            for(boolean tool:new boolean[]{false,true})
              for(boolean protectedBlock:new boolean[]{false,true}){
                var actual=RoomSitePolicy.classify(isAir,compatible,tool,protectedBlock);
                var expected=tool||compatible?CORRECT:isAir?MISSING:protectedBlock?PROTECTED:DEBRIS;
                if(actual!=expected)throw new AssertionError(actual+" expected "+expected);
                assertions++;
              }
        if(RoomSitePolicy.classify(false,true,false,true)!=CORRECT)
            throw new AssertionError("Correct building cell must never be debris");
        assertions++;
        if(RoomSitePolicy.classify(false,false,false,true)!=PROTECTED)
            throw new AssertionError("Protected unknown material must never be auto mined");
        assertions++;
        System.out.println("PASS "+assertions+" room site preflight checks");
    }
}
