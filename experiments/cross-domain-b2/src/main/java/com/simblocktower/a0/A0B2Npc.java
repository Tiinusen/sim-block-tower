package com.simblocktower.a0;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.phys.AABB;
import net.minecraft.network.chat.Component;
import java.util.UUID;

/** One physical owned Villager and an offscreen record, never an invented second Villager. */
final class A0B2Npc {
    private static final String TAG="sbt-a0-b2-owned-person";
    private static final class OwnedVillager extends Villager {
        OwnedVillager(ServerLevel l){super(EntityTypes.VILLAGER,l);}
        @Override public boolean isPushable(){return false;}
    }
    static void spawn(A0B2Fixture f,A0B2State s,A0B2Evidence e){
        OwnedVillager v=new OwnedVillager(f.level);
        var p=f.npc();v.setPos(p.getX()+.5,p.getY(),p.getZ()+.5);
        v.setNoAi(true);v.setPersistenceRequired();v.addTag(TAG);
        v.setCustomName(Component.literal("A0 B2 UUID probe - leave alive"));
        if(!f.level.addFreshEntity(v)){e.result("NPC_B2_SPAWN","FAIL","ADD_ENTITY_FAILED");return;}
        s.npcUuid=v.getUUID().toString();s.setDirty();
        e.result("NPC_B2_SPAWN","PASS","UUID="+s.npcUuid+";REAL_VILLAGER_ENTITY=true");
    }
    private static long[] counts(A0B2Fixture f,String uuid){
        var p=f.npc();
        AABB area=new AABB(p.getX()-4,p.getY()-3,p.getZ()-4,p.getX()+5,p.getY()+6,p.getZ()+5);
        var all=f.level.getEntitiesOfClass(Villager.class,area,v->v.entityTags().contains(TAG));
        long matches=all.stream().filter(v->v.getUUID().toString().equals(uuid)).count();
        return new long[]{all.size(),matches};
    }
    static void tick(A0B2Fixture f,A0B2State s,A0B2Evidence e){
        if(s.npcUuid.isBlank()||s.chunkRejoined)return;
        if(!f.level.hasChunkAt(f.base)){
            if(!s.chunkUnloaded){s.chunkUnloaded=true;s.setDirty();e.event("real_chunk_unload_observed","anchor",A0B2Probe.xyz(f.base),"uuid",s.npcUuid);}
            return;
        }
        if(s.chunkUnloaded){
            long[] c=counts(f,s.npcUuid);
            if(c[0]==1&&c[1]==1){s.chunkRejoined=true;s.setDirty();e.event("real_chunk_rejoin_observed","uuid",s.npcUuid,"count",Long.toString(c[0]));}
            else if(c[0]>1)e.result("NPC_CHUNK_REJOIN_EXCLUSIVE","FAIL","MULTIPLE_OWNED_VILLAGERS_AFTER_CHUNK_LOAD="+c[0]);
        }
    }
    static void finish(A0B2Fixture f,A0B2State s,A0B2Evidence e){
        e.result("REAL_CHUNK_UNLOAD",s.chunkUnloaded?"PASS":"NOT_RUN",
            "HAS_CHUNK_AT_WAS_FALSE="+s.chunkUnloaded+";CHUNK=FIXTURE_ANCHOR;NO_FORCELOAD_WHILE_OFFSCREEN");
        if(!s.chunkUnloaded){e.result("NPC_CHUNK_REJOIN_EXCLUSIVE","NOT_RUN","UNLOAD_NEVER_OBSERVED");return;}
        if(!f.level.hasChunkAt(f.base)){
            e.result("NPC_CHUNK_REJOIN_EXCLUSIVE","NOT_RUN","CHUNK_NOT_RELOADED;RETURN_TO_FIXTURE_FIRST");return;
        }
        long[] c=counts(f,s.npcUuid);
        boolean match=c[0]==1&&c[1]==1&&s.chunkRejoined;
        e.result("NPC_CHUNK_REJOIN_EXCLUSIVE",match?"PASS":"FAIL",
            "OWNED_COUNT="+c[0]+";UUID_MATCHES="+c[1]+";UNLOAD_OBSERVED="+s.chunkUnloaded+
            ";REJOIN_OBSERVED="+s.chunkRejoined);
    }
}
