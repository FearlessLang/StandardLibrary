package _base;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.TreeMap;
import java.util.stream.LongStream;

import static _base.Util.*;

public interface ESparseLists$5jk$0{
  default Object imm$backedWithArray$1(Object p0){ return new ESparseList$2rs$1Instance(new SparseArrayStore(SparseArrayStore.checkedCap("ESparseLists.backedWithArray", Nat$c$0Instance.unwrap(p0)))); }
  default Object imm$backedWithMap$1(Object p0){ return new ESparseList$2rs$1Instance(new SparseMapStore(Nat$c$0Instance.unwrap(p0))); }
  default Object imm$backedWithSparseSegmentTree$1(Object p0){ return new ESparseList$2rs$1Instance(new SparseTreeStore(Nat$c$0Instance.unwrap(p0))); }
  ESparseLists$5jk$0 instance= new ESparseLists$5jk$0(){};
}
interface SparseStore{
  long cap();
  long count();
  Object at(long i);
  void put(long i, Object e);
  long next(long i, int d);
  SparseStore empty(long cap);
  SparseStore copy();
  void grow(String m, long cap);
}
final class SparseArrayStore implements SparseStore{
  SparseArrayStore(int cap){ xs= new Object[cap]; }
  private Object[] xs;
  private long count= 0;
  static int checkedCap(String m, long c){
    if (Long.compareUnsigned(c, Integer.MAX_VALUE) >= 0){ throw detErr(m+": capacity "+Long.toUnsignedString(c)+" is not less than "+Integer.MAX_VALUE); }
    return (int) c;
  }
  @Override public long cap(){ return xs.length; }
  @Override public long count(){ return count; }
  @Override public Object at(long i){ return xs[(int) i]; }
  @Override public void put(long i, Object e){
    count += (e == null ? 0 : 1) - (xs[(int) i] == null ? 0 : 1);
    xs[(int) i] = e;
  }
  @Override public long next(long i, int d){
    for (int k= (int) i; k >= 0 && k < xs.length; k += d){ if (xs[k] != null){ return k; } }
    return -1;
  }
  @Override public SparseStore empty(long cap){ return new SparseArrayStore((int) cap); }
  @Override public SparseStore copy(){
    var r= new SparseArrayStore(0);
    r.xs = xs.clone();
    r.count = count;
    return r;
  }
  @Override public void grow(String m, long cap){ xs = Arrays.copyOf(xs, checkedCap(m, cap)); }
}
final class SparseMapStore implements SparseStore{
  SparseMapStore(long cap){ this.cap= cap; }
  private long cap;
  private TreeMap<Long,Object> m= new TreeMap<>(Long::compareUnsigned);
  @Override public long cap(){ return cap; }
  @Override public long count(){ return m.size(); }
  @Override public Object at(long i){ return m.get(i); }
  @Override public void put(long i, Object e){
    if (e == null){ m.remove(i); return; }
    m.put(i, e);
  }
  @Override public long next(long i, int d){
    var k= d > 0 ? m.ceilingKey(i) : m.floorKey(i);
    return k == null ? -1 : k;
  }
  @Override public SparseStore empty(long cap){ return new SparseMapStore(cap); }
  @Override public SparseStore copy(){
    var r= new SparseMapStore(cap);
    r.m.putAll(m);
    return r;
  }
  @Override public void grow(String m, long cap){ this.cap = cap; }
}
final class SparseTreeStore implements SparseStore{
  SparseTreeStore(long cap){ this.cap= cap; bits= bitsFor(cap); }
  private static final int leafBits= 9;
  private long cap;
  private long count= 0;
  private int bits;
  private Object[] root;
  private static int bitsFor(long cap){ return Long.compareUnsigned(cap, 1) <= 0 ? 0 : 64 - Long.numberOfLeadingZeros(cap - 1); }
  private static Object[] make(int b){ return new Object[b > leafBits ? 2 : 1 << b]; }
  private static int child(long i, int b){ return (int) ((i >>> (b - 1)) & 1); }
  @Override public long cap(){ return cap; }
  @Override public long count(){ return count; }
  @Override public Object at(long i){
    var n= root;
    int b= bits;
    for (; n != null && b > leafBits; b -= 1){ n = (Object[]) n[child(i, b)]; }
    return n == null ? null : n[(int) (i & ((1L << b) - 1))];
  }
  @Override public void put(long i, Object e){
    if (e == null){
      if (root != null && clear(root, bits, i)){ root = null; }
      return;
    }
    if (root == null){ root = make(bits); }
    var n= root;
    for (int b= bits; b > leafBits; b -= 1){
      int c= child(i, b);
      if (n[c] == null){ n[c] = make(b - 1); }
      n = (Object[]) n[c];
    }
    int k= (int) (i & ((1L << Math.min(bits, leafBits)) - 1));
    count += n[k] == null ? 1 : 0;
    n[k] = e;
  }
  private boolean clear(Object[] n, int b, long i){
    if (b <= leafBits){
      int k= (int) (i & ((1L << b) - 1));
      if (n[k] == null){ return false; }
      count -= 1;
      n[k] = null;
      for (var x : n){ if (x != null){ return false; } }
      return true;
    }
    int c= child(i, b);
    if (n[c] == null || !clear((Object[]) n[c], b - 1, i)){ return false; }
    n[c] = null;
    return n[1 - c] == null;
  }
  private static long next(Object[] n, int b, long i, int d){
    if (n == null){ return -1; }
    if (b <= leafBits){
      for (int k= (int) i; k >= 0 && k < n.length; k += d){ if (n[k] != null){ return k; } }
      return -1;
    }
    long half= 1L << (b - 1);
    int c= child(i, b);
    long r= next((Object[]) n[c], b - 1, i & (half - 1), d);
    if (r == -1 && c + d >= 0 && c + d < 2){
      c += d;
      r = next((Object[]) n[c], b - 1, d > 0 ? 0 : half - 1, d);
    }
    return r == -1 ? -1 : r | c * half;
  }
  @Override public long next(long i, int d){ return next(root, bits, i, d); }
  private static Object[] deep(Object[] n, int b){
    var r= n.clone();
    if (b > leafBits){
      for (int c= 0; c < 2; c += 1){ if (r[c] != null){ r[c] = deep((Object[]) r[c], b - 1); } }
    }
    return r;
  }
  @Override public SparseStore empty(long cap){ return new SparseTreeStore(cap); }
  @Override public SparseStore copy(){
    var r= new SparseTreeStore(cap);
    r.count = count;
    r.root = root == null ? null : deep(root, bits);
    return r;
  }
  @Override public void grow(String m, long cap){
    this.cap = cap;
    int nb= bitsFor(cap);
    while (root != null && bits < nb){
      if (bits < leafBits){
        bits = Math.min(nb, leafBits);
        root = Arrays.copyOf(root, 1 << bits);
        continue;
      }
      root = new Object[]{root, null};
      bits += 1;
    }
    bits = Math.max(bits, nb);
  }
}
final class ESparseList$2rs$1Instance implements ESparseList$2rs$1{
  ESparseList$2rs$1Instance(SparseStore s){ this.s= s; }
  private SparseStore s;
  private static Object opt(Object e){ return e == null ? optEmpty() : optSome(e); }
  private static Object nat(long i){ return Nat$c$0Instance.instance(i); }
  private static LongStream upTo(long cap){ return LongStream.iterate(0, i -> Long.compareUnsigned(i, cap) < 0, i -> i + 1); }
  private long idx(String m, Object p0){
    long i= Nat$c$0Instance.unwrap(p0);
    if (Long.compareUnsigned(i, s.cap()) >= 0){ throw detErr("ESparseList."+m+": index "+Long.toUnsignedString(i)+" is out of range for an ESparseList of capacity "+Long.toUnsignedString(s.cap())+"."); }
    return i;
  }
  private boolean test(Object f, long i){ return isTrue(callMF$2(f, s.at(i))); }
  private boolean in(long i){ return Long.compareUnsigned(i, s.cap()) < 0; }
  private void put(long i, Object e){ if (in(i)){ s.put(i, e); } }
  private static long next(SparseStore s, long i, int d){ return Long.compareUnsigned(i, s.cap()) < 0 ? s.next(i, d) : -1; }
  private static LongStream present(SparseStore s){ return LongStream.iterate(next(s, 0, 1), i -> i != -1, i -> next(s, i + 1, 1)); }
  private long firstWhere(Object f){
    for (long i= next(s, 0, 1); i != -1; i = next(s, i + 1, 1)){ if (test(f, i)){ return i; } }
    return -1;
  }
  private long lastWhere(Object f){
    for (long i= next(s, s.cap() - 1, -1); i != -1; i = next(s, i - 1, -1)){ if (test(f, i)){ return i; } }
    return -1;
  }
  private SparseStore drain(){
    var d= s;
    s = s.empty(s.cap());
    return d;
  }
  private long holes(){ return s.cap() - s.count(); }
  private long fill(Object p0){
    var l= (EList$1k$1)p0;
    long n= Nat$c$0Instance.unwrap(l.read$size$0());
    long next= 0;
    for (long i= 0; Long.compareUnsigned(i, s.cap()) < 0 && next < n; i += 1){
      if (s.at(i) == null){ s.put(i, l.mut$get$1(nat(next++))); }
    }
    return next;
  }
  @Override public Object mut$close$0(){ return this; }
  @Override public Object read$close$0(){ return this; }
  @Override public Object read$capacity$0(){ return nat(s.cap()); }
  @Override public Object read$numHoles$0(){ return nat(holes()); }
  @Override public Object mut$get$1(Object p0){ return opt(s.at(idx("get", p0))); }
  @Override public Object read$get$1(Object p0){ return opt(s.at(idx("get", p0))); }
  @Override public Object mut$set$2(Object p0, Object p1){ s.put(idx("set", p0), p1); return this; }
  @Override public Object mut$remove$1(Object p0){ s.put(idx("remove", p0), null); return this; }
  @Override public Object mut$clear$0(){ drain(); return this; }
  @Override public Object mut$swap$2(Object p0, Object p1){
    long i= idx("swap", p0);
    long j= idx("swap", p1);
    var e= s.at(i);
    s.put(i, s.at(j));
    s.put(j, e);
    return this;
  }
  @Override public Object mut$all$1(Object p0){
    for (long i= next(s, 0, 1); i != -1; i = next(s, i + 1, 1)){ if (!test(p0, i)){ return bool(false); } }
    return bool(true);
  }
  @Override public Object mut$any$1(Object p0){ return bool(firstWhere(p0) != -1); }
  @Override public Object mut$none$1(Object p0){ return bool(firstWhere(p0) == -1); }
  private static Object optIndex(long i){ return i == -1 ? optEmpty() : optSome(nat(i)); }
  @Override public Object mut$firstIndexWhere$1(Object p0){ return optIndex(firstWhere(p0)); }
  @Override public Object mut$lastIndexWhere$1(Object p0){ return optIndex(lastWhere(p0)); }
  @Override public Object mut$indicesWhere$1(Object p0){
    var res= new ArrayList<Object>();
    for (long i= next(s, 0, 1); i != -1; i = next(s, i + 1, 1)){ if (test(p0, i)){ res.add(nat(i)); } }
    return Flow$o$1Instance.of(res, FlowMode.ParImm);
  }
  @Override public Object mut$removeIf$1(Object p0){
    for (long i= next(s, 0, 1); i != -1; i = next(s, i + 1, 1)){ if (test(p0, i)){ put(i, null); } }
    return this;
  }
  @Override public Object mut$removeFirstWhere$1(Object p0){ put(firstWhere(p0), null); return this; }
  @Override public Object mut$removeLastWhere$1(Object p0){ put(lastWhere(p0), null); return this; }
  @Override public Object mut$removeAll$1(Object p0){
    var l= (EList$1k$1)p0;
    long n= Nat$c$0Instance.unwrap(l.read$size$0());
    var seen= new HashSet<Long>();
    for (long k= 0; k < n; k += 1){
      long i= idx("removeAll", l.read$get$1(nat(k)));
      if (!seen.add(i)){ throw detErr("ESparseList.removeAll: index "+Long.toUnsignedString(i)+" is present twice in the indices to remove."); }
    }
    seen.forEach(i -> s.put(i, null));
    return this;
  }
  @Override public Object mut$trimTo$2(Object p0, Object p1){
    long start= Nat$c$0Instance.unwrap(p0);
    long end= Nat$c$0Instance.unwrap(p1);
    if (Long.compareUnsigned(end, s.cap()) > 0){ throw detErr("ESparseList.trimTo: the range "+Long.toUnsignedString(start)+" to "+Long.toUnsignedString(end)+" is out of range for an ESparseList of capacity "+Long.toUnsignedString(s.cap())+"."); }
    if (Long.compareUnsigned(start, end) > 0){ throw detErr("ESparseList.trimTo: start "+Long.toUnsignedString(start)+" is greater than end "+Long.toUnsignedString(end)+"."); }
    var r= s.empty(end - start);
    present(s).forEach(i -> {
      if (Long.compareUnsigned(i, start) >= 0 && Long.compareUnsigned(i, end) < 0){ r.put(i - start, s.at(i)); }
    });
    s = r;
    return this;
  }
  @Override public Object mut$reverse$0(){
    var r= s.empty(s.cap());
    present(s).forEach(i -> r.put(s.cap() - 1 - i, s.at(i)));
    s = r;
    return this;
  }
  @Override public Object mut$mapInPlace$1(Object p0){
    for (long i= next(s, 0, 1); i != -1; i = next(s, i + 1, 1)){ put(i, callMF$2(p0, s.at(i))); }
    return this;
  }
  @Override public Object mut$shallowClone$0(){ return new ESparseList$2rs$1Instance(s.copy()); }
  @Override public Object mut$softIncreaseCapacity$1(Object p0){
    long c= Nat$c$0Instance.unwrap(p0);
    if (Long.compareUnsigned(c, s.cap()) > 0){ s.grow("ESparseList.softIncreaseCapacity", c); }
    return this;
  }
  @Override public Object mut$increaseCapacity$1(Object p0){
    long c= Nat$c$0Instance.unwrap(p0);
    if (Long.compareUnsigned(c, s.cap()) <= 0){ throw detErr("ESparseList.increaseCapacity: the capacity "+Long.toUnsignedString(c)+" is not greater than the current capacity "+Long.toUnsignedString(s.cap())); }
    s.grow("ESparseList.increaseCapacity", c);
    return this;
  }
  @Override public Object mut$fillHoles$1(Object p0){
    for (long i= 0; Long.compareUnsigned(i, s.cap()) < 0 && holes() != 0; i += 1){
      if (s.at(i) == null){ put(i, callMF$2(p0, nat(i))); }
    }
    return this;
  }
  @Override public Object mut$mapOpts$1(Object p0){
    for (long i= 0; Long.compareUnsigned(i, s.cap()) < 0; i += 1){
      var o= (Opt$c$1)callMF$3(p0, nat(i), opt(s.at(i)));
      put(i, isTrue(o.read$isSome$0()) ? o.mut$$bang$0() : null);
    }
    return this;
  }
  @Override public Object mut$fillFrom$1(Object p0){ fill(p0); return this; }
  @Override public Object mut$fillAndExpand$1(Object p0){
    var l= (EList$1k$1)p0;
    long next= fill(p0);
    long n= Nat$c$0Instance.unwrap(l.read$size$0());
    if (next == n){ return this; }
    long cap= s.cap();
    if (Long.compareUnsigned(cap, -1L - (n - next)) > 0){ throw detErr("ESparseList.fillAndExpand: capacity "+Long.toUnsignedString(cap)+" plus "+(n - next)+" elements is greater than Math.maxNat"); }
    s.grow("ESparseList.fillAndExpand", cap + (n - next));
    for (long i= cap; next < n; i += 1){ s.put(i, l.mut$get$1(nat(next++))); }
    return this;
  }
  private static Flow$o$1Instance opts(SparseStore d, FlowMode mode){
    Iterable<Object> it= () -> upTo(d.cap()).mapToObj(i -> opt(d.at(i))).iterator();
    return Flow$o$1Instance.of(it, mode);
  }
  private static Flow$o$1Instance flat(SparseStore d, FlowMode mode){ return Flow$o$1Instance.of(present(d).mapToObj(d::at).toList(), mode); }
  @Override public Object mut$seqFlowOpts$0(){ return opts(drain(), FlowMode.Seq); }
  @Override public Object mut$flowOpts$1(Object p0){ return opts(drain(), FlowMode.of(p0)); }
  @Override public Object mut$flatSeqFlow$0(){ return flat(drain(), FlowMode.Seq); }
  @Override public Object mut$flatFlow$1(Object p0){ return flat(drain(), FlowMode.of(p0)); }
}
