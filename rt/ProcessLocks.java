package _base;

import static _base.Util.*;
import static java.nio.file.StandardOpenOption.CREATE;
import static java.nio.file.StandardOpenOption.READ;
import static java.nio.file.StandardOpenOption.WRITE;

import java.io.IOException;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.function.LongSupplier;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/// The locks of the data projects, and what this process and the processes that it started say to each other about them.
/// The lock file of a data project has three locks of the system, each one byte: shared for a read lock, exclusive for the edit lock. Nothing is written in it.
/// - `family`: this process or a process below it has the lock. Who gives its lock to a booked process keeps this one until that process has taken the lock.
/// - `own`: this process has the lock.
/// - `seat`: who has the lock has this one too. Who waits for the lock waits in the system for this one: no other lock is ever waited for in the system.
/// The file `processes` has the `turn`, that a process has only while it tries to take locks, and one byte for each process that another one started: that process and all below it hold it, shared, while they run.
/// The thread `locks` makes all the steps: a stack overflow or an interruption of the program never comes in the middle of one, and it never waits in the system. It also stops this process, whatever the program does.
/// A step can fail, since the memory can be full, and then it can be made again: a release and a message are made again until they are done.
final class ProcessLocks{
  static final String aboveKey= "fearlessProcess.above";
  static final String fromParent= "FearlessLocks: ";
  static final LongSupplier forever= () -> Long.MAX_VALUE;
  record Locks(Map<String,Boolean> edits){
    boolean clash(Locks o){ return edits.entrySet().stream().anyMatch(e -> o.has(e.getKey()) && (e.getValue() || o.edit(e.getKey()))); }
    boolean covers(Locks o){ return o.edits.entrySet().stream().allMatch(e -> has(e.getKey()) && (edit(e.getKey()) || !e.getValue())); }
    boolean has(String name){ return edits.containsKey(name); }
    boolean edit(String name){ return edits.getOrDefault(name, false); }
    @Override public String toString(){ return edits.entrySet().stream().map(e -> URLEncoder.encode(e.getKey(), StandardCharsets.UTF_8)+":"+e.getValue()).collect(Collectors.joining(",", "[", "]")); }
    static Locks of(String text){
      var res= new TreeMap<String,Boolean>();
      Arrays.stream(text.substring(1, text.length()-1).split(",")).filter(l -> !l.isEmpty()).forEach(l -> res.put(URLDecoder.decode(l.substring(0, l.indexOf(':')), StandardCharsets.UTF_8), l.endsWith(":true")));
      return new Locks(res);
    }
  }
  /// A wait of the program, from its request to its end, or to the release of what it took.
  static final class Wait{
    final Fork by= Fork.current();
    private volatile long yours= 0;
    private boolean over= false;
  }
  /// The book `n` that a child got: for a .book in the lambda of `lambda`, or, when `lambda` is null, for the book `relayed` of the parent of this process.
  private static final class Question{
    final long n;
    final Wait lambda;
    final long relayed;
    Optional<Optional<Locks>> answer= Optional.empty();
    Question(long n, Wait lambda, long relayed){ this.n= n; this.lambda= lambda; this.relayed= relayed; }
  }
  /// A process that this one started. `asked` is the number of the last book that it got. `until` and `told` are the "stop" and the "end" that it got.
  static final class Child{
    private final Process p;
    private final LinkedBlockingQueue<Step<Boolean>> out= sender();
    private long number= 0;
    private long asked= 0;
    private final ArrayList<Question> questions= new ArrayList<>();
    private long until= Long.MAX_VALUE;
    private boolean told= false;
    private volatile boolean busy= false;
    private volatile int silent= 0;
    private boolean read= false;
    private boolean cut= false;
    private boolean over= false;
    Child(Process p){
      this.p= p;
    }
    void add(){ with(() -> over(this) || children.add(this) && go()); }
    /// Its main starts only when this process knows it: so this process does not end before it.
    private boolean go(){
      if (number != 0 && children.contains(this) && !told && !ending){ say("go 0"); }
      return true;
    }
    void hears(Runnable line){
      busy = true;
      try{ line.run(); }
      finally{ silent = 0; busy = false; }
    }
    private void stop(long at){
      if (at >= until){ return; }
      say("stop "+Math.max(0, (at-now()+999_999)/1_000_000));
      until = at;
    }
    private void end(){
      if (told){ return; }
      say("end 0");
      told = true;
    }
    /// Once every second after the stop: a process that is well says "alive". One that did not in 10 looks is ended by the system, with all that it started.
    private void look() throws IOException{
      if (until == Long.MAX_VALUE){ return; }
      silent = busy ? 0 : silent+1;
      if (silent < 10){ return; }
      var java= Path.of(_CapSync$5k$0.java()).toRealPath();
      var below= p.descendants().filter(h -> h.info().command().filter(c -> Path.of(c).equals(java)).isPresent()).toList();
      p.destroyForcibly();
      below.forEach(ProcessHandle::destroyForcibly);
    }
    private void say(String text){
      var bs= (fromParent+text+"\n").getBytes(StandardCharsets.UTF_8);
      out.add(() -> {
        p.getOutputStream().write(bs);
        p.getOutputStream().flush();
        return true;
      });
    }
    /// The book `n` is of no use any more: the child forgets it, with its yes. A step that is made again can come here with a yes that is in use.
    private void drop(long n){
      if (promised.stream().noneMatch(p -> p.child() == this && p.n() == n) && said.stream().noneMatch(s -> s.child() == this && s.childN() == n)){ say("not "+n); }
    }
    /// A question is old when its lambda is over, or the book of the parent that it is for.
    private void dropOld(){
      for (var q : List.copyOf(questions)){
        if (q.lambda != null ? !q.lambda.over : ProcessLocks.asked.containsKey(q.relayed)){ continue; }
        if (q.answer.isEmpty() || q.answer.get().isPresent()){ drop(q.n); }
        questions.remove(q);
      }
    }
    private Question ask(Locks offer, Wait lambda, long relayed){
      asked += 1;
      var res= new Question(asked, lambda, relayed);
      say("book "+res.n+" "+offer);
      questions.add(res);
      return res;
    }
  }
  private record Held(Wait by, Locks locks){}
  /// A yes of `child`. At the end of its lambda the child gets "yours", and `lambda` is null.
  private record Promise(Wait lambda, Child child, long n, Locks locks){ boolean kept(){ return lambda == null || lambda.over; } }
  /// A yes to the parent that is still good: for a wait of this process, or passed on from the yes `childN` of `child`.
  private record Said(long n, Locks locks, Wait by, Child child, long childN){}
  private static final class LockFile{
    final FileChannel channel;
    FileLock family= null, own= null, seat= null;
    LockFile(FileChannel channel){ this.channel= channel; }
    FileLock take(FileLock old, long at, boolean edit) throws IOException{
      if (old != null){ return old; }
      try{ return channel.tryLock(at, 1, !edit); }
      catch (OverlappingFileLockException _){ return null; }
    }
    static FileLock drop(FileLock old) throws IOException{
      if (old != null){ old.release(); }
      return null;
    }
  }
  private interface Step<T>{ T run() throws IOException; }
  private static final class Job<T>{
    final Step<T> step;
    T res;
    Throwable error;
    Job(Step<T> step){ this.step= step; }
    void run(){
      error = null;
      try{ res = step.run(); }
      catch (Throwable t){ error = t; }
    }
  }
  private static final Path dir= DataFiles.locks.values().stream().map(Path::getParent).findFirst().orElseGet(() -> pathProperty("fearlessUser.dir").resolve(".out", "waits"));
  private static final String marker= System.getProperty(_CapSync$5k$0.markerKey);
  private static final Object desk= new Object();
  private static Job<?> job= null;
  private static boolean late= false, missing= false;
  private static long news= 0;
  private static boolean started= false;
  /// The end of the time of a stop, and the "end" that this process got. When it is `ending` it waits only for the end of `children`, and `cut` says that a lambda that edits was stopped in the middle in one that has ended.
  private static long until= Long.MAX_VALUE, nextLook= 0;
  private static boolean told= false, ending= false, cut= false, returned= false;
  private static final long zero= System.nanoTime();
  private static String above= "";
  private static FileChannel processes= null;
  private static final ArrayList<FileLock> running= new ArrayList<>();
  private static final TreeMap<String,LockFile> files= new TreeMap<>();
  private static final ArrayList<Child> children= new ArrayList<>();
  private static final ArrayList<Held> held= new ArrayList<>();
  private static final ArrayList<Promise> promised= new ArrayList<>();
  private static final ArrayList<Said> said= new ArrayList<>();
  private static final ArrayList<Wait> events= new ArrayList<>();
  /// The books of the parent that have no answer yet, with their offers.
  private static final TreeMap<Long,Locks> asked= new TreeMap<>();
  private static final LinkedBlockingQueue<Step<Boolean>> out= sender();
  private static final ConcurrentHashMap<String,CompletableFuture<Void>> heard= new ConcurrentHashMap<>();
  private static final ConcurrentHashMap<String,FileChannel> ears= new ConcurrentHashMap<>();
  /// What to wait for after a try in vain: for news, or for a millisecond.
  private static final CompletableFuture<Void> never= new CompletableFuture<>(), soon= new CompletableFuture<>();
  /// Another process has the turn.
  private static final Optional<String> busy= Optional.of("");
  private static final Job<Boolean> clean= new Job<>(ProcessLocks::clean), stop= new Job<>(ProcessLocks::stop);
  static{
    Util.usesLocks = true;
    daemon("locks", ProcessLocks::work);
  }
  static Thread daemon(String name, Runnable r){
    var t= new Thread(null, r, name, 1<<22);
    t.setDaemon(true);
    t.start();
    return t;
  }
  private static void work(){
    synchronized (desk){
      while (true){
        var ms= 10L;
        try{ ms = pause(); }
        catch (Throwable _){}
        try{ if (job == null){ desk.wait(ms); } }
        catch (InterruptedException _){}
        if (late || missing){ clean.run(); desk.notifyAll(); }
        if (job != null){
          job.run();
          job = null;
          desk.notifyAll();
        }
        stop.run();
      }
    }
  }
  private static long pause(){
    if (late || missing){ return 10; }
    if (until == Long.MAX_VALUE && !told && children.stream().allMatch(c -> c.until == Long.MAX_VALUE)){ return 0; }
    var left= (until-now())/1_000_000;
    return left <= 0 ? 1000 : Math.min(left+1, 1000);
  }
  private static long now(){ return System.nanoTime()-zero; }
  /// What is next in a stop: see `stop`, `end` and `alive` in the design.
  private static boolean stop() throws IOException{
    var edits= held.stream().anyMatch(h -> !h.by().over && h.locks().edits().containsValue(true));
    ending |= told && !edits || until <= now();
    var look= now() >= nextLook;
    if (look){ nextLook = now()+1_000_000_000; }
    if (look && until != Long.MAX_VALUE && marker != null){ say("alive 0"); }
    for (var c : List.copyOf(children)){
      c.stop(until);
      if (ending){ c.end(); }
      if (look){ c.look(); }
      if (ending){ over(c); }
    }
    if (!ending || !children.isEmpty()){ return false; }
    var code= marker == null ? 121 : edits || cut ? 1 : 0;
    if (marker != null && !returned){ Runtime.getRuntime().halt(code); }
    Util.leave(code);
    return true;
  }
  /// Writes the messages to one process, until one says false: a full pipe stops only this thread.
  private static LinkedBlockingQueue<Step<Boolean>> sender(){
    var res= new LinkedBlockingQueue<Step<Boolean>>();
    daemon("messages", () -> {
      for (var goesOn= true; goesOn;){
        try{ goesOn = res.take().run(); }
        catch (Throwable _){}
      }
    });
    return res;
  }
  private static int stackLeft(int calls){ return calls == 0 ? 0 : 1+stackLeft(calls-1); }
  private static <T> T with(Step<T> step){
    stackLeft(300);
    var mine= new Job<>(step);
    ask(mine);
    if (mine.error instanceof IOException e){ throw nonDetErr("The locks of the data projects and of the processes cannot be used: "+e.getClass().getSimpleName()+"."); }
    if (mine.error instanceof Error e){ throw e; }
    if (mine.error instanceof RuntimeException e){ throw e; }
    return mine.res;
  }
  private static synchronized void ask(Job<?> mine){
    var interrupted= false;
    synchronized (desk){
      job = mine;
      desk.notifyAll();
      while (job == mine){
        try{ desk.wait(); }
        catch (InterruptedException _){ interrupted = true; }
      }
    }
    if (interrupted){ Thread.currentThread().interrupt(); }
  }
  private static <T> T retry(Step<T> step){
    while (true){
      try{ return with(step); }
      catch (Throwable _){ sleep(); }
    }
  }
  private static void sleep(){
    try{ Thread.sleep(1); }
    catch (InterruptedException _){}
  }
  private static long seen(){ synchronized (desk){ return news; } }
  /// Waits until there are news, or `seat` was free and 10 ms have passed, or the time is over. Nobody tells an argument of a `ForkJoin` that it is forgotten: it looks.
  private static void await(long seen, CompletableFuture<?> seat, LongSupplier left){
    var most= Fork.current() == null ? 1_000_000 : 100;
    var start= System.nanoTime();
    synchronized (desk){
      while (news == seen){
        var rest= Math.min(left.getAsLong(), seat.isDone() ? 10_000_000-(System.nanoTime()-start) : Long.MAX_VALUE);
        if (rest <= 0){ return; }
        try{ desk.wait(Math.min(rest/1_000_000+1, most)); }
        catch (InterruptedException _){ throw interrupted(); }
      }
    }
  }
  static void reqNotForgotten(Fork since){ if (Fork.isForgotten(since)){ throw nonDetErr("An argument of a ForkJoin does not wait for another process after an argument before it has failed."); } }
  static Error interrupted(){ return nonDetErr("A wait of this program was interrupted."); }

