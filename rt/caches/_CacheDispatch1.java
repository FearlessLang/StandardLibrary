package _base;
interface _CacheDispatch1 extends _CacheDispatch{
  Object imm$$hash$1(Object p0);
  default Object imm$_get$1(Object p0){ return _cache().get(p0, () -> _result(imm$$hash$1(p0))); }
}
