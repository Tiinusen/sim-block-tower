import com.simblocktower.core.*;
import java.nio.file.*;
/** Actual R7.52 v17 bytes, not a simulated v18 record with altered flags. */
public final class LegacyReceptionMigrationTest {
 public static void main(String[] args)throws Exception{
  var u=BinaryStore.load(Path.of("tests/fixtures/r752-v17-reception.dat"));
  if(u.towers.size()!=1)throw new AssertionError("old tower missing");
  var t=u.towers.values().iterator().next();
  if(!"Old Reception".equals(t.name)||!t.receptionBuilt||t.receptionStyle!=1
      ||t.money.balance()!=3734||t.minX!=66||t.maxX!=76)
   throw new AssertionError("v17 reading changed older tower's state");
  var out=Files.createTempFile("sbt-v18-migration",".dat");
  try{BinaryStore.save(out,u);var again=BinaryStore.load(out).towers.values().iterator().next();
   if(again.receptionStyle!=1||!again.receptionBuilt||again.money.balance()!=3734)
    throw new AssertionError("v18 roundtrip changed old reception");
  }finally{Files.deleteIfExists(out);Files.deleteIfExists(out.resolveSibling(out.getFileName()+".bak"));}
  System.out.println("PASS legacy R7.52 v17 reception -> v18: no auto-remodel, coins intact");
 }
}
