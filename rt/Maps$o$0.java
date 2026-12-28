package _base;

import java.util.List;
import java.util.stream.Collectors;

import static _base.Util.*;

public interface Maps$o$0 extends Sealed$2o$0{
  default Object imm$$hash$1(Object p0){ // (oh)
    var k= toKey(p0);
    return new Map$c$2Instance(k, new KeyTable());
  }
  default Object imm$$hash$3(Object p0, Object p1, Object p2){ // (oh,k,e)
    var m= new KeyTable();
    var k= toKey(p0);
    put(m, k, p1, p2);
    return new Map$c$2Instance(k, m);
  }
  default Object imm$$hash$5(Object p0, Object p1, Object p2, Object p3, Object p4){ // (oh,k,e,k,e)
    var m= new KeyTable();
    var k= toKey(p0);
    put(m, k, p1, p2);
    put(m, k, p3, p4);
    return new Map$c$2Instance(k, m);
  }
  default Object imm$$hash$7(Object p0, Object p1, Object p2, Object p3, Object p4, Object p5, Object p6){ // 3 pairs
    var m= new KeyTable();
    var k= toKey(p0);
    put(m, k, p1, p2);
    put(m, k, p3, p4);
    put(m, k, p5, p6);
    return new Map$c$2Instance(k, m);
  }
  default Object imm$$hash$9(Object p0, Object p1, Object p2, Object p3, Object p4, Object p5, Object p6, Object p7, Object p8){ // 4 pairs
    var m= new KeyTable();
    var k= toKey(p0);
    put(m, k, p1, p2);
    put(m, k, p3, p4);
    put(m, k, p5, p6);
    put(m, k, p7, p8);
    return new Map$c$2Instance(k, m);
  }
  default Object imm$$hash$11(Object p0, Object p1, Object p2, Object p3, Object p4, Object p5, Object p6, Object p7, Object p8, Object p9, Object p10){ // 5 pairs
    var m= new KeyTable();
    var k= toKey(p0);
    put(m, k, p1, p2);
    put(m, k, p3, p4);
    put(m, k, p5, p6);
    put(m, k, p7, p8);
    put(m, k, p9, p10);
    return new Map$c$2Instance(k, m);
  }
  default Object imm$$hash$13(Object p0, Object p1, Object p2, Object p3, Object p4, Object p5, Object p6, Object p7, Object p8, Object p9, Object p10, Object p11, Object p12){ // 6 pairs
    var m= new KeyTable();
    var k= toKey(p0);
    put(m, k, p1, p2);
    put(m, k, p3, p4);
    put(m, k, p5, p6);
    put(m, k, p7, p8);
    put(m, k, p9, p10);
    put(m, k, p11, p12);
    return new Map$c$2Instance(k, m);
  }
  default Object imm$$hash$15(Object p0, Object p1, Object p2, Object p3, Object p4, Object p5, Object p6, Object p7, Object p8, Object p9, Object p10, Object p11, Object p12, Object p13, Object p14){ // 7 pairs
    var m= new KeyTable();
    var k= toKey(p0);
    put(m, k, p1, p2);
    put(m, k, p3, p4);
    put(m, k, p5, p6);
    put(m, k, p7, p8);
    put(m, k, p9, p10);
    put(m, k, p11, p12);
    put(m, k, p13, p14);
    return new Map$c$2Instance(k, m);
  }
  default Object imm$$hash$17(Object p0, Object p1, Object p2, Object p3, Object p4, Object p5, Object p6, Object p7, Object p8, Object p9, Object p10, Object p11, Object p12, Object p13, Object p14, Object p15, Object p16){ // 8 pairs
    var m= new KeyTable();
    var k= toKey(p0);
    put(m, k, p1, p2);
    put(m, k, p3, p4);
    put(m, k, p5, p6);
    put(m, k, p7, p8);
    put(m, k, p9, p10);
    put(m, k, p11, p12);
    put(m, k, p13, p14);
    put(m, k, p15, p16);
    return new Map$c$2Instance(k, m);
  }
  default Object imm$$hash$19(Object p0, Object p1, Object p2, Object p3, Object p4, Object p5, Object p6, Object p7, Object p8, Object p9, Object p10, Object p11, Object p12, Object p13, Object p14, Object p15, Object p16, Object p17, Object p18){ // 9 pairs
    var m= new KeyTable();
    var k= toKey(p0);
    put(m, k, p1, p2);
    put(m, k, p3, p4);
    put(m, k, p5, p6);
    put(m, k, p7, p8);
    put(m, k, p9, p10);
    put(m, k, p11, p12);
    put(m, k, p13, p14);
    put(m, k, p15, p16);
    put(m, k, p17, p18);
    return new Map$c$2Instance(k, m);
  }
  default Object imm$$hash$21(Object p0, Object p1, Object p2, Object p3, Object p4, Object p5, Object p6, Object p7, Object p8, Object p9, Object p10, Object p11, Object p12, Object p13, Object p14, Object p15, Object p16, Object p17, Object p18, Object p19, Object p20){ // 10 pairs
    var m= new KeyTable();
    var k= toKey(p0);
    put(m, k, p1, p2);
    put(m, k, p3, p4);
    put(m, k, p5, p6);
    put(m, k, p7, p8);
    put(m, k, p9, p10);
    put(m, k, p11, p12);
    put(m, k, p13, p14);
    put(m, k, p15, p16);
    put(m, k, p17, p18);
    put(m, k, p19, p20);
    return new Map$c$2Instance(k, m);
  }
  default Object imm$$hash$23(Object p0, Object p1, Object p2, Object p3, Object p4, Object p5, Object p6, Object p7, Object p8, Object p9, Object p10, Object p11, Object p12, Object p13, Object p14, Object p15, Object p16, Object p17, Object p18, Object p19, Object p20, Object p21, Object p22){ // 11 pairs
    var m= new KeyTable();
    var k= toKey(p0);
    put(m, k, p1, p2);
    put(m, k, p3, p4);
    put(m, k, p5, p6);
    put(m, k, p7, p8);
    put(m, k, p9, p10);
    put(m, k, p11, p12);
    put(m, k, p13, p14);
    put(m, k, p15, p16);
    put(m, k, p17, p18);
    put(m, k, p19, p20);
    put(m, k, p21, p22);
    return new Map$c$2Instance(k, m);
  }
  default Object imm$$hash$25(Object p0, Object p1, Object p2, Object p3, Object p4, Object p5, Object p6, Object p7, Object p8, Object p9, Object p10, Object p11, Object p12, Object p13, Object p14, Object p15, Object p16, Object p17, Object p18, Object p19, Object p20, Object p21, Object p22, Object p23, Object p24){ // 12 pairs
    var m= new KeyTable();
    var k= toKey(p0);
    put(m, k, p1, p2);
    put(m, k, p3, p4);
    put(m, k, p5, p6);
    put(m, k, p7, p8);
    put(m, k, p9, p10);
    put(m, k, p11, p12);
    put(m, k, p13, p14);
    put(m, k, p15, p16);
    put(m, k, p17, p18);
    put(m, k, p19, p20);
    put(m, k, p21, p22);
    put(m, k, p23, p24);
    return new Map$c$2Instance(k, m);
  }
  private static void put(KeyTable m, OrderHashBy$2ea$1 k, Object key, Object e){
    if (m.put(k, key, e) != null){ throw detErr("Maps#: two pairs have the same key "+toStringBy((ToStrBy$5u$1)k, key)+"."); }
  }
  static OrderHashBy$2ea$1 toKey(Object k){return (OrderHashBy$2ea$1) ((OrderHashBy$2ea$2)k).imm$hideKey$0(); }
  default Object imm$singletonRead$3(Object p0, Object p1, Object p2){ return imm$$hash$3(p0, p1, p2); }

