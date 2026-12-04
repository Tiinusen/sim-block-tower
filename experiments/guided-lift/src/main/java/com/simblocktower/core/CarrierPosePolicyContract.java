package com.simblocktower.core;
/** v74 physical failure: correct X/Z, +2Y during DOCK->UP lane transit. */
public final class CarrierPosePolicyContract {
    private static void check(boolean yes,String reason){if(!yes)throw new AssertionError(reason);}
    public static void main(String[]args){
        double baseX=8,z=10,feet=-43;int checks=0;
        for(double dy:new double[]{-.19,0,.18}){
            check(CarrierPosePolicy.inspect(9.2,9.8,12.1,12.7,feet+dy,baseX,z,feet)
                ==CarrierPosePolicy.Decision.INSIDE,"inside genuine pose");checks++;
        }
        for(double dy:new double[]{-2,-.25,.25,2}){
            check(CarrierPosePolicy.inspect(9.2,9.8,12.1,12.7,feet+dy,baseX,z,feet)
                ==CarrierPosePolicy.Decision.RECOVER_VERTICAL,"bounded y drift");checks++;
        }
        // v74 real event: base (8,-54,10), player center (10.700,-41,13.402),
        // traveling cabin car2 deck -44, intended feet -43, Z lane0.
        check(CarrierPosePolicy.inspect(10.4,11.0,13.1,13.7,-41,8,10,-43)
            ==CarrierPosePolicy.Decision.RECOVER_VERTICAL,"v74 exact incident");checks++;
        check(CarrierPosePolicy.inspect(9.2,9.8,12.1,12.7,feet+2.5,baseX,z,feet)
            ==CarrierPosePolicy.Decision.UNSAFE_VERTICAL,"too high");checks++;
        check(CarrierPosePolicy.inspect(8.5,9.8,12.1,12.7,feet+1,baseX,z,feet)
            ==CarrierPosePolicy.Decision.UNSAFE_HORIZONTAL,"outside X");checks++;
        check(CarrierPosePolicy.inspect(9.2,9.8,14.0,14.7,feet+1,baseX,z,feet)
            ==CarrierPosePolicy.Decision.UNSAFE_HORIZONTAL,"outside Z");checks++;
        check(CarrierPosePolicy.inspect(9.2,9.8,12.1,12.7,Double.NaN,baseX,z,feet)
            ==CarrierPosePolicy.Decision.UNSAFE_VERTICAL,"NaN");checks++;
        double y=feet+2;
        for(int tick=0;tick<20 && Math.abs(y-feet)>.20;tick++){
            double d=CarrierPosePolicy.boundedVerticalCorrection(y,feet);
            check(Math.abs(d)<=.160000001,"bounded step");
            y+=d;checks++;
        }
        check(Math.abs(y-feet)<.20,"12-14 safe increments should close 2-block discrepancy");checks++;
        System.out.println("PASS physical player pose policy tests="+checks);
    }
}
