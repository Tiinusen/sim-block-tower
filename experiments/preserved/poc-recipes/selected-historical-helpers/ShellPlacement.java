package com.simblocktower.core;

import java.util.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.RoomTemplate.Material;
import com.simblocktower.core.TowerWorld.Tower;
import com.simblocktower.core.TowerWorld.WorldView;

/** A Shell Block selects a single face from its position. It never silently
 * buys an entire floor or invents a second lot of land. Physical intermediate
 * partitions allow separate sections and future skybridges in the same tower.
 */
public final class ShellPlacement {
    private ShellPlacement() {}
    public enum Face { FRONT, REAR, LEFT, RIGHT, NONE }
    public record Selection(Face face, int wallX, int leftX, int rightX) {
        public boolean side(){return face==Face.LEFT||face==Face.RIGHT;}
    }
    public static Selection locate(Tower t,int floor,Pos marker,WorldView world){
        if(floor<0||floor>=t.maxFloors||marker.x()<t.minX||marker.x()>t.maxX
            ||marker.z()<t.frontZ()||marker.z()>t.frontZ()+16)
            return new Selection(Face.NONE,marker.x(),t.minX,t.maxX);
        int dz=marker.z()-t.frontZ();
        // X decisions follow the purchased plot, not the historical core.
        int leftDistance=marker.x()-t.minX, rightDistance=t.maxX-marker.x();
        Face face=dz<=1?Face.FRONT:dz>=15?Face.REAR:
            leftDistance<rightDistance?Face.LEFT:rightDistance<leftDistance?Face.RIGHT:
            marker.x()<t.core.x()?Face.LEFT:marker.x()>t.core.x()?Face.RIGHT:Face.NONE;
        // Physical adjacent walls override position-based guesses. At corners
        // a wall must actually reach the selected Z to override a glass face.
        if(dz>=1&&dz<=15){
            int left=sideWallMatches(t,floor,marker.x()-1,world);
            int right=sideWallMatches(t,floor,marker.x()+1,world);
            if(dz==1||dz==15){
                if(!wallAtDepth(t,floor,marker.x()-1,dz,world))left=0;
                if(!wallAtDepth(t,floor,marker.x()+1,dz,world))right=0;
            }
            if(left>=30&&left>right)face=Face.LEFT;
            else if(right>=30&&right>left)face=Face.RIGHT;
            else if(dz>1&&dz<15){
                if(marker.x()==t.minX+1)face=Face.LEFT;
                else if(marker.x()==t.maxX-1)face=Face.RIGHT;
            }
        }
        int target=marker.x()+(face==Face.LEFT?-1:face==Face.RIGHT?1:0);
        int left=t.minX,right=t.maxX;
        // Local dividers, not only the outer X edges, can close a segment.
        // The closest genuine full-height side walls determine its span.
        if(face==Face.FRONT||face==Face.REAR){
            Selection span=section(t,floor,marker.x(),world);
            left=span.leftX();right=span.rightX();
        } else if(face==Face.LEFT||face==Face.RIGHT){
            // Floor/ceiling component options require a bounded local section;
            // find the nearest divider on the opposite side of the proposed wall.
            int sign=face==Face.LEFT?-1:1;
            left=face==Face.LEFT?target:t.minX;
            right=face==Face.RIGHT?target:t.maxX;
            for(int x=marker.x()-sign;x>=t.minX&&x<=t.maxX;x-=sign){
                if(sideComplete(t,floor,x,world)){
                    if(face==Face.LEFT)right=x;else left=x;
                    break;
                }
            }
        }
        return new Selection(face,target,left,right);
    }
    /** Physical side-wall evidence at the player's adjacent X column.
     * Incomplete or one-block-damaged walls can still be selected for repair;
     * arbitrary lone stone blocks cannot pose as purchased boundary walls.
     */
    static boolean wallAtDepth(Tower t,int floor,int x,int dz,WorldView world){
        if(x<t.minX||x>t.maxX)return false;
        int y=Geometry.floorY(t.core.y(),floor);
        for(int dy=1;dy<=3;dy++)if(world.read(new Pos(x,y+dy,t.frontZ()+dz))==Material.WALL)return true;
        return false;
    }
    static int sideWallMatches(Tower t,int floor,int x,WorldView world){
        if(x<t.minX||x>t.maxX)return 0;
        int y=t.core.y()+floor*Geometry.FLOOR_PITCH,count=0;
        for(int dy=1;dy<=3;dy++)for(int dz=1;dz<=15;dz++)
            if(world.read(new Pos(x,y+dy,t.frontZ()+dz))==Material.WALL)count++;
        return count;
    }
    /** Find the nearest two physical side-walls around a tool, irrespective
     * of whether the tool is facing a side wall, glass wall, floor or ceiling.
     * The same local section may therefore be completed without repeatedly
     * moving the tool into a corner. This preserves split towers/skybridges.
     */
    public static Selection section(Tower t,int floor,int x,WorldView world){
        if(x<t.minX||x>t.maxX)return new Selection(Face.NONE,x,t.minX,t.maxX);
        int left=t.minX,right=t.maxX;
        for(int i=x;i>=t.minX;i--)if(sideComplete(t,floor,i,world)){left=i;break;}
        for(int i=x;i<=t.maxX;i++)if(sideComplete(t,floor,i,world)){right=i;break;}
        // The marker might be positioned ON a completed divider: pick the
        // adjacent section rather than a degenerate left==right segment.
        if(left==right){
            if(x==t.minX){
                for(int i=x+1;i<=t.maxX;i++)if(sideComplete(t,floor,i,world)){right=i;break;}
            }else{
                for(int i=x-1;i>=t.minX;i--)if(sideComplete(t,floor,i,world)){left=i;break;}
            }
        }
        return new Selection(Face.FRONT,x,left,right);
    }
    /** A wall is selected from the locally paid/physical deck, not the
     * historic Tower Core X. This works for a new wing or a skybridge on F1+
     * even when the closest support lies on the opposite side of the Core.
     * A marker at Z1/Z15 always refers to an X-divider; the footprint is the
     * same when the glazing is finished, pending or not installed yet. */
    public static Selection tabletSide(Tower t,int floor,Pos marker,WorldView world){
        int x=marker.x(),z=marker.z()-t.frontZ();
        if(floor<0||floor>=t.maxFloors||x<=t.minX||x>=t.maxX
            ||z<1||z>15)return new Selection(Face.NONE,x,t.minX,t.maxX);
        boolean glassApproach=z==1||z==15;
        if(glassApproach){
            int[] floorDistance=nearestDeckDistances(t,floor,x,z,world);
            int left=floorDistance[0],right=floorDistance[1];
            // A boundary may be ordered from its INNER supported cell. The
            // evidence on the opposite side is authoritative; no core-center
            // heuristic and no implicit corridor purchase are involved.
            if(x==t.minX+1&&!sideComplete(t,floor,t.minX,world)
                &&(right<left||left==Integer.MAX_VALUE&&right==Integer.MAX_VALUE))
                return new Selection(Face.LEFT,t.minX,t.minX,t.maxX);
            if(x==t.maxX-1&&!sideComplete(t,floor,t.maxX,world)
                &&(left<right||left==Integer.MAX_VALUE&&right==Integer.MAX_VALUE))
                return new Selection(Face.RIGHT,t.maxX,t.minX,t.maxX);
            // All other facade-adjacent markers draw an INTERIOR partition at
            // their own X. Side orientation conveys which deck owns the wall;
            // the target X remains independent of which glass facade exists.
            return new Selection(left<=right?Face.RIGHT:Face.LEFT,x,t.minX,t.maxX);
        }
        // At the actual boundary approach row the unbuilt plot end remains
        // selectable even with no existing wall. Mid-corridor remains free
        // for transport rather than defaulting to core-centered guesses.
        if(x==t.minX+1&&!sideComplete(t,floor,t.minX,world))
            return new Selection(Face.LEFT,t.minX,t.minX,t.maxX);
        if(x==t.maxX-1&&!sideComplete(t,floor,t.maxX,world))
            return new Selection(Face.RIGHT,t.maxX,t.minX,t.maxX);
        // Away from a facade, only a neighbouring EXISTING full divider may
        // act as a side-wall target. Do not suppress transit across the hall.
        if(sideComplete(t,floor,x-1,world))
            return new Selection(Face.LEFT,x-1,t.minX,t.maxX);
        if(sideComplete(t,floor,x+1,world))
            return new Selection(Face.RIGHT,x+1,t.minX,t.maxX);
        return new Selection(Face.NONE,x,t.minX,t.maxX);
    }
    /** Nearest actually materialized or paid deck segments, measured on the
     * two room/corridor access rows. Missing sides receive MAX_VALUE. */
    static int[] nearestDeckDistances(Tower t,int floor,int markerX,int markerDepth,WorldView world){
        int base=Geometry.floorY(t.core.y(),floor);
        int candidateZ=markerDepth==1?1:Geometry.CORRIDOR_START_Z;
        int[] distance={Integer.MAX_VALUE,Integer.MAX_VALUE};
        for(int dx=1;dx<=t.maxX-t.minX;dx++){
            for(int side=0;side<2;side++){
                if(distance[side]!=Integer.MAX_VALUE)continue;
                int x=side==0?markerX-dx:markerX+dx;
                if(x<t.minX||x>t.maxX)continue;
                for(int dz:new int[]{candidateZ,Geometry.CORRIDOR_START_Z,Geometry.CORRIDOR_END_Z}){
                    if(world.read(new Pos(x,base,t.frontZ()+dz))==Material.FLOOR){
                        distance[side]=dx;break;
                    }
                }
            }
            if(distance[0]!=Integer.MAX_VALUE&&distance[1]!=Integer.MAX_VALUE)break;
        }
        return distance;
    }
    /** Glass can only be commissioned for a physically (or PAID pending)
     * enclosed X span: BOTH three-high end walls must exist. Otherwise the
     * blueprint would terminate as an unsupported pane near a land border. */
    public static boolean facadeHasEnds(Tower t,int floor,Selection facade,WorldView paidAndBuilt){
        return (facade.face()==Face.FRONT||facade.face()==Face.REAR)
            &&facade.leftX()<facade.rightX()&&facade.leftX()>=t.minX
            &&facade.rightX()<=t.maxX
            &&sideComplete(t,floor,facade.leftX(),paidAndBuilt)
            &&sideComplete(t,floor,facade.rightX(),paidAndBuilt);
    }
    public static Selection tabletFacade(Tower t,int floor,Pos marker,WorldView world){
        if(floor<0||floor>=t.maxFloors||marker.x()<t.minX||marker.x()>t.maxX)
            return new Selection(Face.NONE,marker.x(),t.minX,t.maxX);
        Face face=marker.z()==t.frontZ()+1?Face.FRONT:
            marker.z()==t.frontZ()+15?Face.REAR:Face.NONE;
        if(face==Face.NONE)return new Selection(Face.NONE,marker.x(),t.minX,t.maxX);
        Selection span=section(t,floor,marker.x(),world);
        return new Selection(face,marker.x(),span.leftX(),span.rightX());
    }
    public static Map<Pos,Material> wall(Tower t,int floor,Selection s){
        LinkedHashMap<Pos,Material> out=new LinkedHashMap<>();
        if(s.face()==Face.NONE)return out;
        int base=t.core.y()+floor*Geometry.FLOOR_PITCH, z=t.frontZ();
        if(s.side()){
            if(s.wallX()<t.minX||s.wallX()>t.maxX)return out;
            for(int y=base+1;y<=base+3;y++)for(int dz=1;dz<=15;dz++)
                out.put(new Pos(s.wallX(),y,z+dz),Material.WALL);
        }else{
            int faceZ=s.face()==Face.FRONT?z:z+16;
            for(int x=s.leftX();x<=s.rightX();x++)for(int y=base+1;y<=base+3;y++){
                // Lobby has a three-wide door arch on EACH glass facade.
                if(floor==0&&Math.abs(x-t.core.x())<=1)continue;
                Pos p=new Pos(x,y,faceZ);
                out.put(p,LobbyEntrance.frame(t,p)==Material.ENTRANCE_POST?Material.ENTRANCE_POST:Material.GLASS);
            }
        }
        return out;
    }
    /** A purchased wall carries only the narrow floor strip directly under
     * its own bottom row. It must not create the rest of an unfinished floor.
     * Correct existing floor blocks are simply reused by the purchase engine.
     * For the lobby entrances no wall is present, so no extra footing is built.
     */
    public static Map<Pos,Material> wallWithFooting(Tower t,int floor,Selection selection){
        LinkedHashMap<Pos,Material> result=new LinkedHashMap<>();
        Map<Pos,Material> wallCells=wall(t,floor,selection);
        int base=t.core.y()+floor*Geometry.FLOOR_PITCH;
        for(var cell:wallCells.entrySet()){
            Pos at=cell.getKey();
            if(at.y()==base+1)
                result.put(new Pos(at.x(),base,at.z()),Material.FLOOR);
        }
        result.putAll(wallCells);
        return result;
    }
    /** Upper walls must stand on the REAL or already PAID roof of the floor
     * directly below, along their entire bottom footprint. A lone tile or
     * the distant roof under the Tower Core does not make a floating side
     * facade valid. An upper floor itself need not be built first. */
    public static boolean supportedByLowerRoof(Tower t,int floor,Selection face,WorldView view){
        if(face.face()==Face.NONE)return false;
        if(floor<=0)return true;
        int base=Geometry.floorY(t.core.y(),floor);
        Map<Pos,Material> wall=wall(t,floor,face);
        if(wall.isEmpty())return false;
        for(Pos part:wall.keySet())if(part.y()==base+1){
            Material support=view.read(new Pos(part.x(),base,part.z()));
            if(support!=Material.CEILING&&support!=Material.ENTRANCE_BEAM
                &&support!=Material.FLOOR)return false;
        }
        return true;
    }
    /** A wall order owns its OWN footing, never an invented corridor across
     * the tower. Construction navigation may step up/down a sound block, but
     * it may not create new floors that were never requested and paid for.
     * Continue to leave genuine two-sided interior corridor passages open. */
    public static Map<Pos,Material> wallWithAccessWalkway(Tower t,int floor,Selection s,WorldView view){
        LinkedHashMap<Pos,Material> result=new LinkedHashMap<>(wallWithFooting(t,floor,s));
        // The roof of F(n-1) occupies exactly the footing level of F(n).
        // NEVER replace a paid/final quartz roof with smooth-stone footing.
        if(floor>0){
            int base=Geometry.floorY(t.core.y(),floor);
            result.entrySet().removeIf(e->e.getKey().y()==base
                &&(view.read(e.getKey())==Material.CEILING
                    ||view.read(e.getKey())==Material.ENTRANCE_BEAM
                    ||view.read(e.getKey())==Material.FLOOR));
        }
        if(s.side()&&corridorPassage(t,floor,s.wallX(),view)){
            int base=Geometry.floorY(t.core.y(),floor);
            for(int dz=Geometry.CORRIDOR_START_Z;dz<=Geometry.CORRIDOR_END_Z;dz++)
                for(int dy=1;dy<=2;dy++)
                    result.remove(new Pos(s.wallX(),base+dy,t.frontZ()+dz));
        }
        return result;
    }
    /** Only a full two-row walkable corridor on BOTH sides of an X-divider
     * can authorize a door; one decorative tile cannot create an opening. */
    public static boolean corridorPassage(Tower t,int floor,int x,WorldView view){
        if(x<=t.minX||x>=t.maxX)return false;
        int base=Geometry.floorY(t.core.y(),floor);
        for(int dz=Geometry.CORRIDOR_START_Z;dz<=Geometry.CORRIDOR_END_Z;dz++){
            int z=t.frontZ()+dz;
            if(view.read(new Pos(x-1,base,z))!=Material.FLOOR
                ||view.read(new Pos(x+1,base,z))!=Material.FLOOR)return false;
            for(int dy=1;dy<=2;dy++)
                if(LiftRoomContext.reservedLiftOpening(t,new Pos(x,base+dy,z)))return false;
        }
        return true;
    }
    public static Map<Pos,Material> deck(Tower t,int floor,Selection s,boolean ceiling){
        LinkedHashMap<Pos,Material> out=new LinkedHashMap<>();
        if(s.face()==Face.NONE||s.leftX()>s.rightX())return out;
        int y=t.core.y()+floor*Geometry.FLOOR_PITCH+(ceiling?4:0);
        for(int x=s.leftX();x<=s.rightX();x++)for(int dz=0;dz<17;dz++){
            int z=t.frontZ()+dz;
            if(LiftConstruction.connectedHatch(t,new Pos(x,y,z))
                ||LiftRoomContext.reservedLiftOpening(t,new Pos(x,y,z)))continue;
            if(!ceiling&&floor==0&&x==t.core.x()&&z==t.core.z())continue;
            Pos p=new Pos(x,y,z);
            // The reception's central sea lantern is a deliberately owned
            // roof fixture (Y+4). Its light must not be treated as an
            // obstructing player block or overwritten with plain quartz.
            if(ceiling&&floor==0&&t.receptionStyle>=3
                &&p.equals(t.core.plus(0,4,0)))continue;
            out.put(p,ceiling?(LobbyEntrance.frame(t,p)==Material.ENTRANCE_BEAM?Material.ENTRANCE_BEAM:Material.CEILING):Material.FLOOR);
        }
        return out;
    }
    public static boolean complete(Map<Pos,Material> blocks,WorldView world){
        return !blocks.isEmpty()&&blocks.entrySet().stream().allMatch(e->world.read(e.getKey())==e.getValue());
    }
    public static boolean sideComplete(Tower t,int floor,int x,WorldView world){
        if(x<t.minX||x>t.maxX)return false;
        int base=t.core.y()+floor*Geometry.FLOOR_PITCH;
        boolean doorway=corridorPassage(t,floor,x,world);
        for(int dy=1;dy<=3;dy++)for(int dz=1;dz<=15;dz++){
            Material actual=world.read(new Pos(x,base+dy,t.frontZ()+dz));
            if(doorway&&dy<=2&&dz>=Geometry.CORRIDOR_START_Z
                &&dz<=Geometry.CORRIDOR_END_Z&&actual==Material.AIR)continue;
            if(actual!=Material.WALL)return false;
        }
        return true;
    }
    public static boolean enclosed(Tower t,int floor,Selection s,WorldView world){
        if(s.leftX()>=s.rightX()||!sideComplete(t,floor,s.leftX(),world)
            ||!sideComplete(t,floor,s.rightX(),world))return false;
        var front=wall(t,floor,new Selection(Face.FRONT,0,s.leftX(),s.rightX()));
        var rear=wall(t,floor,new Selection(Face.REAR,0,s.leftX(),s.rightX()));
        return complete(front,world)&&complete(rear,world);
    }
}
