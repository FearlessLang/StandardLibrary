package _base;

import static _base.Util.*;
import static java.lang.Double.doubleToRawLongBits;

public final class _CapFloatMath$4y0$0 implements CapFloatMath$4y0$0{
  @Override public Object mut$iso$0(){ return this; }
  @Override public Object mut$close$0(){ return this; }
  @Override public Object mut$sameBits$2(Object a, Object b){ return bool(doubleToRawLongBits(Float$1c$0Instance.unwrap(a)) == doubleToRawLongBits(Float$1c$0Instance.unwrap(b))); }
  @Override public Object mut$pow$2(Object a, Object b){ return ((Float$1c$0Instance)a).pow(b, Math::pow); }
}
