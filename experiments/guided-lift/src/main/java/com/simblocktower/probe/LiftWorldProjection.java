package com.simblocktower.probe;

import com.simblocktower.core.LiftKernel;
import com.simblocktower.core.ShaftPlan;
import com.simblocktower.core.ShaftGroundOpening;
import com.simblocktower.core.ShaftTrafficGate;
import com.simblocktower.core.DockHandoffCoordinator;
import com.simblocktower.core.CabinEntranceGeometry;
import com.simblocktower.core.StationLayout;
import com.simblocktower.core.CarrierPosePolicy;
import com.simblocktower.core.PlayerBoardingEnvelope;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Display;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import java.util.*;

/** Real, loaded-world projection of the headless kernel. All cabins share X,
 * move in the PoC's UP0 / DOWN4 / DOCK8 Z-bands and face one hallway.
 * A3 runtime remains a prototype: this is not a proof of chunk parity,
 * actual two-player transport, builder integration or Express capacity.
 */
final class LiftWorldProjection {
    static final int FLOORS=16,HEIGHT=ShaftPlan.FLOOR_PITCH;
    private static final int UP=ShaftPlan.UP_Z,DOWN=ShaftPlan.DOWN_Z,DOCK=ShaftPlan.DOCK_Z;
    private static final int ROOM=ShaftPlan.STANDARD_ROOM_WIDTH,DEPTH=ShaftPlan.CABIN_DEPTH;
    static final class OwnedVillager extends Villager {
        OwnedVillager(ServerLevel l){super(EntityTypes.VILLAGER,l);}
        @Override public boolean isPushable(){return false;}
    }
    /** Version-stable adapter for BlockDisplay state in NeoForge 26.3.
     * Vanilla's getBlockState/setBlockState are PRIVATE. The same
     * BlockState.CODEC is read by vanilla's protected NBT/ValueInput hook.
     * No reflection, access transformer or simulation/kernel dependency.
     */
    private static final class OwnedBlockDisplay extends Display.BlockDisplay {
        private BlockState renderedState = Blocks.AIR.defaultBlockState();

        OwnedBlockDisplay(ServerLevel level) {
            super(EntityTypes.BLOCK_DISPLAY, level);
        }

        BlockState renderedState() {
            return renderedState;
        }

        void setRenderedState(ServerLevel level, BlockState state) {
            if (state.equals(renderedState)) return;
            var problems = new ProblemReporter.Collector();
            var output = TagValueOutput.createWithContext(problems, level.registryAccess());
            output.store(TAG_BLOCK_STATE, BlockState.CODEC, state);
            var input = TagValueInput.create(problems, level.registryAccess(), output.buildResult());
            if (!input.read(TAG_BLOCK_STATE, BlockState.CODEC).filter(state::equals).isPresent()
                    || !problems.isEmpty()) {
                throw new IllegalStateException("BLOCK_DISPLAY_STATE_CODEC_ERROR:" + problems.getReport());
            }
            // This is vanilla's own supported persistence/data-sync path.
            // It updates only this display entity; never reads/writes traffic state.
            super.readAdditionalSaveData(input);
            if (!problems.isEmpty()) {
                throw new IllegalStateException("BLOCK_DISPLAY_STATE_READ_ERROR:" + problems.getReport());
            }
            renderedState = state;
        }
    }

