package _base;

import java.math.BigInteger;
import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;
public final class Util{
  static final String lifelineKey= "fearless.parentLifeline";
  private static final AtomicBoolean parentLifelineStarted= new AtomicBoolean();
  public static void installParentLifeline(){
    //This allows to 'disable' this check if there is no master process
    if (!"stdin".equals(System.getProperty(lifelineKey))){ return; }
    //makes sure this truly happens only one time
    if (!parentLifelineStarted.compareAndSet(false, true)){ return; }
    var t= new Thread(Util::watchParentLifeline, "FearlessParentLifeline");
    t.setDaemon(true);
    t.start();
  }
  private static void watchParentLifeline(){
    try{
      eachLine(System.in, line -> {
        if (line == null){ return; }
        if (line.startsWith(ProcessLocks.fromParent)){ ProcessLocks.hearParent(line.substring(ProcessLocks.fromParent.length())); }
        else{ inputFile(line); }
      });
    }
    finally{ parentGone(); }
  }
  ///When the memory is full it goes on later. A line that is longer than the buffer can be lost: then ``f`` gets null.
  ///The result is what comes after the last end of a line.
  static String eachLine(java.io.InputStream in, java.util.function.Consumer<String> f){
    byte[] bs= null;
    java.io.ByteArrayOutputStream line= null;
    var lost= false;
    for (int at= 0, size= 0;;){
      try{
        if (line == null){ line = new java.io.ByteArrayOutputStream(8192); }
        if (bs == null){ bs = new byte[8192]; }
        if (at == size){
          at = 0;
          size = 0;
          size = Math.max(0, in.read(bs));
          if (size == 0){ return line.size() == 0 ? "" : line.toString(java.nio.charset.StandardCharsets.UTF_8); }
        }
        if (bs[at] != '\n'){ if (!lost){ line.write(bs[at]); } at += 1; continue; }
        if (lost){ f.accept(null); lost = false; at += 1; continue; }
        var text= line.toString(java.nio.charset.StandardCharsets.UTF_8);
        f.accept(text.endsWith("\r") ? text.substring(0, text.length()-1) : text);
        line.reset();
        at += 1;
      }
      catch (java.io.IOException _){ return ""; }
      catch (OutOfMemoryError _){
        if (line != null && line.size() > 8192){ line = null; lost = true; }
        try{ Thread.sleep(10); }
        catch (Throwable _){}
      }
    }
  }
  ///A line FearlessInputFile: followed by a path, as PathClassLoader.argOf of Commons writes it, is one more input file of this program.
  private static void inputFile(String line){
    var prefix= "FearlessInputFile:";
    if (line.startsWith(prefix)){ _CapInputCursor$js0$0.add(java.util.List.of(pathOfArg(line.substring(prefix.length())))); }
  }
  private static void parentGone(){
    int code= 121;
    long haltMs= 2000L;
    try{
      var exit= new Thread(() -> Runtime.getRuntime().exit(code), "FearlessParentLifelineExit");
      exit.setDaemon(true);
      exit.start();
      sleepUninterruptibly(haltMs);
    }
    finally{
      while (true){
        try{ Runtime.getRuntime().halt(code); }
        catch (Throwable _){}
      }
    }
  }
  static void sleepUninterruptibly(long millis){
    boolean interrupted= false;
    try{
      long end= System.nanoTime()+java.util.concurrent.TimeUnit.MILLISECONDS.toNanos(millis);
      for (;;){
        long left= end-System.nanoTime();
        if (left<=0){ return; }
        try{
          Thread.sleep(java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(left));
          return;
        }
        catch (InterruptedException e){ interrupted = true; }
      }
    }
    finally{ if (interrupted){ Thread.currentThread().interrupt(); } }
  }
  public static Bool$o$0 bool(boolean b){ return b ? True$o$0.instance : False$1c$0.instance; }
  public static boolean isTrue(Object b){ return b == True$o$0.instance; }
  private static final Order$1c$0 ordLt= new Order$1c$0(){ @Override public Object read$$hash$1(Object m){ return ((OrderMatch$174$1)m).mut$lt$0(); } };
  private static final Order$1c$0 ordEq= new Order$1c$0(){ @Override public Object read$$hash$1(Object m){ return ((OrderMatch$174$1)m).mut$eq$0(); } };
  private static final Order$1c$0 ordGt= new Order$1c$0(){ @Override public Object read$$hash$1(Object m){ return ((OrderMatch$174$1)m).mut$gt$0(); } };
  public static Object ord(int i){ return i<0? ordLt : i==0? ordEq : ordGt; }
  public static Opt$c$1 optEmpty(){ return Opt$c$1.instance; }
  public static Opt$c$1 optSome(Object x){ return (Opt$c$1) Opts$o$0.instance.imm$$hash$1(x); }
  public static Opt$c$1 optNullable(Object o){
      if (o == null){return optEmpty();}
      return optSome(o);
  }
  public static Opt$c$1 toOpt(Optional<?> opt){
    return optNullable(opt.orElse(null));
  }
  public static Object ok(Object x){ return Actions$5c$0.instance.imm$ok$1(x); }
  public static Object fail(String msg){ return Actions$5c$0.instance.imm$msg$1(new Str$c$0Instance(msg)); }
  public static Object info(Object i){ return Actions$5c$0.instance.imm$info$1(i); }
  public static Action$2o$1 once(Supplier<Object> outcome){
    var res= new Action$2o$1(){
      Supplier<Object> pending; Action$2o$1 done;
      @Override public Object mut$run$1(Object m){
        if (pending != null){ var f= pending; pending= null; done= (Action$2o$1)f.get(); }
        return done.mut$run$1(m);
      }
    };
    res.pending= outcome;
    return res;
  }
  ///The paths a Fearless program reads from its properties are written by PathClassLoader.argOf of Commons.
  public static Path pathProperty(String key){ return pathOfArg(System.getProperty(key)); }
  static String argOfPath(Path p){
    if (!isWindows()){ return p.toUri().toString(); }
    var units= ByteBuffer.allocate(2*p.toString().length()).order(ByteOrder.LITTLE_ENDIAN);
    units.asCharBuffer().put(p.toString());
    return "Base16:"+HexFormat.of().withUpperCase().formatHex(units.array());
  }
  static boolean isWindows(){ return System.getProperty("os.name").startsWith("Windows"); }
  static Path pathOfArg(String text){
    if (!isWindows()){ return Path.of(URI.create(text)); }
    assert text.startsWith("Base16:");
    var units= HexFormat.of().parseHex(text, "Base16:".length(), text.length());
    assert units.length % 2 == 0;
    return Path.of(ByteBuffer.wrap(units).order(ByteOrder.LITTLE_ENDIAN).asCharBuffer().toString());
  }
  public static Error nonDetErr(String msg){
    return (Error)Error$1c$0.instance.imm$nonDeterministic$1(new Str$c$0Instance(msg));
    }
  public static Error detErr(String msg){
    var info= _base.Infos$1c$0.instance.imm$msg$1(new Str$c$0Instance(msg));
    return (Error) Error$1c$0.instance.imm$$bang$1(info);
  }
  public static BigInteger unsignedLongToBigInteger(long x){
    return x >= 0
      ? BigInteger.valueOf(x)
      : BigInteger.valueOf(x & Long.MAX_VALUE).setBit(63);
  }
  public static String toS(Object o){return ((Str$c$0Instance)((ToStr$1g$0)o).read$str$0()).val(); }
  public static String toStringBy(ToStrBy$5u$1 by, Object p0){
    return toS(by.imm$$hash$1(p0));
  }
  public static long natToLong(Object n){
    return ((Nat$c$0Instance)n).val();
  }
  public static long intToLong(Object n){
    return ((Int$c$0Instance)n).val();
  }
  public static int natToInt(Object n){
    long nat= ((Nat$c$0Instance)n).val();
    if (Long.compareUnsigned(nat, Integer.MAX_VALUE) > 0){
      throw nonDetErr("Nat "+Long.toUnsignedString(nat)+" is too large to be represented as an integer");
    }
    return (int) nat;
  }

