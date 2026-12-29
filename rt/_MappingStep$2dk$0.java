package _base;

import static _base.Util.*;

public interface _MappingStep$2dk$0{
  default Object imm$$hash$4(Object m, Object k, Object e, Object repeated){
    var map= (Map$c$2Instance)m;
    if (map.elems().put(map.keyOh(), k, e) != null){ throw detErr(toS(repeated)); }
    return map;
  }
  _MappingStep$2dk$0 instance= new _MappingStep$2dk$0(){};
}
