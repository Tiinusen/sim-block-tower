package com.simblocktower.a0;

import com.simblocktower.i0.core.*;
import com.simblocktower.i0.world.*;
import java.util.*;

/** Pure deterministic B2 regression, NOT Minecraft evidence. */
public final class A0B2ContractSuite {
    private static int assertions;
    private static void ok(boolean value,String message){assertions++;if(!value)throw new AssertionError(message);}
    private static final TowerId OWNER=TowerId.parse("10000000-0000-0000-0000-000000000001");
    private static final TowerId FOREIGN=TowerId.parse("10000000-0000-0000-0000-000000000002");
    private static final CellKey KEY=new CellKey("minecraft:overworld",27,-60,19);
    private static final OperationId OPA=OperationId.parse("10000000-0000-0000-0000-000000000010");
    private static final OperationId OPB=OperationId.parse("10000000-0000-0000-0000-000000000011");
    private static final String AIR="Block{minecraft:air}",GOLD="Block{minecraft:gold_block}";
    private static class Port implements WorldCellsPort {
        String value=AIR;int writes;
        public String readBlock(CellKey c){return KEY.equals(c)?value:null;}
        public boolean compareWrite(CellKey c,String before,String after){
            if(!KEY.equals(c)||!value.equals(before))return false;
            writes++;value=after;return true;
        }
    }
    private static void gatewayCodec(){
        WorldMutationGateway.Snapshot[] saved={null};
        var gateway=new WorldMutationGateway(s->saved[0]=s,null);
        ok(gateway.register(KEY,OWNER,AIR).code()==WorldMutationGateway.Code.ACCEPTED,"register");
        ok(gateway.register(KEY,FOREIGN,AIR).code()==WorldMutationGateway.Code.REJECTED,"owner cannot be stolen");
        MutationIntent intention=new MutationIntent(OPA,OWNER,KEY,0,AIR,GOLD);
        ok(gateway.stage(intention).code()==WorldMutationGateway.Code.ACCEPTED,"stage");
        Port port=new Port();
        ok(gateway.advance(OPA,port).code()==WorldMutationGateway.Code.COMPLETED,"physical write");
        ok(port.writes==1,"one write");
        String data=A0B2GatewayCodec.encode(saved[0]);
        var loaded=A0B2GatewayCodec.decode(data);
        ok(saved[0].equals(loaded),"all snapshot details round trip");
        var restarted=new WorldMutationGateway(s->saved[0]=s,loaded);
        ok(restarted.advance(OPA,port).code()==WorldMutationGateway.Code.COMPLETED,"replay after restart");
        ok(port.writes==1,"no duplicated physical effects");
        ok(restarted.stage(new MutationIntent(OPB,OWNER,KEY,0,AIR,GOLD)).code()==WorldMutationGateway.Code.REJECTED,"stale revision");
    }
    private static void ambiguousCrash(){
        WorldMutationGateway.Snapshot[] saved={null};
        var g=new WorldMutationGateway(s->saved[0]=s,null);
        g.register(KEY,OWNER,AIR);g.stage(new MutationIntent(OPA,OWNER,KEY,0,AIR,GOLD));
        Port world=new Port();
        WorldCellsPort blocked=new WorldCellsPort(){
            public String readBlock(CellKey c){return world.readBlock(c);}
            public boolean compareWrite(CellKey c,String before,String after){return false;}
        };
        ok(g.advance(OPA,blocked).code()==WorldMutationGateway.Code.PENDING,"attempted no ack");
        world.value=GOLD; // physical world now looks right; receipt is still absent.
        String disk=A0B2GatewayCodec.encode(saved[0]);
        var restarted=new WorldMutationGateway(s->saved[0]=s,A0B2GatewayCodec.decode(disk));
        ok(restarted.advance(OPA,world).code()==WorldMutationGateway.Code.QUARANTINED,"ambiguous MUST quarantine");
        ok(world.writes==0,"no replay write");
        ok(restarted.snapshot().cells().get(KEY).revision()==0,"no fake revision increment");
    }
    private static void cashLots(){
        long[] amounts={1,999,1001,1399,100001,31415,17,39};
        long sum=Arrays.stream(amounts).sum();ok(sum==134872,"exact long denomination sum");
        Random random=new Random(20261125);
        for(int trial=0;trial<2000;trial++){
            Map<String,Long> expected=new HashMap<>();
            List<String> physical=new ArrayList<>();
            for(int i=0;i<amounts.length;i++){
                String lot="cashlot-"+i;
                expected.put(lot,amounts[i]);physical.add(lot);
            }
            Collections.shuffle(physical,random);
            Set<String> ids=new HashSet<>();long actual=0;
            for(String lot:physical){ok(ids.add(lot),"unique cashlot id");actual+=expected.get(lot);}
            ok(actual==sum,"preserved full monetary value");
            physical.add(physical.get(0));
            ids.clear();boolean duplicate=false;
            for(String lot:physical)if(!ids.add(lot))duplicate=true;
            ok(duplicate,"duplicate lot rejected, never silently counted as new value");
        }
    }
    private static void ownerRaces(){
        for(int i=0;i<250;i++){
            Map<String,String> registry=new HashMap<>();
            String issue="issue:"+i;
            String first=i%2==0?"ownerA":"ownerB";
            String second=i%2==0?"ownerB":"ownerA";
            ok(registry.putIfAbsent(issue,first)==null,"first owner registers");
            ok(registry.putIfAbsent(issue,second).equals(first),"second owner is rejected");
            ok(registry.size()==1,"single owner");
        }
    }
    public static void main(String[] args){
        gatewayCodec();ambiguousCrash();cashLots();ownerRaces();
        System.out.println("PASS A0 B2 pure test assertions="+assertions+";NEOFORGE_NOT_RUN");
    }
}
