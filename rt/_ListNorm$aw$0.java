package _base;

import static _base.Util.*;

public interface _ListNorm$aw$0{
  default Object imm$$hash$2(Object p0, Object p1){
    var vals= List$o$1Instance.asJava(p0).stream().map(e -> callMF$2(p1, e)).toList();
    return myCache.computeIfAbsent(vals, _ -> new Norm(List$o$1Instance.wrap(vals)));
  }
  java.util.concurrent.ConcurrentHashMap<Object,Object> myCache= new java.util.concurrent.ConcurrentHashMap<>();
  _ListNorm$aw$0 instance= new _ListNorm$aw$0(){};
}
