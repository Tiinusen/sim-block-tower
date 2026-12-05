package com.simblocktower.foundation.journal;
import java.util.*;
/** Owner-thread plan. Its value becomes observable only after the journal ACK. */
public record Transition<T>(List<Event> events,T value,Runnable afterInstall) {
    public Transition { events=List.copyOf(events); Objects.requireNonNull(afterInstall); }
    public static <T> Transition<T> done(T value){return new Transition<>(List.of(),value,()->{});}
    public static <T> Transition<T> of(T value,Event... events){return of(value,List.of(events));}
    public static <T> Transition<T> of(T value,List<Event> events){return new Transition<>(events,value,()->{});}
    public Transition<T> after(Runnable callback){Objects.requireNonNull(callback);return new Transition<>(events,value,()->{afterInstall.run();callback.run();});}
}
