package _base;

import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

public record Cache(ConcurrentHashMap<Object,Entry> map){
  record Key(Object a, Object b){}
  public Cache(){ this(new ConcurrentHashMap<>()); }
  Object get(Object k, Supplier<Object> f){
    var fresh= new Entry();
    var e= map.putIfAbsent(k, fresh);
    return e == null ? fresh.computeNow(f) : e.joinWait(1, f);
  }
}
