package _base;

import static _base.Util.*;

import java.io.ByteArrayOutputStream;
import java.lang.ref.Cleaner;
import java.util.ArrayDeque;
import java.util.function.Function;

/// The list of the events of the answer of one "Follow " or of one "Changes", from the position of its cursor on.
/// The thread that reads the answer holds this object and never the cursor: a cursor that the program no longer holds ends its fearlessMessage.
final class _ManagerEvents{
  private static final Cleaner dropped= Cleaner.create();
  private final String message;
  private final ArrayDeque<Object> events= new ArrayDeque<>();
  private final ByteArrayOutputStream line= new ByteArrayOutputStream();
  private long skipped= 0;
  private boolean ended= false;
  final Process p;
  private _ManagerEvents(String message, Process p){ this.message= message; this.p= p; }
  static _ManagerEvents of(Object cursor, String message, Function<String,Object> ofWord){
    var p= _CapManager$18g$0.start(message);
    var in= new _ManagerAnswer(p.getInputStream());
    var first= in.next();
    if (!(first instanceof _ManagerAnswer.Word(var w))){ throw _CapManager$18g$0.ended(p, message); }
    if (w.equals("Refused\n")){
      var text= new ByteArrayOutputStream();
      for (var t= in.next(); t instanceof _ManagerAnswer.Text(var b); t = in.next()){ text.writeBytes(b); }
      throw nonDetErr(InputFile.portable(text.toString(java.nio.charset.StandardCharsets.UTF_8)));
    }
    if (!w.equals("Applied\n")){ throw _CapManager$18g$0.ended(p, message); }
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
          case _ManagerAnswer.Text(var bytes) -> { for (var b : bytes){ text(b); } }
        }
      }
    }
    finally{ ended(); }
  }
  private synchronized void ended(){
    ended = true;
    notifyAll();
  }
  /// A line is the text up to an end of line, also when that text is empty; text with no end of line before a word is a line too.
  private synchronized void word(Object event){
    if (line.size() != 0){ line(); }
    add(event);
  }
  private synchronized void text(byte b){
    if (b != '\n'){ line.write(b); return; }
    line();
  }
  private void line(){
    add(FollowEvents$4rk$0.instance.imm$output$1(new _OutputLine(line.toByteArray())));
    line.reset();
  }
  private synchronized void add(Object event){
    if (skipped > 0){ skipped -= 1; return; }
    events.addLast(event);
    notifyAll();
  }
  private Object head(){
    if (events.isEmpty() && ended){ throw nonDetErr("The list of the events of the message \""+_CapManager$18g$0.verb(message)+"\" ended."); }
    return events.peekFirst();
  }
  synchronized Object now(){
    var e= head();
    return e == null ? optEmpty() : optSome(e);
  }
  synchronized void next(){ if (events.pollFirst() == null){ skipped += 1; } }
  synchronized Object await(long micros){
    var end= System.nanoTime()+micros*1000;
    try{
      for (var e= head(); e == null; e = head()){
        if (micros < 0){ wait(); continue; }
        var left= end-System.nanoTime();
        if (left <= 0){ return null; }
        wait(left/1_000_000, (int)(left%1_000_000));
      }
    }
    catch (InterruptedException _){ throw nonDetErr("The wait for the events of the message \""+_CapManager$18g$0.verb(message)+"\" was interrupted."); }
    return head();
  }
  synchronized Object inProgress(){ return new _OutputLine(events.isEmpty() && skipped == 0 ? line.toByteArray() : new byte[0]); }
  void stop(){ p.destroyForcibly(); }
}
