package com.simblocktower.core;

import java.util.*;

/** One strictly physical server-thread transaction per one-block cabin step.
 * Minecraft adapter will translate these cells to BlockPos / BlockState, and
 * hold the same rollback contract. Does NOT teleport between floors. */
public final class FleetBlockTransaction {
    private FleetBlockTransaction() {}
    public enum Material { AIR, FLOOR, ROOF, GLASS, FOREIGN }
    public record Pos(int x,int y,int z){}
    public record Point(double x,double y,double z){}
    public interface World {
        Material read(Pos pos);
        boolean safe(Pos pos); // chunk loaded, no block entity, no fluid
        void write(Pos pos,Material material); // may throw
        Point person(UUID id); // null if not a registered person in this car
        /** Check swept 3D volume for strangers who are NOT authorized riders. */
        boolean sweepClear(ThreeLaneLiftTraffic.Pose from,
            ThreeLaneLiftTraffic.Pose to,Set<UUID> riderManifest);
        void position(UUID id,Point point); // may throw
    }
    public record Result(boolean moved,String issue){
        public boolean critical(){return issue.startsWith("CRITICAL:");}
        public static Result success(){return new Result(true,"");}
        public static Result failure(String issue){return new Result(false,issue);}
    }
    public static Map<Pos,Material> envelope(LiftCabinProfile profile,int startX,int startZ,
                                               ThreeLaneLiftTraffic.Pose pose){
        LinkedHashMap<Pos,Material> result=new LinkedHashMap<>();
        for(var e:PhysicalCabinEnvelope.shape(profile,pose.zOffset()).entrySet()){
            var c=e.getKey();
            result.put(new Pos(startX+c.dx(),pose.deckY()+c.dy(),startZ+pose.zOffset()+c.dz()),
                switch(e.getValue()){
                    case FLOOR->Material.FLOOR;case ROOF->Material.ROOF;case GLASS->Material.GLASS;
                });
        }
        return Collections.unmodifiableMap(result);
    }
    /** World.read must be side-effect free, and World.write/position must be
     * reversible for the supported block and entity types. No arbitrary
     * containers, tile entities, or foreign blocks are written or removed. */
    public static Result move(World world,LiftCabinProfile profile,int x,int z,
                        ThreeLaneLiftTraffic.Pose from,ThreeLaneLiftTraffic.Pose to,
                        Set<UUID> riders){
        Objects.requireNonNull(world);Objects.requireNonNull(profile);
        if(Math.abs((long)from.deckY()-to.deckY())+Math.abs((long)from.zOffset()-to.zOffset())!=1)
            return Result.failure("only one block per transaction");
        if(!world.sweepClear(from,to,riders))
            return Result.failure("unregistered person in cabin movement path");
        Map<Pos,Material> old=envelope(profile,x,z,from),future=envelope(profile,x,z,to);
        LinkedHashMap<Pos,Material> rollback=new LinkedHashMap<>();
        LinkedHashMap<UUID,Point> riderRollback=new LinkedHashMap<>();
        for(var e:old.entrySet()){
            Pos p=e.getKey();
            if(!world.safe(p)||world.read(p)!=e.getValue())
                return Result.failure("missing owned cabin cell "+p);
            rollback.put(p,e.getValue());
        }
        for(var e:future.entrySet()){
            Pos p=e.getKey();
            if(!world.safe(p))return Result.failure("protected cell "+p);
            Material present=world.read(p);
            if(!old.containsKey(p)&&present!=Material.AIR)
                return Result.failure("foreign world block "+p);
            rollback.putIfAbsent(p,present);
        }
        // Check the whole cabin, including AIR that is not part of the
        // moving block map. An obstruction in standing space is just as
        // dangerous as an obstruction at the roof's next coordinate.
        for(var pose:List.of(from,to))for(int dx=0;dx<profile.movingFloorWidth();dx++)
            for(int dy=1;dy<profile.height()-1;dy++)for(int dz=0;dz<profile.depth();dz++){
                Pos p=new Pos(x+dx,pose.deckY()+dy,z+pose.zOffset()+dz);
                if(!world.safe(p))return Result.failure("protected interior cell "+p);
                Material expected=old.getOrDefault(p,Material.AIR);
                if(world.read(p)!=expected)return Result.failure("blocked passenger volume "+p);
                rollback.putIfAbsent(p,expected);
            }
        for(UUID id:riders){
            Point at=world.person(id);
            if(at==null)return Result.failure("rider missing "+id);
            // Must already be physically standing INSIDE this moving deck;
            // no passenger is collected from a distant floor by this method.
            int inset=profile.standingStartX(),zInset=profile.standingStartZ();
            if(!Double.isFinite(at.x())||!Double.isFinite(at.y())||!Double.isFinite(at.z())
                ||at.x()<x+inset+.3||at.x()>x+inset+profile.standingWidth()-.3
                ||Math.abs(at.y()-(from.deckY()+1.0))>.1
                ||at.z()<z+from.zOffset()+zInset+.3||at.z()>z+from.zOffset()+zInset+profile.standingDepth()-.3)
                return Result.failure("rider not physically in cabin "+id);
            riderRollback.put(id,at);
        }
        try{
            // A cell may exchange ROOF to GLASS during vertical motion.
            for(Pos p:old.keySet())if(!future.containsKey(p))world.write(p,Material.AIR);
            for(var e:future.entrySet())if(old.get(e.getKey())!=e.getValue())world.write(e.getKey(),e.getValue());
            int dy=to.deckY()-from.deckY(),dz=to.zOffset()-from.zOffset();
            for(var e:riderRollback.entrySet()){
                Point at=e.getValue();
                world.position(e.getKey(),new Point(at.x(),at.y()+dy,at.z()+dz));
            }
            // Some world adapters report failure by doing nothing, not by
            // throwing. Read back every affected cell and rider before commit.
            for(Pos p:rollback.keySet())if(world.read(p)!=future.getOrDefault(p,Material.AIR))
                throw new IllegalStateException("block readback mismatch at "+p);
            for(var e:riderRollback.entrySet()){
                Point at=e.getValue();
                if(!new Point(at.x(),at.y()+dy,at.z()+dz).equals(world.person(e.getKey())))
                    throw new IllegalStateException("rider readback mismatch "+e.getKey());
            }
            return Result.success();
        }catch(RuntimeException failure){
            // Reverse the entire transaction, not just the last written cell.
            boolean restored=true;
            for(var e:rollback.entrySet())try{world.write(e.getKey(),e.getValue());}
                catch(RuntimeException ignored){restored=false;}
            for(var e:riderRollback.entrySet())try{world.position(e.getKey(),e.getValue());}
                catch(RuntimeException ignored){restored=false;}
            for(var e:rollback.entrySet())try{if(world.read(e.getKey())!=e.getValue())restored=false;}
                catch(RuntimeException ignored){restored=false;}
            for(var e:riderRollback.entrySet())try{if(!e.getValue().equals(world.person(e.getKey())))restored=false;}
                catch(RuntimeException ignored){restored=false;}
            return Result.failure((restored?"one-block transaction rolled back: ":
                "CRITICAL: incomplete rollback; halt whole shaft: ")+failure.getMessage());
        }
    }
}
