import com.simblocktower.foundation.SimulationRoot;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.FileJournal;
import com.simblocktower.foundation.scheduler.DurableScheduler;
import java.nio.file.Path;
import java.util.UUID;
/** Compile against original I0.2d only, not I0.3. */
public final class ExportI02dCheckpoint {
    public static void main(String[] args) throws Exception {
        try (var root=new SimulationRoot(new FileJournal(Path.of(args[0])))) {
            root.scheduler.schedule(new DurableScheduler.Job(new OperationId(new UUID(42,1)),new TowerId(new UUID(42,2)),123,"legacy-fixture"));
            root.exportCheckpoint(Path.of(args[1]));
        }
    }
}
