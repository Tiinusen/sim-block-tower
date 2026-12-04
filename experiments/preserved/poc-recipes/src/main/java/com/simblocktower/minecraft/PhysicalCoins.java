package com.simblocktower.minecraft;

import com.simblocktower.core.CoinMath;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import java.util.ArrayList;
import java.util.List;

/** Server-side coin wallet: inventory value is conserved; no ground drops on change. */
public final class PhysicalCoins {
    private PhysicalCoins() {}
    private static Item type(int index){return switch(index){
        case 0->SimBlockTowerMod.COIN_1000.get();
        case 1->SimBlockTowerMod.COIN_100000.get();
        default->throw new IllegalArgumentException("unsupported denomination");
    };}
    public static long unitValue(ItemStack stack){
        if(stack.isEmpty())return 0;
        for(int i=0;i<CoinMath.VALUES.length;i++)if(stack.is(type(i)))return CoinMath.VALUES[i];
        return 0;
    }
    public static long stackValue(ItemStack stack){return Math.multiplyExact(unitValue(stack),stack.getCount());}
    /** Only the two issued denominations are legal physical tender. */
    public static long total(Container inv,int start,int end){
        long balance=0;
        for(int slot=start;slot<end;slot++)balance=Math.addExact(balance,stackValue(inv.getItem(slot)));
        return balance;
    }
    /** Player inventory: 36 main/hotbar slots, deliberately excludes armour and offhand. */
    public static int playerLimit(Container inv){return Math.min(36,inv.getContainerSize());}
    public static long playerTotal(Container inv){return total(inv,0,playerLimit(inv));}
    /** Preflight the treasury's special 100-gold reserve layout, not the
     * wallet's ordinary greedy banknote packing. */
    public static boolean canAdjustTreasury(Container inv,int start,int end,long delta){
        return canAdjust(inv,start,end,delta,true);
    }
    public static boolean canAdjust(Container inv,int start,int end,long delta){return canAdjust(inv,start,end,delta,false);}
    private static boolean canAdjust(Container inv,int start,int end,long delta,boolean reserve){
        long required;
        try{required=CoinMath.adjusted(total(inv,start,end),delta);}catch(ArithmeticException|IllegalArgumentException ex){return false;}
        if(!CoinMath.physicalAmount(required))return false;
        int reusable=0;
        for(int slot=start;slot<end;slot++){
            ItemStack stack=inv.getItem(slot);
            if(stack.isEmpty()||unitValue(stack)>0)reusable++;
        }
        // If change needs more slots than are free, reject BEFORE touching coins.
        return (reserve?CoinMath.packTreasury(required):CoinMath.pack(required)).size()<=reusable;
    }
    /** Change by Tower-Coin value, not by count of items. False = no change made. */
    public static boolean adjust(Container inv,int start,int end,long delta){return adjust(inv,start,end,delta,false);}
    public static boolean adjustTreasury(Container inv,int start,int end,long delta){return adjust(inv,start,end,delta,true);}
    private static boolean adjust(Container inv,int start,int end,long delta,boolean reserve){
        if(!canAdjust(inv,start,end,delta,reserve))return false;
        long required=CoinMath.adjusted(total(inv,start,end),delta);
        List<CoinMath.Stack> packed=reserve?CoinMath.packTreasury(required):CoinMath.pack(required);
        List<Integer> coinSlots=new ArrayList<>(),freeSlots=new ArrayList<>();
        for(int slot=start;slot<end;slot++){
            ItemStack stack=inv.getItem(slot);
            if(unitValue(stack)>0)coinSlots.add(slot);
            else if(stack.isEmpty())freeSlots.add(slot);
        }
        // Always reuse occupied money slots before taking unrelated free slots.
        coinSlots.addAll(freeSlots);
        for(int slot:coinSlots)if(unitValue(inv.getItem(slot))>0)inv.setItem(slot,ItemStack.EMPTY);
        for(int i=0;i<packed.size();i++){
            CoinMath.Stack money=packed.get(i);
            inv.setItem(coinSlots.get(i),new ItemStack(type(money.denomination()),money.count()));
        }
        inv.setChanged();
        return true;
    }
    /** Exact in-memory rollback for synchronous land/terrain transactions only. */
    public record Snapshot(int start,ItemStack[] originals){
        public void restore(Container inv){
            for(int i=0;i<originals.length;i++)inv.setItem(start+i,originals[i].copy());
            inv.setChanged();
        }
    }
    public static Snapshot snapshot(Container inv,int start,int end){
        ItemStack[] originals=new ItemStack[end-start];
        for(int i=start;i<end;i++)originals[i-start]=inv.getItem(i).copy();
        return new Snapshot(start,originals);
    }
    /** A no-op when already canonical, avoiding a forced inventory redraw each second. */
    public static boolean normalize(Container inv,int start,int end){return normalize(inv,start,end,false);}
    public static boolean normalizeTreasury(Container inv,int start,int end){return normalize(inv,start,end,true);}
    private static boolean normalize(Container inv,int start,int end,boolean reserve){
        long total=total(inv,start,end);
        if(!CoinMath.physicalAmount(total))return false;
        if(total==0)return true;
        List<CoinMath.Stack> seen=new ArrayList<>();
        for(int slot=start;slot<end;slot++){
            ItemStack st=inv.getItem(slot);
            if(unitValue(st)==0)continue;
            for(int i=0;i<CoinMath.VALUES.length;i++)if(st.is(type(i))){
                seen.add(new CoinMath.Stack(i,st.getCount()));break;
            }
        }
        List<CoinMath.Stack> expected=reserve?CoinMath.packTreasury(total):CoinMath.pack(total);
        if(seen.size()==expected.size()){
            var sort=java.util.Comparator.comparingInt(CoinMath.Stack::denomination)
                    .thenComparingInt(CoinMath.Stack::count);
            seen.sort(sort);expected.sort(sort);
            if(seen.equals(expected))return true;
        }
        return adjust(inv,start,end,0,reserve);
    }
}
