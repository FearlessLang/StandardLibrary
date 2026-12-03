package _base;

import static _base.Util.*;

public final class _CapChangesCursor$271c$0 implements CapChangesCursor$271c$0{
  private final _ManagerEvents events;
  _CapChangesCursor$271c$0(String message){ events= _ManagerEvents.of(this, message, _ -> Void$o$0.instance); }
  @Override public Object mut$iso$0(){ return this; }
  @Override public Object mut$close$0(){ return this; }
  @Override public Object mut$$hash$0(){ return events.now(); }
  @Override public Object mut$next$0(){ events.next(); return Void$o$0.instance; }
  @Override public Object mut$await$0(){ return events.await(-1); }
  @Override public Object mut$awaitUpTo$1(Object time){
    var e= events.await(_CapFollowCursor$13j4$0.micros(time));
    return e == null ? optEmpty() : optSome(e);
  }
  @Override public Object mut$stop$0(){ events.stop(); return Void$o$0.instance; }
}
