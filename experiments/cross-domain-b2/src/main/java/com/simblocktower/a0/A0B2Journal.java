package com.simblocktower.a0;

import com.simblocktower.i0.core.*;
import com.simblocktower.i0.world.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import java.util.*;

/** Physical NeoForge port + actual serialized I0 WorldMutationGateway snapshot.
 * The ATTEMPTED + matching-world-block case MUST quarantine, not infer a success.
 */
final class A0B2Journal {
    private static final TowerId TOWER=TowerId.parse("00000000-0000-0000-0000-00000000b201");
    private static final TowerId FOREIGN=TowerId.parse("00000000-0000-0000-0000-00000000b202");
    private static final OperationId VERIFIED=OperationId.parse("00000000-0000-0000-0000-00000000b211");
    private static final OperationId AMBIGUOUS=OperationId.parse("00000000-0000-0000-0000-00000000b212");
    private static final OperationId STALE=OperationId.parse("00000000-0000-0000-0000-00000000b213");
    private static final OperationId WRONG=OperationId.parse("00000000-0000-0000-0000-00000000b214");
    private static final String DIM="minecraft:overworld";
    private static final String AIR=Blocks.AIR.defaultBlockState().toString();
    private static final String GOLD=Blocks.GOLD_BLOCK.defaultBlockState().toString();
    private static final String LAPIS=Blocks.LAPIS_BLOCK.defaultBlockState().toString();
    private static final String STONE=Blocks.STONE_BRICKS.defaultBlockState().toString();
    private static final String IRON=Blocks.IRON_BLOCK.defaultBlockState().toString();
    private final A0B2Fixture fixture;
    private final A0B2State state;
    private int physicalWrites;
    A0B2Journal(A0B2Fixture fixture,A0B2State state){this.fixture=fixture;this.state=state;}
    private CellKey key(int cell){BlockPos p=fixture.at(cell);return new CellKey(DIM,p.getX(),p.getY(),p.getZ());}
    private WorldMutationGateway gateway(){
        return new WorldMutationGateway(snapshot->{state.gatewaySnapshot=A0B2GatewayCodec.encode(snapshot);state.setDirty();},
            A0B2GatewayCodec.decode(state.gatewaySnapshot));
    }
    private WorldCellsPort port(){
        return new WorldCellsPort(){
            private BlockPos locate(CellKey c){
                for(int x:new int[]{A0B2Fixture.JOURNAL,A0B2Fixture.UNWRITTEN,A0B2Fixture.STALE})
                    if(key(x).equals(c))return fixture.at(x);
                return null;
            }
            @Override public String readBlock(CellKey c){
                BlockPos p=locate(c);return p==null||!fixture.level.hasChunkAt(p)?null:fixture.level.getBlockState(p).toString();
            }
            @Override public boolean compareWrite(CellKey c,String expected,String replacement){
                BlockPos p=locate(c);
                if(p==null||!fixture.level.hasChunkAt(p)||!Objects.equals(readBlock(c),expected))return false;
                boolean recognized=expected.equals(AIR)&&replacement.equals(GOLD)
                    ||expected.equals(AIR)&&replacement.equals(LAPIS)
                    ||expected.equals(STONE)&&replacement.equals(IRON);
                if(!recognized)return false;
                var block=replacement.equals(GOLD)?Blocks.GOLD_BLOCK:replacement.equals(LAPIS)?Blocks.LAPIS_BLOCK:Blocks.IRON_BLOCK;
                if(!fixture.level.setBlock(p,block.defaultBlockState(),3))return false;
                physicalWrites++;return Objects.equals(readBlock(c),replacement);
            }
        };
    }
    void stage(A0B2Evidence e){
        if(!fixture.level.getBlockState(fixture.at(A0B2Fixture.JOURNAL)).isAir() ||
           !fixture.level.getBlockState(fixture.at(A0B2Fixture.UNWRITTEN)).isAir()){
            e.result("GATEWAY_PREPARE","FAIL","CELLS_NOT_EMPTY");return;
        }
        WorldMutationGateway g=gateway();WorldCellsPort world=port();
        boolean claimed=g.register(key(A0B2Fixture.JOURNAL),TOWER,AIR).code()==WorldMutationGateway.Code.ACCEPTED;
        boolean denied=g.register(key(A0B2Fixture.JOURNAL),FOREIGN,AIR).code()==WorldMutationGateway.Code.REJECTED;
        boolean staged=g.stage(new MutationIntent(VERIFIED,TOWER,key(A0B2Fixture.JOURNAL),0,AIR,GOLD)).code()==WorldMutationGateway.Code.ACCEPTED;
        boolean verified=g.advance(VERIFIED,world).code()==WorldMutationGateway.Code.COMPLETED;
        boolean claimedAmbiguous=g.register(key(A0B2Fixture.UNWRITTEN),TOWER,AIR).code()==WorldMutationGateway.Code.ACCEPTED;
        boolean stagedAmbiguous=g.stage(new MutationIntent(AMBIGUOUS,TOWER,key(A0B2Fixture.UNWRITTEN),0,AIR,LAPIS)).code()==WorldMutationGateway.Code.ACCEPTED;
        // Force ATTEMPTED phase to be snapshotted, but no completed physical receipt.
        WorldCellsPort blocked=new WorldCellsPort(){
            @Override public String readBlock(CellKey c){return world.readBlock(c);}
            @Override public boolean compareWrite(CellKey c,String before,String after){return false;}
        };
        boolean attempted=g.advance(AMBIGUOUS,blocked).code()==WorldMutationGateway.Code.PENDING;
        boolean physicalButUnacknowledged=fixture.level.getBlockState(fixture.at(A0B2Fixture.UNWRITTEN)).isAir() &&
            fixture.level.setBlock(fixture.at(A0B2Fixture.UNWRITTEN),Blocks.LAPIS_BLOCK.defaultBlockState(),3);
        boolean claimedStale=g.register(key(A0B2Fixture.STALE),TOWER,STONE).code()==WorldMutationGateway.Code.ACCEPTED;
        boolean stagedStale=g.stage(new MutationIntent(STALE,TOWER,key(A0B2Fixture.STALE),0,STONE,IRON)).code()==WorldMutationGateway.Code.ACCEPTED;
        boolean sameIdRejected=g.stage(new MutationIntent(VERIFIED,TOWER,key(A0B2Fixture.JOURNAL),0,AIR,LAPIS)).code()==WorldMutationGateway.Code.REJECTED;
        var snap=g.snapshot();
        boolean snapshotRoundtrip=snap.equals(A0B2GatewayCodec.decode(A0B2GatewayCodec.encode(snap)));
        e.result("I0_GATEWAY_PHYSICAL_VERIFIED",claimed&&denied&&staged&&verified&&physicalWrites==1?"PASS":"FAIL",
            "PHYSICAL_WRITE_ACK=1;FOREIGN_OWNER_DENIED="+denied+";REVISION=1;SAVE_PENDING");
        e.result("I0_GATEWAY_PREPARED_AMBIGUOUS",claimedAmbiguous&&stagedAmbiguous&&attempted&&physicalButUnacknowledged?"PASS":"FAIL",
            "ATTEMPTED_WITHOUT_ACK;WORLD_LAPIS="+physicalButUnacknowledged+";MUST_QUARANTINE_ON_RESTART");
        e.result("I0_GATEWAY_STALE_ORDER_PREPARED",claimedStale&&stagedStale&&sameIdRejected?"PASS":"FAIL",
            "EXPECTED_STONE_BRICKS;STALE_ORDER_NO_PHYSICAL_WRITE;REUSED_OP_DENIED="+sameIdRejected);
        e.result("I0_GATEWAY_FULL_SNAPSHOT_CODEC",snapshotRoundtrip?"PASS":"FAIL",
            "CELLS="+snap.cells().size()+";OPERATIONS="+snap.operations().size()+";ENCODED_BYTES="+state.gatewaySnapshot.length());
    }
    void reload(A0B2Evidence e){
        if(!fixture.level.hasChunkAt(fixture.at(A0B2Fixture.JOURNAL))){
            e.result("I0_GATEWAY_RESTART_RESTORE","NOT_RUN","CHUNK_NOT_LOADED");return;
        }
        WorldMutationGateway g=gateway();WorldCellsPort world=port();
        var before=g.snapshot();
        boolean fullSnapshot=before.cells().size()==3&&before.operations().size()==3;
        int writesBefore=physicalWrites;
        boolean alreadyVerified=g.advance(VERIFIED,world).code()==WorldMutationGateway.Code.COMPLETED;
        boolean sameOpNoWrite=physicalWrites==writesBefore;
        var ambiguous=g.advance(AMBIGUOUS,world);
        boolean quarantined=ambiguous.code()==WorldMutationGateway.Code.QUARANTINED &&
            fixture.level.getBlockState(fixture.at(A0B2Fixture.UNWRITTEN)).is(Blocks.LAPIS_BLOCK) &&
            physicalWrites==writesBefore;
        var snap=g.snapshot();
        var verifiedCell=snap.cells().get(key(A0B2Fixture.JOURNAL));
        var ambiguousCell=snap.cells().get(key(A0B2Fixture.UNWRITTEN));
        boolean revisions=verifiedCell!=null&&verifiedCell.revision()==1 &&ambiguousCell!=null&&ambiguousCell.revision()==0;
        e.result("I0_GATEWAY_RESTART_RESTORE",fullSnapshot&&revisions&&alreadyVerified&&sameOpNoWrite?"PASS":"FAIL",
            "SAVEDATA_CELLS="+before.cells().size()+";OPS="+before.operations().size()+
            ";VERIFIED_REPLAY="+alreadyVerified+";PHYSICAL_REWRITE=0;REVISIONS_VALID="+revisions);
        e.result("I0_AMBIGUOUS_WRITE_QUARANTINE",quarantined?"PASS":"FAIL",
            "ACTUAL_LAPIS_WITHOUT_RECEIPT;RESULT="+ambiguous.code()+";NO_REWRITE="+(physicalWrites==writesBefore));
        boolean edited=fixture.level.getBlockState(fixture.at(A0B2Fixture.STALE)).isAir();
        if(edited){
            var stale=g.advance(STALE,world);
            boolean preserved=stale.code()==WorldMutationGateway.Code.QUARANTINED&&
                fixture.level.getBlockState(fixture.at(A0B2Fixture.STALE)).isAir()&&physicalWrites==writesBefore;
            e.result("I0_STALE_ORDER_FOREIGN_EDIT",preserved?"PASS":"FAIL",
                "PLAYER_REMOVED_BRICK;RESULT="+stale.code()+";PHYSICAL_REWRITE=0");
        }else if(fixture.level.getBlockState(fixture.at(A0B2Fixture.STALE)).is(Blocks.STONE_BRICKS)){
            e.result("I0_STALE_ORDER_FOREIGN_EDIT","NOT_RUN","BRICK_UNCHANGED;NO_STALE_WRITE_TRIGGERED");
        }else e.result("I0_STALE_ORDER_FOREIGN_EDIT","FAIL","UNKNOWN_STALE_CELL_STATE_NOT_OVERWRITTEN");
    }
}
