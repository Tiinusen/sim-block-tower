import com.simblocktower.core.Geometry;

/** Regression: the original R5 implementation wrongly used placed core Y-2,
 * creating a one-block-deep trench around every deployed tower.
 */
public final class LobbyElevationTest {
    private static int checks;
    private static void assertEquals(int expected, int actual, String description){
        checks++;
        if (expected != actual) throw new AssertionError(description+": expected "+expected+", got "+actual);
    }
    public static void main(String[] args){
        // Standard Superflat: grass is Y=63, its top is Y=64.
        assertEquals(63,Geometry.lobbyYFromPlacedCore(64),"superflat surface block");
        assertEquals(64,Geometry.lobbyYFromPlacedCore(64)+1,"lobby and grass top align");
        // Ordinary Minecraft landscape with a different surface elevation.
        assertEquals(88,Geometry.lobbyYFromPlacedCore(89),"hillside surface block");
        assertEquals(89,Geometry.lobbyYFromPlacedCore(89)+1,"hillside top aligns");
        // Must be safe for valid negative world levels, too.
        assertEquals(-10,Geometry.lobbyYFromPlacedCore(-9),"negative height surface");
        // Height underflow is an error, not a wraparound into the world.
        try { Geometry.lobbyYFromPlacedCore(Integer.MIN_VALUE);
              throw new AssertionError("expected overflow guard"); }
        catch (ArithmeticException expected) { checks++; }
        System.out.println("PASS "+checks+" lobby-elevation regression checks.");
    }
}
