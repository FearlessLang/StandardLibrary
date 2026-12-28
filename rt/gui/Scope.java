package _base;

final class Scopes{
  static final Painter$5c$0 idP= new Painter$5c$0(){ @Override public Object imm$run$1(Object p0){ return p0; } };

  static Nat$c$0 n(long n){ return new Nat$c$0Instance(n); }
  static Instant$5c$0 time(long n){ return (Instant$5c$0) Instant$5c$0.instance.read$$hash$1(new Nat$c$0Instance(n)); }
  static Instant$5c$0 timeNanos(long n){ return time(n / 1000); }
  static WidthNat$as$0 w(long n){ return (WidthNat$as$0) WidthNat$as$0.instance.read$$hash$1(new Nat$c$0Instance(n)); }
  static HeightNat$lg$0 h(long n){ return (HeightNat$lg$0) HeightNat$lg$0.instance.read$$hash$1(new Nat$c$0Instance(n)); }
  static XInt$s$0 x(long n){ return (XInt$s$0) XInt$s$0.instance.read$$hash$1(new Int$c$0Instance(n)); }
  static YInt$s$0 y(long n){ return (YInt$s$0) YInt$s$0.instance.read$$hash$1(new Int$c$0Instance(n)); }
  static TextRatio$ls$0 ratio(double d){ return (TextRatio$ls$0) TextRatio$ls$0.instance.read$$hash$1(new Float$1c$0Instance(d)); }
  static double ratio(Object r){ return ((Float$1c$0Instance) unwrap(r)).val(); }
  static Object unwrap(Object w){ return ((Wrapper$5c$2) w).read$get$0(); }
  static int level(Object l){ return Byte.toUnsignedInt(((Byte$o$0Instance) unwrap(l)).val()); }
  static final int maxExtent= 32767;
  static final long maxImagePixels= 1L << 28;
  static int extent(Object n, String what){ return extent(Util.natToLong(n), what); }
  static int extent(long v, String what){
    if (Long.compareUnsigned(v, maxExtent) > 0){ throw Util.detErr(what + " " + Long.toUnsignedString(v) + " is too large; it must be <= " + maxExtent); }
    return (int) v;
  }
  static int coord(Object i, String what){
    long v= Util.intToLong(unwrap(i));
    if (v < -32768 || v > maxExtent){ throw Util.detErr(what + " " + v + " is out of range; it must be between -32768 and " + maxExtent); }
    return (int) v;
  }
  static long fpsOf(Object n, String what){
    long v= Util.natToLong(n);
    if (v < 1 || v > 500){ throw Util.detErr(what + " " + Long.toUnsignedString(v) + " is out of range; it must be between 1 and 500"); }
    return v;
  }
  static String newline(String s){
    int i= s.indexOf('\n');
    return i < 0 ? null : "a newline at offset " + s.codePointCount(0, i);
  }
  static String ustr(Object u){
    var cps= ((UStr$s$0Instance) u).val();
    return new String(cps, 0, cps.length);
  }
}