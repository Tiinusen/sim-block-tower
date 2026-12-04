package com.simblocktower.minecraft;

import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.ReceptionPlan;
import com.simblocktower.core.TowerWorld.Tower;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import java.util.*;

/** No arbitrary-world calls: only the four registered fixture positions may
 * summon a role or notify one tower team. All ringing is server authoritative.
 */
final class ReceptionBellService {
    private final Map<BlockPos,Long> lastRings=new HashMap<>();
    void clear(){lastRings.clear();}
    static String stationRole(Tower t,BlockPos p){
        if(p.getY()!=t.core.y()+2||Math.abs(p.getX()-t.core.x())!=2
            ||Math.abs(p.getZ()-t.core.z())!=1)return null;
        int dx=p.getX()-t.core.x(),dz=p.getZ()-t.core.z();
        return dz<0?(dx<0?"cashier":"builder"):(dx<0?"maintenance":"checkin");
    }
    /** Returns true only if this is a physical fixture owned by that tower. */
    static Tower owningTower(Map<UUID,Tower> towers,BlockPos clicked){
        for(Tower t:towers.values())if(t.receptionBuilt&&t.receptionStyle>=3
            &&stationRole(t,clicked)!=null)return t;
        return null;
    }
    void ring(ServerLevel level,ServerPlayer caller,BlockPos clicked,
              Map<UUID,Tower> towers,MaintenanceCrew maintenance){
        long tick=level.getGameTime();
        // Clicks can arrive from each hand or multiple players. One sound and
        // at most one dispatch per desk every 2 seconds; Check-in slower.
        Tower t=owningTower(towers,clicked);
        String role=t==null?null:stationRole(t,clicked);
        long cooldown="checkin".equals(role)?200:40;
        Long previous=lastRings.get(clicked);
        if(previous!=null&&tick>=previous&&tick-previous<cooldown)return;
        // The cache is intentionally bounded: a creative player can place
        // thousands of unowned bells without leaking server memory forever.
        if(lastRings.size()>512)lastRings.clear();
        if(t!=null)lastRings.put(clicked,tick);
        level.playSound(null,clicked,ModSounds.RECEPTION_BELL.get(),SoundSource.BLOCKS,.8f,1f);
        if(t==null||!t.receptionCommissioned&&!ReceptionLayout.complete(level,t))return;
        switch(role){
            case "cashier", "builder"->{} // Bell sound is sufficient; no redundant overlay.
            case "maintenance"->maintenance.requestReturn(t);
            case "checkin"->{
                Pos position=ReceptionPlan.station(t,"checkin");
                boolean staffed=level.players().stream().anyMatch(p->t.isMember(p.getUUID())
                    &&p.blockPosition().getX()==position.x()
                    &&p.blockPosition().getY()==position.y()
                    &&p.blockPosition().getZ()==position.z());
                if(staffed)return;
                for(ServerPlayer member:level.getServer().getPlayerList().getPlayers())
                    if(t.isMember(member.getUUID()))member.sendSystemMessage(Component.literal(
                        "["+t.name+"] Someone is at the reception"));
            }
            default->{} // only four registered desk roles
        }
    }
}
