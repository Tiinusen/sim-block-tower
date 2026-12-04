package com.simblocktower.core;
/** Exact bridge between Tower's fine-grained accounting and TWO physical
 * banknote/coin denominations. No fractional physical item ever appears.
 * A 120-unit physical purchase may consume a 1,000 gold coin and credit the
 * 880-unit difference to the same tower's ledger. Never mint change twice.
 */
public final class CoinTender {
 private CoinTender(){}
 public record Plan(long wallet,long chest,long ledgerDebit,long ledgerCredit) {
  public long valuePaid(){return wallet+chest+ledgerDebit-ledgerCredit;}
 }
 public static Plan quote(long price,long wallet,long chest,long ledger){
  if(price<0||wallet<0||chest<0||ledger<0)throw new IllegalArgumentException("negative balance");
  if(!CoinMath.physicalAmount(wallet)||!CoinMath.physicalAmount(chest))
   throw new IllegalArgumentException("Unbanked legacy small coins require migration");
  long rounded=Math.multiplyExact(Math.addExact(price,CoinMath.GOLD-1)/CoinMath.GOLD,CoinMath.GOLD);
  long available=Math.addExact(wallet,chest);
  long paid=Math.min(available,rounded);
  long fromWallet=Math.min(wallet,paid),fromChest=paid-fromWallet;
  long debit=Math.max(0,price-paid),credit=Math.max(0,paid-price);
  if(debit>ledger)throw new IllegalArgumentException("Insufficient treasury funds, need "+(debit-ledger));
  Plan plan=new Plan(fromWallet,fromChest,debit,credit);
  if(plan.valuePaid()!=price)throw new AssertionError("Monetary split lost value");
  return plan;
 }
}
