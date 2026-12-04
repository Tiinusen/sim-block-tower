package com.simblocktower.fnd;
import com.simblocktower.foundation.journal.JournalStore;
import java.io.*;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
/** Test-only instrumentation of a real FileJournal. Never installed by the normal product. */
final class ProbeStore implements JournalStore {
    private final JournalStore real;private final AtomicBoolean fail=new AtomicBoolean();
    static final class Hold {final CountDownLatch entered=new CountDownLatch(1),release=new CountDownLatch(1);}
    private volatile Hold hold;volatile Thread writer;
    ProbeStore(JournalStore real){this.real=real;}
    Hold holdNext(){if(hold!=null)throw new IllegalStateException("already holding");return hold=new Hold();}
    void failNext(){fail.set(true);}
    void release(){var h=hold;if(h!=null)h.release.countDown();}
    public List<Transaction> readAll()throws IOException{return real.readAll();}
    public void replay(java.util.function.Consumer<Transaction> receiver)throws IOException{real.replay(receiver);}
    public void replayState(java.util.function.LongConsumer base, java.util.function.Consumer<com.simblocktower.foundation.journal.Event> restore, java.util.function.Consumer<Transaction> receiver)throws IOException{real.replayState(base,restore,receiver);}
    public void append(Transaction tx)throws IOException{writer=Thread.currentThread();var h=hold;if(h!=null){h.entered.countDown();try{if(!h.release.await(120,TimeUnit.SECONDS))throw new IOException("TEST_HOLD_DEADLINE");}catch(InterruptedException e){Thread.currentThread().interrupt();throw new IOException(e);}finally{hold=null;}}if(fail.getAndSet(false))throw new IOException("TEST_INJECTED_FAIL_BEFORE_APPEND");real.append(tx);}
    public void close()throws IOException{real.close();}
}
