package _base;

import static _base.Util.*;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;

/// An argument of a parallel call of `ForkJoin`. When enough of them are running, the next ones wait for their turn.
/// Each one has a new virtual thread: a new thread inherits the lambda of a `.locked` that its creator is in, and a pooled one does not.
public final class Fork{
  private static final int most= Runtime.getRuntime().availableProcessors();
  private static final AtomicInteger running= new AtomicInteger();
  private final Supplier<Object> e;
  private final Thread thread;
  private Object res= null;
  private Throwable err= null;
  private Fork(Supplier<Object> e){
    this.e= e;
    if (running.incrementAndGet() <= most){ thread= Thread.startVirtualThread(this::run); return; }
    running.decrementAndGet();
    thread= Thread.currentThread();
  }
  private void run(){
    try{ res = e.get(); }
    catch (Throwable t){ err = t; }
    finally{ running.decrementAndGet(); }
  }
  private Object result(){
    if (thread == Thread.currentThread()){ return e.get(); }
    try{ thread.join(); }
    catch (InterruptedException _){ throw nonDetErr("A wait of this program was interrupted."); }
    return err == null ? res : RunRecursionThread.rethrow(err);
  }
  /// The result is as if `es` were computed one after the other: the error is the one of the first that fails. The ones after it go on, and nobody sees their results.
  /// They are not interrupted: an interrupt closes the file that the thread is reading, as the jar of a class.
  @SafeVarargs public static Object join(Function<Object[],Object> then, Supplier<Object>... es){
    var forks= Stream.of(es).skip(1).map(Fork::new).toList();
    var res= new Object[es.length];
    res[0] = es[0].get();
    for (var i= 1; i < es.length; i += 1){ res[i] = forks.get(i-1).result(); }
    return then.apply(res);
  }
}
