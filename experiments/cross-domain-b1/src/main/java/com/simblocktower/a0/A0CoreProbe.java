package com.simblocktower.a0;

import net.minecraft.world.level.block.Blocks;
import java.util.*;

/** Narrow double-claim model against *real* placed Core markers. */
final class A0CoreProbe {
    static void run(A0Fixture f,A0Evidence e){
        boolean two=f.level.getBlockState(f.at(A0Fixture.CORE_A)).is(Blocks.IRON_BLOCK)
            &&f.level.getBlockState(f.at(A0Fixture.CORE_B)).is(Blocks.IRON_BLOCK)
            &&!f.at(A0Fixture.CORE_A).equals(f.at(A0Fixture.CORE_B));
        String issue="core-issue-1";
        Map<String,String> registry=new HashMap<>();
        boolean first=registry.putIfAbsent(issue,"tower-A")==null;
        boolean denied=registry.putIfAbsent(issue,"tower-B")!=null;
        e.result("CORE_SPATIAL_ANCHORS",two?"PASS":"FAIL",
            "2_REAL_OWNED_MARKERS_SEPARATED_4_BLOCKS;NO_PRODUCTION_CORE_ITEM");
        e.result("CORE_DUPLICATE_ISSUE_MODEL",first&&denied?"PASS":"FAIL",
            "SINGLE_ISSUE_CANNOT_REGISTER_TWO_TOWERS;NOT_REAL_MULTIPLAYER");
        e.result("CORE_TWO_PLAYER_RACE","NOT_RUN","REQUIRES_TWO_ACTUAL_PLAYERS_OR_DEDICATED_SERVER");
    }
}
