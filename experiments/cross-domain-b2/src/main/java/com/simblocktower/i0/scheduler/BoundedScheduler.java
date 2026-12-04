package com.simblocktower.i0.scheduler;
import com.simblocktower.i0.core.*;
import java.util.*;
/** Fair bounded claim of due IDs. Driver handles acknowledgement and durable reschedule. */
public final class BoundedScheduler {
    public record Job(OperationId id,TowerId tower,long dueTick) {
        public Job { if(id==null||tower==null||dueTick<0)throw new IllegalArgumentException(); }
    }
    private final Map<OperationId,Job> jobs=new LinkedHashMap<>();
    private final ArrayDeque<TowerId> rotation=new ArrayDeque<>();
    public BoundedScheduler(Collection<Job> restored){for(Job j:restored)schedule(j);}
    public boolean schedule(Job job){
        Job old=jobs.putIfAbsent(job.id(),job);
        if(old!=null){if(!old.equals(job))throw new IllegalArgumentException("OPERATION_ID_REUSE");return false;}
        if(!rotation.contains(job.tower()))rotation.add(job.tower());return true;
    }
    public List<Job> due(long tick,int budget){
        if(tick<0||budget<0)throw new IllegalArgumentException();
        List<Job> claimed=new ArrayList<>();
        int examined=0;
        while(claimed.size()<budget&&!rotation.isEmpty()&&examined<rotation.size()){
            TowerId tower=rotation.removeFirst();rotation.addLast(tower);examined++;
            Job best=jobs.values().stream().filter(j->j.tower().equals(tower)&&j.dueTick()<=tick)
                .min(Comparator.comparingLong(Job::dueTick).thenComparing(j->j.id().value())).orElse(null);
            if(best!=null){claimed.add(best);jobs.remove(best.id());examined=0;}
        }
        return List.copyOf(claimed);
    }
    public List<Job> snapshot(){return List.copyOf(jobs.values());}
}
