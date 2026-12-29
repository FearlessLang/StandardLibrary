package _base;

import static _base.Util.*;
import static java.nio.charset.StandardCharsets.ISO_8859_1;
import static java.nio.charset.StandardCharsets.UTF_8;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.ProcessBuilder.Redirect;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.CharBuffer;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.NoSuchFileException;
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
  /// Each of names is in the zip file before, the first one in the file at path; each char of a name is one byte.
  private interface InZipOp<T>{ Object apply(T path, List<String> names) throws IOException; }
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
      var path= file.toPath().normalize();
      if (PickDialog.accepts(file, es) && Files.exists(path)){ return optSome(fsPath(isWindows() ? textUnits(path.toString()) : units(path))); }
    }
    catch (InvalidPathException _){}
    throw nonDetErr("No folder"+es.stream().map(e -> " and no file ."+e).collect(Collectors.joining())+" is at the picked path\n"+InputFile.portable(file.toString())+".");
  }
  @Override public Object mut$wholeFsAccess$0(){ return this; }
  @Override public Object mut$insteadOf$0(){ return this; }
  @Override public Object mut$dataRead$0(){ return this; }
  @Override public Object mut$dataEdit$0(){ return this; }
  @Override public Object mut$readBytes$1(Object path){ return act(path, "file", "read", (p, names) -> bytes(inZip(WindowsFile.read(p), names)), (p, names) -> bytes(inZip(Files.readAllBytes(p), names))); }
  private static byte[] inZip(byte[] file, List<String> names) throws IOException{
    if (names.isEmpty()){ return file; }
    return DataFiles.item(DataFiles.items(file, names.subList(0, names.size()-1), ISO_8859_1), names.getLast()).bytes();
  }
  @Override public Object mut$writeBytes$2(Object path, Object content){
    var bs= Byte$o$0Instance.unwrapAll(content);
    act(path, "file", "written", (p, names) -> write(p, names, bs), (p, names) -> write(p, names, bs));
    return Void$o$0.instance;
  }
  private static Object write(Path p, List<String> names, byte[] content) throws IOException{
    var zip= !names.isEmpty() && Files.exists(p);
    if (zip){ return replace(p.toRealPath(), DataFiles.written(Optional.of(Files.readAllBytes(p)), names, content)); }
    var bs= names.isEmpty() ? content : DataFiles.written(Optional.empty(), names, content);
    try{ return Files.write(p, bs); }
    catch (NoSuchFileException _){
      Files.createDirectories(p.getParent());
      return Files.write(p, bs);
    }
  }
  private static Object write(String p, List<String> names, byte[] content) throws IOException{
    var bs= content;
    if (!names.isEmpty()){
      try{ return WindowsFile.replace(p, DataFiles.written(Optional.of(WindowsFile.read(p)), names, content)); }
      catch (NoSuchFileException _){ bs = DataFiles.written(Optional.empty(), names, content); }
    }
    try{ return WindowsFile.write(p, bs); }
    catch (NoSuchFileException _){
      WindowsFile.makeFolders(p);
      return WindowsFile.write(p, bs);
    }
  }
  @Override public Object mut$readBytes$3(Object path, Object zipSteps, Object zipEntry){
    var steps= AssetBytesRead.zipSteps(toS(zipSteps), toS(zipEntry));
    var entry= AssetBytesRead.canonicalZipEntry(toS(zipEntry));
    if (entry.isEmpty()){ return mut$readBytes$1(path); }
    return act(path, inZip(entry), "read", p -> inZip(WindowsFile.read(p), steps, entry), p -> inZip(Files.readAllBytes(p), steps, entry));
  }
  private static String inZip(String entry){ return "file "+Str$c$0Instance.strExpr(entry)+" inside the zip file"; }
  private static Object inZip(byte[] zip, List<String> steps, String entry) throws IOException{ return bytes(DataFiles.item(DataFiles.items(zip, steps, ISO_8859_1), entry).bytes()); }
  @Override public Object mut$writeBytes$4(Object path, Object zipSteps, Object zipEntry, Object content){
    var steps= AssetBytesRead.zipSteps(toS(zipSteps), toS(zipEntry));
    var entry= AssetBytesRead.canonicalZipEntry(toS(zipEntry));
    if (entry.isEmpty()){ return mut$writeBytes$2(path, content); }
    var item= DataFiles.newItem(entry, Byte$o$0Instance.unwrapAll(content), ISO_8859_1);
    act(path, inZip(entry), "written", p -> WindowsFile.replace(p, DataFiles.edit(WindowsFile.read(p), steps, m -> put(m, entry, item), ISO_8859_1)), p -> replace(p.toRealPath(), DataFiles.edit(Files.readAllBytes(p), steps, m -> put(m, entry, item), ISO_8859_1)));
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
    return act(folder, "folder", "listed", (p, names) -> {
      try{ if (names.isEmpty()){ return paths(WindowsFile.list(p).stream().map(_NonPortable::textUnits)); } }
      catch (NotDirectoryException _){}
      return paths(listed(WindowsFile.read(p), names).map(n -> textUnits(windowsText(raw(folder))+windowsName(n))));
    }, (p, names) -> {
      var a= Files.readAttributes(p, BasicFileAttributes.class);
      if (names.isEmpty() && a.isDirectory()){ try (var ps= Files.list(p)){ return paths(ps.map(_NonPortable::units)); } }
      if (!a.isRegularFile()){ throw new NotDirectoryException(p.toString()); }
      return paths(listed(Files.readAllBytes(p), names).map(n -> (new String(raw(folder), ISO_8859_1)+n).getBytes(ISO_8859_1)));
    });
  }
  /// What to add to the path that names give, for each file and folder directly inside.
  private static Stream<String> listed(byte[] file, List<String> names) throws IOException{
    var last= names.isEmpty() ? "" : names.getLast();
    var items= DataFiles.items(file, names.isEmpty() ? names : names.subList(0, names.size()-1), ISO_8859_1);
    var isZip= names.isEmpty() || items.containsKey(last);
    var all= names.isEmpty() || !isZip ? items : DataFiles.items(items.get(last).bytes(), List.of(), ISO_8859_1);
    var start= isZip ? "" : last+"/";
    var res= all.keySet().stream().filter(k -> k.startsWith(start)).map(k -> k.substring(start.length()).split("/")[0]).distinct().map(n -> (isZip ? "//" : "/")+n).toList();
    if (res.isEmpty() && !isZip){ throw new NoSuchFileException(last); }
    return res.stream();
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
    if (parts(path).size() > 1){ throw nonDetErr("The "+kind+" with path "+toS(path)+"\ncannot be "+done+": it is inside a zip file."); }
    return act(path, kind, done, (p, _) -> onWindows.apply(p), (p, _) -> elsewhere.apply(p));
  }
  private static Object act(Object path, String kind, String done, InZipOp<String> onWindows, InZipOp<Path> elsewhere){
    var parts= parts(path);
    var disk= parts.getFirst();
    var names= parts.stream().skip(1);
    if (isWindows() == disk.startsWith("/") || isWindows() && !WindowsFile.isPath(disk)){ throw notOfThisSystem(path); }
    try{ return isWindows() ? onWindows.apply(disk, names.map(n -> zipName(n).orElse("")).toList()) : elsewhere.apply(diskPath(disk), names.toList()); }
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
  /// A name before ".." can be a link to another folder.
  static Path target(Path link) throws IOException{
    var target= Files.readSymbolicLink(link);
    var res= target.isAbsolute() ? target.getRoot() : link.getParent().toRealPath();
    for (var name : target){
      if (name.toString().equals(".")){ continue; }
      if (!name.toString().equals("..")){ res= res.resolve(name); continue; }
      if (Files.exists(res)){ res= res.toRealPath(); }
      if (res.getParent() != null){ res= res.getParent(); }
    }
    return res;
  }
  private static byte[] raw(Object path){ return Byte$o$0Instance.unwrapAll(((FsPath$2w$0)path).imm$bytes$0()); }
  /// The path on the disk, and then each name to follow in the zip file before.
  /// In a path of Windows a char is one code unit, and in any other path a char is one byte.
  private static List<String> parts(Object path){
    var bs= raw(path);
    return List.of((bs[0] == '/' ? new String(bs, ISO_8859_1) : windowsText(bs)).split("//"));
  }
  private static String windowsText(byte[] units){ return ByteBuffer.wrap(units).order(ByteOrder.LITTLE_ENDIAN).asCharBuffer().toString(); }
  /// The name in a zip file that the code units of a path of Windows give: each char is one byte. Empty for code units that windowsName never gives.
  static Optional<String> zipName(String units){
    var res= new ByteArrayOutputStream();
    units.codePoints().forEach(c -> res.writeBytes(c >= 0xDC80 && c <= 0xDCFF ? new byte[]{(byte)c} : Character.toString(c).getBytes(UTF_8)));
    return Optional.of(res.toString(ISO_8859_1)).filter(n -> windowsName(n).equals(units));
  }
  static String windowsName(String name){
    var in= ByteBuffer.wrap(name.getBytes(ISO_8859_1));
    var res= CharBuffer.allocate(in.capacity());
    var decoder= UTF_8.newDecoder();
    for (var r= decoder.decode(in, res, true); r.isMalformed(); r = decoder.reset().decode(in, res, true)){
      for (var i= 0; i < r.length(); i += 1){ res.put((char)(0xDC00 | in.get() & 0xFF)); }
    }
    return res.flip().toString();
  }
  private static Path diskPath(String bytes){ return Path.of(URI.create("file:///"+HexFormat.of().withPrefix("%").formatHex(bytes.substring(1).getBytes(ISO_8859_1)))); }
  static Optional<Path> path(Object path){
    var parts= parts(path);
    if (parts.size() > 1 || isWindows() == parts.getFirst().startsWith("/")){ return Optional.empty(); }
    try{ return Optional.of(isWindows() ? Path.of(parts.getFirst()) : diskPath(parts.getFirst())); }
    catch (InvalidPathException _){ return Optional.empty(); }
  }
}
