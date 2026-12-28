package _base;
interface _CacheDispatch2 extends _CacheDispatch{
  Object imm$$hash$2(Object p0, Object p1);
  default Object imm$_get$2(Object p0, Object p1){ return _cache().get(new Cache.Key(p0, p1), () -> _result(imm$$hash$2(p0, p1))); }
}
