package _base;
public interface _ReprCacheFlush$jdc$0{
  default Object imm$$hash$1(Object p0){
    ((Repr$o$1)p0)._reprCache().map().clear();
    return _base.Void$o$0.instance;
  }
  _ReprCacheFlush$jdc$0 instance= new _ReprCacheFlush$jdc$0(){};}