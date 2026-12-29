package _base;

import static _base.Util.*;
import static java.nio.charset.StandardCharsets.ISO_8859_1;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.ProcessBuilder.Redirect;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.NotDirectoryException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import java.util.stream.Stream;

final class _NonPortable implements CapNonPortable$juo$0, CapWindows$18g$0, CapLinux$b4$0, CapMacOs$b6$0, CapDesk$5k$0, WholeFsAccess$9ls$0, WholeFsAccessInsteadOf$3slxe$0, CapWholeFsRead$js8$0, CapWholeFsEdit$js8$0{
  private interface Op<T>{ Object apply(T path) throws IOException; }
  private static final Infos$1c$0 infos= Infos$1c$0.instance;
  private static final DateTimeFormatter utc= DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ss.SSSSSSSSS'Z'", Locale.ROOT).withZone(ZoneOffset.UTC);
  @Override public Object mut$iso$0(){ return this; }
  @Override public Object mut$close$0(){ return this; }
  @Override public Object mut$windows$0(){ return on("Windows", "windows"); }
  @Override public Object mut$linux$0(){ return on("Linux", "linux"); }
  @Override public Object mut$macOs$0(){ return on("Mac", "macOs"); }
  @Override public Object mut$desk$0(){ return this; }
  @Override public Object mut$open$1(Object path){
    var what= "file with path "+toS(path);
    return act(path, "file", "opened", p -> { WindowsInfo.of(p); return opened(what, "explorer.exe", "\""+WindowsFile.clean(p)+"\""); }, p -> { Files.readAttributes(p, BasicFileAttributes.class); return opened(what, opener(), p.toUri().toString()); });
  }
  @Override public Object mut$openPage$1(Object page){
    var url= toS(((Url$c$0)page).imm$text$0());
    var what= "page \""+url+"\"";
    return isWindows() ? opened(what, "rundll32.exe", "url.dll,FileProtocolHandler", url) : opened(what, opener(), url);
  }
  @Override public Object mut$pick$1(Object extensions){
    var es= List$o$1Instance.asJava(extensions).stream().map(Util::toS).toList();
    var file= PickDialog.show(es);
    if (file == null){ return optEmpty(); }
    try{
      var path= file.toPath();
      if (PickDialog.accepts(file, es) && Files.exists(path)){ return optSome(fsPath(path)); }
    }
    catch (InvalidPathException _){}
    throw nonDetErr("No folder"+es.stream().map(e -> " and no file ."+e).collect(Collectors.joining())+" is at the picked path\n"+InputFile.portable(file.toString())+".");
  }
  private static final ArrayList<Object> dropped= new ArrayList<>();
  private static boolean foldersAccepted;
  static boolean drop(List<Path> paths, boolean onlyFiles){
    synchronized (dropped){
      if (!onlyFiles && !foldersAccepted){ return false; }
      paths.forEach(p -> dropped.add(fsPath(p)));
      return true;
    }
  }
  @Override public Object mut$dropped$0(){
    synchronized (dropped){
      foldersAccepted = true;
      return List$o$1Instance.wrap(new ArrayList<>(dropped));
    }
  }
  @Override public Object mut$wholeFsAccess$0(){ return this; }
  @Override public Object mut$insteadOf$0(){ return this; }
  @Override public Object mut$dataRead$0(){ return this; }
  @Override public Object mut$dataEdit$0(){ return this; }
  @Override public Object mut$readBytes$1(Object path){ return act(path, "file", "read", p -> bytes(WindowsFile.read(p)), p -> bytes(Files.readAllBytes(p))); }
  @Override public Object mut$writeBytes$2(Object path, Object content){
    var bs= Byte$o$0Instance.unwrapAll(content);
    act(path, "file", "written", p -> WindowsFile.write(p, bs), p -> Files.write(p, bs));
    return Void$o$0.instance;
  }
  @Override public Object mut$readBytes$3(Object path, Object zipSteps, Object zipEntry){
    var steps= AssetBytesRead.zipSteps(toS(zipSteps), toS(zipEntry));
    var entry= AssetBytesRead.canonicalZipEntry(toS(zipEntry));
    if (entry.isEmpty()){ return mut$readBytes$1(path); }
    return act(path, inZip(entry), "read", p -> inZip(WindowsFile.read(p), steps, entry), p -> inZip(Files.readAllBytes(p), steps, entry));
  }
  private static String inZip(String entry){ return "file "+Str$c$0Instance.strExpr(entry)+" inside the zip file"; }
  private static Object inZip(byte[] zip, List<String> steps, String entry) throws IOException{ return bytes(DataFiles.item(DataFiles.items(zip, steps), entry).bytes()); }
  @Override public Object mut$writeBytes$4(Object path, Object zipSteps, Object zipEntry, Object content){
    var steps= AssetBytesRead.zipSteps(toS(zipSteps), toS(zipEntry));
    var entry= AssetBytesRead.canonicalZipEntry(toS(zipEntry));
    if (entry.isEmpty()){ return mut$writeBytes$2(path, content); }
    var item= new DataFiles.Item(System.currentTimeMillis(), Byte$o$0Instance.unwrapAll(content));
    act(path, inZip(entry), "written", p -> WindowsFile.replace(p, DataFiles.edit(WindowsFile.read(p), steps, m -> put(m, entry, item))), p -> replace(p.toRealPath(), DataFiles.edit(Files.readAllBytes(p), steps, m -> put(m, entry, item))));
    return Void$o$0.instance;
  }
  private static void put(Map<String,DataFiles.Item> items, String entry, DataFiles.Item item){
    if (items.keySet().stream().anyMatch(k -> k.startsWith(entry+"/") || entry.startsWith(k+"/"))){ throw new UncheckedIOException(new FileAlreadyExistsException(entry)); }
    items.put(entry, item);
  }
  private static Path replace(Path file, byte[] content) throws IOException{
    var tmp= file.resolveSibling("."+UUID.randomUUID()+".tmp");
    try{
      Files.copy(file, tmp, StandardCopyOption.COPY_ATTRIBUTES);
      Files.write(tmp, content);
      return Files.move(tmp, file, StandardCopyOption.ATOMIC_MOVE);
    }
    finally{ Files.deleteIfExists(tmp); }
  }
  @Override public Object mut$makeFolder$1(Object path){
    act(path, "folder", "made", WindowsFile::makeFolder, Files::createDirectory);
    return Void$o$0.instance;
  }
  @Override public Object mut$list$1(Object folder){
    return act(folder, "folder", "listed", p -> paths(WindowsFile.list(p).stream().map(_NonPortable::textUnits)), p -> {
      if (!Files.readAttributes(p, BasicFileAttributes.class).isDirectory()){ throw new NotDirectoryException(p.toString()); }
      try (var ps= Files.list(p)){ return paths(ps.map(_NonPortable::units)); }
    });
  }
  @Override public Object mut$info$1(Object path){
    return act(path, "file", "read", p -> info(WindowsInfo.of(p)), p -> info(runsOn("Mac") ? MacOsInfo.of(p) : LinuxInfo.of(p)));
  }
  private static String opener(){ return runsOn("Mac") ? "open" : "xdg-open"; }
  /// Some openers run the program that they choose, and end only when it ends.
  /// With MM_NOTTTY, a program that needs a terminal gets a new window of a terminal.
  /// explorer.exe always ends with 1; Windows itself shows the person what it can not open.
  private static Object opened(String what, String... command){
    var opener= new ProcessBuilder(command).redirectOutput(Redirect.DISCARD).redirectError(Redirect.DISCARD);
    opener.environment().keySet().removeIf(k -> k.startsWith("_JPACKAGE_"));
    opener.environment().put("MM_NOTTTY", "1");
    opener.directory(new File(System.getProperty("user.home")));
    try{
      var p= opener.start();
      if (!p.waitFor(5, TimeUnit.SECONDS) || p.exitValue() == 0 || isWindows()){ return Void$o$0.instance; }
    }
    catch (IOException _){}
    catch (InterruptedException _){ throw nonDetErr("The opening of the "+what+" was interrupted."); }
    throw nonDetErr("The "+what+"\ncannot be opened: no program of this system opens it.");
  }
  private Object on(String os, String method){
    if (runsOn(os)){ return this; }
    throw nonDetErr("CapNonPortable."+method+": this program runs on another system.");
  }
  private static boolean runsOn(String os){ return System.getProperty("os.name").startsWith(os); }
  private static Object act(Object path, String kind, String done, Op<String> onWindows, Op<Path> elsewhere){
    try{
      if (isWindows()){ return onWindows.apply(windowsText(path).filter(WindowsFile::isPath).orElseThrow(() -> notOfThisSystem(path))); }
      return elsewhere.apply(path(path).orElseThrow(() -> notOfThisSystem(path)));
    }
    catch (UncheckedIOException e){ throw failed(path, kind, done, e.getCause()); }
    catch (IOException e){ throw failed(path, kind, done, e); }
  }
  private static Error failed(Object path, String kind, String done, IOException e){ return nonDetErr("The "+kind+" with path "+toS(path)+"\ncannot be "+done+": "+e.getClass().getSimpleName()+".");
  }
  private static Error notOfThisSystem(Object path){ return detErr("The path "+toS(path)+"\nis not a path of the system running this program."); }
  static Object bytes(byte[] bs){
    var res= new ArrayList<Object>(bs.length);
    for (var b : bs){ res.add(Byte$o$0Instance.instance(b)); }
    return List$o$1Instance.wrap(res);
  }
  private static Object fsPath(Path path){ return fsPath(isWindows() ? textUnits(path.toString()) : units(path)); }
  private static Object fsPath(byte[] bs){ return FsPaths$5s$0.instance.imm$fromBytes$1(bytes(bs)); }
  static String str(String windowsPath){ return toS(fsPath(textUnits(windowsPath))); }
  static String str(Path path){ return toS(fsPath(units(path))); }
  static String time(long seconds, long nanos){ return utc.format(Instant.ofEpochSecond(seconds, nanos)); }
  private static Object paths(Stream<byte[]> all){ return List$o$1Instance.wrap(all.map(_NonPortable::fsPath).sorted(Comparator.comparing(Util::toS)).toList()); }
  private static Object info(Map<String,Object> keys){
    return sum(keys.entrySet().stream().map(e -> infos.imm$map$2(Str$c$0Instance.instance(e.getKey()), value(e.getValue()))));
  }
  private static Object value(Object v){
    if (v instanceof String s){ return infos.imm$msg$1(Str$c$0Instance.instance(s)); }
    return sum(((List<?>)v).stream().map(e -> infos.imm$list$1(value(e))));
  }
  private static Object sum(Stream<Object> all){ return all.reduce((a, b) -> ((Info$o$0)a).imm$$plus$1(b)).orElseThrow(); }
  private static byte[] textUnits(String path){
    var res= ByteBuffer.allocate(2*path.length()).order(ByteOrder.LITTLE_ENDIAN);
    res.asCharBuffer().put(path);
    return res.array();
  }
  static byte[] units(Path path){
    return URLDecoder.decode(path.toUri().getRawPath().replaceFirst("(?<=.)/$", "").replace("+", "%2B"), ISO_8859_1).getBytes(ISO_8859_1);
  }
  /// The target of a link can start from the folder of that link: the real folder, when the path of the link goes through other links.
  /// After a name, ".." is not removed: that name can be a link to another folder.
  static Path target(Path link) throws IOException{
    var target= Files.readSymbolicLink(link);
    if (target.isAbsolute()){ return target; }
    var folder= link.getParent().toRealPath();
    var res= folder;
    for (var name : target){
      if (name.toString().equals(".")){ continue; }
      if (!name.toString().equals("..") || !res.equals(folder)){ res= res.resolve(name); continue; }
      folder= folder.resolve("..").normalize();
      res= folder;
    }
    return res;
  }
  private static byte[] raw(Object path){ return Byte$o$0Instance.unwrapAll(((FsPath$2w$0)path).imm$bytes$0()); }
  private static Optional<String> windowsText(Object path){
    var bs= raw(path);
    return bs[0] == '/' ? Optional.empty() : Optional.of(ByteBuffer.wrap(bs).order(ByteOrder.LITTLE_ENDIAN).asCharBuffer().toString());
  }
  static Optional<Path> path(Object path){
    try{ if (isWindows()){ return windowsText(path).map(Path::of); } }
    catch (InvalidPathException _){ return Optional.empty(); }
    var bs= raw(path);
    return bs[0] != '/' ? Optional.empty() : Optional.of(Path.of(URI.create("file:///"+HexFormat.of().withPrefix("%").formatHex(bs, 1, bs.length).replaceFirst("(%2f)+$", ""))));
  }
}
