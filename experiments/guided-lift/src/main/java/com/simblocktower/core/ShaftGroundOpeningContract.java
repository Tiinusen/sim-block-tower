package com.simblocktower.core;

import java.util.HashSet;

/** Regression for v75 REAL Minecraft failure DOCK_DECK_FOREIGN_BLOCK F0.
 * No NeoForge imports; verifies exact planned world writes and ownership.
 */
public final class ShaftGroundOpeningContract {
    private static void require(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    public static void main(String[] args){
        var cells=ShaftGroundOpening.cells();
        require(cells.size()==24,"2x12 shaft ground footprint, not a whole floor");
        require(new HashSet<>(cells).size()==24,"distinct cells");
        for(var cell:cells){
            require(cell.xOffset()==1||cell.xOffset()==2,"must never remove wall X0/X3");
            require(cell.zOffset()>=0&&cell.zOffset()<12,"must not touch door Z12, corridor Z13+ or rooms");
        }
        require(ShaftGroundOpening.mayPrepare(false,false,true,false),"untouched air allowed");
        require(ShaftGroundOpening.mayPrepare(false,false,false,true),"natural grass/dirt on F0 allowed");
        require(ShaftGroundOpening.mayPrepare(true,true,true,false),"previously journalled free space allowed");
        require(!ShaftGroundOpening.mayPrepare(false,false,false,false),"foreign solid block must block");
        require(!ShaftGroundOpening.mayPrepare(true,false,true,true),"outside revision must block");
        require(!ShaftGroundOpening.mayPrepare(true,true,false,true),"owned occupied cell must block");
        System.out.println("PASS V75.1: 24/24 exact shaft ground cuts + six protective ownership cases");
    }
}
