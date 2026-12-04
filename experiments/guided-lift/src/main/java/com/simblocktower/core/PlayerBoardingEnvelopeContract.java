package com.simblocktower.core;
/** Regression from real Minecraft v75.3.1, 2026-11-23 17:37.
 * Real player BOARD_GROUP was ACKed near door; next travel refused unsafe X/Z.
 * Only full, measured interior pose permits boarding ACK.
 */
public final class PlayerBoardingEnvelopeContract {
    private static void check(boolean b,String message){if(!b)throw new AssertionError(message);}
    private static boolean ready(double x,double z){return PlayerBoardingEnvelope.secure(
        x,z,x-.30,x+.30,z-.30,z+.30,15,9,17.5,11.3);}
    public static void main(String[] args){
        int cases=0;
        check(!ready(17.399,12.468),"Real v75.3.1 near-door incident must NOT board");cases++;
        check(!ready(17.510,12.600),"Near door inside cab is not secure");cases++;
        check(!ready(17.510,12.090),"Intermediate pose must continue walking");cases++;
        check(ready(17.510,11.300),"Docked target deep in cab must board");cases++;
        check(ready(17.399,11.300),"Small lane alignment deviation is fine");cases++;
        check(!ready(17.290,11.300),"Do not ACK off target lane");cases++;
        check(!ready(17.510,11.430),"Do not ACK early from client jitter");cases++;
        check(!ready(17.510,11.000),"Do not ACK past target");cases++;
        check(!ready(17.510,Double.NaN),"NaN rejected");cases++;
        // At target, a full 1-block direction-lane transfer preserves offset.
        for(int newLane=0;newLane<=8;newLane++){
            double destZ=1+newLane+2.30;
            check(PlayerBoardingEnvelope.secure(17.51,destZ,17.21,17.81,
                destZ-.30,destZ+.30,15,1+newLane,17.5,destZ),"safe for lane "+newLane);
            cases++;
        }
        System.out.println("PASS player deep boarding envelope, cases="+cases);
    }
}
