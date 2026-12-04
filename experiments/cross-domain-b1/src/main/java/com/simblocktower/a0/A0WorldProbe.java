package com.simblocktower.a0;

import com.simblocktower.i0.core.*;
import com.simblocktower.i0.world.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.core.BlockPos;
import java.util.*;

/** Real NeoForge WorldCellsPort, with IN-MEMORY snapshot store (not durable). */
final class A0WorldProbe implements WorldCellsPort {
    private final ServerLevel level;
    private final BlockPos reserved;
    private int writes;
    A0WorldProbe(ServerLevel level,BlockPos reserved){this.level=level;this.reserved=reserved;}
    private CellKey key(){return new CellKey("minecraft:overworld",reserved.getX(),reserved.getY(),reserved.getZ());}
    private boolean same(CellKey c){return key().equals(c);}
    public String readBlock(CellKey cell){
        return same(cell)&&level.hasChunkAt(reserved)?level.getBlockState(reserved).toString():null;
    }
    public boolean compareWrite(CellKey cell,String expected,String replacement){
        if(!same(cell)||!level.hasChunkAt(reserved)||!Objects.equals(readBlock(cell),expected))return false;
        if(!replacement.equals(Blocks.LAPIS_BLOCK.defaultBlockState().toString()))return false;
        if(!level.setBlock(reserved,Blocks.LAPIS_BLOCK.defaultBlockState(),3))return false;
        writes++;
        return Objects.equals(readBlock(cell),replacement);
    }
    static void exercise(A0Fixture f,A0Evidence evidence){
        var port=new A0WorldProbe(f.level,f.at(A0Fixture.GATEWAY_CELL));
        final WorldMutationGateway.Snapshot[] memory={null};
        var gateway=new WorldMutationGateway(snapshot->memory[0]=snapshot,null);
        TowerId tower=TowerId.parse("00000000-0000-0000-0000-000000000001");
        TowerId other=TowerId.parse("00000000-0000-0000-0000-000000000002");
        OperationId op=OperationId.parse("00000000-0000-0000-0000-000000000010");
        CellKey cell=port.key();
        String before=Blocks.AIR.defaultBlockState().toString(),after=Blocks.LAPIS_BLOCK.defaultBlockState().toString();
        boolean claimed=gateway.register(cell,tower,before).code()==WorldMutationGateway.Code.ACCEPTED;
        boolean foreign=gateway.register(cell,other,before).code()==WorldMutationGateway.Code.REJECTED;
        var intent=new MutationIntent(op,tower,cell,0,before,after);
        boolean staged=gateway.stage(intent).code()==WorldMutationGateway.Code.ACCEPTED;
        boolean completed=gateway.advance(op,port).code()==WorldMutationGateway.Code.COMPLETED;
        boolean replay=gateway.advance(op,port).code()==WorldMutationGateway.Code.COMPLETED;
        boolean stale=gateway.stage(new MutationIntent(OperationId.parse("00000000-0000-0000-0000-000000000011"),
            tower,cell,0,before,Blocks.GOLD_BLOCK.defaultBlockState().toString())).code()==WorldMutationGateway.Code.REJECTED;
        boolean readback=port.writes==1 && port.readBlock(cell).equals(after);
        evidence.result("I0_REAL_WORLD_GATEWAY",claimed&&foreign&&staged&&completed&&replay&&stale&&readback?"PASS":"FAIL",
            "PHYSICAL_WRITES="+port.writes+";READBACK="+readback+";FOREIGN_OWNER_REJECTED="+foreign+";STALE_REJECTED="+stale);
        evidence.result("I0_DURABLE_GATEWAY_SNAPSHOT","NOT_RUN",
            "RUNTIME_PORT_HAS_IN_MEMORY_SNAPSHOT;SAVEDDATA_FULL_SNAPSHOT_ATOMICITY_STILL_OPEN");
    }
}
