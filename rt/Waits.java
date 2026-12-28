package _base;

import static _base.Util.*;
import static java.nio.file.StandardOpenOption.READ;
import static java.nio.file.StandardOpenOption.WRITE;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/// What each process waits for.
/// A process that was started by another one has a file, made by the process that started it: p<uuid>_<n>.waits,
/// and p<uuid>_<n>_<m>.waits for the m-th process that it starts. The process holds a lock of its file while it runs.
/// Each line of the file is one wait: "w" for a wait of now, "g" for the last one that gave up; its kind; its id; what it waits for.
final class Waits{
  static final String key= "fearlessWaits.file";
  record Stuck(Path file, String id, Map<String,Boolean> locks, boolean bookable){}
  private static final String extension= ".waits";
  private static final String booked= ".booked";
  private static final long alive= Long.MAX_VALUE-1;
  private static final Path own= System.getProperty(key) == null ? null : pathProperty(key);
  private static final FileChannel channel= own == null ? null : join();
  private static final AtomicInteger children= new AtomicInteger();
  private static final Map<String,String> now= new LinkedHashMap<>();
  private static String gaveUp= "";
  private static final class Root{
    static final boolean shared= !DataFiles.locks.isEmpty();
    static final Path dir= shared ? DataFiles.locks.values().iterator().next().getParent() : temporary();
    static final Path base= dir.resolve("p"+UUID.randomUUID());
    static{ Runtime.getRuntime().addShutdownHook(new Thread(Root::drop)); }
    private static Path temporary(){
      try{ return Files.createTempDirectory("fearless"); }
      catch (IOException e){ throw new UncheckedIOException(e); }
    }
    private static void drop(){
      try{
        for (var f : tree(base)){ Files.deleteIfExists(f); }
        if (!shared){ Files.deleteIfExists(dir); }
      }
      catch (IOException _){}
    }
  }
  private static FileChannel join(){
    try{
      var res= FileChannel.open(own, READ, WRITE);
      if (res.tryLock(alive, 1, false) != null){ return res; }
    }
    catch (NoSuchFileException _){}
    catch (IOException e){ throw new UncheckedIOException(e); }
    Runtime.getRuntime().halt(121);
    throw new AssertionError();
  }
  static Path child(){
    var base= own == null ? Root.base : base(own);
    try{ return Files.createFile(base.resolveSibling(base.getFileName()+"_"+children.incrementAndGet()+extension)); }
    catch (IOException e){ throw new UncheckedIOException(e); }
  }
  private static Path base(Path f){ return f.resolveSibling(f.getFileName().toString().replace(extension, "")); }
  private static List<Path> tree(Path base) throws IOException{
    var n= base.getFileName().toString();
    try (var s= Files.list(base.getParent())){
      return s.filter(p -> p.getFileName().toString().equals(n+extension) || p.getFileName().toString().startsWith(n+"_")).toList();
    }
  }
  static final class Wait implements AutoCloseable{
    final String id;
    private Wait(String id){ this.id= id; }
    @Override public void close(){
      synchronized (now){ if (now.remove(id) != null){ write(); } }
    }
  }
  static final Wait none= new Wait("");
  static Wait on(String kind, String what){
    var id= UUID.randomUUID().toString();
    synchronized (now){ now.put(id, kind+" "+id+" "+what); write(); }
    return new Wait(id);
  }
  static void gaveUp(String kind, String what){
    synchronized (now){ gaveUp = kind+" - "+what; write(); }
  }
  static void started(){
    synchronized (now){
      if (gaveUp.isEmpty()){ return; }
      gaveUp = "";
      write();
    }
  }
  private static void write(){
    if (channel == null){ return; }
    var text= Stream.concat(now.values().stream().map(l -> "w "+l+"\n"), Stream.of(gaveUp).filter(l -> !l.isEmpty()).map(l -> "g "+l+"\n")).collect(Collectors.joining());
    var bytes= ByteBuffer.wrap((text.hashCode()+"\n"+text).getBytes(StandardCharsets.UTF_8));
    var size= bytes.remaining();
    try{
      for (var at= 0L; bytes.hasRemaining();){ at += channel.write(bytes, at); }
      channel.truncate(size);
    }
    catch (IOException e){ throw new UncheckedIOException(e); }
  }
  private static List<String> read(Path f){
    while (true){
      try{
        var s= Files.readString(f);
        if (s.isEmpty()){ return List.of(); }
        var nl= s.indexOf('\n');
        if (nl >= 0 && s.substring(0, nl).equals(""+s.substring(nl+1).hashCode())){ return s.substring(nl+1).lines().toList(); }
      }
      catch (NoSuchFileException _){ return List.of(); }
      catch (IOException e){ throw new UncheckedIOException(e); }
      if (!runs(f)){ return List.of(); }
      pause();
    }
  }
  private static synchronized boolean runs(Path f){
    try (var ch= FileChannel.open(f, WRITE); var l= ch.tryLock(alive, 1, false)){ return l == null; }
    catch (NoSuchFileException _){ return false; }
    catch (IOException e){ throw new UncheckedIOException(e); }
  }
  static synchronized boolean ended(Path f){
    try{
      for (var p : tree(base(f))){
        try (var ch= FileChannel.open(p, WRITE); var l= ch.tryLock(alive, 1, false)){
          if (l == null){ return false; }
          Files.delete(p);
        }
        catch (NoSuchFileException _){}
      }
      return true;
    }
    catch (IOException e){ throw new UncheckedIOException(e); }
  }
  static Optional<Stuck> stuck(Path f){
    var all= read(f);
    var waits= all.stream().filter(l -> l.startsWith("w ")).toList();
    var res= (waits.isEmpty() ? all : waits).stream().flatMap(l -> stuck(f, l.split(" ", -1)).stream()).toList();
    return res.size() < 2 ? res.stream().findFirst() : Optional.of(new Stuck(f, "", Map.of(), false));
  }
  private static Optional<Stuck> stuck(Path f, String[] line){
    return switch (line[1]){
      case "process" -> stuck(f.resolveSibling(line[3]));
      case "locks" -> Optional.of(new Stuck(f, line[2], locks(line[3]), line[0].equals("w")));
      case "event" -> Optional.of(new Stuck(f, line[2], Map.of(), false));
      default -> throw new AssertionError(line[1]);
    };
  }
  static String text(Map<Path,Boolean> locks){ return locks.entrySet().stream().map(e -> e.getKey().getFileName()+(e.getValue() ? ":edit" : ":read")).collect(Collectors.joining(",")); }
  private static Map<String,Boolean> locks(String text){ return Arrays.stream(text.split(",")).collect(Collectors.toMap(t -> t.substring(0, t.length()-5), t -> t.endsWith(":edit"))); }
  static boolean still(Path f, String id){ return read(f).stream().anyMatch(l -> l.startsWith("w locks "+id+" ")) && runs(f); }
  static void reserve(Path dir, Stuck s){
    try{
      for (var e : s.locks().entrySet()){ Files.createFile(dir.resolve(e.getKey()+"."+(e.getValue() ? "edit" : "read")+"."+s.id()+"."+s.file().getFileName()+booked)); }
    }
    catch (IOException e){ throw new UncheckedIOException(e); }
  }
  static boolean free(Path lock, boolean edit, String id) throws IOException{
    var name= lock.getFileName()+".";
    List<Path> all;
    try (var s= Files.list(lock.getParent())){ all= s.filter(p -> p.getFileName().toString().startsWith(name) && p.getFileName().toString().endsWith(booked)).toList(); }
    for (var p : all){
      var n= p.getFileName().toString();
      var parts= n.substring(name.length(), n.length()-booked.length()).split("\\.", 3);
      var valid= !parts[1].equals(id) && still(p.resolveSibling(parts[2]), parts[1]);
      if (!valid){ Files.deleteIfExists(p); continue; }
      if (edit || parts[0].equals("edit")){ return false; }
    }
    return true;
  }
  static void pause(){
    try{ Thread.sleep(10); }
    catch (InterruptedException _){ throw nonDetErr("A wait of this program was interrupted."); }
  }
}
