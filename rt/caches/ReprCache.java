package _base;

import java.util.concurrent.ConcurrentHashMap;

record ReprCache(ConcurrentHashMap<Object,Entry> map) implements Cache{
  ReprCache(){ this(new ConcurrentHashMap<>()); }
  @Override public Entry former(Object k, Entry candidate){ return map.putIfAbsent(k, candidate); }
}
