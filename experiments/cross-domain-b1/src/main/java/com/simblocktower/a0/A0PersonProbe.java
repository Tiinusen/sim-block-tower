package com.simblocktower.a0;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.phys.AABB;
import net.minecraft.network.chat.Component;
import java.util.UUID;

/** This is a real vanilla Villager UUID persistence probe, not an offscreen-simulation proof. */
final class A0PersonProbe {
    private static final class OwnedVillager extends Villager {
        OwnedVillager(ServerLevel l){super(EntityTypes.VILLAGER,l);}
        @Override public boolean isPushable(){return false;}
    }
    static UUID spawn(A0Fixture f,A0Evidence evidence){
        OwnedVillager v=new OwnedVillager(f.level);
        var p=f.villager();
        v.setPos(p.getX()+0.5,p.getY(),p.getZ()+0.5);
        v.setNoAi(true);v.setPersistenceRequired();
        v.setCustomName(Component.literal("A0-ID-PROBE (DO NOT KILL)"));
        v.addTag("sbt-a0-owned-person");
        if(!f.level.addFreshEntity(v)){
            evidence.result("NPC_SPAWN_UUID","FAIL","VANILLA_VILLAGER_SPAWN_REJECTED");return null;
        }
        evidence.result("NPC_SPAWN_UUID","PASS","VANILLA_ENTITY_UUID="+v.getUUID());
        return v.getUUID();
    }
    static void reload(A0Fixture f,String uuid,A0Evidence evidence){
        if(uuid==null||uuid.isBlank()){evidence.result("NPC_IDENTITY_RESTART","FAIL","MISSING_SAVED_UUID");return;}
        UUID wanted;
        try{wanted=UUID.fromString(uuid);}catch(IllegalArgumentException x){evidence.result("NPC_IDENTITY_RESTART","FAIL","INVALID_SAVED_UUID");return;}
        var pos=f.villager();
        AABB area=new AABB(pos.getX()-8,pos.getY()-4,pos.getZ()-8,pos.getX()+8,pos.getY()+6,pos.getZ()+8);
        var all=f.level.getEntitiesOfClass(Villager.class,area,v->v.entityTags().contains("sbt-a0-owned-person"));
        long matches=all.stream().filter(e->e.getUUID().equals(wanted)).count();
        evidence.result("NPC_IDENTITY_RESTART",all.size()==1&&matches==1?"PASS":"FAIL",
            "TAGGED_VILLAGERS="+all.size()+";SAME_UUID="+matches+";SAVED_UUID="+uuid);
        evidence.result("NPC_UNLOADED_REJOIN", "NOT_RUN",
            "NEEDS_REAL_CHUNK_UNLOAD_OBSERVATION;RESTART_PERSISTENCE_IS_SEPARATE");
    }
}
