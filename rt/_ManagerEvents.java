package _base;

import static _base.Util.*;

import java.io.ByteArrayOutputStream;
import java.lang.ref.Cleaner;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.function.Function;

/// The list of the events of the answer of one "Follow " or of one "Changes", from the position of its cursor on.
/// The thread that reads the answer holds this object and never the cursor: a cursor that the program no longer holds ends its fearlessMessage.
final class _ManagerEvents{
  private static final Cleaner dropped= Cleaner.create();
  private static final int maxEvents= 100;
  private final String message;
  private final ArrayDeque<Object> events= new ArrayDeque<>();
  private final ByteArrayOutputStream arriving= new ByteArrayOutputStream();
  private long skipped= 0;
  private boolean ended= false;
  final Process p;
  private _ManagerEvents(String message, Process p){ this.message= message; this.p= p; }
  static _ManagerEvents of(Object cursor, String message, Function<String,Object> ofWord){
    var p= _CapManager$18g$0.start(message);
    var in= _CapManager$18g$0.applied(p, message);
    var res= new _ManagerEvents(message, p);
    Thread.ofPlatform().daemon().start(() -> res.read(in, ofWord));
    dropped.register(cursor, p::destroyForcibly);
    return res;
  }
  private void read(_ManagerAnswer in, Function<String,Object> ofWord){
    try{
      for (var t= in.next(); t != null; t = in.next()){
        switch (t){
          case _ManagerAnswer.Word(var w) -> word(ofWord.apply(w));
          case _ManagerAnswer.Text(var bytes) -> text(bytes);
        }
      }
    }
    finally{ ended(); }
  }
  private synchronized void ended(){
    ended = true;
    notifyAll();
  }
  private void word(Object event){
    output(arriving.size());
    add(event);
  }
  private void text(byte[] bytes){
    arriving.writeBytes(bytes);
    output(whole(arriving.toByteArray()));
  }
  private void output(int size){
    if (size == 0){ return; }
    var all= arriving.toByteArray();
    arriving.reset();
    arriving.write(all, size, all.length-size);
    add(FollowEvents$4rk$0.instance.imm$output$1(new _OutputText(Arrays.copyOf(all, size))));
  }
  private static int whole(byte[] bs){
    if (bs[bs.length-1] == '\r'){ return bs.length-1; }
    for (var i= bs.length-1; i >= Math.max(0, bs.length-3); i -= 1){
      var b= Byte.toUnsignedInt(bs[i]);
      if (b < 0x80){ break; }
      if (b >= 0xC0){ return i+(b < 0xE0 ? 2 : b < 0xF0 ? 3 : 4) > bs.length ? i : bs.length; }
    }
    return bs.length;
  }
  private synchronized void add(Object event){
    if (skipped > 0){ skipped -= 1; return; }
    events.addLast(event);
    notifyAll();
    if (events.size() < maxEvents){ return; }
    try{ while (events.size() > maxEvents/2 && p.isAlive()){ wait(10); } }
    catch (InterruptedException e){ throw new Error(e); }
  }
  private Object head(){
    if (events.isEmpty() && ended){ throw nonDetErr("The list of the events of the message \""+_CapManager$18g$0.verb(message)+"\" ended."); }
    return events.peekFirst();
  }
  Object now(){ return awaitUpTo(0); }
  Object tryGet(){
    try{ return ok(now()); }
    catch (NonDeterministic d){ return info(d.i); }
  }
  Object awaitUpTo(long micros){
    var e= await(micros);
    return e == null ? optEmpty() : optSome(e);
  }
  synchronized void next(){ if (events.pollFirst() == null){ skipped += 1; } }
  Object await(long micros){
    DataFiles.notInLambda("The events of the message \""+_CapManager$18g$0.verb(message)+"\" are read in the lambda of a .locked: the main that gives those events could wait for a lock of that .locked.");
    var first= arrived(0);
    if (first != null){ return first; }
    var w= new ProcessLocks.Wait();
    try{
      ProcessLocks.waitForEvent(w);
      return arrived(micros);
    }
    finally{ ProcessLocks.end(w); }
  }
  private synchronized Object arrived(long micros){
    var end= System.nanoTime()+micros*1000;
    try{
      for (var e= head(); e == null; e = head()){
        ProcessLocks.reqNotForgotten(null);
        var left= micros < 0 ? Long.MAX_VALUE : end-System.nanoTime();
        if (left <= 0){ return null; }
        if (Fork.current() != null){ left = Math.min(left, 100_000_000); }
        wait(left/1_000_000, (int)(left%1_000_000));
      }
    }
    catch (InterruptedException _){ throw nonDetErr("The wait for the events of the message \""+_CapManager$18g$0.verb(message)+"\" was interrupted."); }
    return head();
  }
  void stop(){ p.destroyForcibly(); }
}
