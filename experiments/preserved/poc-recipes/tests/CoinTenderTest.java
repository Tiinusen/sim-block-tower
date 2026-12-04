import com.simblocktower.core.CoinTender;
public class CoinTenderTest {
 static int checks;static void ok(boolean b,String s){checks++;if(!b)throw new AssertionError(s);}
 public static void main(String[] args){
  for(long bill:new long[]{0,1,119,120,999,1000,1020,2500,99999,100000,100001,200000})
   for(long w:new long[]{0,1000,2000,100000})for(long c:new long[]{0,1000,200000}){
    var q=CoinTender.quote(bill,w,c,1000000);
    ok(q.valuePaid()==bill,"value exact");
    ok(q.wallet()%1000==0&&q.chest()%1000==0,"physical coins divisible by 1000");
    ok(q.wallet()<=w&&q.chest()<=c,"never double spends");
   }
  var change=CoinTender.quote(120,1000,0,0);
  ok(change.wallet()==1000&&change.ledgerCredit()==880,"120 price gives 880 ledger change");
  var mixed=CoinTender.quote(1200,1000,0,200);
  ok(mixed.wallet()==1000&&mixed.ledgerDebit()==200,"combine physical money and ledger");
  try{CoinTender.quote(2000,1000,0,0);throw new AssertionError("free money");}
  catch(IllegalArgumentException expected){checks++;}
  System.out.println("PASS "+checks+" exact dual-denomination tender allocations");
 }
}
