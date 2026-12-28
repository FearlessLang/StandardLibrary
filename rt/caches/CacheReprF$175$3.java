package _base;
public interface CacheReprF$175$3 extends _base.CaptureFree$2dk$0{
  default Object imm$_uniqueCache$0(){ return _base.Void$o$0.instance; }
  default Object imm$$hash$2(Object p0, Object p1){
    throw new AssertionError("Uncallable method: CacheReprF$175$3.imm$$hash$2 on "+this.getClass().getName());
  }
  default Object imm$_get$2(Object p0, Object p1){
    var a$= (Repr$o$1)p0;
    var b$= (Norm$o$1)p1;
    return a$._reprCache().get(new Cache2.Key(this, b$), () -> this.imm$$hash$2(a$.read$look$1(new F$3$2(){@Override public Object read$$hash$1(Object x){ return x;}}), b$), 1);
  }
}