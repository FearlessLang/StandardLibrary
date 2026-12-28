package _base;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Supplier;

public interface Norm$o$1 extends _base.Sealed$2o$0{
  default Object imm$get$0(){
    throw new AssertionError("Uncallable method: Norm$o$1.imm$get$0 on "+this.getClass().getName());
  }
  default Object read$as$1(Object p0){ return this; }
  default Object imm$as$1(Object p0){ return this; }
  static Norm$o$1 of(Object o){ return new Norm(o); }
  interface Own{ Object _norm(); }
}
final class Norm implements Norm$o$1{
  final Object get;//fearless will guarantee that T is always deeply immutable
  Norm(Object get){ this.get= get; }
  @Override public Object imm$get$0(){return get; }
}
final class Entry{
  private final CompletableFuture<Object> ready= new CompletableFuture<>();
  private volatile boolean broken= false;
  Object computeNow(Supplier<Object> s){
    try{ var res= s.get(); ready.complete(res); return res; }
    catch (Throwable t){ ready.completeExceptionally(t); throw t; }//Compiles in Java 24
  }
  Object joinWait(Supplier<Object> s){
    if (ready.isDone() || !broken){
      try{ return ready.get(1, TimeUnit.SECONDS); }
      catch (TimeoutException _){ broken = true; }
      catch (ExecutionException ex){ return sneakyThrow(ex.getCause()); }
      catch (InterruptedException ex){
        Thread.currentThread().interrupt();
        throw new RuntimeException(ex);
      }
    }
    var res= s.get();
    return ready.isDone() ? joinWait(s) : res;//return the more normalized if possible
  }
  @SuppressWarnings("unchecked")
  private static <E extends Throwable,T> T sneakyThrow(Throwable t) throws E{ throw (E)t; }
}
