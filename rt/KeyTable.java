package _base;

import static _base.Util.*;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;

final class KeyTable{
  private record Slot(long hash, int n){ Slot next(){ return new Slot(hash, n+1); } }
  record Elem(Object key, Object close, Object val){}
  private LinkedHashMap<Slot,Elem> elems= new LinkedHashMap<>();
  boolean sharedHash;
  static KeyTable of(OrderHashBy$2ea$2 by, Stream<Object> keys){
    var res= new KeyTable();
    keys.forEach(k -> res.put(by, k, k));
    return res;
  }
  KeyTable copy(){
    var res= new KeyTable();
    res.elems.putAll(elems);
    res.sharedHash = sharedHash;
    return res;
  }
  int size(){ return elems.size(); }
  Collection<Elem> elems(){ return elems.values(); }
  Stream<Object> keys(){ return elems.values().stream().map(Elem::key); }
  private Slot slot(OrderHash$lk$1 k){
    var s= new Slot(natToLong(k.read$hash$0()), 0);
    for (var e= elems.get(s); e != null && !isTrue(k.read$$eq_eq$1(e.close())); e = elems.get(s)){ s = s.next(); }
    return s;
  }
  Elem get(OrderHashBy$2ea$2 by, Object k){ return elems.get(slot((OrderHash$lk$1)by.imm$$hash$1(k))); }
  Object key(OrderHashBy$2ea$2 by, Object k){
    var e= get(by, k);
    return e == null ? null : e.key();
  }
  Elem put(OrderHashBy$2ea$2 by, Object k, Object val){
    var ord= (OrderHash$lk$1)by.imm$$hash$1(k);
    var s= slot(ord);
    var old= elems.get(s);
    sharedHash |= s.n() > 0;
    elems.put(s, old == null ? new Elem(k, ord.read$close$0(), val) : new Elem(old.key(), old.close(), val));
    return old;
  }
  Elem remove(OrderHashBy$2ea$2 by, Object k){ return remove(slot((OrderHash$lk$1)by.imm$$hash$1(k))); }
  private Elem remove(Slot s){
    var res= elems.remove(s);
    if (!elems.containsKey(s.next())){ return res; }
    var old= elems;
    elems = new LinkedHashMap<>();
    old.forEach((t, e) -> elems.put(t.hash() == s.hash() && t.n() > s.n() ? new Slot(t.hash(), t.n()-1) : t, e));
    return res;
  }
  void removeIf(Predicate<Object> p){
    for (var e : List.copyOf(elems.entrySet())){
      if (!p.test(e.getValue().key())){ continue; }
      var s= e.getKey();
      while (elems.get(s) != e.getValue()){ s = new Slot(s.hash(), s.n()-1); }
      remove(s);
    }
  }
  void replaceVals(UnaryOperator<Object> f){ elems.replaceAll((_, e) -> new Elem(e.key(), e.close(), f.apply(e.val()))); }
}
