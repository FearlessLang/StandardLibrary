package _base;

import static _base.Util.nonDetErr;

public interface _MagicMath$lk$0 extends _base.Sealed$2o$0{
  static void logContract(String methodName, double x){
    if (x < 0.0){
      throw nonDetErr("Math."+methodName+": Cannot take the "+methodName+" of a negative number, given " + x);
    }
    if (Double.isNaN(x)){
      throw nonDetErr("Math."+methodName+": Input was NaN, cannot take the "+methodName+" of NaN");
    }
  }
  static void inverseTrigContract(String methodName, double x){
    if (Math.abs(x) > 1){
      throw nonDetErr("Math."+methodName+": Expected a number in the range [-1, 1], got: " + x);
    }
    if (Double.isNaN(x)){
      throw nonDetErr("Math."+methodName+": Input was NaN, cannot take the "+methodName+" of NaN");
    }
  }

  default Object imm$ln$1(Object p0){
    double x= Float$1c$0Instance.unwrap(p0);
    logContract("ln", x);
    return Float$1c$0Instance.instance(StrictMath.log(x));
  }
  default Object imm$log$1(Object p0){
    double x= Float$1c$0Instance.unwrap(p0);
    logContract("log", x);
    return Float$1c$0Instance.instance(StrictMath.log10(x));
  }
  default Object imm$logb$2(Object p0, Object p1){
    double b= Float$1c$0Instance.unwrap(p0);
    double x= Float$1c$0Instance.unwrap(p1);
    if (!(Double.isFinite(b) && b > 0.0 && b != 1.0)){ throw nonDetErr("Math.logb: the base must be greater than 0, finite, and not 1.0, given " + b); }
    logContract("logb", x);
    return Float$1c$0Instance.instance(StrictMath.log(x) / StrictMath.log(b));
  }
  default Object imm$log2$1(Object p0){
    double x= Float$1c$0Instance.unwrap(p0);
    logContract("log2", x);
    double res= StrictMath.log(x) / StrictMath.log(2.0);
    double k= Math.rint(res);
    return Float$1c$0Instance.instance(Math.scalb(1.0, (int)k) == x ? k : res);
  }
  default Object imm$asin$1(Object p0){
    double x= ((Float$1c$0Instance) p0).val();
    inverseTrigContract("asin", x);
    var theta= Float$1c$0Instance.instance(StrictMath.asin(x));
    return new Radian$2o$0(){
      @Override public Object read$$hash$0(){
        return theta;
      }
    };
  }
  default Object imm$acos$1(Object p0){
    double x= Float$1c$0Instance.unwrap(p0);
    inverseTrigContract("acos", x);
    var theta= Float$1c$0Instance.instance(StrictMath.acos(x));
    return new Radian$2o$0(){
      @Override public Object read$$hash$0(){
        return theta;
      }
    };
  }
  default Object imm$atan$1(Object p0){
    double x= Float$1c$0Instance.unwrap(p0);
    if (Double.isNaN(x)){
      throw nonDetErr("Math.atan: Input was NaN, cannot take the atan of NaN");
    }
    var theta= Float$1c$0Instance.instance(StrictMath.atan(x));
    return new Radian$2o$0(){
      @Override public Object read$$hash$0(){
        return theta;
      }
    };
  }

  default Object imm$atan2$2(Object p0, Object p1){
    double x= Float$1c$0Instance.unwrap(p0);
    double y= Float$1c$0Instance.unwrap(p1);
    if (Double.isNaN(x)){
      throw nonDetErr("Math.atan2: First argument was NaN, cannot take atan2 of NaN");
    }
    if (Double.isNaN(y)){
      throw nonDetErr("Math.atan2: Second argument was NaN, cannot take atan2 of NaN");
    }
    var theta= Float$1c$0Instance.instance(StrictMath.atan2(y, x));
    return new Radian$2o$0(){
      @Override public Object read$$hash$0(){
        return theta;
      }
    };
  }

  default Object imm$hypot$2(Object p0, Object p1){
    double x= Float$1c$0Instance.unwrap(p0);
    double y= Float$1c$0Instance.unwrap(p1);
    if (Double.isNaN(x)){
      throw nonDetErr("Math.hypot: First argument was NaN, cannot take hypot of NaN");
    }
    if (Double.isNaN(y)){
      throw nonDetErr("Math.hypot: Second argument was NaN, cannot take hypot of NaN");
    }
    return Float$1c$0Instance.instance(StrictMath.hypot(x, y));
  }
}