    record StepResult(boolean complete,boolean safe,String detail) {}
    /** Static structure proof, independent from later traffic PASS. */
    record LayoutAudit(int stations,int clearCorridorCells,int floorsWithRooms,
                       int doorPairs, boolean pass, String firstFailure) {}
    record CleanupResult(int restored,int foreignEdits,int ourNpcsRemoved,int itemDropsBefore,int itemDropsAfter) {}
    private final ServerLevel level;
    private final BlockPos base;
    private final PlayerRideController playerControl;
    private final LinkedHashMap<BlockPos,BlockState> original=new LinkedHashMap<>();
    private final Map<BlockPos,BlockState> lastOwnedWrite=new HashMap<>();
    private final Map<Integer,Map<BlockPos,BlockState>> carShapes=new HashMap<>();
    // Cabin blocks inside the common shaft are NON-SOLID BlockDisplay entities;
    // the only real cabin blocks are the supported deck during docked boarding.
    private final Map<Integer,Map<BlockPos,OwnedBlockDisplay>> carVisuals=new HashMap<>();
    private final Map<Integer,Set<BlockPos>> physicalDeck=new HashMap<>();
    private final ShaftTrafficGate shaftGate=new ShaftTrafficGate();
    private final Map<Integer,Integer> carZOffset=new HashMap<>();
    private final Map<Integer,Integer> carFloor=new HashMap<>();
    private final Map<Integer,Integer> carBaseY=new HashMap<>();
    private final Set<Integer> retiredEmptyCars=new HashSet<>();
    private long demandRetirements,revivals,unauthorizedEjections;
    private final Set<UUID> displacedUnauthorized=new HashSet<>();
    private final Map<Integer,TravelProgress> travel=new HashMap<>();
    private final Map<Long,OwnedVillager> npc=new HashMap<>();
    private final Map<Long,UUID> identity=new HashMap<>();
    private final Map<Long,Float> health=new HashMap<>();
    private final Map<Integer,Integer> queueRank=new HashMap<>();
    private final Map<Long,Integer> actionAge=new HashMap<>();
    private final Map<Long,Long> bodyMoves=new HashMap<>();
    private long visualSteps,boarded,alighted,occupiedDeferrals,worldRefusals;
    private long queueBodySteps,queueMoveDenied,playerQueueBodySteps,playerQueueMoveDenied;
    private long boardMoveDenied,exitMoveDenied;
    private long playerVerticalRecoverySteps,playerVerticalRecoveryBlocked,playerVerticalDriftEvents;
    private String playerCarrierPoseDetail="";
    private long securePlayerBoardChecks;
    private final Set<String> seenPlayerDrifts=new HashSet<>();
    private final Set<Long> carrierArmedCloseActions=new HashSet<>();
    private final Set<Long> carrierAcknowledgedCloseActions=new HashSet<>();
    private long realCarrierDeckSteps,realCarrierDeckBlocks,carrierArmAcks;
    private long displayFrames,deckTransitions,physicalDockDeferrals;
    private long softCabinNpcOverlaps,foreignBodyWaits,stationDoorWaits;
    private int preparedShaftCells, naturalSurfaceCells;
    private String lastBlockReason="";
    private Boolean playerOriginalNoGravity;
    private boolean safe=true;
    private String fault="";
    private static final class TravelProgress {
        final long action;
        int stage; // 0 = shift to direction lane, 1 = vertical, 2 = done
        int height;
        TravelProgress(long action){this.action=action;}
    }
    LiftWorldProjection(ServerLevel level,BlockPos base,PlayerRideController playerControl){
        ShaftPlan.verify();this.level=level;this.base=base;
        this.playerControl=Objects.requireNonNull(playerControl);
    }
    int carX(int id){return base.getX();}
    int deck(int floor){return base.getY()+HEIGHT*floor;}
    int carZ(){return base.getZ();}
    int actualZ(int car){return carZOffset.getOrDefault(car,DOCK);}
    int physicalFloor(int car){return carFloor.getOrDefault(car,0);}
    // User-approved UX: one wall button DIRECTLY BESIDE the door (X0/Z13),
    // never at the outer facade or in the side queue's walking lane.
    BlockPos stationButton(int floor){return new BlockPos(base.getX()+StationLayout.CALL_BUTTON_X,deck(floor)+2,
        base.getZ()+StationLayout.CALL_BUTTON_Z);}
    BlockPos finishButton(){return new BlockPos(base.getX()+16,deck(0)+1,base.getZ()+15);}
    boolean isSafe(){return safe;}
    String fault(){return fault;}
    long physicalSteps(){return visualSteps;}
    long boarded(){return boarded;}
    long alighted(){return alighted;}
    long occupancyDeferrals(){return occupiedDeferrals;}
    long worldRefusals(){return worldRefusals;}
    long playerVerticalRecoverySteps(){return playerVerticalRecoverySteps;}
    long playerVerticalRecoveryBlocked(){return playerVerticalRecoveryBlocked;}
    long playerVerticalDriftEvents(){return playerVerticalDriftEvents;}
    long realCarrierDeckSteps(){return realCarrierDeckSteps;}
    long realCarrierDeckBlocks(){return realCarrierDeckBlocks;}
    long carrierArmAcks(){return carrierArmAcks;}
    String playerCarrierPoseDetail(){return playerCarrierPoseDetail;}
    long securePlayerBoardChecks(){return securePlayerBoardChecks;}
    long boardMoveDenied(){return boardMoveDenied;}
    long exitMoveDenied(){return exitMoveDenied;}
    long queueBodySteps(){return queueBodySteps;}
    long queueMoveDenied(){return queueMoveDenied;}
    long playerQueueBodySteps(){return playerQueueBodySteps;}
    long playerQueueMoveDenied(){return playerQueueMoveDenied;}
    long demandRetirements(){return demandRetirements;}
    long revivals(){return revivals;}
    long unauthorizedEjections(){return unauthorizedEjections;}
    long renderedFrames(){return displayFrames;}
    long deckTransitions(){return deckTransitions;}
    long physicalDockDeferrals(){return physicalDockDeferrals;}
    int preparedShaftCells(){return preparedShaftCells;}
    int naturalSurfaceCells(){return naturalSurfaceCells;}
    long softCabinNpcOverlaps(){return softCabinNpcOverlaps;}
    long foreignBodyWaits(){return foreignBodyWaits;}
    String lastBlockReason(){return lastBlockReason;}
    int activeDisplays(){return carVisuals.values().stream().mapToInt(Map::size).sum();}
    String positionSummary(){return carFloor+"/Y"+carBaseY+"/Z"+carZOffset+"/retired="+retiredEmptyCars+"/leases="+shaftGate.status();}
    boolean isProtectedCabinDeck(BlockPos pos){
        if(pos==null)return false;
        for(Set<BlockPos> owned:physicalDeck.values())if(owned.contains(pos))return true;
        return false;
    }
    boolean ownedStationButton(BlockPos p,int floor){
        if(!p.equals(stationButton(floor)))return false;
        BlockState expected=lastOwnedWrite.get(p);
        return expected!=null&&expected.is(Blocks.STONE_BUTTON)&&level.getBlockState(p).equals(expected);
    }
    boolean isStationButton(BlockPos p){for(int f=0;f<FLOORS;f++)if(ownedStationButton(p,f))return true;return false;}
    boolean isQueueCancelArea(ServerPlayer player,LiftKernel.PersonView ticket){
        if(player==null||ticket==null)return false;
        int floor=ticket.origin();
        return Math.abs(player.getY()-(deck(floor)+1))<.7&&
            player.getX()>base.getX()+1.1&&player.getX()<base.getX()+17&&
            player.getZ()>base.getZ()+13.6&&player.getZ()<base.getZ()+16.1;
    }
    boolean playerInCabin(ServerPlayer p){
        if(p==null)return false;
        for(int car:carShapes.keySet())if(inside(p,car))return true;
        return false;
    }
    boolean playerAboveTemporaryFloor(ServerPlayer p){
        if(p==null)return false;
        return p.getY()>deck(0)+2.5 &&
            p.getX()>base.getX()+StationLayout.PUBLIC_MIN_X-1 &&
            p.getX()<base.getX()+StationLayout.PUBLIC_MAX_X+2 &&
            p.getZ()>base.getZ()-1 && p.getZ()<base.getZ()+24;
    }
    private boolean put(BlockPos p,BlockState value){return put(p,value,3);}
    private boolean put(BlockPos p,BlockState value,int flags){
        if(!safe)return false;
        if(!level.hasChunkAt(p)){safe=false;fault="CHUNK_NOT_LOADED:"+p;return false;}
        BlockState old=level.getBlockState(p);
        if(!original.containsKey(p)){
            if(!old.isAir()&&!old.is(Blocks.GRASS_BLOCK)&&!old.is(Blocks.DIRT)&&!old.is(Blocks.BEDROCK)){
                safe=false;fault="FOREIGN_BLOCK_REFUSAL:"+p+":"+old.getBlock();return false;
            }
            original.put(p,old);
        }else if(lastOwnedWrite.containsKey(p)&&!lastOwnedWrite.get(p).equals(old)){
            safe=false;fault="FOREIGN_EDIT:"+p+":"+old.getBlock();worldRefusals++;return false;
        }
        if(old.equals(value)){lastOwnedWrite.put(p,value);return true;}
        if(!level.setBlock(p,value,flags)||!level.getBlockState(p).equals(value)){
            safe=false;fault="WORLD_WRITE_UNCONFIRMED:"+p;return false;
        }
        lastOwnedWrite.put(p,value);return true;
    }
    private BlockState doorState(int side,boolean upper){
        return StationFixtureBuilder.stationDoor(side,upper);
    }
    private boolean setStationDoor(int floor,boolean open){
        for(int side=1;side<=2;side++)for(int dy=1;dy<=2;dy++){
            BlockPos p=new BlockPos(base.getX()+side,deck(floor)+dy,base.getZ()+ShaftPlan.HALL_DOOR_Z);
            BlockState current=level.getBlockState(p),owned=lastOwnedWrite.get(p);
            if(owned==null||!owned.equals(current) ||
               !(current.isAir()||current.is(Blocks.IRON_DOOR))){
                safe=false;fault="STATION_DOOR_DAMAGED:"+p;return false;
            }
        }
        for(int side=1;side<=2;side++)for(int dy=1;dy<=2;dy++){
            BlockPos p=new BlockPos(base.getX()+side,deck(floor)+dy,base.getZ()+ShaftPlan.HALL_DOOR_Z);
            BlockState desired=open?Blocks.AIR.defaultBlockState():doorState(side,dy==2);
            // PoC LiftIronDoorActuator: paired halves, client updates only,
            // suppress intermediate neighbor survival recalculation (2|16).
            if(!put(p,desired,2|16))return false;
        }
        return true;
    }
    /** v75.1 real-world regression: F0's deck level is also the natural
     * Superflat surface. First free the INNER 2x12 shaft footprint so the
     * initial docked deck and later lane transfers do not collide with dirt.
     * Preflight EVERY cell before mutating ANY; refuse player builds, walls,
     * bedrock or foreign edits. Every actual write uses the existing world
     * ownership/revision journal and is restored on fixture cleanup.
     */
    private boolean prepareFloorZeroShaftGround(){
        var footprint=ShaftGroundOpening.cells();
        for(var cell:footprint){
            BlockPos p=new BlockPos(base.getX()+cell.xOffset(),deck(0),base.getZ()+cell.zOffset());
            if(!level.hasChunkAt(p)){
                safe=false;fault="SHAFT_GROUND_CHUNK_UNLOADED:"+p;return false;
            }
            BlockState state=level.getBlockState(p);
            boolean tracked=original.containsKey(p);
            boolean revisionMatches=tracked && lastOwnedWrite.containsKey(p)
                && state.equals(lastOwnedWrite.get(p));
            boolean topsoil=state.is(Blocks.GRASS_BLOCK)||state.is(Blocks.DIRT);
            if(!ShaftGroundOpening.mayPrepare(tracked,revisionMatches,state.isAir(),topsoil)){
                safe=false;fault="SHAFT_GROUND_FOREIGN_BLOCK:"+p+":"+state.getBlock();
                worldRefusals++;return false;
            }
        }
        for(var cell:footprint){
            BlockPos p=new BlockPos(base.getX()+cell.xOffset(),deck(0),base.getZ()+cell.zOffset());
            BlockState before=level.getBlockState(p);
            if(!put(p,Blocks.AIR.defaultBlockState()))return false;
            if(!before.isAir())naturalSurfaceCells++;
            preparedShaftCells++;
        }
        return true;
    }
    void createFixture(int[] initialFloors){
        // No cabin may start over F0 terrain that the journal has not cleared.
        if(!prepareFloorZeroShaftGround())return;
        // The geometry is a standalone presentation fixture. Traffic logic
        // cannot edit its window/door/button positions.
        if(!StationFixtureBuilder.build(base,FLOORS,this::put))return;
        for(int car=0;car<initialFloors.length;car++){
            int f=initialFloors[car];
            if(!shaftGate.tryDock(f,car)){safe=false;fault="DUPLICATE_INITIAL_DOCK:"+f;return;}
            var initial=shape(f,DOCK,false);
            if(!renderShape(car,initial)||!setPhysicalDeck(car,f,true))return;
            carShapes.put(car,initial);carZOffset.put(car,DOCK);carFloor.put(car,f);
            carBaseY.put(car,deck(f));
        }
    }
    LayoutAudit auditLayout(){
        int stations=0,clear=0,rooms=0,doors=0;
        String first="";
        for(int f=0;f<FLOORS;f++){
            int y=deck(f);
            if(ownedStationButton(stationButton(f),f))stations++;
            else if(first.isEmpty())first="BUTTON_NOT_MOUNTED_BESIDE_DOOR_F"+f;
            boolean pair=true;
            for(int x=1;x<=2;x++)for(int dy=1;dy<=2;dy++)
                if(!level.getBlockState(new BlockPos(base.getX()+x,y+dy,base.getZ()+12)).is(Blocks.IRON_DOOR))pair=false;
            if(pair)doors++;else if(first.isEmpty())first="DOOR_PAIR_MISSING_F"+f;
            boolean roomFloor=true;
            for(int z=17;z<=21;z++)
                if(!level.getBlockState(new BlockPos(base.getX()+3,y,base.getZ()+z)).is(Blocks.SMOOTH_STONE))roomFloor=false;
            if(roomFloor)rooms++;else if(first.isEmpty())first="ROOM_FLOOR_MISSING_F"+f;
            // PoC fixed wall contract: STONE shaft sides and mainly STONE
            // room partitions, not floor-to-ceiling glass. Windows limited
            // to dedicated outer facade openings, never the entire room wall.
            for(int z:new int[]{0,4,8,11})for(int x:new int[]{0,ROOM-1}){
                BlockPos p=new BlockPos(base.getX()+x,y+2,base.getZ()+z);
                if(!level.getBlockState(p).is(Blocks.POLISHED_ANDESITE)&&first.isEmpty())
                    first="SHAFT_FIXED_STONE_WALL_MISSING_F"+f+"_X"+x+"_Z"+z;
            }
            for(int x:new int[]{-1,3,6,11}){
                BlockPos p=new BlockPos(base.getX()+x,y+2,base.getZ()+16);
                if(!level.getBlockState(p).is(Blocks.POLISHED_ANDESITE)&&first.isEmpty())
                    first="ROOM_FRONT_NOT_STONE_F"+f+"_X"+x;
            }
            // Critical: no invisible collision in all 3 public lanes around
            // door and initial queue. No visual PASS is inferred from this.
            for(int x=1;x<=4;x++)for(int z=13;z<=15;z++){
                if(!level.getBlockState(new BlockPos(base.getX()+x,y,base.getZ()+z)).is(Blocks.SMOOTH_STONE)){
                    if(first.isEmpty())first="CORRIDOR_FLOOR_MISSING_F"+f+"_X"+x+"_Z"+z;
                }
                for(int dy=1;dy<=2;dy++){
                    BlockPos p=new BlockPos(base.getX()+x,y+dy,base.getZ()+z);
                    if(level.getBlockState(p).isAir())clear++;
                    else if(first.isEmpty())first="OBSTRUCTED_CORRIDOR_F"+f+"_X"+x+"_Z"+z;
                }
            }
        }
        return new LayoutAudit(stations,clear,rooms,doors,
            stations==FLOORS&&doors==FLOORS&&rooms==FLOORS&&clear==FLOORS*4*3*2&&first.isEmpty(),first);
    }
    private Map<BlockPos,BlockState> shape(int floor,int zOffset,boolean doorsOpen){
        var result=new LinkedHashMap<BlockPos,BlockState>();int y=deck(floor);
        for(int x=1;x<=2;x++)for(int dz=0;dz<DEPTH;dz++){
            result.put(new BlockPos(base.getX()+x,y,base.getZ()+zOffset+dz),PoCLiftAppearance.cabinFloor());
            result.put(new BlockPos(base.getX()+x,y+4,base.getZ()+zOffset+dz),PoCLiftAppearance.roof());
        }
        for(int x=1;x<=2;x++)for(int dy=1;dy<=3;dy++){
            result.put(new BlockPos(base.getX()+x,y+dy,base.getZ()+zOffset),PoCLiftAppearance.cabinEnd());
            if(!doorsOpen)result.put(new BlockPos(base.getX()+x,y+dy,base.getZ()+zOffset+3),PoCLiftAppearance.cabinEnd());
        }
        return result;
    }
    /** Render a moving cabin without any solid block in the world shaft.
     * Every Display entity is owned by exactly one CarId and cleaned explicitly.
     * No Domain/dispatcher logic can be inferred from its position.
     */
    private boolean renderShape(int car,Map<BlockPos,BlockState> desired){
        Map<BlockPos,OwnedBlockDisplay> before=carVisuals.getOrDefault(car,Map.of());
        var target=new LinkedHashMap<BlockPos,OwnedBlockDisplay>();
        for(var e:desired.entrySet()){
            OwnedBlockDisplay visual=before.get(e.getKey());
            if(visual==null){
                visual=new OwnedBlockDisplay(level);
                visual.setRenderedState(level,e.getValue());
                visual.setPos(e.getKey().getX(),e.getKey().getY(),e.getKey().getZ());
                visual.addTag("sbt-v71-cabin-"+car);
                if(!level.addFreshEntity(visual)){
                    safe=false;fault="CABIN_DISPLAY_SPAWN_FAILED:"+car+":"+e.getKey();return false;
                }
            }else if(!e.getValue().equals(visual.renderedState()))visual.setRenderedState(level,e.getValue());
            target.put(e.getKey(),visual);
        }
        for(var e:before.entrySet())if(!target.containsKey(e.getKey()))e.getValue().discard();
        carVisuals.put(car,target);updateFloorVisualVisibility(car);displayFrames++;return true;
    }
    private boolean shiftDisplays(int car,int dy,int dz){
        Map<BlockPos,OwnedBlockDisplay> old=carVisuals.get(car);
        if(old==null){safe=false;fault="MISSING_VISUALS_FOR_SHIFT:"+car;return false;}
        Map<BlockPos,OwnedBlockDisplay> shifted=new LinkedHashMap<>();
        for(var e:old.entrySet()){
            BlockPos newPos=e.getKey().offset(0,dy,dz);
            OwnedBlockDisplay visual=e.getValue();
            if(!visual.isAlive()){safe=false;fault="CABIN_VISUAL_LOST:"+car;return false;}
            visual.setPos(newPos.getX(),newPos.getY(),newPos.getZ());
            shifted.put(newPos,visual);
        }
        carVisuals.put(car,shifted);updateFloorVisualVisibility(car);displayFrames++;return true;
    }
    private void updateFloorVisualVisibility(int car){
        Set<BlockPos> solid=physicalDeck.getOrDefault(car,Set.of());
        for(var e:carVisuals.getOrDefault(car,Map.of()).entrySet()){
            OwnedBlockDisplay visual=e.getValue();
            boolean shouldHide=solid.contains(e.getKey());
            if(visual.isInvisible()!=shouldHide)visual.setInvisible(shouldHide);
        }
    }
    private boolean removeDisplays(int car){
        for(OwnedBlockDisplay display:carVisuals.getOrDefault(car,Map.of()).values())display.discard();
        carVisuals.remove(car);return true;
    }
    private boolean setPhysicalDeck(int car,int floor,boolean docked){
        // This real dock floor is the body-safe handoff between station and
        // non-colliding moving projection. Only one car may own it.
        Set<BlockPos> current=physicalDeck.getOrDefault(car,Set.of());
        if(!docked){
            for(BlockPos p:current)if(!put(p,Blocks.AIR.defaultBlockState()))return false;
            physicalDeck.remove(car);updateFloorVisualVisibility(car);deckTransitions++;return true;
        }
        if(shaftGate.dockOwner(floor)!=car){safe=false;fault="DECK_WITHOUT_DOCK_LEASE:"+car+":"+floor;return false;}
        var target=new LinkedHashSet<BlockPos>();
        for(int x=1;x<=2;x++)for(int dz=0;dz<DEPTH;dz++)
            target.add(new BlockPos(base.getX()+x,deck(floor),base.getZ()+DOCK+dz));
        for(BlockPos p:target)if(!current.contains(p)&&!level.getBlockState(p).isAir()){
            safe=false;fault="DOCK_DECK_FOREIGN_BLOCK:"+p+":"+level.getBlockState(p).getBlock();return false;
        }
        for(BlockPos p:target)if(!put(p,Blocks.IRON_BLOCK.defaultBlockState()))return false;
        physicalDeck.put(car,target);updateFloorVisualVisibility(car);deckTransitions++;return true;
    }
    /** Player-only moving REAL vanilla floor. NPC-only cabins retain the
     * previously verified lightweight projection. This is a safety layer,
     * never a substitute for the real-body + client-ACK inside guard.
     *
     * Preflight ALL eight next cells before removing ANY old support.
     * A foreign block or another cabin's floor makes motion wait/fail safely.
     * Each step is complete within ONE server tick: remove old-only cells,
     * move real bodies, lay new-only blocks, verify the eight-cell support.
     */
    private Set<BlockPos> supportFootprint(int y,int z){
        Set<BlockPos> cells=new LinkedHashSet<>();
        for(int x=1;x<=2;x++)for(int dz=0;dz<DEPTH;dz++)
            cells.add(new BlockPos(base.getX()+x,y,base.getZ()+z+dz));
        return cells;
    }
    private static Set<com.simblocktower.core.MovingCarrierDeckPolicy.Cell> policyCells(Set<BlockPos> cells){
        Set<com.simblocktower.core.MovingCarrierDeckPolicy.Cell> result=new HashSet<>();
        for(BlockPos p:cells)result.add(new com.simblocktower.core.MovingCarrierDeckPolicy.Cell(p.getX(),p.getY(),p.getZ()));
        return result;
    }
    private boolean checkEightBlockSupport(int car,Set<BlockPos> cells){
        if(cells.size()!=8){safe=false;fault="CARRIER_SUPPORT_NOT_EIGHT_CELLS:"+car;return false;}
        for(BlockPos p:cells)if(!level.getBlockState(p).is(Blocks.IRON_BLOCK)){
            safe=false;fault="CARRIER_SUPPORT_BLOCK_MISSING:"+car+":"+p;return false;
        }
        return true;
    }
    private boolean hasOnboardPlayer(int car,LiftKernel sim){
        for(var p:sim.people())if(p.carId()==car&&p.status()==LiftKernel.Status.ONBOARD &&
            p.owner().startsWith("PLAYER:"))return true;
        return false;
    }
    private boolean carrierDeckPreflight(int car,int dy,int dz,Set<BlockPos> next){
        Set<BlockPos> old=physicalDeck.getOrDefault(car,Set.of());
        if(!checkEightBlockSupport(car,old))return false;
        Set<BlockPos> obstacles=new HashSet<>();
        for(BlockPos p:next){
            if(!level.hasChunkAt(p)){safe=false;fault="CARRIER_MOVING_DECK_CHUNK_UNLOADED:"+p;return false;}
            if(!old.contains(p)&&!level.getBlockState(p).isAir())obstacles.add(p);
        }
        try{com.simblocktower.core.MovingCarrierDeckPolicy.plan(
            policyCells(old),policyCells(next),policyCells(obstacles));}
        catch(RuntimeException ex){lastBlockReason="CARRIER_SOLID_FLOOR_BLOCKED:"+ex.getMessage();return false;}
        return true;
    }
    /** Keep real support whenever possible: horizontal shifts lay the new
     * strip before carrying; up shifts retain old support until after carry;
     * down shifts first lay the lower floor, then clear the old floor so
     * Minecraft's collision does not prevent genuine downward movement.
     */
    private boolean beginDeckTransfer(int car,Set<BlockPos> next,int dy){
        Set<BlockPos> previous=physicalDeck.get(car);
        if(dy<=0)for(BlockPos p:next)if(!previous.contains(p)&&
            !put(p,Blocks.IRON_BLOCK.defaultBlockState()))return false;
        if(dy<0)for(BlockPos p:previous)if(!next.contains(p)&&
            !put(p,Blocks.AIR.defaultBlockState()))return false;
        return true;
    }
    private boolean finishDeckTransfer(int car,Set<BlockPos> next,int dy){
        Set<BlockPos> previous=physicalDeck.get(car);
        if(dy>0)for(BlockPos p:next)if(!previous.contains(p)&&
            !put(p,Blocks.IRON_BLOCK.defaultBlockState()))return false;
        if(dy>=0)for(BlockPos p:previous)if(!next.contains(p)&&
            !put(p,Blocks.AIR.defaultBlockState()))return false;
        physicalDeck.put(car,new LinkedHashSet<>(next));
        realCarrierDeckSteps++;
        realCarrierDeckBlocks+=next.size();
        updateFloorVisualVisibility(car);
        return checkEightBlockSupport(car,next);
    }
    private void freezeSupportAfterFailedCarry(int car,Set<BlockPos> previous,Set<BlockPos> next){
        // A failure does NOT approve the action or cleanup. For the narrow
        // previously journalled old deck cells, reinstate support even when
        // safe=false; never touch foreign or untracked cells.
        for(BlockPos p:previous){
            if(!original.containsKey(p) || !level.getBlockState(p).isAir() ||
               !Blocks.AIR.defaultBlockState().equals(lastOwnedWrite.get(p)))continue;
            if(level.setBlock(p,Blocks.IRON_BLOCK.defaultBlockState(),3))
                lastOwnedWrite.put(p,Blocks.IRON_BLOCK.defaultBlockState());
        }
        physicalDeck.put(car,new LinkedHashSet<>(previous));
    }
    private boolean replaceShape(int car,Map<BlockPos,BlockState> desired){
        if(!carShapes.containsKey(car)){safe=false;fault="MISSING_VISUAL_CABIN:"+car;return false;}
        if(!renderShape(car,desired))return false;
        carShapes.put(car,desired);return true;
    }
    private boolean inside(Entity entity,int car){
        if(entity==null||entity.level()!=level||!carShapes.containsKey(car))return false;
        AABB box=entity.getBoundingBox();int y=carBaseY.getOrDefault(car,deck(physicalFloor(car))),z=base.getZ()+actualZ(car);
        return CabinEntranceGeometry.insideStandard(new CabinEntranceGeometry.Body(
            box.minX,box.maxX,box.minZ,box.maxZ,entity.getY()),base.getX(),y+1,z);
    }
    private boolean outOfCabin(Entity entity,int floor){
        return entity!=null&&entity.getBoundingBox().minZ>base.getZ()+14.0&&
            Math.abs(entity.getY()-(deck(floor)+1))<.25;
    }
    private boolean alightedAndParked(Entity entity,int floor,int rank){
        if(!outOfCabin(entity,floor))return false;
        if(entity instanceof ServerPlayer)return true; // real player's own control
        double[] spot=StationLayout.exitPark(rank);
        return Math.abs(entity.getX()-(base.getX()+spot[0]))<.23 &&
            Math.abs(entity.getZ()-(base.getZ()+spot[1]))<.28;
    }
    private boolean move(Entity v,Vec3 delta,boolean full){
        if(v instanceof ServerPlayer && !playerControl.ready()){
            lastBlockReason="WAIT_CLIENT_ACK_BEFORE_BODY_STEP";return false;
        }
        Vec3 before=v.position();
        boolean moved=PhysicalPassengerMotion.move(v,delta,full);
        if(v instanceof ServerPlayer player && v.position().distanceToSqr(before)>1.0e-7)
            playerControl.publish(player,playerControl.phase(),level.getGameTime());
        return moved;
    }
    private boolean walk(Entity body,double x,double z,double speed,byte phase){
        if(body instanceof ServerPlayer && !playerControl.ready())return false;
        Vec3 before=body.position();
        boolean ok=PhysicalPassengerMotion.walkPlanar(body,x,z,speed);
        if(body instanceof ServerPlayer player && body.position().distanceToSqr(before)>1.0e-7)
            playerControl.publish(player,phase,level.getGameTime());
        return ok;
    }
    private Entity riderEntity(LiftKernel.PersonView p,ServerPlayer player){
        return p.owner().startsWith("PLAYER:")?player:npc.get(p.id());
    }
    private boolean carry(int car,Vec3 delta,LiftKernel sim,ServerPlayer player){
        for(var p:sim.people())if(p.carId()==car&&p.status()==LiftKernel.Status.ONBOARD){
            Entity entity=riderEntity(p,player);
            if(entity==null||!entity.isAlive()||!inside(entity,car)){
                safe=false;fault="CARRIER_MISSING_OR_NOT_INSIDE:"+p.id();return false;
            }
        }
        // Real loaded bodies are moved with the block shell; partial movement
        // is NOT an ACK. The domain never moves a person by changing coordinates.
        for(var p:sim.people())if(p.carId()==car&&p.status()==LiftKernel.Status.ONBOARD){
            Entity entity=riderEntity(p,player);
            if(entity instanceof ServerPlayer)playerControl.phase((byte)2);
            if(!move(entity,delta,true)){
                safe=false;fault="CARRIER_PARTIAL_MOTION:"+p.id();return false;
            }
            bodyMoves.merge(p.id(),1L,Long::sum);
        }
        return true;
    }
    private boolean shiftCar(int car,int dy,int dz,LiftKernel sim,ServerPlayer player){
        for(var ticket:sim.people())if(ticket.carId()==car&&ticket.status()==LiftKernel.Status.ONBOARD&&
            ticket.owner().startsWith("PLAYER:")&&!playerControl.ready()){
            lastBlockReason="PLAYER_CLIENT_POSITION_ACK_PENDING";
            return false;
        }
        Map<BlockPos,BlockState> from=carShapes.get(car);
        if(from==null){safe=false;fault="MOVING_UNMATERIALIZED_CABIN:"+car;return false;}
        if(dy==0&&dz==0)return true;
        // A cabin display may intersect another cabin display; it may NEVER
        // intersect foreign solid walls or move an unregistered living body.
        var target=new LinkedHashMap<BlockPos,BlockState>();
        for(var e:from.entrySet()){
            BlockPos at=e.getKey().offset(0,dy,dz);
            if(!level.hasChunkAt(at)){safe=false;fault="MOVING_INTO_UNLOADED_CHUNK:"+at;return false;}
            BlockState world=level.getBlockState(at);
            if(!world.getCollisionShape(level,at).isEmpty() && !physicalDeck.getOrDefault(car,Set.of()).contains(at)){
                safe=false;fault="CABIN_PROJECTION_WORLD_SOLID:"+at;return false;
            }
            target.put(at,e.getValue());
        }
        if(!clearForMotion(car,sim,player))return false;
        int oldZ=actualZ(car),oldFloor=physicalFloor(car);
        boolean carryingPlayer=hasOnboardPlayer(car,sim);
        Set<BlockPos> previousFloor=carryingPlayer?new LinkedHashSet<>(physicalDeck.getOrDefault(car,Set.of())):Set.of();
        Set<BlockPos> nextFloor=carryingPlayer?supportFootprint(carBaseY.get(car)+dy,oldZ+dz):Set.of();
        if(carryingPlayer){
            if(!playerControl.ready()||playerControl.phase()!=2){
                lastBlockReason="PLAYER_CARRIER_NOT_ARMED_OR_ACKED";return false;
            }
            if(!carrierDeckPreflight(car,dy,dz,nextFloor))return false;
            if(!beginDeckTransfer(car,nextFloor,dy))return false;
        }else if(oldZ==DOCK && !physicalDeck.getOrDefault(car,Set.of()).isEmpty()){
            if(!setPhysicalDeck(car,oldFloor,false))return false;
        }
        // Real vanilla entity.move and real world floor; never setPos/noClip.
        if(!carry(car,new Vec3(0,dy,dz),sim,player)){
            if(carryingPlayer)freezeSupportAfterFailedCarry(car,previousFloor,nextFloor);
            return false;
        }
        if(carryingPlayer&&!finishDeckTransfer(car,nextFloor,dy))return false;
        if(!shiftDisplays(car,dy,dz))return false;
        carShapes.put(car,target);visualSteps++;
        if(dy!=0)carBaseY.put(car,carBaseY.get(car)+dy);
        if(dz!=0)carZOffset.put(car,oldZ+dz);
        if(oldZ==DOCK&&actualZ(car)!=DOCK && shaftGate.dockOwner(oldFloor)==car)
            shaftGate.releaseDock(oldFloor,car);
        if(actualZ(car)==DOCK){
            int newFloor=(carBaseY.get(car)-base.getY())/HEIGHT;
            if(!setPhysicalDeck(car,newFloor,true))return false;
        }
        return true;
    }
    private boolean idleCarCanYield(int car,int floor,LiftKernel sim,ServerPlayer player){
        if(carFloor.getOrDefault(car,-1)!=floor||!carShapes.containsKey(car)||actualZ(car)!=DOCK)return false;
        LiftKernel.CarView state=sim.cars().stream().filter(c->c.id()==car).findFirst().orElse(null);
        if(state==null||state.phase()!=LiftKernel.Phase.IDLE||state.pending()||state.occupied()!=0||state.reserved()!=0)
            return false;
        // A player not registered for this idle car makes retirement unsafe.
        return clearForMotion(car,sim,player);
    }
    private boolean retireEmptyCar(int car,int floor,LiftKernel sim,ServerPlayer player){
        if(!idleCarCanYield(car,floor,sim,player))return false;
        if(!setPhysicalDeck(car,floor,false))return false;
        removeDisplays(car);carShapes.remove(car);
        if(shaftGate.dockOwner(floor)==car)shaftGate.releaseDock(floor,car);
        retiredEmptyCars.add(car);demandRetirements++;return true;
    }
    private boolean rematerializeEmptyCar(int car,int targetLane,LiftKernel sim){
        if(!retiredEmptyCars.contains(car))return carShapes.containsKey(car);
        LiftKernel.CarView c=sim.cars().stream().filter(v->v.id()==car).findFirst().orElse(null);
        if(c==null||c.occupied()!=0){safe=false;fault="REVIVAL_WITH_PASSENGERS:"+car;return false;}
        int floor=physicalFloor(car);
        if(targetLane==DOCK&&!shaftGate.tryDock(floor,car)){
            physicalDockDeferrals++;return false;
        }
        var desired=shape(floor,targetLane,false);
        if(!renderShape(car,desired))return false;
        carShapes.put(car,desired);carZOffset.put(car,targetLane);carBaseY.put(car,deck(floor));
        if(targetLane==DOCK&&!setPhysicalDeck(car,floor,true))return false;
        retiredEmptyCars.remove(car);revivals++;return true;
    }
    /** A cab may be retired ONLY empty, idle and when a different car
     * needs this dock. It is revived before its next owned action. */
    private boolean yieldDockFor(int incoming,int floor,LiftKernel sim,ServerPlayer player){
        for(var entry:new ArrayList<>(carShapes.entrySet())){
            int other=entry.getKey();
            if(other==incoming||actualZ(other)!=DOCK||physicalFloor(other)!=floor)continue;
            if(!idleCarCanYield(other,floor,sim,player))return false;
            if(!retireEmptyCar(other,floor,sim,player))return false;
        }
        return true;
    }
    /** Owner-scoped queue slots. They are NOT passenger seats; they are
     * physical side-lane targets generated from current waiting tickets.
     * Rank 0 is closest to doors. Z13 remains freely traversable.
     */
    private Vec3 queueSlot(int floor,int rank){
        double[] slot=CabinEntranceGeometry.queueSlot(Math.min(23,Math.max(0,rank)));
        return new Vec3(base.getX()+slot[0],deck(floor)+1,base.getZ()+slot[1]);
    }
    private void spawnNpc(LiftKernel.PersonView person){
        long id=person.id();if(npc.containsKey(id))return;
        int floor=person.origin();int rank=queueRank.merge(floor,1,Integer::sum)-1;
        Vec3 slot=queueSlot(floor,rank);
        OwnedVillager entity=new OwnedVillager(level);
        entity.setPos(slot.x,slot.y,slot.z);
        entity.setCustomName(Component.literal("SBT #"+id));entity.setPersistenceRequired();entity.setNoAi(true);
        entity.addTag("sbt-owned-v72");
        if(!level.addFreshEntity(entity)){safe=false;fault="OWNED_NPC_SPAWN_FAILED:"+id;return;}
        npc.put(id,entity);identity.put(id,entity.getUUID());health.put(id,entity.getHealth());
    }
    void syncWaiting(LiftKernel sim){
        for(var p:sim.people())if(p.owner().startsWith("NPC:")&&
            (p.status()==LiftKernel.Status.WAITING||p.status()==LiftKernel.Status.RESERVED||
             p.status()==LiftKernel.Status.BOARDING))spawnNpc(p);
        // Only physical queue owner may move WAITING/RESERVED actors. The
        // BOARD_GROUP door owner takes over a rider before door approach.
        for(int floor=0;floor<FLOORS;floor++){
            // The SINGLE FIFO order contains NPC and player tickets; it does
            // not invent a separate lane or always make the player last.
            var queue=orderedWaiters(sim,floor);
            for(int rank=0;rank<queue.size();rank++){
                var person=queue.get(rank);
                if(!person.owner().startsWith("NPC:"))continue;
                OwnedVillager actor=npc.get(person.id());
                if(actor==null||!actor.isAlive())continue;
                Vec3 target=queueSlot(floor,rank);
                if(Math.abs(actor.getY()-target.y)>.3)continue;
                Vec3 before=actor.position();
                if(!PhysicalPassengerMotion.walkPlanar(actor,target.x,target.z,.115))
                    queueMoveDenied++;
                else if(actor.position().distanceToSqr(before)>.0001)queueBodySteps++;
                // Visual truth: while walking face the target slot; when
                // standing, face the NEXT slot/door. Minecraft Villagers have
                // independent body/head yaw; set all, not only setYRot.
                Vec3 toward=actor.position().distanceToSqr(target)<.08
                    ?queueForwardTarget(floor,rank):target;
                PhysicalPassengerMotion.face(actor,toward.x,toward.z);
            }
        }
    }
    private List<LiftKernel.PersonView> orderedWaiters(LiftKernel sim,int floor){
        return sim.people().stream().filter(p->p.origin()==floor&&
            (p.status()==LiftKernel.Status.WAITING||p.status()==LiftKernel.Status.RESERVED))
            .sorted(Comparator.comparingLong(LiftKernel.PersonView::requestTick)
                .thenComparingLong(LiftKernel.PersonView::id)).toList();
    }
    private Vec3 queueForwardTarget(int floor,int rank){
        double[] p=StationLayout.queueForward(rank);
        return new Vec3(base.getX()+p[0],deck(floor)+1,base.getZ()+p[1]);
    }
    void guidePlayerQueue(LiftKernel sim,ServerPlayer player,long ticket){
        if(player==null||ticket<0||!playerControl.owns(player,ticket))return;
        LiftKernel.PersonView owner=sim.person(ticket);
        if(owner==null||(owner.status()!=LiftKernel.Status.WAITING&&owner.status()!=LiftKernel.Status.RESERVED))return;
        int floor=owner.origin();
        if(Math.abs(player.getY()-(deck(floor)+1))>.4)return; // no abducting flying players
        var queue=orderedWaiters(sim,floor);
        int rank=-1;
        for(int i=0;i<queue.size();i++)if(queue.get(i).id()==ticket){rank=i;break;}
        if(rank<0)return;
        Vec3 target=queueSlot(floor,rank);
        if(Math.abs(player.getX()-target.x)>8||Math.abs(player.getZ()-target.z)>6)return;
        if(!playerControl.ready())return;
        Vec3 before=player.position();
        if(!walk(player,target.x,target.z,.12,(byte)0))playerQueueMoveDenied++;
        else if(player.position().distanceToSqr(before)>.0001)playerQueueBodySteps++;
        if(player.position().distanceToSqr(target)<.08&&playerControl.ready()){
            Vec3 toward=queueForwardTarget(floor,rank);
            float yaw=PhysicalPassengerMotion.face(player,toward.x,toward.z);
            if(Float.isNaN(playerControlOrientation)||Math.abs(yaw-playerControlOrientation)>10){
                playerControlOrientation=yaw;
                playerControl.publish(player,(byte)0,level.getGameTime());
            }
        }
    }
    private float playerControlOrientation=Float.NaN;
    void resetPlayerOrientation(){playerControlOrientation=Float.NaN;}
    private boolean verifyFixedShaftWalls(int from,int to){
        for(int floor: new int[]{from,to})for(int dy=1;dy<=3;dy++)for(int z=0;z<ShaftPlan.LANE_DEPTH;z++){
            for(int x:new int[]{0,ROOM-1}){
                BlockPos p=new BlockPos(base.getX()+x,deck(floor)+dy,base.getZ()+z);
                BlockState expected=lastOwnedWrite.get(p);
                if(expected==null||!level.getBlockState(p).equals(expected)){
                    safe=false;fault="SHAFT_STRUCTURAL_DAMAGE:"+p;return false;
                }
            }
        }
        return true;
    }
    /** Gentle, solid-block-respecting egress of an unregistered body.
     * No entity is ever silently carried by a moving cabin without a ticket.
     * Called ONLY at a docked, open-door station before closing. */
    private boolean clearUnauthorizedOccupants(int car,LiftKernel sim,ServerPlayer player){
        if(actualZ(car)!=DOCK)return true;
        int y=carBaseY.get(car),z=base.getZ()+DOCK;
        AABB footprint=new AABB(base.getX()+.95,y+.9,z+.05,
            base.getX()+3.05,y+3.9,base.getZ()+13.0);
        Set<UUID> accepted=new HashSet<>();
        for(var p:sim.people())if(p.carId()==car&&p.status()==LiftKernel.Status.ONBOARD){
            Entity entity=riderEntity(p,player);if(entity!=null)accepted.add(entity.getUUID());
        }
        for(var living:level.getEntitiesOfClass(LivingEntity.class,footprint,Entity::isAlive)){
            if(accepted.contains(living.getUUID()))continue;
            if(living.getZ()>base.getZ()+12.8)continue;
            if(!move(living,new Vec3(0,0,.17),false)){
                return false; // preserve body collision safety; action watchdog diagnoses stall
            }
            if(displacedUnauthorized.add(living.getUUID()))unauthorizedEjections++;
            return false; // move one body per tick; verify again before actual close
        }
        return true;
    }
    /** v74/F2->F11 evidence: before TRAVEL_FLOOR #277, a controlled
     * player stood 2 Y above the registered cabin while still inside X/Z.
     * Never waive the inside guard. If ONLY Y is wrong and there are no
     * unowned solid blocks, move in small real collision-respecting steps,
     * synchronize each via the existing client ACK, THEN retry next tick.
     * No setPos, teleportTo, noClip or invented success. */
    private boolean reconcilePlayerCabinPose(ServerPlayer player,int car,long ticket){
        if(player==null||!playerControl.owns(player,ticket))return false;
        AABB body=player.getBoundingBox();
        int y=carBaseY.getOrDefault(car,deck(physicalFloor(car)));
        int z=base.getZ()+actualZ(car);
        var decision=CarrierPosePolicy.inspect(body.minX,body.maxX,body.minZ,body.maxZ,
            player.getY(),base.getX(),z,y+1);
        playerCarrierPoseDetail="ticket="+ticket+" car="+car+" decision="+decision+
            " feetY="+player.getY()+" expectedFeet="+(y+1)+
            " actualLane="+actualZ(car)+" floor="+physicalFloor(car)+
            " bounds="+String.format(java.util.Locale.ROOT,"[%.3f..%.3f,%.3f..%.3f]",
                body.minX,body.maxX,body.minZ,body.maxZ)+
            " cabinBounds="+String.format(java.util.Locale.ROOT,"[%.2f..%.2f,%.2f..%.2f]",
                base.getX()+.99,base.getX()+3.01,z+.08,z+3.92)+
            " xyz="+player.position()+" expectedClient="+playerControl.expectedPose()+
            " ack="+playerControl.acknowledgedSequence()+"/"+playerControl.pendingSequence();
        if(decision==CarrierPosePolicy.Decision.INSIDE)return true;
        if(decision!=CarrierPosePolicy.Decision.RECOVER_VERTICAL){
            safe=false;fault="REGISTERED_RIDER_OUTSIDE:"+ticket+":"+decision+
                ":"+playerCarrierPoseDetail;return false;
        }
        String episode=car+":"+ticket;
        if(seenPlayerDrifts.add(episode))playerVerticalDriftEvents++;
        if(!playerControl.ready()){
            lastBlockReason="PLAYER_CARRIER_CLIENT_ACK_PENDING_DURING_POSE_RECOVERY";return false;
        }
        double dy=CarrierPosePolicy.boundedVerticalCorrection(player.getY(),y+1);
        Vec3 before=player.position();
        // Same measured collision path as boarding, with its existing packet.
        if(!move(player,new Vec3(0,dy,0),false)||
            Math.abs(player.getY()-before.y)<Math.abs(dy)*.80){
            playerVerticalRecoveryBlocked++;
            lastBlockReason="PLAYER_CARRIER_VERTICAL_RECONCILIATION_BLOCKED:"+playerCarrierPoseDetail;
            return false;
        }
        playerVerticalRecoverySteps++;
        lastBlockReason="PLAYER_CARRIER_VERTICAL_RECONCILIATION_PROGRESS:"+playerCarrierPoseDetail;
        return false; // physical action stays unacknowledged until inside+ACK
    }
    /** The carrier is monitored on EVERY server tick, not only while the
     * dispatcher happens to have a TRAVEL_FLOOR action pending. Real block
     * support plus server no-gravity are independent containment layers.
     */
    void monitorPlayerCarrier(LiftKernel sim,ServerPlayer player){
        if(player==null||!safe)return;
        for(var rider:sim.people())if(rider.owner().startsWith("PLAYER:") &&
            rider.status()==LiftKernel.Status.ONBOARD && playerControl.owns(player,rider.id())){
            int car=rider.carId();
            if(!checkEightBlockSupport(car,physicalDeck.getOrDefault(car,Set.of())))return;
            if(!player.isNoGravity())player.setNoGravity(true);
            player.setDeltaMovement(Vec3.ZERO);
            if(!inside(player,car))reconcilePlayerCabinPose(player,car,rider.id());
            break;
        }
    }
    private boolean clearForMotion(int car,LiftKernel sim,ServerPlayer player){
        if(!carShapes.containsKey(car)){safe=false;fault="UNKNOWN_CABIN:"+car;return false;}
        int y=carBaseY.getOrDefault(car,deck(physicalFloor(car))),z=base.getZ()+actualZ(car);
        AABB moving=new AABB(base.getX()+.95,y+.9,z+.02,base.getX()+3.05,y+4.2,z+3.99);
        Set<UUID> authorized=new HashSet<>();
        for(var p:sim.people())if(p.carId()==car&&p.status()==LiftKernel.Status.ONBOARD){
            Entity entity=riderEntity(p,player);
            if(entity instanceof ServerPlayer controlled && !inside(entity,car)){
                if(!reconcilePlayerCabinPose(controlled,car,p.id()))return false;
            } else if(entity==null||!inside(entity,car)){
                safe=false;fault="REGISTERED_RIDER_OUTSIDE:"+p.id();return false;
            }
            authorized.add(entity.getUUID());
        }
        for(var living:level.getEntitiesOfClass(LivingEntity.class,moving,Entity::isAlive)){
            if(authorized.contains(living.getUUID()))continue;
            // v64.1 proven soft pairing between OWN NPCs. Cabin display
            // overlap does not make real foreign actors/player safe to cross.
            if(living instanceof OwnedVillager owned){
                boolean anotherCabinRider=false;
                for(var person:sim.people())if(person.carId()!=car &&
                    person.status()==LiftKernel.Status.ONBOARD &&
                    person.owner().startsWith("NPC:") &&
                    owned.getUUID().equals(identity.get(person.id())) &&
                    health.containsKey(person.id()) &&
                    owned.getHealth()>=health.get(person.id())-.01f &&
                    inside(owned,person.carId())){
                    anotherCabinRider=true;break;
                }
                if(anotherCabinRider){softCabinNpcOverlaps++;continue;}
            }
            foreignBodyWaits++;
            lastBlockReason="UNAUTHORIZED_BODY:"+living.getUUID()+":car="+car;
            return false;
        }
        lastBlockReason="";
        return true;
    }
    /** Physical v57/v64.1 style doorway pass; one movement owner. Same
     * entity enters and leaves; two independent door lanes, soft own-NPC
     * pairing, hard walls/foreign actors, strict real AABB terminal proof.
     */
    private boolean groupComplete(LiftKernel.Action a,LiftKernel sim,ServerPlayer player,boolean board){
        boolean all=true;
        for(long id:a.people()){
            LiftKernel.PersonView person=sim.people().stream().filter(v->v.id()==id).findFirst().orElse(null);
            if(person==null){safe=false;fault="MISSING_TICKET:"+id;return false;}
            Entity actor=riderEntity(person,player);
            if(actor==null||!actor.isAlive()){safe=false;fault="RIDER_MISSING:"+id;return false;}
            if(actor instanceof ServerPlayer)playerControl.phase(board?(byte)1:(byte)3);
            if(actor instanceof OwnedVillager v&&(!v.getUUID().equals(identity.get(id))||v.getHealth()<health.get(id)-.01f)){
                safe=false;fault="RIDER_ID_OR_HEALTH_CHANGED:"+id;return false;
            }
            if(actor instanceof ServerPlayer && !playerControl.ready()){
                all=false;continue;
            }
            // v75.3.1 real FAIL #366: "inside" near the front door was
            // acknowledged as BOARD_GROUP, but the player could drift beyond
            // the cabin after the first lateral step. Unlike NPC traffic,
            // the client-driven body MUST reach its intended inner X/Z
            // boarding spot, not merely cross the minimal door AABB.
            if(board && inside(actor,a.carId())){
                if(!(actor instanceof ServerPlayer))continue;
                double destX=base.getX()+(id%2==0?1.50:2.50);
                double destZ=base.getZ()+actualZ(a.carId())+2.30;
                AABB b=actor.getBoundingBox();
                if(PlayerBoardingEnvelope.secure(actor.getX(),actor.getZ(),
                    b.minX,b.maxX,b.minZ,b.maxZ,base.getX(),
                    base.getZ()+actualZ(a.carId()),destX,destZ)){
                    securePlayerBoardChecks++;
                    continue;
                }
            }
            int exitRank=a.people().indexOf(id);
            if(!board && alightedAndParked(actor,a.from(),Math.min(5,exitRank)))continue;
            double doorX=base.getX()+(id%2==0?1.50:2.50);
            double zGoal=base.getZ()+(board?actualZ(a.carId())+2.30:14.36);
            // The opening is X1/X2, Z12. Reach matching x alignment OUTSIDE
            // before moving through the real door. Reuse real body movement,
            // not Minecraft independent AI, and never claim an uncompleted path.
            if(board){
                if(actor.getZ()>base.getZ()+13.35&&Math.abs(actor.getX()-doorX)>.14){
                    if(!walk(actor,doorX,actor.getZ(),.18,(byte)1))boardMoveDenied++;
                    else bodyMoves.merge(id,1L,Long::sum);
                }else if(Math.abs(actor.getZ()-zGoal)>.045){
                    Vec3 dz=new Vec3(0,0,Math.copySign(Math.min(Math.abs(zGoal-actor.getZ()),.18),zGoal-actor.getZ()));
                    if(!move(actor,dz,false))boardMoveDenied++;
                    else bodyMoves.merge(id,1L,Long::sum);
                }else if(Math.abs(actor.getX()-doorX)>.09){
                    if(!walk(actor,doorX,actor.getZ(),.15,(byte)1))boardMoveDenied++;
                    else bodyMoves.merge(id,1L,Long::sum);
                }
            }else{
                if(actor.getZ()<zGoal-.04){
                    // Clear door/through zone first; no permanent waiting in
                    // the next boarding passenger's sweep.
                    Vec3 dz=new Vec3(0,0,Math.min(zGoal-actor.getZ(),.18));
                    if(!move(actor,dz,false))exitMoveDenied++;
                    else bodyMoves.merge(id,1L,Long::sum);
                }else if(!(actor instanceof ServerPlayer)){
                    // Then leave to the opposite wing (negative X), completely
                    // separate from FIFO's positive-X serpentine queue.
                    double[] spot=StationLayout.exitPark(Math.min(20,exitRank));
                    // First move to the side wing, then along its return lane;
                    // no waiting in the door/through-lane and no teleport.
                    double tx=base.getX()+spot[0];
                    double tz=actor.getX()>tx+.12?actor.getZ():base.getZ()+spot[1];
                    if(!walk(actor,tx,tz,.18,(byte)3))
                        exitMoveDenied++;
                    else bodyMoves.merge(id,1L,Long::sum);
                }
            }
            all=false;
        }
        return all;
    }
    StepResult apply(LiftKernel.Action a,LiftKernel sim,ServerPlayer player){
        if(!safe)return new StepResult(false,false,fault);
        int age=actionAge.merge(a.id(),1,Integer::sum);
        if(age>440){safe=false;fault="ACTION_NO_PROGRESS:"+a.id()+":"+a.type()+":car="+a.carId()+
            ":from="+a.from()+":to="+a.to()+":lane="+actualZ(a.carId())+
            ":dockOwner="+shaftGate.dockOwner(a.from())+":lastWait="+lastBlockReason;
            return new StepResult(false,false,fault);}
        int car=a.carId(),floor=physicalFloor(car),lane=actualZ(car);
        switch(a.type()){
            case TRAVEL_FLOOR -> {
                if(!verifyFixedShaftWalls(a.from(),a.to()))break;
                if(retiredEmptyCars.contains(car)&&!rematerializeEmptyCar(car,ShaftPlan.lane(Integer.compare(a.to(),a.from())),sim))
                    return new StepResult(false,safe,"REVIVAL_WAIT");
                TravelProgress progress=travel.computeIfAbsent(car,k->new TravelProgress(a.id()));
                if(progress.action!=a.id()){
                    safe=false;fault="TRAVEL_OWNER_CONFLICT:"+car;break;
                }
                int sign=Integer.compare(a.to(),a.from());
                if(sign==0){safe=false;fault="ZERO_TRAVEL_ACTION";break;}
                int laneTarget=ShaftPlan.lane(sign);
                if(progress.stage==0){
                    if(lane==laneTarget){progress.stage=1;}
                    else if(shiftCar(car,0,Integer.compare(laneTarget,lane),sim,player)){
                        if(actualZ(car)==laneTarget)progress.stage=1;
                    }
                }else if(progress.stage==1){
                    if(shiftCar(car,sign,0,sim,player)){
                        progress.height++;
                        if(progress.height>=HEIGHT){carFloor.put(car,a.to());progress.stage=2;}
                    }
                }
                if(progress.stage==2){
                    if(sim.people().stream().anyMatch(t->t.carId()==car&&t.status()==LiftKernel.Status.ONBOARD&&
                        t.owner().startsWith("PLAYER:"))&&!playerControl.ready())
                        return new StepResult(false,true,"WAIT_CLIENT_CARRIER_ACK");
                    travel.remove(car);return new StepResult(true,true,"REAL_CABIN_5Y_SHARED_SHAFT");
                }
            }
            case OPEN_DOORS -> {
                if(floor!=a.from()){safe=false;fault="OPEN_AT_WRONG_FLOOR:"+car;break;}
                // v75.1 real regression: an incoming car may be retired at the
                // station and still require the dock held by a DIFFERENT idle
                // car. Retire the old owner safely BEFORE reviving the incoming
                // car, otherwise OPEN_DOORS stalls with DOCK_REVIVAL_WAIT.
                DockHandoffCoordinator.Result handoff=DockHandoffCoordinator.prepare(
                    car,floor,retiredEmptyCars.contains(car),new DockHandoffCoordinator.Port(){
                        @Override public int dockOwner(int f){return shaftGate.dockOwner(f);}
                        @Override public boolean retireIfSafe(int owner,int f){
                            return retireEmptyCar(owner,f,sim,player);
                        }
                        @Override public boolean reviveAtDock(int incoming,int f){
                            return rematerializeEmptyCar(incoming,DOCK,sim);
                        }
                    });
                if(handoff!=DockHandoffCoordinator.Result.READY){
                    physicalDockDeferrals++;
                    lastBlockReason="DOCK_HANDOFF_"+handoff+":floor="+floor+
                        ":incoming="+car+":owner="+shaftGate.dockOwner(floor);
                    return new StepResult(false,safe,lastBlockReason);
                }
                // Guard against a stray materialized cabin not represented in
                // the lease table. Do NOT remove an occupied or active cabin.
                if(!yieldDockFor(car,floor,sim,player)){
                    lastBlockReason="DOCK_HELD_FLOOR:"+floor+":lease="+shaftGate.dockOwner(floor);
                    return new StepResult(false,safe,lastBlockReason);
                }
                if(!shaftGate.tryDock(floor,car)){
                    physicalDockDeferrals++;
                    lastBlockReason="DOCK_LEASE_WAIT_FLOOR:"+floor+":owner="+shaftGate.dockOwner(floor);
                    return new StepResult(false,true,lastBlockReason);
                }
                if(lane!=DOCK){
                    if(!shiftCar(car,0,Integer.compare(DOCK,lane),sim,player))
                        return new StepResult(false,safe,safe?"DOCK_WAIT:"+lastBlockReason:"DOCK_ERROR:"+fault);
                    if(actualZ(car)!=DOCK)return new StepResult(false,true,"DOCKING");
                }
                if(!setStationDoor(floor,true))break;
                if(replaceShape(car,shape(floor,DOCK,true)))return new StepResult(true,true,"DOORS_OPEN_AT_REAL_STATION");
            }
            case ALIGHT_GROUP -> {
                if(groupComplete(a,sim,player,false)&&
                    (!a.people().contains(playerControl.ticket())||playerControl.ready())){
                    for(long id:a.people()){
                        if(npc.containsKey(id))npc.get(id).setNoGravity(false);
                        else if(player!=null && playerOriginalNoGravity!=null){
                            player.setNoGravity(playerOriginalNoGravity);playerOriginalNoGravity=null;
                        }
                    }
                    alighted+=a.people().size();return new StepResult(true,true,"ALL_BODIES_EXITED");
                }
            }
            case BOARD_GROUP -> {
                if(groupComplete(a,sim,player,true)&&
                    (!a.people().contains(playerControl.ticket())||playerControl.ready())){
                    for(long id:a.people()){
                        if(npc.containsKey(id))npc.get(id).setNoGravity(true);
                        else if(player!=null){
                            if(playerOriginalNoGravity==null)playerOriginalNoGravity=player.isNoGravity();
                            player.setNoGravity(true);
                        }
                    }
                    boarded+=a.people().size();return new StepResult(true,true,"ALL_BODIES_ENTERED");
                }
            }
            case CLOSE_DOORS -> {
                if(player!=null&&hasOnboardPlayer(car,sim)&&
                    playerControl.owns(player,playerControl.ticket())){
                    if(carrierArmedCloseActions.add(a.id())){
                        if(!checkEightBlockSupport(car,physicalDeck.getOrDefault(car,Set.of())))
                            return new StepResult(false,false,fault);
                        // Send gravity-off to CLIENT while docked on real iron
                        // floor; ACK is required before that floor moves.
                        playerControl.publish(player,(byte)2,level.getGameTime());
                        lastBlockReason="WAIT_CLIENT_PHYSICAL_FLOOR_ARM_ACK";
                        return new StepResult(false,true,lastBlockReason);
                    }
                    if(!playerControl.ready())return new StepResult(false,true,"WAIT_CLIENT_PHYSICAL_FLOOR_ARM_ACK");
                    if(carrierAcknowledgedCloseActions.add(a.id()))carrierArmAcks++;
                }
                if(!playerControl.ready() && sim.people().stream().anyMatch(t->
                    t.carId()==car&&t.status()==LiftKernel.Status.ONBOARD&&t.owner().startsWith("PLAYER:")))
                    return new StepResult(false,true,"WAIT_CLIENT_DOOR_ACK");
                if(!clearUnauthorizedOccupants(car,sim,player))
                    return new StepResult(false,safe,"SAFE_UNAUTHORIZED_EGRESS_IN_PROGRESS");
                if(!clearForMotion(car,sim,player))return new StepResult(false,safe,"UNREGISTERED_BODY_IN_CABIN");
                // Door plane Z12..13, NOT the entire front half of the cab.
                // Every registered rider is already fully inside() above.
                // v71.1's Z11.05 start mistakenly counted its own riders and
                // blocked 3 cabins after 8 successful boards (raw run 042414).
                AABB threshold=new AABB(base.getX()+.95,deck(floor)+1,base.getZ()+11.94,
                    base.getX()+3.05,deck(floor)+3.8,base.getZ()+13.02);
                for(LivingEntity body:level.getEntitiesOfClass(LivingEntity.class,threshold,Entity::isAlive)){
                    AABB b=body.getBoundingBox();
                    if(CabinEntranceGeometry.crossesStationDoor(
                        new CabinEntranceGeometry.Body(b.minX,b.maxX,b.minZ,b.maxZ,body.getY()),
                        base.getX(),base.getZ()+12,deck(floor)+1))
                        return new StepResult(false,true,"REAL_BODY_CROSSING_DOOR_PLANE");
                }
                if(!setStationDoor(floor,false))break;
                if(replaceShape(car,shape(floor,DOCK,false)))return new StepResult(true,true,"DOORS_CLOSED_SAFE");
            }
        }
        return new StepResult(false,safe,safe?"IN_PROGRESS":fault);
    }
    void restorePlayerSettings(ServerPlayer player){
        if(player!=null&&playerOriginalNoGravity!=null){
            player.setNoGravity(playerOriginalNoGravity);
            playerOriginalNoGravity=null;
        }
    }
    CleanupResult cleanup(){
        AABB area=new AABB(base.getX()+StationLayout.PUBLIC_MIN_X-2,
                           base.getY()-1,base.getZ()-2,
                           base.getX()+StationLayout.PUBLIC_MAX_X+2,
                           deck(FLOORS-1)+7,base.getZ()+24);
        int before=level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,area,Entity::isAlive).size();
        int removed=0;
        for(var v:npc.values())if(v.isAlive()){v.discard();removed++;}
        for(int id:new ArrayList<>(carVisuals.keySet()))removeDisplays(id);
        // Paired iron doors must be removed with both halves before changing
        // their supporting floor, or vanilla neighbor updates drop items.
        // Never mask FOREIGN edits: only our exact last-written halves qualify.
        for(int f=0;f<FLOORS;f++)for(int x=1;x<=2;x++)for(int dy=1;dy<=2;dy++){
            BlockPos key=new BlockPos(base.getX()+x,deck(f)+dy,base.getZ()+12);
            BlockState expected=lastOwnedWrite.get(key);
            if(expected!=null&&level.getBlockState(key).equals(expected)){
                if(level.setBlock(key,Blocks.AIR.defaultBlockState(),2|16))
                    lastOwnedWrite.put(key,Blocks.AIR.defaultBlockState());
            }
        }
        var entries=new ArrayList<>(original.entrySet());Collections.reverse(entries);
        int restored=0,foreign=0;
        for(var e:entries){
            if(!level.hasChunkAt(e.getKey())||!level.getBlockState(e.getKey()).equals(lastOwnedWrite.get(e.getKey()))){foreign++;continue;}
            // Fixture may contain doors; use suppression only for their
            // paired known halves, never for arbitrary foreign world blocks.
            int offsetY=Math.floorMod(e.getKey().getY()-base.getY(),HEIGHT);
            boolean doorHalf=e.getKey().getZ()==base.getZ()+12&&
                e.getKey().getX()>base.getX()&&e.getKey().getX()<base.getX()+3&&
                (offsetY==1||offsetY==2);
            int flags=doorHalf?(2|16):3;
            level.setBlock(e.getKey(),e.getValue(),flags);
            if(level.getBlockState(e.getKey()).equals(e.getValue()))restored++;else foreign++;
        }
        int after=level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,area,Entity::isAlive).size();
        return new CleanupResult(restored,foreign,removed,before,after);
    }
}
