package com.simblocktower.neoforge;

import com.mojang.serialization.Codec;
import com.simblocktower.foundation.journal.SaveIdentity;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;

/** Native SavedData counterpart of the existing journal SaveIdentity. Startup/shutdown only.
 * Manifest contains bounded scope digests, never a competing world model. A matching marker
 * and actual re-read of sealed block values still do not prove BE/body/ingress closure. */
final class WorldSaveMarker extends SavedData {
    private static final Codec<WorldSaveMarker> CODEC=Codec.STRING.fieldOf("binding").codec().xmap(WorldSaveMarker::decode,WorldSaveMarker::encode);
    private static final SavedDataType<WorldSaveMarker> TYPE=new SavedDataType<>(Identifier.fromNamespaceAndPath("simblocktower","world_identity"),WorldSaveMarker::fresh,CODEC);
    private final UUID save;
    private SaveIdentity.WorldBoundary boundary;
    private Map<String,String> evidence;
    private WorldSaveMarker(UUID save,SaveIdentity.WorldBoundary boundary,Map<String,String> evidence){this.save=Objects.requireNonNull(save);this.boundary=boundary;this.evidence=checkedEvidence(evidence);
        if(boundary==null?!evidence.isEmpty():!boundary.save().equals(save)||!boundary.evidenceDigest().equals(digest(evidence)))throw new IllegalArgumentException("native marker evidence mismatch");}
    private static WorldSaveMarker fresh(){return new WorldSaveMarker(UUID.randomUUID(),null,Map.of());}
    record Startup(WorldSaveMarker marker,boolean fresh){
        SaveIdentity.WorldStartup identity(){return new SaveIdentity.WorldStartup(marker.save,Optional.ofNullable(marker.boundary),fresh);}
        void publish(ServerLevel level){if(fresh){marker.setDirty();level.getDataStorage().set(TYPE,marker);}}
    }
    static Startup read(ServerLevel level){var old=level.getDataStorage().get(TYPE);return old==null?new Startup(fresh(),true):new Startup(old,false);}
    Map<String,String> evidence(){return evidence;}
    void seal(SaveIdentity.WorldBoundary next,Map<String,String> evidence){
        var checked=checkedEvidence(evidence);if(!save.equals(next.save())||!next.evidenceDigest().equals(digest(checked)))throw new IllegalArgumentException("foreign native marker/evidence");
        boundary=next;this.evidence=checked;setDirty();
    }
    static String scopeKey(String profile,long generation){if(!profile.matches("[0-9a-f]{64}")||generation<1)throw new IllegalArgumentException("scope identity");return profile+":"+generation;}
    private static Map<String,String> checkedEvidence(Map<String,String> source){
        var result=Map.copyOf(source);if(result.size()>256||result.entrySet().stream().anyMatch(e->!e.getKey().matches("[0-9a-f]{64}:[1-9][0-9]{0,18}")||!e.getValue().matches("[0-9a-f]{64}")))throw new IllegalArgumentException("native scope manifest shape/budget");return result;
    }
    static String digest(Map<String,String> evidence){
        try{var hash=MessageDigest.getInstance("SHA-256");for(var e:new TreeMap<>(checkedEvidence(evidence)).entrySet())hash.update((e.getKey()+"="+e.getValue()+"\n").getBytes(StandardCharsets.UTF_8));return HexFormat.of().formatHex(hash.digest());}
        catch(NoSuchAlgorithmException ex){throw new IllegalStateException(ex);}
    }
    private String encode(){
        var out=new StringBuilder(save.toString()).append(';');if(boundary==null)return out.append(";0;").toString();
        out.append(boundary.session()).append(';').append(boundary.sequence()).append(';').append(boundary.evidenceDigest());
        new TreeMap<>(evidence).forEach((k,v)->out.append(';').append(k).append('=').append(v));return out.toString();
    }
    private static WorldSaveMarker decode(String encoded){
        if(encoded.length()>40000)throw new IllegalArgumentException("native marker budget");var f=encoded.split(";",-1);if(f.length<4||f.length>260)throw new IllegalArgumentException("native marker shape");
        var save=UUID.fromString(f[0]);long sequence=Long.parseLong(f[2]);
        if(f.length==4&&f[1].isEmpty()&&sequence==0&&f[3].isEmpty())return new WorldSaveMarker(save,null,Map.of());
        var evidence=new TreeMap<String,String>();for(int i=4;i<f.length;i++){var row=f[i].split("=",-1);if(row.length!=2||evidence.putIfAbsent(row[0],row[1])!=null)throw new IllegalArgumentException("native marker duplicate/malformed scope");}
        return new WorldSaveMarker(save,new SaveIdentity.WorldBoundary(save,UUID.fromString(f[1]),sequence,f[3]),evidence);
    }
}
