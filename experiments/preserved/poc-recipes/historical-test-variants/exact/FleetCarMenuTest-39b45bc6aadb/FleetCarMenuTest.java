import java.util.*;
import java.util.stream.*;
import com.simblocktower.core.*;
import com.simblocktower.core.FleetCarMenu.Tone;
public final class FleetCarMenuTest {
 static void ok(boolean b,String msg){if(!b)throw new AssertionError(msg);}
 public static void main(String[] args){
  var floors=IntStream.rangeClosed(-1,28).boxed().toList();var cfg=new FleetCarConfig();cfg.setHome(0,floors);cfg.toggle(2,floors);cfg.direction=FleetCarConfig.Direction.UP;
  var buttons=FleetCarMenu.build(1,8,cfg,floors,false,"Dormant").buttons();
  ok(FleetCarMenu.COLUMNS==6&&buttons.size()==36,"six controls + all 30 floors");
  ok(buttons.get(0).command().equals("cars 8 0")&&buttons.get(4).command().equals("cars 2 0"),"wrap and next");
  ok(buttons.get(2).tone()==Tone.SELECTED,"selected direction");
  var grid=buttons.subList(6,buttons.size());
  ok(grid.stream().allMatch(b->b.label().length()<=3),"compact floor labels");
  ok(grid.stream().map(FleetCarMenu.Button::label).distinct().count()==30,"one per floor");
  ok(grid.get(1).tone()==Tone.HOME&&grid.get(1).command().equals("cars 1 0"),"home protected");
  ok(grid.get(3).tone()==Tone.DISABLED&&grid.get(3).command().equals("carstop 1 2"),"disabled toggle");
  ok(buttons.get(5).command().equals("cars 1 1"),"home mode switch");
  var home=FleetCarMenu.build(8,8,cfg,floors,true,"Active").buttons();
  ok(home.size()==35&&home.get(4).command().equals("cars 1 1"),"home wraps and excludes disabled");
  ok(home.get(5).command().equals("cars 8 0"),"return to stops");
  ok(home.subList(6,35).stream().allMatch(b->b.command().startsWith("carhome 8 ")),"home selection");
  ok(FleetCarMenu.build(1,1,new FleetCarConfig(),List.of(-1,0,15,30,45,60,75,90),false,"Dormant").buttons().size()==14,"express");
  ok(FleetCarMenu.build(1,1,new FleetCarConfig(),List.of(0),false,"Dormant").buttons().get(6).tone()==Tone.HOME,"single stop");
  System.out.println("PASS compact Cars dialog: 30 stops in five rows, direction, wrap, home grid, express, single stop");
 }
}
