import com.simblocktower.minecraft.*;
import net.minecraft.world.item.*;
public final class PhysicalCoinsTest{
 static int checks;static void ok(boolean b,String m){checks++;if(!b)throw new AssertionError(m);}
 static void set(FakeInventory i,int slot,Item item,int n){i.setItem(slot,new ItemStack(item,n));}
 public static void main(String[] args){
  FakeInventory wallet=new FakeInventory(36);
  set(wallet,0,SimBlockTowerMod.COIN_100000.get(),1);
  ok(PhysicalCoins.playerTotal(wallet)==100000,"one note value");
  ok(PhysicalCoins.adjust(wallet,0,36,-1000),"one gold coin spent");
  ok(wallet.getItem(0).is(SimBlockTowerMod.COIN_1000.get())&&wallet.getItem(0).getCount()==99,"note change is 99 gold coins");
  ok(PhysicalCoins.playerTotal(wallet)==99000,"value conserved");
  ok(!PhysicalCoins.adjust(wallet,0,36,-1),"fractional physical spending rejected");
  ok(PhysicalCoins.playerTotal(wallet)==99000,"small debit cannot lose value");
  ok(PhysicalCoins.adjust(wallet,0,36,1000),"accept 1000");
  ok(wallet.getItem(0).is(SimBlockTowerMod.COIN_100000.get()),"wallet upgrades to note");
  FakeInventory chest=new FakeInventory(27);
  set(chest,0,SimBlockTowerMod.COIN_100000.get(),2);
  ok(PhysicalCoins.normalizeTreasury(chest,0,27),"bank reserves change in chest");
  ok(PhysicalCoins.total(chest,0,27)==200000,"chest total intact");
  int coins=0,notes=0;
  for(int i=0;i<27;i++){ItemStack st=chest.getItem(i);
   if(st.is(SimBlockTowerMod.COIN_1000.get()))coins+=st.getCount();
   if(st.is(SimBlockTowerMod.COIN_100000.get()))notes+=st.getCount();
  }
  ok(coins==100&&notes==1,"100 coins available and one storage note");
  ok(PhysicalCoins.adjustTreasury(chest,0,27,-1000),"deduct exact coin");
  ok(PhysicalCoins.total(chest,0,27)==199000,"chest payment exact");
  coins=0;for(int i=0;i<27;i++)if(chest.getItem(i).is(SimBlockTowerMod.COIN_1000.get()))coins+=chest.getItem(i).getCount();
  ok(coins>=100,"reserve maintained after bank purchase");
  FakeInventory full=new FakeInventory(36);Item other=new Item("other");
  set(full,0,SimBlockTowerMod.COIN_100000.get(),1);
  for(int i=1;i<36;i++)set(full,i,other,1);
  ok(PhysicalCoins.adjust(full,0,36,-1000),"99 coins fit in same slot");
  ok(full.getItem(1).is(other),"other item never touched");
  ok(!PhysicalCoins.adjust(full,0,36,200000),"overflow rejects before mutation");
  ok(PhysicalCoins.playerTotal(full)==99000,"overflow doesn't mint or destroy money");
  System.out.println("PASS "+checks+" physical two-denomination wallet/treasury tests");
 }
}
