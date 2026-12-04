import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.RoomTemplate.Material;
import com.simblocktower.core.ShellPlacement.*;
import com.simblocktower.core.TowerWorld.*;
import com.sun.source.util.JavacTask;
import javax.tools.*;
import java.nio.file.*;
import java.util.*;

/** R7.23: a WHOLE outer wall must still offer Buy Land; a former outer wall
 * must be removable after expansion and targetable from BOTH adjacent sides.
 * Source/UI checks are not a real NeoForge compilation.
 */
public final class R723ShellContextRegressionTest {
    static int checks;
    static void check(boolean b,String msg){checks++;if(!b)throw new AssertionError(msg);}
    static final class World implements WorldView {
        final Map<Pos,Material> map=new HashMap<>();
        public Material read(Pos p){return map.getOrDefault(p,Material.AIR);}
        public boolean canPlace(Pos p,Material m){return read(p)==Material.AIR;}
        public void put(Pos p,Material m){if(m==Material.AIR)map.remove(p);else map.put(p,m);}
        void put(Map<Pos,Material> planned){map.putAll(planned);}
    }
    private static int start(String source,String fragment){int i=source.indexOf(fragment);check(i>=0,"source missing "+fragment);return i;}
    public static void main(String[] args)throws Exception{
        Universe game=new Universe();Tower tower=game.create(UUID.randomUUID(),"Shell edge",new Pos(10,80,25),-64,1000);
        World world=new World();int z=tower.frontZ();
        var right=new Selection(Face.RIGHT,tower.maxX,tower.minX,tower.maxX);
        world.put(ShellPlacement.wallWithFooting(tower,0,right));
        int oldBoundary=tower.maxX;
        check(ShellPlacement.complete(ShellPlacement.wallWithFooting(tower,0,right),world),
            "edge wall including footing starts fully intact");
        var markerInside=new Pos(oldBoundary-1,81,z+8);
        var selected=ShellPlacement.locate(tower,0,markerInside,world);
        check(selected.face()==Face.RIGHT&&selected.wallX()==oldBoundary,
            "finished RIGHT boundary selected without mining a block");
        // The lobby boundary offers NEW land regardless of wall completion.
        var buy=LandPolicy.quote(tower,LandPolicy.Side.RIGHT,3);
        LandPolicy.applyPaidClaim(tower,buy);
        check(tower.maxX==oldBoundary+3,"actual purchased land expansion");
        selected=ShellPlacement.locate(tower,0,markerInside,world);
        check(selected.face()==Face.RIGHT&&selected.wallX()==oldBoundary,
            "old boundary is now an INTERIOR divider, still selected from inside");
        check(selected.wallX()!=tower.maxX,"old divider is NOT the new plot boundary");
        var markerOutside=new Pos(oldBoundary+1,81,z+8);
        selected=ShellPlacement.locate(tower,0,markerOutside,world);
        check(selected.face()==Face.LEFT&&selected.wallX()==oldBoundary,
            "old divider selected from OUTSIDE even though x is right of core");
        check(ShellPlacement.complete(ShellPlacement.wallWithFooting(tower,0,selected),world),
            "complete divider is eligible for the Destroy Wall command");
        var newEdge=ShellPlacement.locate(tower,0,new Pos(tower.maxX-1,81,z+8),world);
        check(newEdge.face()==Face.RIGHT&&newEdge.wallX()==tower.maxX,
            "new empty boundary selects Build Wall + Buy Land independently");
        // Partial damage should still select wall based on 44 matching cells.
        Pos missing=new Pos(oldBoundary,83,z+7);
        world.map.remove(missing);
        check(ShellPlacement.locate(tower,0,markerOutside,world).wallX()==oldBoundary,
            "one damaged wall cell must not redirect Shell Block away from a real wall");
        world.map.put(missing,Material.WALL);
        check(ShellPlacement.locate(tower,1,markerOutside.plus(0,5,0),world).face()==Face.LEFT
            || ShellPlacement.locate(tower,1,markerOutside.plus(0,5,0),world).face()==Face.RIGHT,
            "upper-floor selectors do not accidentally allow lobby-only land purchase");
        // The ACTUAL menu dispatch must check side actions BEFORE the terminal
        // 'enclosed' branch. A complete shell is not a reason to hide land.
        String adapter=Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/SimBlockTowerMod.java"));
        int menu=start(adapter,"private void showContextShell(");
        int end=start(adapter,"private static boolean finishedShellPiece(");
        String body=adapter.substring(menu,end);
        check(body.indexOf("if(sel.side())") < body.indexOf("ShellPlacement.enclosed("),
            "side boundary actions are evaluated BEFORE complete-shell actions");
        check(body.contains("if(edge&&context.floor()==0)"),"land controls on lobby outer boundaries only");
        check(body.contains("built||structuralConflict"),
            "room/shaft ownership hides Buy Wall, but MUST NOT hide Buy Land");
        check(body.contains("shell_r73_side_destroy")&&body.contains("shell_r73_side_edge_done"),
            "finished INTERIOR wall offers demolition; finished BOUNDARY offers land");
        check(adapter.contains("Only a former interior end wall can be removed")
            &&adapter.contains("A registered room still uses this wall"),
            "server independently rejects demolition of a live boundary or room-owned wall");
        check(adapter.contains("sel.wallX()==t.minX||sel.wallX()==t.maxX"),
            "purchase code never permits tearing down actual outer wall");
        String resource="src/main/resources/data/simblocktower/dialog/";
        String land=Files.readString(Path.of(resource+"shell_r73_side_edge_done.json"));
        String erase=Files.readString(Path.of(resource+"shell_r73_side_destroy.json"));
        String build=Files.readString(Path.of(resource+"shell_r73_side_edge_build.json"));
        check(land.contains("Buy Land")&&!land.contains("Buy Wall"),
            "complete boundary action is LAND even if wall is intact");
        check(build.contains("Buy Land")&&build.contains("Buy Wall"),
            "incomplete owned boundary can offer BOTH wall and land purchases");
        check(erase.contains("Destroy Wall")&&!erase.contains("Buy Land"),
            "finished interior wall offers actual demolition");
        for(String base:List.of("shell_r73_side_edge_done","shell_r73_side_destroy"))
            for(String component:List.of("floor","ceiling")){
                String name=base+"_"+component;
                String dialog=Files.readString(Path.of(resource+name+".json"));
                check(dialog.contains(component.equals("floor")?"Buy Floor":"Buy Ceiling"),
                    "complete side wall still offers next "+component+" purchase");
                check(dialog.contains(base.equals("shell_r73_side_edge_done")?"Buy Land":"Destroy Wall"),
                    "the second contextual action is NOT hidden by the "+component+" option");
                if(base.equals("shell_r73_side_edge_done"))
                    for(int n=1;n<=7;n++)check(Files.readString(Path.of(
                        resource+name+"_pref"+n+".json")).contains("\"initial\": "+n),
                        "land purchase preference "+n+" persists in composite "+name);
            }
        check(adapter.contains("shell_r73_side_edge_done_floor")
                &&adapter.contains("shell_r73_side_edge_done_ceiling"),
            "composite land dialogs participate in server's last-choice pref lookup");
        // Parsing these files with javac proves their grammar remains valid,
        // but does not replace Windows NeoForge Java 25 compilation.
        JavaCompiler compiler=ToolProvider.getSystemJavaCompiler();
        check(compiler!=null,"javac available");
        DiagnosticCollector<JavaFileObject> diagnostics=new DiagnosticCollector<>();
        try(StandardJavaFileManager fm=compiler.getStandardFileManager(diagnostics,null,null)){
            var units=fm.getJavaFileObjectsFromStrings(List.of(
                "src/main/java/com/simblocktower/core/ShellPlacement.java",
                "src/main/java/com/simblocktower/minecraft/SimBlockTowerMod.java"));
            JavacTask parse=(JavacTask)compiler.getTask(null,fm,diagnostics,List.of("-proc:none"),null,units);
            for(var unused:parse.parse())checks++;
        }
        check(diagnostics.getDiagnostics().stream().noneMatch(d->d.getKind()==Diagnostic.Kind.ERROR),
            "Java source parser found invalid syntax: "+diagnostics.getDiagnostics());
        System.out.println("PASS "+checks+" R7.23 shell land/obsolete-wall context checks");
    }
}
