package _base;

import static _base.Util.*;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;

final class KeyTable{
  private record Slot(long hash, int n){ Slot next(){ return new Slot(hash, n+1); } }
  record Elem(long at, Object key, Object close, Object val){ Elem with(Object v){ return new Elem(at, key, close, v); } }
  private final LinkedHashMap<Slot,Elem> elems= new LinkedHashMap<>();
  private long puts;
  boolean sharedHash;
  static KeyTable of(OrderHashBy$2ea$2 by, Stream<Object> keys){
    var res= new KeyTable();
    keys.forEach(k -> res.put(by, k, k));
    return res;
  }
  KeyTable copy(){
    var res= new KeyTable();
    res.elems.putAll(elems);
    res.puts = puts;
    res.sharedHash = sharedHash;
    return res;
  }
  int size(){ return elems.size(); }
  Elem last(){ return elems.lastEntry().getValue(); }
  private Stream<Map.Entry<Slot,Elem>> entries(){ return elems.entrySet().stream().sorted(Comparator.comparingLong(e -> e.getValue().at())); }
  List<Elem> elems(){ return entries().map(Map.Entry::getValue).toList(); }
  Stream<Object> keys(){ return elems().stream().map(Elem::key); }
  private Slot slot(OrderHash$lk$1 k){
    var s= new Slot(natToLong(k.read$hash$0()), 0);
    for (var e= elems.get(s); e != null && !isTrue(k.read$$eq_eq$1(e.close())); e = elems.get(s)){ s = s.next(); }
    return s;
  }
  Elem get(OrderHashBy$2ea$2 by, Object k){ return elems.get(slot((OrderHash$lk$1)by.imm$$hash$1(k))); }
  Elem put(OrderHashBy$2ea$2 by, Object k, Object val){
    var ord= (OrderHash$lk$1)by.imm$$hash$1(k);
    var s= slot(ord);
    var old= elems.get(s);
    sharedHash |= s.n() > 0;
    elems.put(s, old == null ? new Elem(puts++, k, ord.read$close$0(), val) : old.with(val));
    return old;
  }
  Elem remove(OrderHashBy$2ea$2 by, Object k){ return remove(slot((OrderHash$lk$1)by.imm$$hash$1(k))); }
  private Elem remove(Slot s){
    var res= elems.remove(s);
    for (var e= elems.remove(s.next()); e != null; e = elems.remove(s.next())){
      elems.put(s, e);
      s = s.next();
    }
    return res;
  }
  void removeIf(Predicate<Object> p){
    for (var e : entries().toList()){
      if (!p.test(e.getValue().key())){ continue; }
      var s= e.getKey();
      while (elems.get(s) != e.getValue()){ s = new Slot(s.hash(), s.n()-1); }
      remove(s);
    }
  }
  void replaceVals(UnaryOperator<Object> f){ elems.replaceAll((_, e) -> e.with(f.apply(e.val()))); }
}
