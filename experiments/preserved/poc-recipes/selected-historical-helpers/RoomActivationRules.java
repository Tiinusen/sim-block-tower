package com.simblocktower.core;

import com.simblocktower.core.RoomTemplate.Kind;

/** Data-only functional minima for an ordinary, already completed room.
 * It does not replace Builder's structural validation and is deliberately
 * inapplicable to the strict physical elevator inspector. */
public final class RoomActivationRules {
    private RoomActivationRules(){}
    public record Requirements(int registers,int workstations,int beds,int seats){
        public Requirements {if(registers<0||workstations<0||beds<0||seats<0)throw new IllegalArgumentException("negative minimum");}
    }
    public record Equipment(int registers,int accessibleRegisters,int workstations,int beds,int seats){}
    public static Requirements minimum(Kind kind){
        return switch(kind){
            case FAST_FOOD -> new Requirements(4,0,0,0);
            case RESTAURANT -> new Requirements(1,0,0,2);
            case SHOP,LOBBY -> new Requirements(1,0,0,0);
            case OFFICE,SECURITY,HOUSEKEEPING,MEDICAL_CENTER -> new Requirements(0,1,0,0);
            case CONDO,HOTEL_SINGLE,HOTEL_SUITE -> new Requirements(0,0,1,0);
            case HOTEL_DOUBLE -> new Requirements(0,0,2,0);
            case CINEMA,PARTY_HALL -> new Requirements(0,0,0,2);
            default -> new Requirements(0,0,0,0);
        };
    }
    public static String missing(Kind kind,Equipment have){
        if(kind.isElevator())return "Lift uses strict physical inspection";
        Requirements need=minimum(kind);
        if(have.registers()<need.registers())return "Cash registers "+have.registers()+"/"+need.registers();
        if(have.accessibleRegisters()<need.registers())return "Reachable cashier/customer sides "+have.accessibleRegisters()+"/"+need.registers();
        if(have.workstations()<need.workstations())return "Workstations "+have.workstations()+"/"+need.workstations();
        if(have.beds()<need.beds())return "Beds "+have.beds()+"/"+need.beds();
        if(have.seats()<need.seats())return "Seats "+have.seats()+"/"+need.seats();
        return null;
    }
}
