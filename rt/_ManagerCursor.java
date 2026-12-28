package _base;

import static _base.Util.*;

final class _ManagerCursor implements CapFollowCursor$13j4$0, CapChangesCursor$271c$0{
  private final _ManagerEvents events;
  _ManagerCursor(String message){ events= _ManagerEvents.of(this, message); }
  static Object event(String word){
    if (word.equals("Changed\n")){ return Void$o$0.instance; }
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
  @Override public Object mut$awaitUpTo$1(Object time){ return events.awaitUpTo(micros(time)); }
  @Override public Object mut$stop$0(){ events.stop(); return Void$o$0.instance; }
}