  private static FileChannel open(String name) throws IOException{
    Files.createDirectories(dir);
    return FileChannel.open(dir.resolve(name), CREATE, READ, WRITE);
  }
  private static FileChannel processes() throws IOException{
    if (processes == null){ processes = open("processes"); }
    return processes;
  }
  private static LockFile file(String name) throws IOException{
    if (!files.containsKey(name)){ files.put(name, new LockFile(open(name))); }
    return files.get(name);
  }
  /// Releases what this process does not need, and takes the family lock and the seat of what it has.
  private static void complete() throws IOException{
    var res= false;
    for (var e : files.entrySet()){
      var name= e.getKey();
      var f= e.getValue();
      var has= held.stream().anyMatch(h -> h.locks().has(name));
      if (!has){ f.own = LockFile.drop(f.own); }
      if (!has && promised.stream().noneMatch(p -> p.kept() && p.locks().has(name))){ f.family = LockFile.drop(f.family); }
      if (!has){ f.seat = LockFile.drop(f.seat); continue; }
      var edit= held.stream().anyMatch(h -> h.locks().edit(name));
      f.family = f.take(f.family, 0, edit);
      f.seat = f.take(f.seat, 2, edit);
      res |= f.family == null || f.seat == null;
    }
    missing = res;
  }
  /// The first one of `wanted` that this process keeps for a process below it, or that another thread has. This process is not stuck there: it will have it.
  private static Optional<String> ofThisProcess(Locks wanted){
    return wanted.edits().keySet().stream().filter(k -> promised.stream().anyMatch(p -> p.kept() && p.locks().has(k)) || held.stream().anyMatch(h -> h.locks().has(k) && (h.locks().edit(k) || wanted.edit(k)))).findFirst();
  }
  /// Takes all of `wanted`, or none of them: then the result is the first one that can not be taken, or `busy`.
  private static Optional<String> takeAll(Wait w, Locks wanted) throws IOException{
    complete();
    if (wanted.edits().isEmpty()){ held.add(new Held(w, wanted)); return Optional.empty(); }
    var turn= processes().tryLock(0, 1, false);
    if (turn == null){ return busy; }
    try{
      for (var name : wanted.edits().keySet()){
        var f= file(name);
        f.family = f.take(f.family, 0, wanted.edit(name));
        if (f.family != null){ f.own = f.take(f.own, 1, wanted.edit(name)); }
        if (f.family == null || f.own == null){ return Optional.of(name); }
      }
      held.add(new Held(w, wanted));
      return Optional.empty();
    }
    finally{
      try{ complete(); }
      finally{ turn.release(); }
    }
  }
  /// The end of a wait in the system for the seat of `name`. Such a wait can not be stopped: the next one for the same seat joins it.
  private static CompletableFuture<Void> seat(String name, boolean edit){
    return heard.compute(name+edit, (_, old) -> {
      if (old != null && !old.isDone()){ return old; }
      var res= new CompletableFuture<Void>();
      daemon("listener", () -> sit(name, edit, res));
      return res;
    });
  }
  /// Closing any channel of a file can release all the locks that the process has on that file: so a channel is used again, and never closed.
  private static void sit(String name, boolean edit, CompletableFuture<Void> res){
    try{
      if (!ears.containsKey(name)){ ears.put(name, open(name)); }
      ears.get(name).lock(2, 1, !edit).release();
    }
    catch (IOException|OverlappingFileLockException|OutOfMemoryError _){}
    synchronized (desk){
      res.complete(null);
      desk.notifyAll();
    }
  }

