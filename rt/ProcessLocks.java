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
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.function.LongSupplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/// The locks of the data projects, and what this process and the processes that it started say to each other about them.
/// The lock file of a data project has three locks of the system, each one byte: shared for a read lock, exclusive for the edit lock. Nothing is written in it.
/// - `family`: this process or a process below it has the lock. Who gives its lock to a booked process keeps this one until that process has taken the lock.
/// - `own`: this process has the lock.
/// - `seat`: who has the lock has this one too. Who waits for the lock waits in the system for this one: no other lock is ever waited for in the system.
/// The file `processes` has the `turn`, that a process has only while it tries to take locks, and one byte for each process that another one started: that process and all below it hold it, shared, while they run.
/// The thread `locks` makes all the steps: a stack overflow or an interruption of the program never comes in the middle of one, and it never waits in the system.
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
  enum Booked{ booked, notBooked }
  /// A wait of the program, from its request to its end, or to the release of what it took.
  static final class Wait{
    private final Job<Boolean> end= new Job<>(() -> release(this));
    private Wait next;
    private long yours= 0;
  }
  /// A process that this one started. `asked` is the number of the last book that it got: for the lambda of `lambda`, or for the book `relayed` of the parent of this process.
  static final class Child{
    private final Process p;
    private long number= 0;
    private long asked= 0;
    private Wait lambda= null;
    private long relayed= 0;
    private Optional<Answer> answer= Optional.empty();
    private boolean read= false;
    private boolean over= false;
    Child(Process p){ this.p= p; }
    private void say(String text){
      var bs= (fromParent+text+"\n").getBytes(StandardCharsets.UTF_8);
      out.add(() -> {
        p.getOutputStream().write(bs);
        p.getOutputStream().flush();
        return true;
      });
    }
    private void ask(Locks offer, Wait lambda, long relayed){
      say("book "+(asked+1)+" "+offer);
      asked += 1;
      this.lambda = lambda;
      this.relayed = relayed;
      answer = Optional.empty();
    }
  }
  private record Answer(Optional<Locks> yes){}
  private record Asked(long n, Locks offer){}
  private record Held(Wait by, Locks locks){}
  private record Promise(Wait lambda, Child child, long n, Locks locks){}
  private record Kept(Child child, long n, Locks locks){}
  /// A yes to the parent that is still good: for a wait of this process, or passed on from the yes `childN` of `child`.
  private record Said(long n, Locks locks, Wait by, Child child, long childN){}
  private record Look(Optional<String> inTheWay, boolean yours){}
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
  private static Wait late= null;
  private static boolean missing= false;
  private static long news= 0;
  private static boolean started= false;
  private static String above= "";
  private static FileChannel processes= null;
  private static final ArrayList<FileLock> running= new ArrayList<>();
  private static final TreeMap<String,LockFile> files= new TreeMap<>();
  private static final ArrayList<Held> held= new ArrayList<>();
  private static final ArrayList<Promise> promised= new ArrayList<>();
  private static final ArrayList<Kept> kept= new ArrayList<>();
  private static final ArrayList<Said> said= new ArrayList<>();
  private static final ArrayList<Wait> events= new ArrayList<>();
  private static Optional<Asked> asked= Optional.empty();
  private static final LinkedBlockingQueue<Step<Boolean>> out= new LinkedBlockingQueue<>();
  private static final ConcurrentHashMap<String,CompletableFuture<Void>> heard= new ConcurrentHashMap<>();
  private static final ConcurrentHashMap<String,ConcurrentLinkedQueue<FileChannel>> ears= new ConcurrentHashMap<>();
  private static final CompletableFuture<Void> never= new CompletableFuture<>();
  private static final CompletableFuture<Void> soon= CompletableFuture.completedFuture(null);
  private static final ExecutorService listeners= Executors.newCachedThreadPool(r -> {
    var t= new Thread(r, "listener");
    t.setDaemon(true);
    return t;
  });
  static{
    daemon("locks", ProcessLocks::work);
    daemon("messages", ProcessLocks::speak);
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
        try{ if (job == null){ desk.wait(late == null && !missing ? 0 : 10); } }
        catch (InterruptedException _){}
        if (job != null){
          job.run();
          job = null;
          desk.notifyAll();
        }
        if (late != null){
          late.end.run();
          if (late.end.error == null){ late = late.next; }
        }
        if (missing){
          try{ complete(); }
          catch (Throwable _){}
        }
      }
    }
  }
  /// Writes the messages: a full pipe stops only this thread.
  private static void speak(){
    while (true){
      try{ out.take().run(); }
      catch (Throwable _){}
    }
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
  /// Waits until there are news, or `seat` was free and 10 ms have passed, or the time is over.
  private static void await(long seen, CompletableFuture<?> seat, LongSupplier left){
    var start= System.nanoTime();
    synchronized (desk){
      while (news == seen){
        var rest= Math.min(left.getAsLong(), seat.isDone() ? 10_000_000-(System.nanoTime()-start) : Long.MAX_VALUE);
        if (rest <= 0){ return; }
        try{ desk.wait(Math.min(rest/1_000_000+1, 1_000_000)); }
        catch (InterruptedException _){ throw nonDetErr("A wait of this program was interrupted."); }
      }
    }
  }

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
      if (!has && kept.stream().noneMatch(k -> k.locks().has(name))){ f.family = LockFile.drop(f.family); }
      if (!has){ f.seat = LockFile.drop(f.seat); continue; }
      var edit= held.stream().anyMatch(h -> h.locks().edit(name));
      f.family = f.take(f.family, 0, edit);
      f.seat = f.take(f.seat, 2, edit);
      res |= f.family == null || f.seat == null;
    }
    missing = res;
  }
  /// Takes all of `wanted`, or none of them: then the result is the first one that can not be taken.
  private static Optional<String> takeAll(Wait w, Locks wanted) throws IOException{
    var here= wanted.edits().keySet().stream().filter(k -> kept.stream().anyMatch(l -> l.locks().has(k)) || held.stream().anyMatch(h -> h.locks().has(k) && (h.locks().edit(k) || wanted.edit(k)))).findFirst();
    if (here.isPresent()){ return here; }
    if (wanted.edits().isEmpty()){ held.add(new Held(w, wanted)); return here; }
    var turn= processes().tryLock(0, 1, false);
    for (; turn == null; turn = processes().tryLock(0, 1, false)){ sleep(); }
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
    return heard.computeIfAbsent(name, _ -> {
      var res= new CompletableFuture<Void>();
      listeners.execute(() -> sit(name, edit, res));
      return res;
    });
  }
  /// Closing any channel of a file can release all the locks that the process has on that file: so a channel is used again, and never closed.
  private static void sit(String name, boolean edit, CompletableFuture<Void> res){
    var free= ears.computeIfAbsent(name, _ -> new ConcurrentLinkedQueue<>());
    var ear= free.poll();
    try{
      if (ear == null){ ear = open(name); }
      ear.lock(2, 1, !edit).release();
    }
    catch (IOException|OverlappingFileLockException _){}
    finally{
      if (ear != null){ free.add(ear); }
      heard.remove(name);
      res.complete(null);
      synchronized (desk){ desk.notifyAll(); }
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
  private static void answer(Optional<Locks> yes, Wait w, Child child){
    var n= asked.orElseThrow().n();
    if (yes.isPresent() && said.stream().noneMatch(s -> s.n() == n)){ said.add(new Said(n, yes.get(), w, child, child == null ? 0 : child.asked)); }
    say(yes.map(l -> "yes "+n+" "+l).orElse("no "+n));
    asked = Optional.empty();
  }
  /// An earlier yes for the same lock was for another process.
  private static boolean forOther(Locks wanted, Wait w, Child child){ return said.stream().anyMatch(s -> s.locks().clash(wanted) && (s.by() != w || s.child() != child)); }
  /// The end of each yes for the wait `w`: "taken" for the one that brought the locks, and "not" for the others.
  private static void close(Wait w){
    for (var s : List.copyOf(said)){
      if (s.by() != w){ continue; }
      say((s.n() == w.yours ? "taken " : "not ")+s.n());
      said.remove(s);
    }
  }
  private static Optional<String> look(Wait w, Locks wanted, boolean giveUp) throws IOException{
    if (w.yours == 0){
      var res= takeAll(w, wanted);
      if (res.isPresent() && asked.isPresent()){ answer(Optional.of(wanted).filter(l -> !giveUp && asked.get().offer().covers(l) && !forOther(l, w, null)), w, null); }
      if (res.isEmpty() || giveUp){ close(w); }
      return res;
    }
    if (held.stream().noneMatch(h -> h.by() == w)){
      for (var name : wanted.edits().keySet()){
        var f= file(name);
        f.own = f.take(f.own, 1, wanted.edit(name));
        if (f.own == null){ return Optional.of(name); }
      }
      held.add(new Held(w, wanted));
    }
    close(w);
    complete();
    return wanted.edits().keySet().stream().filter(k -> files.get(k).family == null).findFirst();
  }
  static boolean take(LongSupplier left, Wait w, Locks wanted){
    while (true){
      var seen= seen();
      var giveUp= left.getAsLong() <= 0;
      var res= with(() -> new Look(look(w, wanted, giveUp), w.yours != 0));
      if (res.inTheWay().isEmpty()){ return true; }
      if (res.yours()){ sleep(); continue; }
      if (giveUp){ return false; }
      var name= res.inTheWay().get();
      await(seen, seat(name, wanted.edit(name)), left);
    }
  }
  private static boolean release(Wait w) throws IOException{
    events.remove(w);
    close(w);
    for (var p : promised){ if (p.lambda() == w && kept.stream().noneMatch(k -> k.child() == p.child() && k.n() == p.n())){ kept.add(new Kept(p.child(), p.n(), p.locks())); } }
    held.removeIf(h -> h.by() == w);
    complete();
    for (var p : List.copyOf(promised)){
      if (p.lambda() != w){ continue; }
      p.child().say("yours "+p.n());
      promised.remove(p);
    }
    news += 1;
    return true;
  }
  static void end(Wait w){
    ask(w.end);
    if (w.end.error == null){ return; }
    synchronized (desk){
      w.next = late;
      late = w;
      desk.notifyAll();
    }
  }
  /// The program found no event: up to the end of `w` it waits for one.
  static void waitForEvent(Wait w){
    with(() -> {
      if (asked.isPresent()){ answer(Optional.empty(), w, null); }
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
    for (var s : List.copyOf(said)){
      if (s.child() != c){ continue; }
      say("not "+s.n());
      said.remove(s);
    }
    kept.removeIf(k -> k.child() == c);
    promised.removeIf(p -> p.child() == c);
    complete();
    news += 1;
    c.over = true;
    return true;
  }
  static boolean isOver(Child c){ return with(() -> over(c)); }
  /// All that `c` said has been read.
  static void wasRead(Child c){
    while (!retry(() -> {
      c.read = true;
      return over(c);
    })){ sleep(); }
  }
  static boolean awaitEnd(LongSupplier left, Child c){
    while (true){
      var seen= seen();
      var giveUp= left.getAsLong() <= 0;
      var res= with(() -> {
        if (over(c)){ return true; }
        if (asked.isEmpty()){ return false; }
        if (c.relayed != asked.get().n()){ c.ask(asked.get().offer(), null, asked.get().n()); return false; }
        if (c.answer.isPresent()){ answer(c.answer.get().yes().filter(l -> !forOther(l, null, c)), null, c); }
        return false;
      });
      if (res || giveUp){ return res; }
      await(seen, never, left);
    }
  }
  /// The answer of `c`, or nothing when it has ended.
  static Optional<Booked> book(Wait lambda, Child c){
    with(() -> {
      var others= promised.stream().filter(p -> p.lambda() == lambda && p.child() != c).map(Promise::locks).toList();
      var offer= new TreeMap<String,Boolean>();
      for (var h : held){
        if (h.by() != lambda){ continue; }
        h.locks().edits().forEach((name, edit) -> {
          if (others.stream().noneMatch(l -> l.edit(name))){ offer.put(name, edit && others.stream().noneMatch(l -> l.has(name))); }
        });
      }
      c.ask(new Locks(offer), lambda, 0);
      return true;
    });
    while (true){
      var seen= seen();
      var res= with(() -> new Object[]{over(c), c.answer});
      if ((boolean)res[0]){ return Optional.empty(); }
      if (((Optional<?>)res[1]).orElse(null) instanceof Answer a){ return Optional.of(a.yes().isPresent() ? Booked.booked : Booked.notBooked); }
      await(seen, never, forever);
    }
  }
  static void hearChild(Child c, String text){
    var ws= text.split(" ");
    var n= Long.parseLong(ws[1]);
    retry(() -> {
      switch (ws[0]){
        case "ready" -> { c.number = n; c.say("go 0"); }
        case "yes", "no" -> {
          if (n != c.asked){ break; }
          var yes= Optional.of(ws[0]).filter(w -> w.equals("yes")).map(_ -> Locks.of(ws[2]));
          if (c.lambda != null && yes.isPresent() && promised.stream().noneMatch(p -> p.child() == c && p.n() == n)){ promised.add(new Promise(c.lambda, c, n, yes.get())); }
          c.answer = Optional.of(new Answer(yes));
        }
        case "taken", "not" -> {
          for (var s : List.copyOf(said)){
            if (s.child() != c || s.childN() != n){ continue; }
            say(ws[0]+" "+s.n());
            said.remove(s);
          }
          kept.removeIf(k -> k.child() == c && k.n() == n);
          promised.removeIf(p -> p.child() == c && p.n() == n);
          if (n == c.asked){ c.relayed = 0; }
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
        case "book" -> {
          asked = Optional.of(new Asked(n, Locks.of(ws[2])));
          if (!events.isEmpty()){ answer(Optional.empty(), null, null); }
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
