package com.simblocktower.core;
import java.util.*;
/** One floor button per station; reuse the grid for home selection. */
public final class FleetCarMenu {
    private FleetCarMenu() {}
    public static final int COLUMNS=6, BUTTON_WIDTH=46;
    public enum Tone { NORMAL, SELECTED, ENABLED, DISABLED, HOME }
    public record Button(String label,String command,Tone tone) {}
    public record View(String title,List<Button> buttons) {}
    public static View build(int number,int count,FleetCarConfig config,Collection<Integer> built,boolean homeMode,String status){
        if(number<1||number>count||count>8||built.isEmpty())throw new IllegalArgumentException("Invalid car menu");
        int mode=homeMode?1:0,home=config.home(built);
        SortedSet<Integer> allowed=config.stops(built);
        List<Button> buttons=new ArrayList<>();
        int prev=number==1?count:number-1,next=number==count?1:number+1;
        buttons.add(new Button("◀","cars "+prev+" "+mode,Tone.NORMAL));
        for(var direction:FleetCarConfig.Direction.values()){
            String label=switch(direction){case BOTH->"Both";case UP->"Up";case DOWN->"Down";};
            buttons.add(new Button(label,"cardirection "+number+" "+direction.name(),config.direction==direction?Tone.SELECTED:Tone.NORMAL));
        }
        buttons.add(new Button("▶","cars "+next+" "+mode,Tone.NORMAL));
        buttons.add(new Button(homeMode?"Stops":"Home","cars "+number+" "+(homeMode?0:1),Tone.NORMAL));
        for(int floor:new TreeSet<>(built)){
            if(homeMode&&!allowed.contains(floor))continue;
            Tone tone=floor==home?Tone.HOME:allowed.contains(floor)?Tone.ENABLED:Tone.DISABLED;
            String command=homeMode?"carhome "+number+" "+floor:floor==home?"cars "+number+" 0":"carstop "+number+" "+floor;
            buttons.add(new Button(LiftStopRules.label(floor),command,tone));
        }
        return new View("Car "+number+"/"+count+" · "+(homeMode?"Choose home":"Stops")+" · Home "+LiftStopRules.label(home)+" · "+status,List.copyOf(buttons));
    }
}