  Maps$o$0 instance= new Maps$o$0(){};
}

record Map$c$2Instance(OrderHashBy$2ea$1 keyOh, KeyTable elems) implements Map$c$2{

  @Override public Object read$size$0(){ return Nat$c$0Instance.instance(elems.size()); }
  @Override public Object read$isEmpty$0(){ return bool(elems.size() == 0); }
  @Override public Object read$keyOh$0(){ return keyOh; }

  @Override public Object read$str$1(Object p0){
    var byE= (ToStrBy$5u$1)p0;
    var byK= (ToStrBy$5u$1)keyOh;
    String res= elems.elems().stream().map(e ->
      toS(byK.imm$$hash$1(e.key()))
      +": "+toS(byE.imm$$hash$1(e.val()))
      ).collect(Collectors.joining(", ", "{", "}"));
    return Str$c$0Instance.instance(res);
  }
  @Override public Object mut$get$1(Object p0){
    var e= elems.get(keyOh, p0);
    if (e == null){ throw detErr(absent(p0)); }
    return e.val();
  }
  @Override public Object mut$tryGet$1(Object p0){
    var e= elems.get(keyOh, p0);
    if (e == null){ return fail(absent(p0)); }
    return ok(e.val());
  }
  private String absent(Object p0){ return "Map.get: Tried to get key "+toStringBy((ToStrBy$5u$1)keyOh, p0)+" that is not contained in this map."; }
  @Override public Object read$get$1(Object p0){ return mut$get$1(p0); }
  @Override public Object read$tryGet$1(Object p0){ return mut$tryGet$1(p0); }

