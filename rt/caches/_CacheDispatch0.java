package _base;
interface _CacheDispatch0 extends _CacheDispatch{
  Object imm$$hash$0();
  default Object imm$_get$0(){ return _cache().get(this, () -> _result(imm$$hash$0())); }
}
