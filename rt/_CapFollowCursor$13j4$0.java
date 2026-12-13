package _base;

import static _base.Util.*;

public final class _CapFollowCursor$13j4$0 implements CapFollowCursor$13j4$0{
  private final _ManagerEvents events;
  _CapFollowCursor$13j4$0(String message){ events= _ManagerEvents.of(this, message, _CapFollowCursor$13j4$0::event); }
  private static Object event(String word){
    var f= FollowEvents$4rk$0.instance;
    if (word.equals("CompileError\n")){ return f.imm$compileError$0(); }
    if (word.equals("Terminated\n")){ return f.imm$terminated$0(); }
    if (word.startsWith("Compile ")){ return f.imm$compile$0(); }
    assert word.startsWith("Run ");
    return f.imm$run$1(strOf(word.split(" ")[3], "The main of a \"Run \""));
  }
  static long micros(Object time){
    var t= natToLong(((Duration$ao$0)time).read$get$0());
    return t < 0 || t > Long.MAX_VALUE/2000 ? -1 : t;
  }
  @Override public Object mut$iso$0(){ return this; }
  @Override public Object mut$close$0(){ return this; }
  @Override public Object mut$$hash$0(){ return events.now(); }
  @Override public Object mut$next$0(){ events.next(); return Void$o$0.instance; }
  @Override public Object mut$await$0(){ return events.await(-1); }
  @Override public Object mut$awaitUpTo$1(Object time){
    var e= events.await(micros(time));
    return e == null ? optEmpty() : optSome(e);
  }
  @Override public Object mut$inProgress$0(){ return events.inProgress(); }
  @Override public Object mut$stop$0(){ events.stop(); return Void$o$0.instance; }
}
