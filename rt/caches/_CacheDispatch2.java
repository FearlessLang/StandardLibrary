package _base;
interface _CacheDispatch2 extends _CacheDispatch{
  default Object imm$_uniqueCache$0(){ return _base.Void$o$0.instance; }
  default Object imm$$hash$2(Object p0, Object p1){
    throw new AssertionError("Uncallable method: imm$$hash$2 on "+this.getClass().getName());
  }
  default Object imm$_get$2(Object p0, Object p1){
    var a$= (_base.Norm$o$1)p0;
    var b$= (_base.Norm$o$1)p1;
    return _cache().get(new Cache.Key(a$, b$), () -> _result(imm$$hash$2(p0, p1)));
  }
}