  private static void say(String text){
    var bs= (marker+" "+text+"\n").getBytes(StandardCharsets.UTF_8);
    out.add(() -> {
      System.err.write(bs, 0, bs.length);
      System.err.flush();
      return true;
    });
  }
  private static void answer(long n, Optional<Locks> yes, Wait w, Child child, long childN){
    if (yes.isPresent() && said.stream().noneMatch(s -> s.n() == n)){ said.add(new Said(n, yes.get(), w, child, childN)); }
    say(yes.map(l -> "yes "+n+" "+l).orElse("no "+n));
    asked.remove(n);
  }
  /// An earlier yes for the same lock was for another process.
  private static boolean forOther(Locks wanted, Wait w, Child child){ return said.stream().anyMatch(s -> s.locks().clash(wanted) && (s.by() != w || s.child() != child)); }
  private static void close(Predicate<Said> of, String word){
    for (var s : List.copyOf(said)){
      if (!of.test(s)){ continue; }
      say(word+" "+s.n());
      said.remove(s);
    }
  }
  /// The end of each yes for the wait `w`: "taken" for the one that brought the locks, and "not" for the others.
  private static void close(Wait w){
    close(s -> s.by() == w && s.n() == w.yours, "taken");
    close(s -> s.by() == w, "not");
  }
  /// One try to take `wanted`: when it is in vain, the result is what to wait for.
  private static Optional<CompletableFuture<Void>> look(Wait w, Locks wanted, boolean giveUp) throws IOException{
    var stops= until != Long.MAX_VALUE && !wanted.edits().isEmpty() && held.stream().noneMatch(h -> h.by() == w);
    var own= stops ? Optional.<String>empty() : ofThisProcess(wanted);
    if (w.yours == 0 || stops){
      var res= own.isPresent() ? own : stops ? wanted.edits().keySet().stream().findFirst() : takeAll(w, wanted);
      if (res == busy){ return Optional.of(soon); }
      if (res.isPresent() && own.isEmpty()){ List.copyOf(asked.keySet()).forEach(n -> answer(n, Optional.of(wanted).filter(l -> !giveUp && !stops && asked.get(n).covers(l) && !forOther(l, w, null)), w, null, 0)); }
      if (res.isEmpty() || giveUp || stops && w.yours != 0){ close(w); }
      return res.map(k -> own.isPresent() || giveUp || stops ? never : seat(k, wanted.edit(k)));
    }
    if (held.stream().noneMatch(h -> h.by() == w)){
      if (own.isPresent()){ return Optional.of(soon); }
      for (var name : wanted.edits().keySet()){
        var f= file(name);
        f.own = f.take(f.own, 1, wanted.edit(name));
        if (f.own == null){ return Optional.of(soon); }
      }
      held.add(new Held(w, wanted));
    }
    close(w);
    complete();
    return wanted.edits().keySet().stream().filter(k -> files.get(k).family == null).findFirst().map(_ -> soon);
  }
  static boolean take(LongSupplier left, Wait w, Locks wanted){
    while (true){
      reqNotForgotten(null);
      var seen= seen();
      var giveUp= left.getAsLong() <= 0;
      var inTheWay= with(() -> look(w, wanted, giveUp));
      if (inTheWay.isEmpty()){ return true; }
      if (inTheWay.get() == soon){ sleep(); continue; }
      if (giveUp){ return false; }
      await(seen, inTheWay.get(), left);
    }
  }
  /// The end of the waits that are over. When it fails it is made again.
  private static boolean clean() throws IOException{
    events.removeIf(w -> w.over);
    for (var s : List.copyOf(said)){ if (s.by() != null && s.by().over){ close(s.by()); } }
    held.removeIf(h -> h.by().over);
    complete();
    promised.replaceAll(ProcessLocks::give);
    news += 1;
    late = false;
    return true;
  }
  private static Promise give(Promise p){
    if (p.lambda() == null || !p.lambda().over){ return p; }
    p.child().say("yours "+p.n());
    return new Promise(null, p.child(), p.n(), p.locks());
  }
  static void end(Wait w){
    synchronized (desk){ w.over = true; late = true; }
    ask(clean);
  }
  /// The program found no event: up to the end of `w` it waits for one.
  static void waitForEvent(Wait w){
    with(() -> {
      List.copyOf(asked.keySet()).forEach(n -> answer(n, Optional.empty(), w, null, 0));
      return events.add(w);
    });
  }

