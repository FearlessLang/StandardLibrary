package _base;

import static _base.Util.*;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public interface _AssetOnce$lk$0{
  Set<List<String>> seen= ConcurrentHashMap.newKeySet();
  default Object imm$$hash$3(Object requestId, Object method, Object path){
    if (seen.add(List.of(toS(requestId), toS(method), toS(path)))){ return new _CapAssetRead$4y0$0(); }
    throw nonDetErr("Asset read consumed more than once.\nrequestId: "+toS(requestId)+"\nmethod: "+toS(method)+"\npath: "+toS(path));
  }
  _AssetOnce$lk$0 instance= new _AssetOnce$lk$0(){};
}
