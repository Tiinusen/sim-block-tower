package com.simblocktower.k3;

import com.simblocktower.foundation.business.RoomInputBook;
import com.simblocktower.foundation.business.RoomInputInbox.Coverage;
import com.simblocktower.foundation.business.RoomInputInbox.CoveragePresence;
import com.simblocktower.foundation.business.RoomVolumeReadback;
import com.simblocktower.neoforge.NeoForgeCellPort;
import com.simblocktower.neoforge.RoomInputProducer;
import net.minecraft.server.level.ServerLevel;
import java.util.Optional;

/** K3-only candidate bridge to the ordinary producer, not installed by FND. Uses the same
 * physically exercised palette/lifecycle observer; conservatively refuses partial, tainted,
 * missed-Post and rejoin windows. Stable actual-input intervals only, no vanilla prediction. */
public final class RuntimeRoomContinuity implements RoomInputProducer.CoverageObserver {
    private final RegionPaletteObserver observer;private final RoomVolumeReadback room;
    private long throughRaw,lastPost=-1,intervalStart;
    private CoveragePresence lastPresence;
    private Coverage window;
    public RuntimeRoomContinuity(ServerLevel level,NeoForgeCellPort port,RoomVolumeReadback room){this(level,port,room,false);}
    private RuntimeRoomContinuity(ServerLevel level,NeoForgeCellPort port,RoomVolumeReadback room,boolean sharedEvents){this.room=java.util.Objects.requireNonNull(room);observer=new RegionPaletteObserver(level,port,room,false,sharedEvents);}
    /** Candidate factory: use the actual port's typed lifecycle events, with no per-room
     * callback registration or saved observation. Explicit opt-in; production grant remains open. */
    public static RoomInputProducer.CoverageFactory factory(ServerLevel level,NeoForgeCellPort port){return room->new RuntimeRoomContinuity(level,port,room,true);}
    @Override public boolean boundTo(RoomVolumeReadback profile){return room==profile;}
    public void signal(ServerLevel level,int x,int z,boolean load){observer.signal(level,x,z,load);}
    @Override public void sample(long post,long raw){
        window=null;
        if(lastPost>=0&&(post!=lastPost+1||raw<throughRaw)){observer.reset();lastPresence=null;}
        lastPost=post;throughRaw=raw;
        var status=observer.sample(post);
        if(status!=RegionContinuity.Status.LIVE_BASELINE&&status!=RegionContinuity.Status.PARTIAL_PENDING&&status!=RegionContinuity.Status.CLEAN_ABSENT_CANDIDATE){
            lastPresence=null;if(!observer.capturePhysicalActual(post))return;
            status=observer.status();
        }
        var presence=switch(status){case CLEAN_ABSENT_CANDIDATE->CoveragePresence.ABSENT;case LIVE_BASELINE->CoveragePresence.LIVE;default->null;};
        if(presence==null){lastPresence=null;return;}
        if(lastPresence!=presence){intervalStart=raw;lastPresence=presence;}
        var condition=observer.baselineCondition().orElseThrow()==RegionContinuity.BaselineCondition.FUNCTIONAL?RoomInputBook.Condition.FUNCTIONAL:RoomInputBook.Condition.BLOCKED;
        window=new Coverage(intervalStart,raw,condition,presence);
    }
    @Override public Optional<Coverage> at(long observedRaw){return window!=null&&window.throughRaw()==observedRaw&&observer.coverageStillClean()?Optional.of(window):Optional.empty();}
    @Override public void reset(){observer.reset();window=null;lastPost=-1;lastPresence=null;}
    public RegionContinuity.Status status(){return observer.status();}
}
