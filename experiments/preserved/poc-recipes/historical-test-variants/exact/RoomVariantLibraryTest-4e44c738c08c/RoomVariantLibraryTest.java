import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.TowerWorld.Tower;
import java.nio.file.*;
import java.util.*;
/** Validates that CUSTOM is a portable design, not a new rent-bearing room. */
public final class RoomVariantLibraryTest {
 static int n;static void ok(boolean b,String m){n++;if(!b)throw new AssertionError(m);}
 public static void main(String[]a)throws Exception {
  Tower t=new Tower(UUID.randomUUID(),UUID.randomUUID(),"Design A",new Pos(0,64,8),10000,48);
  t.maxX=t.core.x()+25;
  var area=RoomDesignScan.custom(t,0,t.core.x()+t.entranceHalfWidth+2,6);
  ok(area.kind().equals("CUSTOM")&&area.width()==6,"custom design arbitrary legal width");
  var reader=(RoomDesignScan.Reader)p->new RoomDesignScan.Sample(p.y()%2==0?"minecraft:stone_bricks":"minecraft:air",false,false);
  Path tmp=Files.createTempDirectory("sbt-variants");
  Path one=RoomDesignScan.saveVariant(tmp,t,area,"my house",reader);
  ok(Files.exists(one)&&one.getFileName().toString().endsWith(".json"),"shareable file exists");
  Path renamed=RoomDesignScan.saveVariant(tmp,t,area,"another title",reader);
  ok(one.equals(renamed),"same design never duplicated with different name");
  Tower shifted=new Tower(UUID.randomUUID(),UUID.randomUUID(),"Design B",new Pos(100,94,8),10000,48);
  shifted.maxX=shifted.core.x()+25;
  var shiftedArea=RoomDesignScan.custom(shifted,0,shifted.core.x()+shifted.entranceHalfWidth+2,6);
  Path two=RoomDesignScan.saveVariant(tmp,shifted,shiftedArea,"a third name",reader);
  ok(one.equals(two),"normalized design independent of tower/world/location");
  String json=Files.readString(one);
  ok(!json.contains("Design A")&&!json.contains(t.id.toString())&&!json.contains("blockEntity"),"export excludes tower identities and NBT");
  ok(!json.contains("\"z\":14")&&!json.contains("\"z\":15")&&!json.contains("\"z\":16"),"shared corridors and rear facade not copied");
  ok(json.contains("simblocktower-room-variant-v2"),"explicit safe interior-only schema");
  ok(!json.contains("\"z\":0"),"shared front facade must never enter a portable room blueprint");
  ok(!json.contains("\"y\":0")&&!json.contains("\"y\":4"),
      "shared lower deck and upper roof must not be copied as room interior");
  ok(json.contains("\"y\":1")&&json.contains("\"z\":1"),
      "real interior furnishing cells must remain present");
  try{RoomDesignScan.custom(t,0,t.minX-1,3);throw new AssertionError("outside land");}
  catch(IllegalArgumentException expected){n++;}
  try{RoomDesignScan.custom(t,0,t.core.x(),4);throw new AssertionError("entrance");}
  catch(IllegalArgumentException expected){n++;}
  System.out.println("PASS "+n+" portable CUSTOM design and deduplication checks");
 }
}
