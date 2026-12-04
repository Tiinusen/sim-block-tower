package com.simblocktower.core;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.RoomTemplate.Material;
import com.simblocktower.core.TowerWorld.Tower;

/** Canonical starter width and arch geometry; independent of shell purchase UI. */
public final class LobbyEntrance {
    private LobbyEntrance(){}
    public static final int STARTER_HALF_WIDTH=5;
    public static Material frame(Tower t,Pos p){
        if(!t.framedEntrance||(p.z()!=t.frontZ()&&p.z()!=t.frontZ()+Geometry.DEPTH-1))return null;
        int dx=Math.abs(p.x()-t.core.x()),dy=p.y()-t.core.y();
        if(dx<=2&&dy==4)return Material.ENTRANCE_BEAM;
        if(dx==2&&dy>=1&&dy<=3)return Material.ENTRANCE_POST;
        return null;
    }
}
