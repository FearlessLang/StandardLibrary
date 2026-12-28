package _base;

public interface _CacheFlush$174$0{
  default Object imm$flush$1(Object p0){
    if (p0 instanceof _CacheDispatch c){ c._cache().map().clear(); }
    return _base.Void$o$0.instance;
  }
  //repr caches are flushed by repr instead
  //CacheReprF$175$3
  //CacheReprF$175$2
  _CacheFlush$174$0 instance= new _CacheFlush$174$0(){};}