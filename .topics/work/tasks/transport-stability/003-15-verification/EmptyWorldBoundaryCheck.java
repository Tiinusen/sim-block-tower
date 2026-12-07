import com.simblocktower.foundation.SimulationRoot;
import com.simblocktower.foundation.journal.FileJournal;
import com.simblocktower.foundation.journal.SaveIdentity;
import java.nio.file.*;
import java.util.*;
import java.util.random.RandomGenerator;

/** Real canonical Foundation journal/owner and async seal path, not native Minecraft. */
public final class EmptyWorldBoundaryCheck {
    private static final String DIGEST="e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855";
    private static void need(boolean value,String what){if(!value)throw new AssertionError(what);}
    public static void main(String[] args)throws Exception{
        Path out=Path.of(args[0]);Files.createDirectory(out);Path journal=out.resolve("world.journal");
        UUID save=UUID.randomUUID();Optional<SaveIdentity.WorldBoundary> prior=Optional.empty();
        for(int boot=1;boot<=2;boot++){
            long start,matched=prior.map(SaveIdentity.WorldBoundary::sequence).orElse(0L);
            String matchedSession=prior.map(b->b.session().toString()).orElse("none");
            try(var root=new SimulationRoot(new FileJournal(journal),RandomGenerator.getDefault(),null,new SaveIdentity.WorldStartup(save,prior,boot==1))){
                need(root.saveIdentity.matchedStartupBoundary().equals(prior),"exact startup boundary");
                start=root.sequence();need(start==(boot==1?3:6),"unexpected startup sequence");
                var lane=root.enableRuntime(128);
                for(int post=0;post<200;post++)lane.pump();
                need(root.sequence()==start,"idle root mutated");
                lane.cancelQueuedForShutdown();var ticket=lane.sealWorldAfterDrain(root.saveIdentity,DIGEST).orElseThrow();
                long until=System.nanoTime()+10_000_000_000L;
                while(!lane.idle()){lane.pump();if(System.nanoTime()>until)throw new AssertionError("seal deadline");Thread.sleep(1);}
                prior=Optional.of(ticket.value());need(root.sequence()==prior.orElseThrow().sequence(),"exact final seal");
            }
            var boundary=prior.orElseThrow();Files.copy(journal,out.resolve("boot-"+boot+".journal"));
            String log="SBT_ACTIVATION mod_loaded\nSBT_ACTIVATION bound save="+save+" sequence="+start+" matched_sequence="+matched+" matched_session="+matchedSession+"\nSBT_ACTIVATION first_post save="+save+"\nSBT_ACTIVATION seal_ack_and_close save="+save+" sequence="+boundary.sequence()+" posts=200\n";
            // Deliberately generated local log vocabulary: does not claim native observation.
            Files.writeString(out.resolve("boot-"+boot+".model-log.txt"),log,StandardOpenOption.CREATE_NEW);
            System.out.println("FOUNDATION_ONLY boot="+boot+" start="+start+" seal="+boundary.sequence()+" save="+save);
        }
    }
}
