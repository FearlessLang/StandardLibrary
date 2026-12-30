package _base;


import static _base.Util.*;

final class ESet$s$1Instance implements ESet$s$1{
    /// A map to allow for O(1) get
    private KeyTable set= new KeyTable();
    private OrderHashBy$2ea$2 ordering;

    ESet$s$1Instance(OrderHashBy$2ea$2 ordering){
        this.ordering= ordering;
    }

    private KeyTable drain(){
        var r= set;
        set = new KeyTable();
        return r;
    }

    @Override public Object mut$self$0(){ return this; }
    @Override public Object read$self$0(){ return this; }
    @Override public Object read$size$0(){ return Nat$c$0Instance.instance(set.size()); }
    @Override public Object read$orderHash$0(){
        return this.ordering.imm$hideKey$0();
    }
    @Override public Object read$contains$1(Object p0){ return bool(set.get(ordering, p0) != null); }
    @Override public Object read$containsAll$1(Object p0){
        return bool(((ESet$s$1Instance) p0).set.keys().allMatch(e -> set.get(ordering, e) != null));
    }
    @Override public Object mut$add$1(Object p0){
        set.put(ordering, p0, p0);
        return this;
    }
    @Override public Object mut$remove$1(Object p0){
        set.remove(ordering, p0);
        return this;
    }
    @Override public Object mut$clear$0(){
        drain();
        return this;
    }
    @Override public Object read$shallowClone$0(){
        var r= new ESet$s$1Instance(ordering);
        r.set= set.copy();
        return r;
    }
    @Override public Object mut$addAll$1(Object p0){
        ((ESet$s$1Instance) p0).set.keys().toList().forEach(this::mut$add$1);
        return this;
    }
    @Override public Object mut$removeIf$1(Object p0){
        set.removeIf(k -> isTrue(callF$2(p0, k)));
        return this;
    }
    @Override public Object mut$opt$1(Object p0){ return optNullable(key(p0)); }
    private Object key(Object p0){
        var e= set.get(ordering, p0);
        return e == null ? null : e.key();
    }
    @Override public Object mut$get$1(Object p0){
        Object key= key(p0);
        if (key != null){ return key; }
        throw detErr(absent(p0));
    }
    @Override public Object mut$tryGet$1(Object p0){
        Object key= key(p0);
        if (key != null){ return ok(key); }
        return fail(absent(p0));
    }
    private String absent(Object p0){ return "ESet.get: Tried to get value "+toStringBy(ordering, p0)+" that is not contained in this set."; }
    @Override public Object mut$flow$0(){ return Flow$o$1Instance.of(drain().keys(), FlowMode.ParImm); }
    @Override public Object mut$seqFlow$0(){ return Flow$o$1Instance.of(drain().keys(), FlowMode.Seq); }
    @Override public Object mut$set$0(){
        var res= new Set$c$1Instance(ordering, set);
        drain();
        return res;
    }
    @Override public Object mut$distinctBy$1(Object p0){
        var by= (OrderHashBy$2ea$2) p0;
        set = KeyTable.of(by, set.keys());
        ordering = by;
        return this;
    }
}
