package _base;

import static _base.Util.*;
import static java.nio.charset.StandardCharsets.UTF_16BE;
import static java.nio.charset.StandardCharsets.UTF_16LE;
import static java.nio.charset.StandardCharsets.UTF_8;
import java.nio.IntBuffer;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

public record UStr$s$0Instance(int[] val) implements UStr$s$0{
  private static final Pattern uCodeText= Pattern.compile("[0-9A-F]{1,6}(?: [0-9A-F]{1,6})*+");
  private static final int[] empty= {};
  private static final int[] nl= {'\n'};
  private static final Charset utf32le= Charset.forName("UTF-32LE");
  private static final Charset utf32be= Charset.forName("UTF-32BE");
  private static final int[] quote= {'"'};
  private static final String strChars=
    "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ+-*/=<>,.;:()[]{}`'\"!?@#$%^&_|~\\ \n";

  private static final UStr$s$0Instance emptyUStr= new UStr$s$0Instance(empty);
  private static final UStr$s$0Instance[] size1= IntStream.range(0, 256)
    .mapToObj(c -> new UStr$s$0Instance(new int[]{ c }))
    .toArray(UStr$s$0Instance[]::new);
  public static UStr$s$0 instance(int[] val){
    if (val.length == 0){ return emptyUStr; }
    if (val.length == 1 && val[0] < size1.length){ return size1[val[0]]; }
    return new UStr$s$0Instance(val);
  }
  public static UStr$s$0 instance(String val){
    var res= val.codePoints().toArray();
    assert Arrays.stream(res).allMatch(UStr$s$0Instance::isScalar);
    return instance(res);
  }
  static UStr$s$0Instance size1(int c){ return size1[c]; }

  @Override public String toString(){ return "UStr["+strUCode(val)+"]"; }

  @Override public Object read$uStr$0(){ return this; }
  @Override public Object read$imm$0(){ return this; }

  @Override public Object imm$$plus$1(Object p0){
    return new UStr$s$0Instance(cat("UStr+", val, ((UStr$s$0Instance)p0).val));
  }
  @Override public Object imm$$or$1(Object p0){
    return new UStr$s$0Instance(cat("UStr|", val, nl, ((UStr$s$0Instance)p0).val));
  }
  @Override public Object imm$$xor$1(Object p0){
    return new UStr$s$0Instance(cat("UStr^", val, quote, ((UStr$s$0Instance)p0).val));
  }

  @Override public Object imm$$or$0(){ return new UStr$s$0Instance(cat("UStr|", val, nl)); }
  @Override public Object imm$$xor$0(){ return new UStr$s$0Instance(cat("UStr^", val, quote)); }

  @Override public Object imm$isEmpty$0(){ return bool(val.length == 0); }
  @Override public Object imm$size$0(){ return Nat$c$0Instance.instance(val.length); }

  @Override public Object imm$escape$0(){ return Str$c$0Instance.instance(escapeText(val)); }

  @Override public Object imm$scalarHex$0(){ return Str$c$0Instance.instance(strUCode(val)); }

  @Override public Object imm$isStr$0(){ return bool(isStr(val)); }

  @Override public Object imm$tryGetStr$0(){
    if (isStr(val)){ return ok(Str$c$0Instance.instance(new String(val, 0, val.length))); }
    int i= 0;
    while (isStrScalar(val[i])){ i += 1; }
    return fail(String.format(Locale.ROOT, "UStr.getStr: the scalar value .u`%04X` at index %d is not a character of Str; the characters of Str are .u`000A` and .u`0020` to .u`007E`.", val[i], i));
  }
  @Override public Object imm$str$0(){
    return isStr(val)
      ? optSome(Str$c$0Instance.instance(new String(val, 0, val.length)))
      : optEmpty();
  }
  @Override public Object imm$flow$0(){
    return Flow$o$1Instance.of(Arrays.stream(val).mapToObj(e -> (Object)Nat$c$0Instance.instance((long)e)), FlowMode.ParImm);
  }
  @Override public Object read$seqFlow$0(){ return Flow$o$1Instance.of(Arrays.stream(val).mapToObj(e -> (Object)Nat$c$0Instance.instance((long)e)), FlowMode.Seq); }
  @Override public Object mut$seqFlow$0(){ return read$seqFlow$0(); }
  @Override public Object imm$equalRepr$1(Object p0){
    return bool(Arrays.equals(val, ((UStr$s$0Instance)p0).val));
  }
  @Override public Object imm$hashRepr$0(){
    return Nat$c$0Instance.instance(Arrays.hashCode(val));
  }
  @Override public Object imm$u$1(Object p0){ return u("UStr.u", val, p0); }
  static Object u(String m, int[] val, Object p0){ return new UStr$s$0Instance(cat(m, val, parseUCode(m, ((Str$c$0Instance)p0).val()))); }
  @Override public Object imm$joinStr$1(Object p0){
    @SuppressWarnings("unchecked")
    List<UStr$s$0Instance> parts= (List<UStr$s$0Instance>)(Object)Flow$o$1Instance.toJava(p0);
    return new UStr$s$0Instance(join("UStr.joinStr", val, parts));
  }
  @Override public Object imm$utf8$0(){ return bytes(UTF_8); }
  @Override public Object imm$utf16Le$0(){ return bytes(UTF_16LE); }
  @Override public Object imm$utf16Be$0(){ return bytes(UTF_16BE); }
  @Override public Object imm$utf32Le$0(){ return bytes(utf32le); }
  @Override public Object imm$utf32Be$0(){ return bytes(utf32be); }
  private Object bytes(Charset cs){
    var bs= new String(val, 0, val.length).getBytes(cs);
    var res= new ArrayList<Object>(bs.length);
    for (var b : bs){ res.add(Byte$o$0Instance.instance(b)); }
    return List$o$1Instance.wrap(res);
  }
  @Override public Object imm$norm$0(){ return myCache.computeIfAbsent(IntBuffer.wrap(val), _ -> new Norm(this)); }
  static java.util.concurrent.ConcurrentHashMap<Object,Object> myCache= new java.util.concurrent.ConcurrentHashMap<>(); 

