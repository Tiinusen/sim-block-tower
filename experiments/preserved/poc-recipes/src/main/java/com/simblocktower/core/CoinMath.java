package com.simblocktower.core;

import java.util.ArrayList;
import java.util.List;

/** Only TWO new physical denominations: 1,000 gold coin and 100,000 note.
 * The tower's internal accounting still uses individual base units for rent,
 * component quotes and 1..999 residual balances. Those residuals are ledger
 * credit, never invented physical small coins or silently rounded away.
 */
public final class CoinMath {
    private CoinMath() {}
    public static final long GOLD=1_000L,NOTE=100_000L;
    public static final long[] VALUES={GOLD,NOTE};
    public static final int MAX_STACK=99;
    public record Stack(int denomination,int count) {
        public Stack{if(denomination<0||denomination>=VALUES.length||count<1||count>MAX_STACK)
            throw new IllegalArgumentException("invalid physical money stack");}
        public long value(){return Math.multiplyExact(VALUES[denomination],count);}
    }
    public static boolean physicalAmount(long value){return value>=0&&value%GOLD==0;}
    public static List<Stack> pack(long value){return packInternal(value,false);}
    /** Keep at least 100 gold coins in the treasury whenever it holds >=1 note
     * worth of physical money. The remainder is banknotes. This is NOT minting
     * extra coins; changing format conserves the exact total. */
    public static List<Stack> packTreasury(long value){return packInternal(value,true);}
    private static List<Stack> packInternal(long value,boolean reserve){
        if(!physicalAmount(value))throw new IllegalArgumentException("Physical money must be a multiple of 1000; use tower ledger for smaller values");
        long notes=reserve&&value>=NOTE?(value-NOTE)/NOTE:value/NOTE;
        long gold=(value-notes*NOTE)/GOLD;
        ArrayList<Stack> result=new ArrayList<>();
        for(int denomination=1;denomination>=0;denomination--){
            long count=denomination==1?notes:gold;
            while(count>0){int batch=(int)Math.min(MAX_STACK,count);result.add(new Stack(denomination,batch));count-=batch;}
        }
        return result;
    }
    public static long valueOf(Iterable<Stack> stacks){
        long sum=0;for(Stack s:stacks)sum=Math.addExact(sum,s.value());return sum;
    }
    /** Transfer only legitimate ledger wealth into a visible 100-gold-coin
     * change reserve. Never mint a free reserve for a tower worth less than
     * one note.  Caller MUST debit the ledger by the returned amount before
     * creating those physical coins, and refund on failure. */
    public static long reserveTopUp(long chestPhysical,long ledger){
        if(!physicalAmount(chestPhysical)||ledger<0)return 0;
        long missing=Math.max(0,NOTE-chestPhysical);
        return ledger>=missing?missing:0;
    }
    public static long adjusted(long current,long delta){
        long result=Math.addExact(current,delta);
        if(result<0)throw new IllegalArgumentException("insufficient physical coins");
        return result;
    }
}
