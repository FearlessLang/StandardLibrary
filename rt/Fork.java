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
  private static final AtomicInteger lambdas= new AtomicInteger();
  private static final InheritableThreadLocal<Fork> mine= new InheritableThreadLocal<>();
  private final Fork parent= mine.get();
  private volatile boolean isForgotten= false;
  private final Supplier<Object> e;
  private Thread thread= null;
  private Object res= null;
  private Throwable err= null;
  private Fork(Supplier<Object> e){ this.e= e; }
  private void start(){
    if (running.incrementAndGet() <= most){
      try{ thread = Thread.startVirtualThread(this::run); return; }
      catch (OutOfMemoryError _){}
    }
    running.decrementAndGet();
  }
  private void run(){
    mine.set(this);
    try{ res = e.get(); }
    catch (Throwable t){ err = t; }
    finally{ running.decrementAndGet(); }
  }
  private Object result(){
    if (thread == null){ return e.get(); }
    try{ thread.join(); }
    catch (InterruptedException _){ throw ProcessLocks.interrupted(); }
    return err == null ? res : RunRecursionThread.rethrow(err);
  }
  static Fork current(){ return mine.get(); }
  /// An argument before this one, or before one that started this one after `since`, has failed: so nobody sees what this thread does.
  static boolean isForgotten(Fork since){
    for (var f= mine.get(); f != since; f = f.parent){ if (f.isForgotten){ return true; } }
    return false;
  }
  static void inLambda(int more){ lambdas.addAndGet(more); }
  /// A lambda of a .locked that a forgotten argument is in goes on to its end, also when the main has ended.
  static void awaitLambdas(){ while (lambdas.get() > 0){ sleepUninterruptibly(1); } }
  /// The result is as if `es` were computed one after the other: the error is the one of the first that fails. The ones after it are forgotten: they go on, and nobody sees their results.
  /// They are not interrupted: an interrupt closes the file that the thread is reading, as the jar of a class.
  @SafeVarargs public static Object join(Function<Object[],Object> then, Supplier<Object>... es){
    var forks= Stream.of(es).skip(1).map(Fork::new).toList();
    var res= new Object[es.length];
    try{
      forks.forEach(Fork::start);
      res[0] = es[0].get();
      for (var i= 1; i < es.length; i += 1){ res[i] = forks.get(i-1).result(); }
    }
    catch (Throwable t){ forks.forEach(f -> f.isForgotten = true); throw t; }
    return then.apply(res);
  }
}