  private static int[] cat(String m, int[] a, int[] b){
    var res= new int[Str$c$0Instance.size(m, "UStr", (long) a.length + b.length)];
    System.arraycopy(a, 0, res, 0, a.length);
    System.arraycopy(b, 0, res, a.length, b.length);
    return res;
  }
  private static int[] cat(String m, int[] a, int[] b, int[] c){
    var res= new int[Str$c$0Instance.size(m, "UStr", (long) a.length + b.length + c.length)];
    System.arraycopy(a, 0, res, 0, a.length);
    System.arraycopy(b, 0, res, a.length, b.length);
    System.arraycopy(c, 0, res, a.length + b.length, c.length);
    return res;
  }
  private static int[] join(String m, int[] sep, List<UStr$s$0Instance> parts){
    if (parts.isEmpty()){ return empty; }
    long size= (long) sep.length * (parts.size() - 1);
    for (var p : parts){ size += p.val.length; }
    var res= new int[Str$c$0Instance.size(m, "UStr", size)];
    int off= 0;
    for (int i= 0; i<parts.size(); i += 1){
      if (i!=0){
        System.arraycopy(sep, 0, res, off, sep.length);
        off += sep.length;
      }
      var cur= parts.get(i).val;
      System.arraycopy(cur, 0, res, off, cur.length);
      off += cur.length;
    }
    return res;
  }
  private static boolean isStr(int[] cps){
    for (int cp : cps){ if (!isStrScalar(cp)){ return false; } }
    return true;
  }

  private static String strUCode(int[] cps){
    if (cps.length==0){ return ""; }
    var res= new StringBuilder();
    for (int i= 0; i<cps.length; i += 1){
      if (i!=0){ res.append(' '); }
      appendHex(res, cps[i]);
    }
    return res.toString();
  }
  private static void appendHex(StringBuilder res, int cp){
    String s= Integer.toHexString(cp).toUpperCase(Locale.ROOT);
    for (int i= s.length(); i < 4; i += 1){ res.append('0'); }
    res.append(s);
  }
  private static int[] parseUCode(String m, String s){
    if (s.isEmpty()){ return empty; }
    if (!uCodeText.matcher(s).matches()){ throw detErr(m+": "+Str$c$0Instance.strExpr(s)+" is not a sequence of uppercase hexadecimal numbers of 1 to 6 digits separated by single spaces."); }
    String[] parts= s.split(" ");
    var res= new int[parts.length];
    for (int i= 0; i<parts.length; i += 1){
      int cp= Integer.parseInt(parts[i], 16);
      if (!isScalar(cp)){ throw detErr(String.format(Locale.ROOT, "%s: %04X is not a unicode scalar value; the unicode scalar values are .u`0000` to .u`D7FF` and .u`E000` to .u`10FFFF`.", m, cp)); }
      res[i] = cp;
    }
    return res;
  }
  private static String escapeText(int[] cps){
    var res= new StringBuilder();
    int i= 0;
    do{
      int j= run(cps, i, true);
      int k= run(cps, j, false);
      var hex= k == j ? "" : "\""+strUCode(Arrays.copyOfRange(cps, j, k))+"\"";
      var term= receiver(Str$c$0Instance.strExpr(new String(cps, i, j-i)))+".u"+hex;
      res.append(i == 0 ? term : "+("+term+")");
      i = k;
    } while (i < cps.length);
    return res.toString();
  }
  private static int run(int[] cps, int i, boolean safe){
    while (i < cps.length && isStrScalar(cps[i]) == safe){ i += 1; }
    return i;
  }
  private static String receiver(String e){
    return isOneLiteral(e) ? e : "("+e+")";
  }
  private static boolean isOneLiteral(String e){
    return e.length() >= 2
      && (e.charAt(0) == '"' || e.charAt(0) == '`')
      && e.indexOf(e.charAt(0), 1) == e.length() - 1;
  }
  public static boolean isScalar(int cp){
    return 0 <= cp && cp <= 0x10FFFF && !(0xD800 <= cp && cp <= 0xDFFF);
  }
  public static boolean isStrScalar(int cp){
    return cp < 128 && strChars.indexOf((char)cp) != -1;
  }
}