  private static boolean over(Child c) throws IOException{
    if (c.over){ return true; }
    if (!c.read || c.p.isAlive()){ return false; }
    if (c.number != 0){
      var l= processes().tryLock(c.number, 1, false);
      if (l == null){ return false; }
      l.release();
    }
    close(s -> s.child() == c, "not");
    promised.removeIf(p -> p.child() == c);
    complete();
    c.cut = c.p.exitValue() != 0;
    c.out.add(() -> false);
    cut |= c.cut;
    children.remove(c);
    news += 1;
    c.over = true;
    return true;
  }
  /// Stops `c`, when it is not over, and waits for its end. `r` is made before that end, or never. The result is false when a lambda that edits was stopped in the middle, or when this can not be known.
  static boolean terminate(Child c, long millis, Runnable r){
    with(() -> {
      if (over(c)){ return true; }
      r.run();
      c.stop(now()+millis*1_000_000);
      c.end();
      return true;
    });
    while (true){
      DataFiles.reqNotForgotten();
      var seen= seen();
      if (with(() -> over(c))){ return !c.cut; }
      await(seen, never, forever);
    }
  }
  /// A process that is ending starts no other one.
  static void reqNotEnding(){ while (with(() -> ending)){ sleepUninterruptibly(1000); } }
  /// The main has returned: first the lambdas of the other threads end, and the processes that this one started.
  static void awaitChildren(){
    while (true){
      while (with(() -> !held.isEmpty())){ sleep(); }
      var c= with(() -> children.stream().findFirst());
      if (c.isEmpty()){ return; }
      awaitEnd(forever, c.get());
    }
  }
  /// The end of a process that another one started, after its main: its hooks run. Any other process goes on.
  static void finish(){
    if (marker == null){ return; }
    retry(() -> returned = told = true);
    while (true){ sleepUninterruptibly(1000); }
  }
  static void parentGone(){
    retry(() -> {
      until = Math.min(until, now());
      return told = true;
    });
  }
  /// All that `c` said has been read.
  static void wasRead(Child c){
    while (!retry(() -> {
      c.read = true;
      return over(c);
    })){ sleep(); }
  }
  static boolean awaitEnd(LongSupplier left, Child c){
    while (true){
      reqNotForgotten(null);
      var seen= seen();
      var giveUp= left.getAsLong() <= 0;
      var res= with(() -> {
        if (over(c)){ return true; }
        c.dropOld();
        for (var n : List.copyOf(asked.keySet())){
          var q= c.questions.stream().filter(qi -> qi.relayed == n).findFirst().orElseGet(() -> c.ask(asked.get(n), null, n));
          if (q.answer.isEmpty()){ continue; }
          var yes= q.answer.get().filter(l -> !forOther(l, null, c));
          if (yes.isEmpty() && q.answer.get().isPresent()){ c.drop(q.n); }
          answer(n, yes, null, c, q.n);
          c.questions.remove(q);
        }
        return false;
      });
      if (res || giveUp){ return res; }
      await(seen, never, left);
    }
  }
  /// The answer of `c`, or nothing when it has ended.
  static Optional<Boolean> book(Wait lambda, Child c){
    var q= with(() -> {
      var offer= held.stream().filter(h -> h.by() == lambda).findFirst().orElseThrow().locks();
      asked.values().removeIf(offer::clash);
      c.dropOld();
      return c.ask(offer, lambda, 0);
    });
    while (true){
      reqNotForgotten(lambda.by);
      var seen= seen();
      var res= with(() -> ending ? Optional.<Optional<Boolean>>empty() : over(c) ? Optional.of(Optional.<Boolean>empty()) : q.answer.map(yes -> Optional.of(yes.isPresent())));
      if (res.isPresent()){ return res.get(); }
      await(seen, never, forever);
    }
  }
  static void hearChild(Child c, String text){
    var ws= text.split(" ");
    var n= Long.parseLong(ws[1]);
    retry(() -> {
      switch (ws[0]){
        case "ready" -> {
          c.number = n;
          c.go();
        }
        case "alive" -> {}
        case "yes", "no" -> {
          var told= Optional.of(ws[0]).filter(w -> w.equals("yes")).map(_ -> Locks.of(ws[2]));
          var q= c.questions.stream().filter(qi -> qi.n == n).findFirst().orElse(null);
          if (q == null){ c.drop(n); break; }
          var yes= told.filter(l -> q.lambda == null || !q.lambda.over && promised.stream().noneMatch(p -> p.child() != c && p.locks().clash(l)));
          if (q.lambda != null && yes.isPresent() && promised.stream().noneMatch(p -> p.child() == c && p.n() == n)){ promised.add(new Promise(q.lambda, c, n, yes.get())); }
          if (yes.isEmpty() && told.isPresent()){ c.drop(n); }
          q.answer = Optional.of(yes);
          if (q.lambda != null){ c.questions.remove(q); }
        }
        case "taken", "not" -> {
          close(s -> s.child() == c && s.childN() == n, ws[0]);
          promised.removeIf(p -> p.child() == c && p.n() == n);
          c.questions.removeIf(q -> q.n == n && q.lambda == null);
          complete();
        }
        default -> throw new AssertionError(text);
      }
      news += 1;
      return true;
    });
  }
  static void hearParent(String text){
    var ws= text.split(" ");
    var n= Long.parseLong(ws[1]);
    retry(() -> {
      switch (ws[0]){
        case "go" -> started = true;
        case "stop" -> until = Math.min(until, now()+n*1_000_000);
        case "end" -> told = true;
        case "book" -> {
          asked.put(n, Locks.of(ws[2]));
          if (!events.isEmpty()){ answer(n, Optional.empty(), null, null, 0); }
        }
        case "not" -> {
          asked.remove(n);
          for (var s : List.copyOf(said)){
            if (s.n() != n){ continue; }
            if (s.child() != null){ s.child().say("not "+s.childN()); }
            said.remove(s);
          }
        }
        case "yours" -> {
          for (var s : said){
            if (s.n() != n){ continue; }
            if (s.child() != null){ s.child().say("yours "+s.childN()); continue; }
            if (s.by().yours == 0){ s.by().yours = n; }
          }
        }
        default -> throw new AssertionError(text);
      }
      news += 1;
      return true;
    });
  }
  /// The numbers of this process and of those above it.
  static String aboveChild(){ return above; }
  /// The first step of a process that another one started. Its main starts only after an answer: so it does not start when that one has ended.
  static void joined(){
    var me= ProcessHandle.current();
    var number= (me.pid() & (1L<<22)-1)<<40 | me.info().startInstant().orElseThrow().toEpochMilli() & (1L<<40)-1;
    above = Stream.of(System.getProperty(aboveKey), ""+number).filter(n -> !n.isEmpty()).collect(Collectors.joining(","));
    with(() -> {
      for (var n : above.split(",")){
        var l= processes().tryLock(Long.parseLong(n), 1, true);
        if (l == null){ Runtime.getRuntime().halt(121); }
        running.add(l);
      }
      say("ready "+number);
      return true;
    });
    for (var seen= seen(); !with(() -> started); seen = seen()){ await(seen, never, forever); }
  }
}
