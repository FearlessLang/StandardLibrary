package _base;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import static java.nio.charset.StandardCharsets.UTF_8;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import static java.nio.file.StandardOpenOption.*;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicBoolean;

public final class AppLog{
  public static final int keepLogs= 10;
  public static final int keepErrLogs= 100;
  public static final int maxStampRetries= 10;
  public static final String stampPattern= "yyyyMMdd_HHmmss_SSS'Z'";
  private static final DateTimeFormatter stampFmt= DateTimeFormatter.ofPattern(stampPattern).withZone(ZoneOffset.UTC);
  private static final ConcurrentLinkedQueue<AppLog> all= new ConcurrentLinkedQueue<>();
  private static final AtomicBoolean closing= new AtomicBoolean();
  public static final Path errPath= Util.pathProperty("fearlessUser.dir").resolve(".out", "logs", "err.log");
  private static final boolean child= System.getProperty(Waits.key) != null;
  private static final Path logs= errPath.getParent();
  private static boolean started= child;
  static{
    Runtime.getRuntime().addShutdownHook(new Thread(AppLog::shutdown, "AppLog-shutdown"));
  }
  public static AppLog open(Path path, boolean raw){
    var log= new AppLog(path, raw);
    all.add(log);
    return log;
  }
  private static void shutdown(){
    closing.set(true);
    for (var log : all){
      try{ log.close(); }
      catch (IOException e){ err("close failed: "+log.path, e); }
    }
    if (child){ return; }
    live().forEach(p -> archiveAtEnd(p, keepLogs));
    if (Files.exists(errPath)){ archiveAtEnd(errPath, keepErrLogs); }
  }
  private static void archiveAtEnd(Path p, int keep){
    try{ archive(p, keep, false); }
    catch (IOException e){ err("rotate failed: "+p, e); }
  }
  private final Path name;
  private final Path path;
  private final Object lock= new Object();
  private BufferedWriter out;
  private final boolean raw;
  private AppLog(Path name, boolean raw){
    this.name= name;
    this.path= Util.pathProperty("fearlessUser.dir").resolve(name).normalize();
    this.raw= raw;
  }
  public void append(String msg){
    var line= raw ? msg : stampNow()+" "+msg+"\n";
    synchronized (lock){
      if (closing.get()){ err("append during shutdown for "+path+"\n"+msg, null); return; }
      try{
        if (out == null){
          start();
          Files.createDirectories(path.getParent());
          out = Files.newBufferedWriter(path, UTF_8, CREATE, APPEND);
        }
        out.write(line);
        out.flush();
      }
      catch (IOException|UncheckedIOException e){ throw Util.nonDetErr("The log file "+name.toString().replace('\\', '/')+"\ncannot be written"); }
    }
  }
  static synchronized void start() throws IOException{
    if (started){ return; }
    for (var p : live()){ archive(p, keepLogs, true); }
    started = true;
  }
  private static List<Path> live(){
    if (!Files.exists(logs)){ return List.of(); }
    try (var ps= Files.find(logs, 2, (p, a) -> a.isRegularFile() && !p.equals(errPath) && p.toString().endsWith(".log") && !p.getFileName().toString().contains("$"))){ return ps.toList(); }
    catch (IOException e){ throw new UncheckedIOException(e); }
  }
  private void close() throws IOException{
    synchronized (lock){ if (out != null){ out.close(); } }
  }
  private static void archive(Path p, int keep, boolean interrupted) throws IOException{
    if (Files.size(p) == 0){ Files.deleteIfExists(p); return; }
    var dst= moveToStamped(p);
    if (interrupted){ Files.writeString(dst, "\n"+stampNow()+" interrupted here\n", APPEND); }
    enforceRetention(p, keep);
  }
  private static String stampNow(){ return stampFmt.format(Instant.now()); }
  private static Path moveToStamped(Path src) throws IOException{
    for (int i= 0; i < maxStampRetries; i += 1){
      var fName= src.getFileName().toString().replace(".log", "$"+stampNow()+".log");//note: this is going to be the second $ of the file
      try{ return Files.move(src, src.resolveSibling(fName)); }
      catch (FileAlreadyExistsException e){ Util.sleepUninterruptibly(100); }//refuse to interrupt during log cleanup
    }
    throw new IOException(" OS timestamps unresponsive when renaming "+src);
  }
  private static void enforceRetention(Path p, int keep) throws IOException{
    var prefix= p.getFileName().toString().replace(".log", "$");
    try (var ps= Files.list(p.getParent())){
      var old= ps.filter(f -> f.getFileName().toString().startsWith(prefix)).sorted().toList();
      for (var f : old.subList(0, Math.max(0, old.size()-keep))){ Files.deleteIfExists(f); }
    }
  }
  private static void err(String msg, Throwable t){
    var text= new StringWriter().append(stampNow()+" "+msg+"\n");
    if (t != null){ t.printStackTrace(new PrintWriter(text, true)); }
    System.err.print(text);
    try{
      Files.createDirectories(errPath.getParent());
      Files.writeString(errPath, text.toString(), CREATE, APPEND);
    }
    catch (Throwable tt){ System.err.println("Loggers failure via "+tt); }// best effort only
  }
}
