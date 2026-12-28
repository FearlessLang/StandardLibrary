package _base;
public interface CacheReprF$175$2 extends _base.CaptureFree$2dk$0{
  default Object imm$_uniqueCache$0(){ return _base.Void$o$0.instance; }
  default Object imm$$hash$1(Object p0){
    throw new AssertionError("Uncallable method: CacheReprF$175$2.imm$$hash$1 on "+this.getClass().getName());
  }
  default Object imm$_get$1(Object p0){
    var a$= (Repr$o$1)p0;
    return a$._reprCache().get(this, () -> this.imm$$hash$1(a$.read$look$1(new F$3$2(){@Override public Object read$$hash$1(Object x){ return x;}})), 1);
  }
}