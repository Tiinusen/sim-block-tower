package com.simblocktower.foundation.business;

import com.simblocktower.foundation.core.Ids.CellKey;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;

/** Stable, versioned identity of the declared observation contract, not evidence that it is complete. */
final class RoomProfileDigest {
    private static final Comparator<CellKey> ORDER=Comparator.comparing(CellKey::dimension).thenComparingInt(CellKey::x).thenComparingInt(CellKey::y).thenComparingInt(CellKey::z);
    private final MessageDigest digest;
    private RoomProfileDigest(){try{digest=MessageDigest.getInstance("SHA-256");}catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}}
    static String of(RoomVolumeReadback.Profile p){var h=new RoomProfileDigest();h.profile(p);return HexFormat.of().formatHex(h.digest.digest());}
    private void fields(Object... values){for(var value:values){var bytes=value.toString().getBytes(StandardCharsets.UTF_8);digest.update(ByteBuffer.allocate(4).putInt(bytes.length).array());digest.update(bytes);}}
    private void cell(CellKey c){fields(c.dimension(),c.x(),c.y(),c.z());}
    private void map(Map<CellKey,String> m){fields(m.size());m.entrySet().stream().sorted(Map.Entry.comparingByKey(ORDER)).forEach(e->{cell(e.getKey());fields(e.getValue());});}
    private void profile(RoomVolumeReadback.Profile p){
        var s=p.section();fields("room-profile-v1",p.version(),s.id(),s.tower().value(),s.kind(),s.policy(),s.specs().size());
        for(var spec:s.specs()){cell(spec.cell());fields(spec.target(),spec.prerequisites().size());spec.prerequisites().forEach(this::cell);}
        map(p.external());fields(p.nodes().size());p.nodes().forEach(n->{fields(n.id(),n.tower().value(),n.kind());cell(n.anchor());});
        fields(p.edges().size());p.edges().forEach(e->{fields(e.id(),e.from(),e.to(),e.mode(),e.duration(),e.revision(),e.enabled());var walk=p.walks().get(e.id());fields(walk.size());walk.forEach(this::cell);});
        fields(p.functionalStates().size());p.functionalStates().forEach(g->{fields(g.variants().size());g.variants().forEach(this::map);});
    }
}
