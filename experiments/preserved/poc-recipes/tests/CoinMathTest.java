import com.simblocktower.core.CoinMath;
import java.util.*;
public final class CoinMathTest {
 static long checks;static void ok(boolean b,String message){checks++;if(!b)throw new AssertionError(message);}
 public static void main(String[] args){
  ok(CoinMath.reserveTopUp(0,200000)==100000,"fund genuine 100-gold reserve from bank ledger");
  ok(CoinMath.reserveTopUp(40000,70000)==60000,"complete partial reserve without losing value");
  ok(CoinMath.reserveTopUp(0,99000)==0,"never mint gold from insufficient ledger money");
  ok(CoinMath.reserveTopUp(100000,500000)==0,"never duplicate an already funded reserve");

  ok(CoinMath.VALUES.length==2&&CoinMath.VALUES[0]==1000&&CoinMath.VALUES[1]==100000,"only two new physical denominations");
  ok(CoinMath.pack(0).isEmpty(),"zero");
  ok(CoinMath.valueOf(CoinMath.pack(1000))==1000,"one gold coin");
  ok(CoinMath.valueOf(CoinMath.pack(100000))==100000,"one note");
  ok(CoinMath.packTreasury(99000).size()==1,"treasury with <100k uses gold coins");
  ok(CoinMath.packTreasury(100000).size()==2&&CoinMath.packTreasury(100000).stream().allMatch(s->s.denomination()==0),"treasury keeps 99+1 coins at 100k");
  ok(CoinMath.valueOf(CoinMath.packTreasury(201000))==201000,"treasury exchange exact");
  ok(CoinMath.packTreasury(201000).stream().filter(c->c.denomination()==0).mapToInt(CoinMath.Stack::count).sum()==101,"treasury reserves >=100 gold coins");
  ok(CoinMath.pack(100000).getFirst().denomination()==1,"wallet uses note at 100k");
  for(long bad:new long[]{1,999,1001,99999})try{CoinMath.pack(bad);throw new AssertionError("accepted fractional physical value "+bad);}catch(IllegalArgumentException ok){checks++;}
  Random rng=new Random(0x758L);for(int i=0;i<20000;i++){
   long v=Math.floorMod(rng.nextLong(),200000000L)*1000L;
   ok(CoinMath.valueOf(CoinMath.pack(v))==v,"wallet conserved "+i);
   ok(CoinMath.valueOf(CoinMath.packTreasury(v))==v,"treasury conserved "+i);
  }
  ok(CoinMath.adjusted(8000,-5000)==3000,"exact internal money math");
  System.out.println("PASS "+checks+" two-denomination conservation/reserve assertions");
 }
}
