package _base;

import static _base.Util.*;
import static java.nio.file.StandardOpenOption.CREATE;
import static java.nio.file.StandardOpenOption.READ;
import static java.nio.file.StandardOpenOption.WRITE;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.AccessDeniedException;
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
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/// What each process waits for.
/// A process that starts others has the file p<uuid>.waits; the n-th process that it starts has the file p<uuid>_<n>.waits, the m-th process that this one starts has p<uuid>_<n>_<m>.waits.
/// Each process holds a lock of its file while it runs.
/// Each line of a file is one wait: "w" for a wait of now, "g" for the last one that gave up; its kind; its id; what it waits for.
/// A booked lock is an empty file: <name of the lock file>.<edit or read>.<id of the wait>.<name of the file of the process that waits>.booked
final class Waits{
  static final String key= "fearlessWaits.file";
  record Stuck(Path file, String id, Map<String,Boolean> locks){}
  private static final String extension= ".waits";
  private static final String booked= ".booked";
  private static final long alive= Long.MAX_VALUE-1;
  private static final Path own= System.getProperty(key) == null ? null : pathProperty(key);
  private static final FileChannel channel= own == null ? null : join();
  private static final AtomicInteger children= new AtomicInteger();
  private static final Map<String,String> now= new LinkedHashMap<>();
  private static String gaveUp= "";
  private static final class Root{
    static final Path dir= DataFiles.locks.values().stream().map(Path::getParent).findFirst().orElseGet(() -> pathProperty("fearlessUser.dir").resolve(".out", "waits"));
    static final Path base= dir.resolve("p"+UUID.randomUUID());
    static final FileChannel channel= join();
    static{ Runtime.getRuntime().addShutdownHook(new Thread(() -> tree(base).forEach(Waits::delete))); }
    private static FileChannel join(){
      try{
        Files.createDirectories(dir);
        files(dir, n -> n.endsWith(extension)).stream().filter(f -> !runs(f.resolveSibling(f.getFileName().toString().split("[_.]")[0]+extension))).forEach(Waits::delete);
        files(dir, n -> n.endsWith(booked)).stream().filter(f -> !Booking.of(f).still()).forEach(Waits::delete);
        var file= base.resolveSibling(base.getFileName()+extension);
        while (true){
          var res= FileChannel.open(file, CREATE, WRITE);
          if (res.tryLock(alive, 1, false) != null && Files.exists(file)){ return res; }
          res.close();
        }
      }
      catch (IOException e){ throw new UncheckedIOException(e); }
    }
  }
  private static FileChannel join(){
    try{
      var res= FileChannel.open(own, READ, WRITE);
      if (res.tryLock(alive, 1, false) != null && Files.exists(own)){ return res; }
    }
    catch (NoSuchFileException | AccessDeniedException _){}
    catch (IOException e){ throw new UncheckedIOException(e); }
    Runtime.getRuntime().halt(121);
    throw new AssertionError();
  }
  private static void delete(Path f){
    try{ Files.deleteIfExists(f); }
    catch (IOException _){}
  }
  static Path child(){
    var base= own == null ? Root.base : base(own);
    try{ return Files.createFile(base.resolveSibling(base.getFileName()+"_"+children.incrementAndGet()+extension)); }
    catch (IOException e){ throw new UncheckedIOException(e); }
  }
  private static Path base(Path f){ return f.resolveSibling(f.getFileName().toString().replace(extension, "")); }
  private static List<Path> files(Path dir, Predicate<String> name){
    try (var s= Files.list(dir)){ return s.filter(p -> name.test(p.getFileName().toString())).toList(); }
    catch (IOException e){ throw new UncheckedIOException(e); }
  }
  private static List<Path> tree(Path base){
    var b= base.getFileName().toString();
    return files(base.getParent(), n -> n.equals(b+extension) || n.startsWith(b+"_"));
  }
  private record Booking(boolean edit, String id, Path file){
    static Booking of(Path p){
      var ps= p.getFileName().toString().split("\\.");
      return new Booking(ps[ps.length-5].equals("edit"), ps[ps.length-4], p.resolveSibling(ps[ps.length-3]+extension));
    }
    boolean still(){ return Waits.still(file, id); }
  }
  static final class Wait implements AutoCloseable{
    final String id= UUID.randomUUID().toString();
    boolean others;
    private final String line;
    Wait(String kind, String what){ line= kind+" "+id+" "+what; }
    Wait show(){
      synchronized (now){ if (now.put(id, line) == null){ write(); } }
      return this;
    }
    void hide(){
      synchronized (now){ if (now.remove(id) != null){ write(); } }
    }
    @Override public void close(){ hide(); }
  }
  static void gaveUp(String kind, String what){ gaveUp(kind+" - "+what); }
  static void started(){ gaveUp(""); }
  private static void gaveUp(String line){
    synchronized (now){
      if (gaveUp.equals(line)){ return; }
      gaveUp = line;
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
      catch (NoSuchFileException | AccessDeniedException _){ return List.of(); }
      catch (IOException e){ throw new UncheckedIOException(e); }
      if (!runs(f)){ return List.of(); }
      pause();
    }
  }
  private static synchronized boolean runs(Path f){
    try (var ch= FileChannel.open(f, WRITE); var l= ch.tryLock(alive, 1, false)){ return l == null; }
    catch (NoSuchFileException | AccessDeniedException _){ return false; }
    catch (IOException e){ throw new UncheckedIOException(e); }
  }
  static synchronized boolean ended(Path f){
    try{
      for (var ps= tree(base(f)); !ps.isEmpty(); ps = tree(base(f))){
        for (var p : ps){
          try (var ch= FileChannel.open(p, WRITE); var l= ch.tryLock(alive, 1, false)){
            if (l == null){ return false; }
            Files.delete(p);
          }
          catch (NoSuchFileException _){}
        }
      }
      return true;
    }
    catch (AccessDeniedException _){ return false; }
    catch (IOException e){ throw new UncheckedIOException(e); }
  }
  static Optional<Stuck> stuck(Path f){
    var all= read(f);
    var waits= all.stream().filter(l -> l.startsWith("w ")).toList();
    var res= (waits.isEmpty() ? all : waits).stream().flatMap(l -> stuck(f, l.split(" ", -1)).stream()).toList();
    return res.size() < 2 ? res.stream().findFirst() : Optional.of(new Stuck(f, "", Map.of()));
  }
  private static Optional<Stuck> stuck(Path f, String[] line){
    return switch (line[1]){
      case "process" -> stuck(f.resolveSibling(line[3]));
      case "locks" -> Optional.of(new Stuck(f, line[2], line[0].equals("w") ? locks(line[3]) : Map.of()));
      case "event" -> Optional.of(new Stuck(f, line[2], Map.of()));
      default -> throw new AssertionError(line[1]);
    };
  }
  static String text(Map<Path,Boolean> locks){ return locks.entrySet().stream().map(e -> e.getKey().getFileName()+(e.getValue() ? ":edit" : ":read")).collect(Collectors.joining(",")); }
  private static Map<String,Boolean> locks(String text){ return Arrays.stream(text.split(",")).collect(Collectors.toMap(t -> t.substring(0, t.length()-5), t -> t.endsWith(":edit"))); }
  static boolean still(Path f, String id){
    if (own != null && f.getFileName().equals(own.getFileName())){ synchronized (now){ return now.containsKey(id); } }
    return read(f).stream().anyMatch(l -> l.startsWith("w locks "+id+" ")) && runs(f);
  }
  static void reserve(Path dir, Stuck s){
    try{
      for (var e : s.locks().entrySet()){ FileChannel.open(dir.resolve(e.getKey()+"."+(e.getValue() ? "edit" : "read")+"."+s.id()+"."+s.file().getFileName()+booked), CREATE, WRITE).close(); }
    }
    catch (IOException e){ throw new UncheckedIOException(e); }
  }
  static boolean free(Path lock, boolean edit, String id){
    var name= lock.getFileName()+".";
    for (var p : files(lock.getParent(), n -> n.startsWith(name) && n.endsWith(booked))){
      var b= Booking.of(p);
      if (b.id().equals(id)){ continue; }
      if (!b.still()){ delete(p); continue; }
      if (edit || b.edit()){ return false; }
    }
    return true;
  }
  static void pause(){
    try{ Thread.sleep(10); }
    catch (InterruptedException _){ throw nonDetErr("A wait of this program was interrupted."); }
  }
}
