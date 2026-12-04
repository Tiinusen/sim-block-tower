package com.simblocktower.core;

import java.util.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.RoomTemplate.Kind;
import com.simblocktower.core.RoomTemplate.Material;
import com.simblocktower.core.TowerWorld.Tower;
import com.simblocktower.core.TowerWorld.WorldView;

/**
 * Server-side construction eligibility, independent of Minecraft GUI,
 * currencies, and entity movement. A single read-only decision powers
 * survey placement, action buttons and retention of an existing draft.
 *
 * Every action still requires revalidation at payment; preview eligibility
 * is not authorization to debit or place blocks.
 */
public final class ConstructionOfferPolicy {
    private ConstructionOfferPolicy(){}

    /** Runtime observations that cannot be decided from the logical shell.
     * Implementations must be read-only and must never purchase or reserve a room. */
    public interface Transport {
        boolean landingReady(int floor, int anchorX);
        boolean connectionAlreadyBuilt(int floor, int anchorX, boolean up, boolean escalator);
        boolean liftPossible(Kind kind, Pos site);
    }

    public enum Offer {
        WALL("shell wall","Wall",Family.SHELL),
        GLASS("shell glass","Glass wall",Family.SHELL),
        FLOOR("shell floor","Floor",Family.SHELL),
        CEILING("shell ceiling","Ceiling / roof",Family.SHELL),
        STAIR_UP("choose stairs up","Staircase up",Family.STAIR),
        STAIR_DOWN("choose stairs down","Staircase down",Family.STAIR),
        SERVICE_LIFT("roomkind elevator_service","Service Lift",Family.LIFT),
        STANDARD_LIFT("roomkind elevator_standard","Standard Lift",Family.LIFT),
        EXPRESS_LIFT("roomkind elevator_express","Express Lift",Family.LIFT),
        ESCALATOR_UP("choose escalator up","Escalator up",Family.ESCALATOR),
        ESCALATOR_DOWN("choose escalator down","Escalator down",Family.ESCALATOR);

        private final String command,label;
        private final Family family;
        Offer(String command,String label,Family family){
            this.command=command;this.label=label;this.family=family;
        }
        public String command(){return command;}
        public String label(){return label;}
        public Family family(){return family;}
        public static Optional<Offer> fromCommand(String command){
            for(Offer entry:values())if(entry.command.equals(command))return Optional.of(entry);
            return Optional.empty();
        }
    }
    public enum Family { SHELL, STAIR, LIFT, ESCALATOR }

    /** Stable UI order: shell actions first; then 3 transport columns.
     * This is a presentation order only. It does not change eligibility. */
    public static List<Offer> menuOrder(Collection<Offer> choices){
        EnumSet<Offer> included=EnumSet.noneOf(Offer.class);
        included.addAll(choices);
        ArrayList<Offer> ordered=new ArrayList<>();
        for(Offer e:Offer.values())if(e.family==Family.SHELL&&included.contains(e))ordered.add(e);
        List<Offer> stairs=ofFamily(included,Family.STAIR);
        List<Offer> lifts=ofFamily(included,Family.LIFT);
        List<Offer> escalators=ofFamily(included,Family.ESCALATOR);
        int rows=Math.max(stairs.size(),Math.max(lifts.size(),escalators.size()));
        for(int row=0;row<rows;row++){
            if(row<stairs.size())ordered.add(stairs.get(row));
            if(row<lifts.size())ordered.add(lifts.get(row));
            if(row<escalators.size())ordered.add(escalators.get(row));
        }
        return List.copyOf(ordered);
    }
    private static List<Offer> ofFamily(Set<Offer> choices,Family family){
        ArrayList<Offer> result=new ArrayList<>();
        for(Offer offer:Offer.values())if(offer.family==family&&choices.contains(offer))result.add(offer);
        return result;
    }