  @Override public Object mut$opt$1(Object p0){
    var e= elems.get(keyOh, p0);
    return e == null ? optEmpty() : optSome(e.val());
  }
  @Override public Object read$opt$1(Object p0){ return mut$opt$1(p0); }
  @Override public Object imm$opt$1(Object p0){ return mut$opt$1(p0); }

  @Override public Object read$containsKey$1(Object p0){ return bool(elems.get(keyOh, p0) != null); }

  @Override public Object mut$with$2(Object p0, Object p1){
    var m= elems.copy();
    m.put(keyOh, p0, p1); // preserves existing representative key if equal
    return new Map$c$2Instance(keyOh, m);
  }
  @Override public Object read$with$2(Object p0, Object p1){ return mut$with$2(p0, p1); }
  @Override public Object read$hash$1(Object p0){
    var byE= (_base.OrderHashBy$2ea$2)p0;
    long h= 0;
    for (var e : elems.elems()){
      long kh= natToLong(((_base.OrderHash$lk$1)keyOh.imm$$hash$1(e.key())).read$hash$0());
      long vh= natToLong(((_base.OrderHash$lk$1)byE.imm$$hash$1(e.val())).read$hash$0());
      h += kh ^ vh;
    }
    return new Nat$c$0Instance(h);
  }
  @Override public Object read$cmp$3(Object p0, Object p1, Object p2){
    var byE= (OrderBy$5e$2)p0;
    var a= (Map$c$2Instance)p1;
    var b= (Map$c$2Instance)p2;
    int c= a.elems.size() - b.elems.size();
    if (c != 0){ return ord(c); }
    var ia= a.elems.elems().iterator();
    var ib= b.elems.elems().iterator();
    while (ia.hasNext()){
      var ea= ia.next();
      var eb= ib.next();
      c = cmp(a.keyOh, ea.key(), eb.key());
      if (c != 0){ return ord(c); }
      c = cmp(byE, ea.val(), eb.val());
      if (c != 0){ return ord(c); }
    }
    return ord(0);
  }
  @Override public Object mut$without$1(Object p0){
    var m= elems.copy();
    if (m.remove(keyOh, p0) == null){ throw detErr("Map.without: Tried to remove key "+toStringBy((ToStrBy$5u$1)keyOh, p0)+" that is not contained in this map."); }
    return new Map$c$2Instance(keyOh, m);
  }
  @Override public Object read$without$1(Object p0){ return mut$without$1(p0); }

  @Override public Object mut$$plus_plus$1(Object p0){
    var other= (Map$c$2Instance)p0;
    if (other.elems.size() == 0){ return this; }
    var m= elems.copy();
    for (var e : other.elems.elems()){
      if (m.get(keyOh, e.key()) == null){ m.put(keyOh, e.key(), e.val()); } // reinterpret under LEFT ordering
    }
    return new Map$c$2Instance(keyOh, m);
  }
  @Override public Object read$$plus_plus$1(Object p0){ return mut$$plus_plus$1(p0); }

  @Override public Object read$as$1(Object p0){ return this; }
  @Override public Object imm$as$1(Object p0){ return this; }
  
  @Override public Object mut$flow$0(){ return MultiFlow.of(List.of(elems.keys().toList(), elems.elems().stream().map(KeyTable.Elem::val).toList())); }
  @Override public Object read$flow$0(){ return mut$flow$0(); }
  @Override public Object imm$flow$0(){ return mut$flow$0(); }
  @Override public Object read$keys$0(){ return Flow$o$1Instance.of(elems.keys(), FlowMode.ParImm); }
  @Override public Object read$elems$0(){ return Flow$o$1Instance.of(elems.elems().stream().map(KeyTable.Elem::val), FlowMode.Seq); }

  @Override public Object read$close$0(){ return this; }
  @Override public Object mut$close$0(){ return this; }
  @Override public Object read$imm$1(Object p0){
    var by= (ToImmBy$5u$2)p0;
    var m= elems.copy();
    m.replaceVals(v -> ((ToImm$1g$1)by.imm$$hash$1(v)).read$imm$0());
    return new Map$c$2Instance(keyOh, m);
  }
}
