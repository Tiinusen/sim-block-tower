package com.simblocktower.a0;

import com.simblocktower.i0.core.*;
import com.simblocktower.i0.world.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Exact snapshot serialization for ALL owned cells and operation records, not just a revision counter.
 * Experimental B2 codec: versioned, fails closed on malformed/corrupted data.
 */
final class A0B2GatewayCodec {
    private static String b(String x){return Base64.getUrlEncoder().withoutPadding().encodeToString(x.getBytes(StandardCharsets.UTF_8));}
    private static String u(String x){return new String(Base64.getUrlDecoder().decode(x),StandardCharsets.UTF_8);}
    static String encode(WorldMutationGateway.Snapshot snapshot){
        List<String> lines=new ArrayList<>();lines.add("A0B2GATEWAYv1");
        for(var en:snapshot.cells().entrySet()){
            CellKey k=en.getKey();var v=en.getValue();
            lines.add(String.join("|","C",b(k.dimension()),Integer.toString(k.x()),Integer.toString(k.y()),Integer.toString(k.z()),
                v.owner().value().toString(),Long.toString(v.revision()),b(v.expectedBlock())));
        }
        for(var en:snapshot.operations().entrySet()){
            OperationId id=en.getKey();var r=en.getValue();MutationIntent i=r.intent();CellKey k=i.cell();
            lines.add(String.join("|","O",id.value().toString(),i.tower().value().toString(),b(k.dimension()),
                Integer.toString(k.x()),Integer.toString(k.y()),Integer.toString(k.z()),Long.toString(i.expectedRevision()),
                b(i.before()),b(i.after()),r.phase().name(),b(r.detail())));
        }
        Collections.sort(lines.subList(1,lines.size()));
        return String.join(";",lines);
    }
    static WorldMutationGateway.Snapshot decode(String packed){
        if(packed==null||packed.isBlank())return null;
        String[] rows=packed.split(";",-1);
        if(!rows[0].equals("A0B2GATEWAYv1"))throw new IllegalArgumentException("UNKNOWN_GATEWAY_FORMAT");
        Map<CellKey,WorldMutationGateway.OwnedCell> cells=new HashMap<>();
        Map<OperationId,WorldMutationGateway.Record> operations=new HashMap<>();
        for(int n=1;n<rows.length;n++){
            String[] a=rows[n].split("\\|",-1);
            if(a[0].equals("C")&&a.length==8){
                CellKey k=new CellKey(u(a[1]),Integer.parseInt(a[2]),Integer.parseInt(a[3]),Integer.parseInt(a[4]));
                var value=new WorldMutationGateway.OwnedCell(TowerId.parse(a[5]),Long.parseLong(a[6]),u(a[7]));
                if(cells.putIfAbsent(k,value)!=null)throw new IllegalArgumentException("DUPLICATE_OWNED_CELL");
            }else if(a[0].equals("O")&&a.length==12){
                OperationId id=OperationId.parse(a[1]);TowerId owner=TowerId.parse(a[2]);
                CellKey k=new CellKey(u(a[3]),Integer.parseInt(a[4]),Integer.parseInt(a[5]),Integer.parseInt(a[6]));
                MutationIntent intent=new MutationIntent(id,owner,k,Long.parseLong(a[7]),u(a[8]),u(a[9]));
                var record=new WorldMutationGateway.Record(intent,WorldMutationGateway.Phase.valueOf(a[10]),u(a[11]));
                if(operations.putIfAbsent(id,record)!=null)throw new IllegalArgumentException("DUPLICATE_OPERATION");
            }else throw new IllegalArgumentException("BAD_SNAPSHOT_RECORD_"+n);
        }
        return new WorldMutationGateway.Snapshot(cells,operations);
    }
}
