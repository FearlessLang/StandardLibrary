package _base;
interface _CacheDispatch1 extends _CacheDispatch{
  default Object imm$_uniqueCache$0(){ return _base.Void$o$0.instance; }
  default Object imm$$hash$1(Object p0){
    throw new AssertionError("Uncallable method: imm$$hash$1 on "+this.getClass().getName());
  }
  default Object imm$_get$1(Object p0){
    var a$= (_base.Norm$o$1)p0;
    return _cache().get(a$, () -> _result(imm$$hash$1(p0)));
  }
}