  public static Object callMF$1(Object f){ return ((MF$7$1)f).mut$$hash$0(); }
  public static Object callMF$2(Object f, Object x){ return ((MF$7$2)f).mut$$hash$1(x); }
  public static Object callMF$3(Object f, Object x, Object y){ return ((MF$7$3)f).mut$$hash$2(x, y); }
  public static Object callMF$4(Object f, Object x, Object y, Object z){ return ((MF$7$4)f).mut$$hash$3(x, y, z); }
  public static Object callF$1(Object f){ return ((F$3$1)f).read$$hash$0(); }
  public static Object callF$2(Object f, Object x){ return ((F$3$2)f).read$$hash$1(x); }
  public static Object callF$3(Object f, Object x, Object y){ return ((F$3$3)f).read$$hash$2(x, y); }
  public static Object callF$4(Object f, Object x, Object y, Object z){ return ((F$3$4)f).read$$hash$3(x, y, z); }
  public static Object callF$5(Object f, Object w, Object x, Object y, Object z){ return ((F$3$5)f).read$$hash$4(w, x, y, z); }
  public static Object callF$6(Object f, Object v, Object w, Object x, Object y, Object z){ return ((F$3$6)f).read$$hash$5(v, w, x, y, z); }

  public static void check(boolean ok, String msg){
    if (!ok){ throw detErr(msg); }
  }
  private static final Integer lt= -1, eq= 0, gt= 1;//avoid some access to the cached integer maps
  private static final OrderMatch$174$1 cmpM= new OrderMatch$174$1(){
    @Override public Object mut$lt$0(){ return lt; }
    @Override public Object mut$eq$0(){ return eq; }
    @Override public Object mut$gt$0(){ return gt; }
  };
  public static int cmp(OrderBy$5e$2 by, Object a, Object b){//so this is the more general method
    var ohA= (Order$1c$1)by.imm$$hash$1(a);
    var ohB= (Order$1c$1)by.imm$$hash$1(b);
    return (Integer)((Order$1c$0)ohA.read$cmp$2(ohA.read$self$0(), ohB.read$self$0())).read$$hash$1(cmpM);
  }
  public static Comparator<Object> toComparator(OrderBy$5e$2 ordering){
    return (a, b) -> cmp(ordering, a, b);
  }
  public static Deterministic deterministic(Info$o$0 i){ return new Deterministic(i); }
  public static NonDeterministic nonDeterministic(Info$o$0 i){ return new NonDeterministic(i); }
  public static boolean topLevel(Supplier<Object> r){
    try{ var res= r.get(); endMarker(); _CapSync$5k$0.result("ok", res instanceof Info$o$0 i ? i : null); return true; }
    catch (Deterministic d){ uncaught("det", d.i, d); }
    catch (NonDeterministic d){ uncaught("nondet", d.i, d); }
    catch (EndedByManager _){ return true; }
    catch (Throwable t){ uncaught("nondet", (Info$o$0)Infos$1c$0.instance.imm$msg$1(new Str$c$0Instance(javaErrMsg(t))), t); }
    finally{
      Fork.awaitLambdas();
      System.out.flush();
    }
    return false;
  }
  public static void end(boolean ok){
    if (ok){ return; }
    Thread.currentThread().setUncaughtExceptionHandler((_, _) -> {});
    throw new Error();
  }
  private static void uncaught(String kind, Info$o$0 i, Throwable d){
    if (_CapSync$5k$0.result(kind, (Info$o$0)_CapTry$2s$0.addStackInfo(i, d))){ return; }
    printInfo(i, d);
  }
  private static void endMarker(){
    var m= System.getProperty("fearless.endMarker");
    if (m != null){ System.out.print(m+"\n"); }
  }
  public static void printInfo(Info$o$0 i, Throwable d){
    printPart(i);
    for (var f : _Throw$1c$0.frames(d.getStackTrace())){ System.err.print(_Throw$1c$0.fmtFrame(f)+"\n"); }
  }
  private static void printPart(Info$o$0 i){
    var map= ((Map$c$2Instance)i.imm$softMap$0()).elems();
    var list= List$o$1Instance.asJava(i.imm$softList$0());
    if (map.size() == 0 && list.isEmpty()){ printMsg(i); return; }
    var caught= map.size() == 2 && map.keys().allMatch(k -> is(k, "info") || is(k, "stack"));
    if (caught){
      printPart((Info$o$0)entry(map, "info"));
      List$o$1Instance.asJava(((Info$o$0)entry(map, "stack")).imm$softList$0()).forEach(f -> printFrame((Info$o$0)f));
      return;
    }
    list.forEach(e -> printElement((Info$o$0)e));
    map.elems().forEach(Util::printEntry);
  }
  private static void printEntry(KeyTable.Elem e){
    if (is(e.key(), "msg")){ printPart((Info$o$0)e.val()); return; }
    System.err.print(toS(e.key())+": "+toS(e.val())+"\n");
  }
  private static void printElement(Info$o$0 e){
    var plain= ((Map$c$2Instance)e.imm$softMap$0()).elems().size() == 0 && List$o$1Instance.asJava(e.imm$softList$0()).isEmpty();
    if (plain){ printMsg(e); return; }
    System.err.print(toS(e)+"\n");
  }
  private static void printFrame(Info$o$0 f){
    var m= ((Map$c$2Instance)f.imm$softMap$0()).elems();
    System.err.print(_Throw$1c$0.fmtFrame(msg(m, "fileName"), msg(m, "typeName"), msg(m, "methodName"), msg(m, "lineNumber"))+"\n");
  }
  private static Object entry(KeyTable m, String label){ return m.elems().stream().filter(e -> is(e.key(), label)).findFirst().orElseThrow().val(); }
  private static String msg(KeyTable m, String label){ return ((Str$c$0Instance)((Info$o$0)entry(m, label)).imm$softMsg$0()).val(); }
  private static boolean is(Object k, String label){
    return k instanceof Str$c$0Instance s && s.val().equals(label);
    }
  private static void printMsg(Info$o$0 i){ System.err.print(((Str$c$0Instance)i.imm$softMsg$0()).val()+"\n"); }
  public static RuntimeException asFearlessError(Throwable t){
    for (var c= t; c != null; c = c.getCause()){
      if (c instanceof Deterministic d){ return d; }
      if (c instanceof NonDeterministic n){ return n; }
    }
    return nonDeterministic((Info$o$0)Infos$1c$0.instance.imm$msg$1(new Str$c$0Instance(javaErrMsg(t))));
}
  static String javaErrMsg(Throwable t){
    for (var c= t; c != null; c = c.getCause()){
      if (c instanceof StackOverflowError){ return "The program ran out of stack space"; }
      if (c instanceof OutOfMemoryError){ return "The program ran out of memory"; }
    }
    var msg= t.getMessage();
    var crash= "Fearless crashed (this is a bug).\nPlease report this error and include the details below.\n"+t.getClass().getName();
    if (msg == null || msg.isBlank()){ return crash; }
    return crash+": "+InputFile.portable(msg);
  }
  static Object strOf(String text, String where){
    var bad= text.codePoints().filter(c -> !UStr$s$0Instance.isStrScalar(c)).findFirst();
    if (bad.isPresent()){ throw nonDetErr(where+" holds the character "+String.format(java.util.Locale.ROOT, ".u`%04X`", bad.getAsInt())+", which a Str cannot hold."); }
    return Str$c$0Instance.instance(text);
  }
}
@SuppressWarnings("serial")
final class Deterministic extends RuntimeException{
  final Info$o$0 i;Deterministic(Info$o$0 i){this.i= i;}
  Deterministic plus(Object more){
    var res= new Deterministic((Info$o$0)i.imm$$plus$1(more));
    res.setStackTrace(getStackTrace());
    return res;
  }
}
@SuppressWarnings("serial")
final class NonDeterministic extends RuntimeException{
  final Info$o$0 i;NonDeterministic(Info$o$0 i){this.i= i;}
}
@SuppressWarnings("serial")
final class EndedByManager extends Error{}