package com.simblocktower.foundation;

import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.construction.BuildPlanRegistry.*;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.navigation.RouteNetwork.*;
import java.util.*;

/** Explicit disposable test design, not an approved product room size or offscreen closure claim.
 * 5x4 room, 2-block clearance, real doorway, desk/standing position, walking corridor and one-cell
 * ingress observation shell. The shell is a test sampling boundary, NOT a vanilla protection boundary. */
public record OfficeProbeLayout(RoomVolumeReadback.Profile profile,OfficeBook.Layout office,CellKey doorLower,CellKey doorUpper,CellKey ingress,CellKey corridor,CellKey desk) {
    public static OfficeProbeLayout create(TowerId tower,UUID section,UUID room,CellKey origin,String lower,String upper){
        var cells=new ArrayList<Spec>();
        for(int y=0;y<4;y++)for(int x=0;x<5;x++)for(int z=0;z<4;z++){
            var c=at(origin,x,y,z);String target=target(x,y,z,lower,upper);
            cells.add(new Spec(c,target,y==0?List.of():List.of(at(origin,x,y-1,z))));
        }
        var s=new Section(section,tower,Kind.ROOM,Policy.STRICT,cells);var external=new LinkedHashMap<CellKey,String>();
        for(int y=-1;y<=4;y++)for(int x=-1;x<=5;x++)for(int z=-1;z<=4;z++){
            if(x>=0&&x<5&&z>=0&&z<4&&y>=0&&y<4)continue;
            external.put(at(origin,x,y,z),x==-1&&y==0&&z==1?"stone":"air");
        }
        var corridor=at(origin,-1,1,1);var anchor=at(origin,3,1,1);
        var a=new Node(id(room,"corridor"),tower,corridor,NodeKind.INTERIOR);var b=new Node(id(room,"office"),tower,anchor,NodeKind.INTERIOR);
        var edges=List.of(new Edge(id(room,"in"),a.id(),b.id(),Mode.WALK,3,1,true),new Edge(id(room,"out"),b.id(),a.id(),Mode.WALK,3,1,true));
        var walk=new ArrayList<CellKey>();for(int x=-1;x<=3;x++)walk.add(at(origin,x,1,1));
        var p=new RoomVolumeReadback.Profile("office-k2-fixture-v1",s,external,List.of(a,b),edges,Map.of(edges.getFirst().id(),walk,edges.getLast().id(),walk.reversed()));
        return new OfficeProbeLayout(p,new OfficeBook.Layout(room,tower,section,b.id()),at(origin,0,1,1),at(origin,0,2,1),at(origin,1,4,1),corridor,at(origin,3,1,2));
    }
    public RoomVolumeReadback.Profile functionalDoor(String lowerOpen,String upperOpen){
        var closed=new HashMap<CellKey,String>();for(var spec:profile.section().specs())if(spec.cell().equals(doorLower)||spec.cell().equals(doorUpper))closed.put(spec.cell(),spec.target());
        var group=new RoomVolumeReadback.StateGroup(List.of(closed,Map.of(doorLower,lowerOpen,doorUpper,upperOpen)));
        return new RoomVolumeReadback.Profile("office-k3-functional-door-fixture-v1",profile.section(),profile.external(),profile.nodes(),profile.edges(),profile.walks(),List.of(group));
    }
    private static String target(int x,int y,int z,String lower,String upper){
        if(y==0||y==3)return "stone";
        if(x==0&&z==1)return y==1?lower:upper;
        if(x==0||x==4||z==0||z==3)return "stone";
        return x==3&&y==1&&z==2?"iron":"air";
    }
    private static CellKey at(CellKey c,int x,int y,int z){return new CellKey(c.dimension(),c.x()+x,c.y()+y,c.z()+z);}
    private static UUID id(UUID base,String suffix){return UUID.nameUUIDFromBytes((base+"/"+suffix).getBytes(java.nio.charset.StandardCharsets.UTF_8));}
}
