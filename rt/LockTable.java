package _base;

import static _base.Util.*;
import static java.nio.file.StandardOpenOption.CREATE;
import static java.nio.file.StandardOpenOption.READ;
import static java.nio.file.StandardOpenOption.WRITE;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BooleanSupplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.CRC32;

/// What the processes hold and wait for: one table, in one file that all of them share.
/// A process reads and changes the table only while it holds the lock of the byte `mutex` of the file, so each change is seen as a whole.
/// A process holds the lock of the byte `mutex+<its number>` of the file while it runs.
/// The table is written in the half of the file that does not hold the last table: a process ended in the middle leaves the table as it was.
/// Who holds a lock in the table holds the lock of its lock file too: fearlessManager looks at the lock files, and not at the table.
/// One thread makes all the changes of a process: a stack overflow or an interruption of the program never comes in the middle of a change.
/// A release allocates nothing, since the memory can be full: the release that can not be made then is made a moment later.
final class LockTable{
  static final String key= "fearlessProcess.number";
  sealed interface Target{}
  record Locks(Map<String,Boolean> edits) implements Target{
    boolean clash(Locks o){ return edits.entrySet().stream().anyMatch(e -> o.edits.containsKey(e.getKey()) && (e.getValue() || o.edits.get(e.getKey()))); }
    boolean covers(Locks o){ return o.edits.entrySet().stream().allMatch(e -> edits.containsKey(e.getKey()) && (edits.get(e.getKey()) || !e.getValue())); }
  }
  record Child(long number) implements Target{}
  record Event() implements Target{}
  enum Phase{ waits, booked, holds }
  record Entry(long id, Phase phase, Target target){}
  enum Booked{ booked, notBooked }
  private static final class Proc{
    final long number, parent;
    boolean joined, closed;
    Optional<Target> gave= Optional.empty();
    final ArrayList<Entry> entries= new ArrayList<>();
    Proc(long number, long parent){ this.number= number; this.parent= parent; }
    List<Entry> waits(){ return entries.stream().filter(e -> e.phase() != Phase.holds).toList(); }
    void set(Entry e){ remove(e.id()); entries.add(e); }
    void remove(long id){ entries.removeIf(e -> e.id() == id); }
  }
  private record Last(Proc p, Entry e){}
  private static final long mutex= Long.MAX_VALUE/2;
  private static final int half= 1<<24;
  private static final AtomicLong ids= new AtomicLong();
  private static final Path dir= DataFiles.locks.values().stream().map(Path::getParent).findFirst().orElseGet(() -> pathProperty("fearlessUser.dir").resolve(".out", "waits"));
  private static final FileChannel channel= table();
  private static final TreeMap<String,LockFile> files= new TreeMap<>();
  private static final Object desk= new Object();
  private static Job<?> job= null;
  private static Wait late= null;
  static{
    var t= new Thread(null, LockTable::work, "locks", 1<<22);
    t.setDaemon(true);
    t.start();
  }
  private static long own= 0;
  private static FileLock alive= null;
  private final TreeMap<Long,Proc> procs= new TreeMap<>();
  private long numbers;
  private LockTable(String text){
    var lines= text.lines().toList();
    numbers = Long.parseLong(lines.getFirst());
    for (var l : lines.subList(1, lines.size())){
      var ps= l.split(" ");
      var p= new Proc(Long.parseLong(ps[0]), Long.parseLong(ps[1]));
      p.joined = ps[2].equals("joined");
      p.closed = ps[3].equals("closed");
      p.gave = ps[4].equals("none") ? Optional.empty() : Optional.of(target(ps[4]));
      for (var i= 5; i < ps.length; i += 3){ p.entries.add(new Entry(Long.parseLong(ps[i]), Phase.valueOf(ps[i+1]), target(ps[i+2]))); }
      procs.put(p.number, p);
    }
  }
  @Override public String toString(){ return numbers+"\n"+procs.values().stream().map(LockTable::line).collect(Collectors.joining()); }
  private static String line(Proc p){
    var entries= p.entries.stream().map(e -> " "+e.id()+" "+e.phase()+" "+text(e.target())).collect(Collectors.joining());
    return p.number+" "+p.parent+" "+(p.joined ? "joined" : "starts")+" "+(p.closed ? "closed" : "open")+" "+p.gave.map(LockTable::text).orElse("none")+entries+"\n";
  }
  private static String text(Target t){
    return switch (t){
      case Locks l -> l.edits().entrySet().stream().map(e -> URLEncoder.encode(e.getKey(), StandardCharsets.UTF_8)+":"+e.getValue()).collect(Collectors.joining(",", "locks:", ""));
      case Child c -> "child:"+c.number();
      case Event _ -> "event";
    };
  }
  private static Target target(String s){
    if (s.equals("event")){ return new Event(); }
    if (s.startsWith("child:")){ return new Child(Long.parseLong(s.substring(6))); }
    var locks= new TreeMap<String,Boolean>();
    Arrays.stream(s.substring(6).split(",")).filter(l -> !l.isEmpty()).forEach(l -> locks.put(URLDecoder.decode(l.substring(0, l.indexOf(':')), StandardCharsets.UTF_8), l.endsWith(":true")));
    return new Locks(locks);
  }
  private static FileChannel open(String name) throws IOException{
    Files.createDirectories(dir);
    return FileChannel.open(dir.resolve(name), CREATE, READ, WRITE);
  }
  private static FileChannel table(){
    try{ return open("table"); }
    catch (IOException e){ throw new UncheckedIOException(e); }
  }
  private static final class LockFile{
    final FileChannel channel;
    FileLock lock= null;
    LockFile(FileChannel channel){ this.channel= channel; }
  }
  private static boolean takeFiles(Locks wanted) throws IOException{
    for (var e : wanted.edits().entrySet()){
      if (!files.containsKey(e.getKey())){ files.put(e.getKey(), new LockFile(open(e.getKey()))); }
      var f= files.get(e.getKey());
      if (f.lock == null){ f.lock = f.channel.tryLock(0, Long.MAX_VALUE, !e.getValue()); }
      if (f.lock == null){ return false; }
    }
    return true;
  }
  private void dropFiles() throws IOException{
    for (var f : files.entrySet()){
      var held= me().entries.stream().anyMatch(e -> e.phase() == Phase.holds && e.target() instanceof Locks l && l.edits().containsKey(f.getKey()));
      if (held || f.getValue().lock == null){ continue; }
      f.getValue().lock.release();
      f.getValue().lock = null;
    }
  }
  private record Half(long at, long turn, String text){
    static Half read(long at) throws IOException{
      var head= ByteBuffer.allocate(24);
      var empty= new Half(at, 0, "0\n");
      if (channel.read(head, at) < 24){ return empty; }
      var turn= head.getLong(0);
      var size= head.getLong(8);
      if (size < 0 || size > half-24){ return empty; }
      var bs= ByteBuffer.allocate((int)size);
      while (bs.hasRemaining() && channel.read(bs, at+24+bs.position()) >= 0){}
      return !bs.hasRemaining() && sum(turn, bs.array()) == head.getLong(16) ? new Half(at, turn, new String(bs.array(), StandardCharsets.UTF_8)) : empty;
    }
    static long sum(long turn, byte[] bs){
      var res= new CRC32();
      res.update(ByteBuffer.allocate(8).putLong(turn).flip());
      res.update(bs);
      return res.getValue();
    }
    void write(long turn, String text) throws IOException{
      var bs= text.getBytes(StandardCharsets.UTF_8);
      assert bs.length <= half-24;
      var all= ByteBuffer.allocate(24+bs.length).putLong(turn).putLong(bs.length).putLong(sum(turn, bs)).put(bs).flip();
      while (all.hasRemaining()){ channel.write(all, at+all.position()); }
    }
  }
  private interface Change<T>{ T of(LockTable t) throws IOException; }
  private static final class Job<T>{
    final Change<T> change;
    T res;
    Throwable error;
    Job(Change<T> change){ this.change= change; }
    void run(){
      error = null;
      try{
        if (own == 0){
          if (alive != null){ alive.release(); }
          own = change(LockTable::join);
        }
        res = change(change);
      }
      catch (Throwable t){ error = t; }
    }
  }
  /// A wait, from its request to its end, or to the release of what it took.
  static final class Wait{
    private final long id= ids.incrementAndGet();
    private final Job<Boolean> end= new Job<>(t -> t.drop(id));
    private Wait next;
  }
  private static void work(){
    synchronized (desk){
      while (true){
        try{ if (job == null){ desk.wait(late == null ? 0 : 10); } }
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
      }
    }
  }
  private static int stackLeft(int calls){ return calls == 0 ? 0 : 1+stackLeft(calls-1); }
  private static <T> T with(Change<T> change){
    stackLeft(300);
    var mine= new Job<>(change);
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
  private static <T> T change(Change<T> change) throws IOException{
    try (var _= channel.lock(mutex, 1, false)){
      var a= Half.read(0);
      var b= Half.read(half);
      var last= a.turn() > b.turn() ? a : b;
      var t= new LockTable(last.text());
      t.clean();
      if (own != 0 && (!t.procs.containsKey(own) || t.me().closed)){ stop(); }
      var res= change.of(t);
      var text= t.toString();
      if (!text.equals(last.text())){ (last == a ? b : a).write(last.turn()+1, text); }
      if (own != 0){ t.dropFiles(); }
      return res;
    }
  }
  private static void stop(){
    if (System.getProperty(key) == null){ throw new Error("Broken Environment"); }
    Runtime.getRuntime().halt(121);
  }
  private Proc me(){ return procs.get(own); }
  private long join() throws IOException{
    var given= System.getProperty(key);
    var number= given == null ? add(0) : Long.parseLong(given);
    if (!procs.containsKey(number) || procs.get(number).closed){ stop(); }
    alive = channel.tryLock(mutex+number, 1, false);
    if (alive == null){ throw new Error("Broken Environment"); }
    procs.get(number).joined = true;
    return number;
  }
  private long add(long parent){
    numbers += 1;
    procs.put(numbers, new Proc(numbers, parent));
    return numbers;
  }
  private void clean() throws IOException{
    for (var p : List.copyOf(procs.values())){
      if (p.parent != 0 && (!procs.containsKey(p.parent) || procs.get(p.parent).closed)){ close(p); }
      if (dead(p)){ p.entries.clear(); close(p); }
    }
    for (var p : List.copyOf(procs.descendingMap().values())){
      if (p.closed && dead(p) && procs.values().stream().noneMatch(q -> q.parent == p.number)){ procs.remove(p.number); }
    }
  }
  private static void close(Proc p){
    p.closed = true;
    p.gave = Optional.empty();
    p.entries.removeIf(e -> e.phase() != Phase.holds);
  }
  private static boolean dead(Proc p) throws IOException{
    if (p.number == own){ return false; }
    if (!p.joined){ return p.closed; }
    try (var l= channel.tryLock(mutex+p.number, 1, false)){ return l != null; }
  }
  private Stream<Last> all(){ return procs.values().stream().flatMap(p -> p.entries.stream().map(e -> new Last(p, e))); }
  private boolean inTheWay(Last l, Locks wanted){ return l.e().phase() != Phase.waits && l.e().target() instanceof Locks held && held.clash(wanted); }
  private boolean against(long id, Locks wanted){ return all().anyMatch(l -> !(l.p().number == own && l.e().id() == id) && inTheWay(l, wanted)); }
  private boolean taken(Proc p, Locks wanted){ return all().anyMatch(l -> l.p() != p && inTheWay(l, wanted)); }
  private boolean stuck(Proc p){
    var ws= p.waits();
    return ws.isEmpty() ? p.gave.filter(t -> stuckOn(p, t)).isPresent() : ws.stream().anyMatch(e -> stuckOn(p, e.target()));
  }
  private boolean stuckOn(Proc p, Target t){
    return switch (t){
      case Locks l -> taken(p, l);
      case Child c -> procs.containsKey(c.number()) && stuck(procs.get(c.number()));
      case Event _ -> true;
    };
  }
  private Optional<Last> last(Proc p){
    var ws= p.waits();
    if (ws.isEmpty()){ return p.gave.flatMap(t -> t instanceof Child c && procs.containsKey(c.number()) ? last(procs.get(c.number())) : Optional.empty()); }
    var stuck= ws.stream().filter(e -> stuckOn(p, e.target())).toList();
    if (stuck.size() != 1){ return Optional.empty(); }
    return switch (stuck.getFirst().target()){
      case Locks _ -> Optional.of(new Last(p, stuck.getFirst()));
      case Child c -> last(procs.get(c.number()));
      case Event _ -> Optional.empty();
    };
  }
  private boolean bookable(Locks held, Last x){
    var wanted= (Locks)x.e().target();
    return held.covers(wanted) && all().noneMatch(l -> !l.equals(x) && l.e().phase() == Phase.booked && inTheWay(l, wanted));
  }
  private Optional<Booked> book(Locks held, long number){
    var p= procs.get(number);
    if (p == null || !stuck(p)){ return Optional.empty(); }
    var x= last(p).filter(l -> bookable(held, l));
    x.ifPresent(l -> l.p().set(new Entry(l.e().id(), Phase.booked, l.e().target())));
    return Optional.of(x.isPresent() ? Booked.booked : Booked.notBooked);
  }
  private boolean take(long id, Locks wanted, boolean lambda) throws IOException{
    if (against(id, wanted) || !takeFiles(wanted)){ return false; }
    me().set(new Entry(id, Phase.holds, wanted));
    if (lambda){ me().gave = Optional.empty(); }
    return true;
  }
  private void waitFor(long id, Target t, boolean giveUp){
    if (giveUp){ me().remove(id); me().gave = Optional.of(t); return; }
    if (me().entries.stream().noneMatch(e -> e.id() == id && e.target().equals(t))){ me().set(new Entry(id, Phase.waits, t)); }
  }
  private boolean drop(long id){
    me().remove(id);
    return true;
  }
  private boolean ended(long number, BooleanSupplier over){
    if (!over.getAsBoolean()){ return false; }
    if (procs.containsKey(number) && !procs.get(number).joined){ procs.remove(number); }
    return !procs.containsKey(number);
  }
  private static boolean until(BooleanSupplier passed, Wait w, Target t, Change<Boolean> done){
    while (true){
      var giveUp= passed.getAsBoolean();
      var ok= with(x -> {
        if (done.of(x)){ return true; }
        x.waitFor(w.id, t, giveUp);
        return false;
      });
      if (ok || giveUp){ return ok; }
      pause();
    }
  }
  static boolean take(BooleanSupplier passed, Wait w, Locks wanted, boolean lambda){ return until(passed, w, wanted, t -> t.take(w.id, wanted, lambda)); }
  static boolean awaitEnd(BooleanSupplier passed, Wait w, long number, BooleanSupplier over){ return until(passed, w, new Child(number), t -> t.ended(number, over)); }
  static void release(Wait w){
    ask(w.end);
    if (w.end.error == null){ return; }
    synchronized (desk){
      w.next = late;
      late = w;
      desk.notifyAll();
    }
  }
  static void waitForEvent(Wait w){ with(t -> { t.waitFor(w.id, new Event(), false); return true; }); }
  static void event(Wait w, boolean came){
    with(t -> {
      t.me().remove(w.id);
      t.me().gave = came ? Optional.empty() : Optional.of(new Event());
      return true;
    });
  }
  static Optional<Booked> bookIn(Locks held, long number){ return with(t -> t.book(held, number)); }
  static boolean hasEnded(long number, BooleanSupplier over){ return with(t -> t.ended(number, over)); }
  static void joined(){ if (System.getProperty(key) != null){ with(_ -> true); } }
  static long child(){ return with(t -> t.add(own)); }
  static void close(long number){ with(t -> { if (t.procs.containsKey(number)){ close(t.procs.get(number)); } return true; }); }
  static void pause(){
    try{ Thread.sleep(10); }
    catch (InterruptedException _){ throw nonDetErr("A wait of this program was interrupted."); }
  }
}
