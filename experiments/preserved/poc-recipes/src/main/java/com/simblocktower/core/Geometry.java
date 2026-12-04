package com.simblocktower.core;

import java.util.*;

/** Coordinates are integer block positions. X is tower length; Z is front->rear. */
public final class Geometry {
    private Geometry() {}
    public static final int DEPTH = 17;
    public static final int FLOOR_PITCH = 5;
    public static final int FREE_HEIGHT = 3;
    public static final int FRONT_Z = 0;
    public static final int ROOM_BACK_Z = 13;
    public static final int CORRIDOR_START_Z = 14;
    public static final int CORRIDOR_END_Z = 15;
    public static final int REAR_WALL_Z = 16;
    public static final int MAX_FLOORS = 100;
    /** The first underground landing is playable without a purchased basement shell.
     * More underground levels require a separate basement construction model. */
    public static final int MIN_BASEMENT_FLOOR = -1;
    public record Pos(int x, int y, int z) implements Comparable<Pos> {
        public Pos plus(int dx, int dy, int dz) { return new Pos(x+dx,y+dy,z+dz); }
        public int compareTo(Pos b) {
            int a = Integer.compare(y,b.y); if (a!=0) return a;
            a=Integer.compare(z,b.z);return a!=0?a:Integer.compare(x,b.x);
        }
    }
    public record Box(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        public Box {
            if (minX>maxX || minY>maxY || minZ>maxZ) throw new IllegalArgumentException("inverted box");
        }
        public boolean contains(Pos p) {return p.x>=minX&&p.x<=maxX&&p.y>=minY&&p.y<=maxY&&p.z>=minZ&&p.z<=maxZ;}
        public boolean intersects(Box b) {return minX<=b.maxX&&maxX>=b.minX&&minY<=b.maxY&&maxY>=b.minY&&minZ<=b.maxZ&&maxZ>=b.minZ;}
    }
    /** The undeployed core sits in air ON TOP of the grass/stone surface. The
     * lobby floor REPLACES that surface block, not the dirt immediately below.
     * For a grass block at Y=63, core at 64 -> lobby floor at 63: both top faces Y=64.
     */
    public static int lobbyYFromPlacedCore(int placedCoreY){
        return Math.subtractExact(placedCoreY,1);
    }
    public static int floorAt(int baseY, int y) {return Math.floorDiv(y-baseY,FLOOR_PITCH);}
    public static int floorY(int baseY,int floor) {if(floor<MIN_BASEMENT_FLOOR||floor>=MAX_FLOORS)throw new IllegalArgumentException("floor");return Math.addExact(baseY,Math.multiplyExact(floor,FLOOR_PITCH));}
    public static boolean fitsWorld(int baseY,int minBuildHeight,int maxBuildHeightExclusive) {
        return baseY>=minBuildHeight&&((long)baseY+MAX_FLOORS*FLOOR_PITCH)<=(long)maxBuildHeightExclusive;
    }
}
