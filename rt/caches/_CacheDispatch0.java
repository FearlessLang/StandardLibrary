package _base;
interface _CacheDispatch0 extends _CacheDispatch{
  default Object imm$_uniqueCache$0(){ return _base.Void$o$0.instance; }
  default Object imm$$hash$0(){
    throw new AssertionError("Uncallable method: imm$$hash$0 on "+this.getClass().getName());
  }
  default Object imm$_get$0(){
    return _cache().get(this, () -> _result(imm$$hash$0()));
  }
}
