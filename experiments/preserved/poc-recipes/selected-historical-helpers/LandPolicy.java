package com.simblocktower.core;

import com.simblocktower.core.TowerWorld.Tower;
import java.util.Objects;

/** Pure, deterministic land quotes. Payment and terrain are performed by the Minecraft adapter. */
public final class LandPolicy {
    private LandPolicy() {}
    public static final long COINS_PER_COLUMN=12;
    public static final int MAX_COLUMNS_PER_PURCHASE=20;
    public static final int MAX_ROOM_CLAIM_COLUMNS=32;
    public static final int MAX_TOTAL_COLUMNS=4096;
    public enum Side { LEFT, RIGHT }
    public record Quote(int oldMinX,int oldMaxX,int newMinX,int newMaxX,int addedColumns,long physicalCoins) {
        public boolean changesBounds(){return addedColumns>0;}
        public int fromX(){return newMinX<oldMinX?newMinX:oldMaxX+1;}
        public int toX(){return newMinX<oldMinX?oldMinX-1:newMaxX;}
    }
    public static Quote quote(Tower tower,Side side,int columns){
        Objects.requireNonNull(tower);Objects.requireNonNull(side);
        if(columns<1||columns>MAX_COLUMNS_PER_PURCHASE)throw new IllegalArgumentException("Buy 1.."+MAX_COLUMNS_PER_PURCHASE+" columns at a time");
        int left=tower.minX,right=tower.maxX;
        int newLeft=side==Side.LEFT?Math.subtractExact(left,columns):left;
        int newRight=side==Side.RIGHT?Math.addExact(right,columns):right;
        if((long)newRight-newLeft+1>MAX_TOTAL_COLUMNS)throw new IllegalArgumentException("Tower reached horizontal size limit");
        return new Quote(left,right,newLeft,newRight,columns,Math.multiplyExact(columns,COINS_PER_COLUMN));
    }
    /** Price the exact missing columns required by one Room Block. No purchase occurs. */
    public static Quote quoteForRoom(Tower tower,int leftX,int rightX){
        if(leftX>rightX)throw new IllegalArgumentException("inverted room bounds");
        int newMin=Math.min(tower.minX,leftX),newMax=Math.max(tower.maxX,rightX);
        int left= tower.minX-newMin, right=newMax-tower.maxX;
        if(left>0&&right>0)throw new IllegalArgumentException("Cannot buy both ends of a tower in one room purchase");
        int count=Math.addExact(left,right);
        if(count<1||count>MAX_ROOM_CLAIM_COLUMNS)throw new IllegalArgumentException("Room requires too many additional columns");
        if((long)newMax-newMin+1>MAX_TOTAL_COLUMNS)throw new IllegalArgumentException("Tower width limit");
        return new Quote(tower.minX,tower.maxX,newMin,newMax,count,Math.multiplyExact(count,COINS_PER_COLUMN));
    }
    /** Only call after an independently validated, successful physical-coin transaction and terrain preparation. */
    public static void applyPaidClaim(Tower tower,Quote quote){
        if(tower.minX!=quote.oldMinX()||tower.maxX!=quote.oldMaxX())throw new IllegalStateException("stale land quote");
        if(quote.addedColumns()<1||quote.addedColumns()>MAX_ROOM_CLAIM_COLUMNS
           ||quote.newMinX()>quote.oldMinX()||quote.newMaxX()<quote.oldMaxX()
           ||(quote.oldMinX()-quote.newMinX())+(quote.newMaxX()-quote.oldMaxX())!=quote.addedColumns())
            throw new IllegalArgumentException("invalid land expansion");
        tower.minX=quote.newMinX();tower.maxX=quote.newMaxX();
    }
}
