package _base;

import java.util.*;
import java.util.stream.Stream;

import static _base.Util.*;

public final class Set$c$1Instance implements Set$c$1{
  private final OrderHashBy$2ea$2 ordering;
  private final KeyTable set;
  private final List<KeyTable.Elem> sorted;
  private final List<Object> sortedList;

  static Set$c$1Instance fromUnsortedList(OrderHashBy$2ea$2 ordering, List<Object> unsortedList){
    return new Set$c$1Instance(ordering, KeyTable.of(ordering, unsortedList.stream()));
  }
  private Set$c$1Instance(OrderHashBy$2ea$2 ordering, List<KeyTable.Elem> sorted, KeyTable set){
    this.ordering= ordering;
    this.set= set;
    this.sorted= sorted;
    sortedList= sorted.stream().map(KeyTable.Elem::key).toList();
  }

  Set$c$1Instance(OrderHashBy$2ea$2 ordering, KeyTable set){ this(ordering, sorted(ordering, set), set); }
  private static List<KeyTable.Elem> sorted(OrderHashBy$2ea$2 ordering, KeyTable set){
    try{ return set.elems().stream().sorted(byKey(ordering)).toList(); }
    catch (IllegalArgumentException _){ throw detErr("Set: the OrderHash does not give a consistent order to the elements"); }
  }
  private static Comparator<KeyTable.Elem> byKey(OrderHashBy$2ea$2 ordering){ return (a, b) -> cmp(ordering, a.key(), b.key()); }

  @Override public Object read$seqFlow$0(){ return Flow$o$1Instance.of(sortedList, FlowMode.Seq); }
  @Override public Object mut$seqFlow$0(){ return read$seqFlow$0(); }
  static Set$c$1Instance toSet(Object p0){ return (Set$c$1Instance) p0; }
  static OrderHashBy$2ea$2 ordering(Object ordering){ return (OrderHashBy$2ea$2) ordering; }

  @Override public Object imm$size$0(){ return Nat$c$0Instance.instance(set.size()); }
  @Override public Object read$imm$0(){ return this; }
  @Override public Object read$imm$1(Object p0){ return this; }
  @Override public Object imm$orderHash$0(){ return ordering.imm$hideKey$0(); }
  @Override public Object imm$contains$1(Object p0){ return bool(set.get(ordering, p0) != null); }
  @Override public Object imm$get$1(Object p0){
    Object key= key(p0);
    if (key == null){ throw detErr(absent(p0)); }
    return key;
  }
  @Override public Object imm$tryGet$1(Object p0){
    Object key= key(p0);
    if (key == null){ return fail(absent(p0)); }
    return ok(key);
  }
  private String absent(Object p0){ return "Set.get: Tried to get value "+toStringBy(ordering, p0)+" that is not contained in this set."; }
  @Override public Object imm$opt$1(Object p0){ return optNullable(key(p0)); }
  private Object key(Object p0){
    var e= set.get(ordering, p0);
    return e == null ? null : e.key();
  }
  @Override public Object imm$$plus$1(Object p0){
    if (set.get(ordering, p0) != null){ return this; }
    var map= set.copy();
    map.put(ordering, p0, p0);
    var list= new ArrayList<>(sorted);
    list.add(insertionPosition(sorted, map.last(), byKey(ordering)), map.last());
    return new Set$c$1Instance(ordering, list, map);
  }
  static <T> int insertionPosition(List<T> list, T t, Comparator<T> comparator){
    /*
    the index of the search key, if it is contained in the list; otherwise:
    (-(insertion point) - 1). The insertion point is defined as the point at which
    the key would be inserted into the list: the index of the first element greater
    than the key, or list.size()
    i = -insertion_point - 1
    => insertion_point = -(i+1)
     */
    int index= Collections.binarySearch(list, t, comparator);
    if (index >= 0){ throw Util.detErr("Set+: the OrderHash does not give a consistent order and hash to the elements"); }
    return -(index+1);
  }
  @Override public Object imm$$dash$1(Object p0){
    // Need to figure out if this is actually more efficient
    // Hashes twice 2*O(1) - but doesn't allocate the memory if the set O(n) if the element doesn't exist
    if (set.get(ordering, p0) == null){ return this; }
    var s= set.copy();
    var old= s.remove(ordering, p0);
    var list= new ArrayList<>(sorted);
    list.removeIf(e -> e == old);
    return new Set$c$1Instance(ordering, list, s);
  }
  @Override public Object imm$union$2(Object p0, Object p1){
    return fromUnsortedList(ordering(p0), Stream.concat(sortedList.stream(), toSet(p1).sortedList.stream()).toList());
  }
  /// Without two elements of the same hash no element is compared with another one, so the table does not depend on the order of insertion.
  private KeyTable under(OrderHashBy$2ea$2 by){ return by == ordering && !set.sharedHash ? set : KeyTable.of(by, sortedList.stream()); }
  @Override public Object imm$difference$2(Object p0, Object p1){
    var newOrdering= ordering(p0);
    var other= toSet(p1).under(newOrdering);
    return fromUnsortedList(newOrdering, sortedList.stream().filter(e -> other.get(newOrdering, e) == null).toList());
  }
  @Override public Object imm$intersection$2(Object p0, Object p1){
    var newOrdering= ordering(p0);
    var other= toSet(p1).under(newOrdering);
    return fromUnsortedList(newOrdering, sortedList.stream().filter(e -> other.get(newOrdering, e) != null).toList());
  }
  @Override public Object imm$containsAll$2(Object p0, Object p1){
    var newOrdering= ordering(p0);
    var all= under(newOrdering);
    return bool(toSet(p1).sortedList.stream().allMatch(e -> all.get(newOrdering, e) != null));
  }
  @Override public Object imm$distinctBy$1(Object p0){ return fromUnsortedList(ordering(p0), sortedList); }
  @Override public Object imm$list$0(){
    return List$o$1Instance.wrap(sortedList);
  }
}
