package com.simblocktower.foundation.world;
import java.util.*;
import static com.simblocktower.foundation.core.Ids.text;
/** Lifecycle callbacks only invalidate and enqueue; later safe server ticks sample authoritative availability. */
public final class ChunkObservationGate {
    public record Key(String dimension,int x,int z){public Key{text(dimension);}}
    public record Ticket(Key key,UUID session,long generation){}
    public enum State { UNKNOWN, ABSENT, BLOCK_DATA, ENTITY_TICKING }
    public record View(long generation,State state){}
    private final Thread owner=Thread.currentThread();
    private final UUID session=UUID.randomUUID();
    private final Map<Key,View> views=new HashMap<>();
    private final LinkedHashSet<Key> pending=new LinkedHashSet<>();
    private long serial;
    private void thread(){if(Thread.currentThread()!=owner)throw new IllegalStateException("server-thread only");}
    /** Observe lifecycle notification, not world data. Invalidates stale tokens immediately. */
    public void invalidate(Key key){thread();serial=Math.addExact(serial,1);views.put(key,new View(serial,State.UNKNOWN));pending.add(key);}
    public List<Ticket> take(int budget){thread();if(budget<0)throw new IllegalArgumentException();var result=new ArrayList<Ticket>();var it=pending.iterator();while(result.size()<budget&&it.hasNext()){var key=it.next();result.add(new Ticket(key,session,views.get(key).generation()));it.remove();}return List.copyOf(result);}
    /** Only a later safe-tick probe may publish. A stale event/probe cannot reopen access. */
    public boolean publish(Ticket ticket,State actual){thread();Objects.requireNonNull(actual);var old=views.get(ticket.key());if(!session.equals(ticket.session())||old==null||old.generation()!=ticket.generation()||old.state()!=State.UNKNOWN)return false;views.put(ticket.key(),new View(old.generation(),actual));if(actual==State.UNKNOWN)pending.add(ticket.key());return true;}
    /** Final observation owner retired this key. Global session serial prevents ABA on re-watch,
     * without retaining a tombstone for every previously observed chunk. No world load or write. */
    public void release(Key key){thread();views.remove(key);pending.remove(key);}
    public record Metrics(int tracked,int pending){}
    public Metrics metrics(){thread();return new Metrics(views.size(),pending.size());}
    public View view(Key key){thread();return views.getOrDefault(key,new View(0,State.UNKNOWN));}
    public boolean permits(Ticket ticket,boolean body){var view=view(ticket.key());return session.equals(ticket.session())&&view.generation()==ticket.generation()&&(view.state()==State.ENTITY_TICKING||!body&&view.state()==State.BLOCK_DATA);}
}
