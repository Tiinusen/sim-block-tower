package com.simblocktower.k3;
import net.minecraft.nbt.*;
import net.minecraft.world.level.ChunkPos;
import java.util.*;
/** Raw NBT-shaped API double tests only. No native storage or body-clearance claim. */
public final class EntityRegionRecordAudit {
 static int checks;
 static void ok(boolean b){if(!b)throw new AssertionError();checks++;}
 static void rejects(Runnable r){try{r.run();}catch(RuntimeException expected){checks++;return;}throw new AssertionError("malformed record accepted");}
 static CompoundTag entity(int... id){var t=new CompoundTag();t.putIntArray("UUID",id);return t;}
 static CompoundTag chunk(int version,int x,int z,CompoundTag... entities){var t=new CompoundTag();t.version=version;t.putIntArray("Position",new int[]{x,z});var list=new ListTag();list.addAll(Arrays.asList(entities));t.put("Entities",list);return t;}
 public static void main(String[] args){var p=new ChunkPos(-3,19);int v=5023;var marker=entity(0x12345678,0x89abcdef,0xfedcba98,0x76543210);var id=UUID.fromString("12345678-89ab-cdef-fedc-ba9876543210");
 var missing=K3EntityRegionProbe.decode(p,Optional.empty(),v);ok(missing.missing()&&missing.identities().isEmpty());var empty=K3EntityRegionProbe.decode(p,Optional.of(chunk(v,-3,19)),v);ok(!empty.missing()&&empty.identities().isEmpty());
 var actual=K3EntityRegionProbe.decode(p,Optional.of(chunk(v,-3,19,marker)),v);ok(actual.identities().equals(Set.of(id))&&!actual.missing());
 rejects(()->K3EntityRegionProbe.decode(p,Optional.of(chunk(v+1,-3,19,marker)),v));rejects(()->K3EntityRegionProbe.decode(p,Optional.of(chunk(v,3,19,marker)),v));rejects(()->K3EntityRegionProbe.decode(p,Optional.of(chunk(v,-3,19,marker,marker)),v));rejects(()->K3EntityRegionProbe.decode(p,Optional.of(chunk(v,-3,19,entity(1,2,3))),v));rejects(()->K3EntityRegionProbe.decode(p,Optional.of(chunk(v,-3,19,new CompoundTag())),v));
 var malformed=chunk(v,-3,19);malformed.putIntArray("Position",new int[]{-3});rejects(()->K3EntityRegionProbe.decode(p,Optional.of(malformed),v));var absentList=new CompoundTag();absentList.version=v;absentList.putIntArray("Position",new int[]{-3,19});rejects(()->K3EntityRegionProbe.decode(p,Optional.of(absentList),v));
 var over=new CompoundTag[257];Arrays.fill(over,marker);rejects(()->K3EntityRegionProbe.decode(p,Optional.of(chunk(v,-3,19,over)),v));System.out.println("ENTITY_REGION_RECORD_MODEL_PASS checks="+checks+"; no native persistence or empty-body authority");}
}