    public static boolean finished(Tower tower,Map<Pos,Material> plan,WorldView world){
        return !plan.isEmpty()&&plan.entrySet().stream().allMatch(entry->{
            Material actual=world.read(entry.getKey());
            return actual==entry.getValue()||TransitSystem.approvedOpening(tower,
                entry.getKey(),entry.getValue(),actual);
        });
    }
    public static boolean missing(Tower tower,Map<Pos,Material> plan,WorldView world){
        return !plan.isEmpty()&&!finished(tower,plan,world);
    }
    /** Wall eligibility ignores the associated approach walkway if the wall
     * itself has already been built or ordered. Maintenance owns damage. */
    public static boolean wallMissing(Tower tower,int floor,ShellPlacement.Selection face,WorldView world){
        if(face.face()==ShellPlacement.Face.NONE)return false;
        return face.side()
            ? !ShellPlacement.sideComplete(tower,floor,face.wallX(),world)
                &&missing(tower,ShellPlacement.wall(tower,floor,face),world)
            :missing(tower,ShellPlacement.wall(tower,floor,face),world);
    }

    public static List<Offer> available(Tower tower,Pos at,WorldView paidAndBuilt,Transport runtime){
        Objects.requireNonNull(tower);Objects.requireNonNull(at);
        Objects.requireNonNull(paidAndBuilt);Objects.requireNonNull(runtime);
        int floor=Geometry.floorAt(tower.core.y(),at.y());
        if(floor<0||floor>=tower.maxFloors)return List.of();
        ArrayList<Offer> choices=new ArrayList<>();
        ShellPlacement.Selection side=ShellPlacement.tabletSide(tower,floor,at,paidAndBuilt);
        if(side.side()&&ShellPlacement.supportedByLowerRoof(tower,floor,side,paidAndBuilt)){
            Map<Pos,Material> wall=ShellPlacement.wallWithAccessWalkway(tower,floor,side,paidAndBuilt);
            if(!LiftRoomContext.wallConflicts(tower,floor,wall.keySet())
                &&wallMissing(tower,floor,side,paidAndBuilt))choices.add(Offer.WALL);
        }
        ShellPlacement.Selection facade=ShellPlacement.tabletFacade(tower,floor,at,paidAndBuilt);
        if(ShellPlacement.facadeHasEnds(tower,floor,facade,paidAndBuilt)
            &&ShellPlacement.supportedByLowerRoof(tower,floor,facade,paidAndBuilt)){
            Map<Pos,Material> glass=ShellPlacement.wallWithAccessWalkway(tower,floor,facade,paidAndBuilt);
            if(!LiftRoomContext.facadeConflicts(tower,floor,glass)
                &&wallMissing(tower,floor,facade,paidAndBuilt))choices.add(Offer.GLASS);
        }
        ShellPlacement.Selection span=ShellPlacement.section(tower,floor,at.x(),paidAndBuilt);
        if(ShellPlacement.enclosed(tower,floor,span,paidAndBuilt)){
            Map<Pos,Material> floorPlan=ShellPlacement.deck(tower,floor,span,false);
            if(missing(tower,floorPlan,paidAndBuilt))choices.add(Offer.FLOOR);
            if(finished(tower,floorPlan,paidAndBuilt)
                &&missing(tower,ShellPlacement.deck(tower,floor,span,true),paidAndBuilt))
                choices.add(Offer.CEILING);
        }
        // The Z14 walkway is valid for transport unless a real side wall
        // claims this location. Z15 (beside glass) is reserved for facade.
        if(at.z()==tower.frontZ()+Geometry.CORRIDOR_START_Z&&!side.side()){
            int anchor=TransitPlacementPolicy.snapX(tower,floor,at.x());
            if(runtime.landingReady(floor,anchor)){
                for(boolean escalator:new boolean[]{false,true}){
                    for(boolean up:new boolean[]{true,false}){
                        int lower=up?floor:floor-1;
                        if(lower>=Geometry.MIN_BASEMENT_FLOOR&&lower<tower.maxFloors-1
                            &&TransitPlacementPolicy.valid(tower,lower,anchor)
                            &&!runtime.connectionAlreadyBuilt(floor,anchor,up,escalator))
                            choices.add(escalator
                                ?(up?Offer.ESCALATOR_UP:Offer.ESCALATOR_DOWN)
                                :(up?Offer.STAIR_UP:Offer.STAIR_DOWN));
                    }
                }
            }
            if(runtime.liftPossible(Kind.ELEVATOR_SERVICE,at))choices.add(Offer.SERVICE_LIFT);
            if(runtime.liftPossible(Kind.ELEVATOR_STANDARD,at))choices.add(Offer.STANDARD_LIFT);
            if(runtime.liftPossible(Kind.ELEVATOR_EXPRESS,at))choices.add(Offer.EXPRESS_LIFT);
        }
        return List.copyOf(choices);
    }
}
