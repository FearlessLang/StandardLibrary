package _base;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.ZipInputStream;

import static _base.Util.*;

final class AssetBytesRead{
  static final Set<Key> seen= ConcurrentHashMap.newKeySet();


  record Key(
    String requestId,
    String method,
    String path,
    String diskPath
    ){}

  static void consumeOnce(
    String requestId, String method, String path, String diskPath
    ){
    if (seen.add(new Key(requestId, method, path, diskPath))){ return; }
    throw nonDetErr(
      "Asset read consumed more than once.\n"
      +"requestId: "+requestId+"\n"
      +"method: "+method+"\n"
      +"path: "+path
      );
  }

  static String str(Object o){ return ((Str$c$0Instance)o).val(); }

  static long nat(Object o){ return ((Nat$c$0Instance)o).val(); }

  static byte[] bytes(String path, String diskPath){
    checkAutoloaded(path, diskPath);
    var names= List.of(diskPath.split("//"));
    try{
      var full= localAssetPath(path, names.getFirst());
      if (names.size() == 1){ return Files.readAllBytes(full); }
      var res= new ReadZip(
        n -> { throw nonDetErr("Files under project root has been altered.\nBad zip entry name: "+n); },
        n -> { throw nonDetErr("Files under project root has been altered.\nDuplicate zip entry name: "+n); },
        n -> { throw nonDetErr("Files under project root has been altered.\nZip entry too large: "+n); }
        ).readEntry(
          () -> new ZipInputStream(Files.newInputStream(full), StandardCharsets.UTF_8),
          names.subList(1, names.size()-1),
          names.getLast(),
          StandardCharsets.UTF_8
          );
      if (res == null){ throw unreadable(path); }
      return res;
    }
    catch (IOException|UncheckedIOException _){ throw unreadable(path); }
  }
  static Error unreadable(String path){ return nonDetErr("Resource with path "+path.substring("fear:".length())+"\ncannot be read as bytes"); }

  static final ConcurrentHashMap<String,List<String>> autoloadCache= new ConcurrentHashMap<>();

  /** this.path/diskPath are plain Str fields any Fearless type can override
   * with an arbitrary literal, so they cannot be trusted on their own: this checks the exact
   * diskPath against the compiler's own compiled-in record of which files it auto-imported for
   * the package path claims to come from (base.<pkg>.Main.autoloadedAssets), rejecting anything
   * that is not literally one of those files. */
  static void checkAutoloaded(String path, String diskPath){
    var javaPkg= autoloadJavaPackage(path);
    if (autoloadCache.computeIfAbsent(javaPkg, AssetBytesRead::loadAutoloaded).contains(diskPath)){ return; }
    throw invalidAssetDescriptor(
      "This file was not recognized by the compiler as auto-imported.\n"
      +"package: "+javaPkg+"\ndiskPath: "+diskPath
      );
  }

  private static final Pattern packageFolder= Pattern.compile("/(_[a-z][a-z0-9_]*)/");
  static String autoloadJavaPackage(String path){
    var prefix= "fear:/";
    if (!path.startsWith(prefix)){ throw invalidAssetDescriptor("path does not start with "+prefix+"\npath: "+path); }
    var m= packageFolder.matcher(path);
    if (!m.find()){ throw invalidAssetDescriptor("path has no valid package folder: "+path); }
    return m.group(1);
  }

  static List<String> loadAutoloaded(String javaPkg){
    try{
      var cls= Class.forName(javaPkg+".Main", true, AssetBytesRead.class.getClassLoader());
      var field= cls.getField("autoloadedAssets");
      return Stream.of(((String)field.get(null)).split(" ")).filter(p -> !p.isEmpty()).toList();
    }
    catch (ClassNotFoundException e){ return List.of(); }
    catch (ReflectiveOperationException|ClassCastException e){
      throw invalidAssetDescriptor("Cannot resolve auto-imported assets for package \""+javaPkg+"\": "+e);
    }
  }

  static Optional<Path> zippedProject(Path root) throws IOException{
    try (var s= Files.list(root)){
      return Optional.of(s.filter(p -> !p.getFileName().toString().startsWith(".")).toList()).filter(v -> v.size() == 1).map(List::getFirst)
        .filter(p -> p.getFileName().toString().endsWith(".zip") && Files.isRegularFile(p, NOFOLLOW_LINKS));
    }
  }

  static Path localAssetPath(String path, String onDisk) throws IOException{
    var dirKey= autoloadJavaPackage(path).equals("_base") ? "fearlessBase.dir" : "fearlessUser.dir";
    var full= pathProperty(dirKey).toAbsolutePath().normalize();
    if (onDisk.equals(".")){ return zippedProject(full).orElseThrow(() -> unreadable(path)); }
    for (var s : onDisk.split("/")){
      full = full.resolve(s);
      if (isLink(full)){ throw invalidAssetDescriptor("asset path contains symbolic link/junction: "+onDisk); }
    }
    return full;
  }

  // A junction or a drive mounted in a folder of Windows is a reparse point (isOther) that resolves elsewhere, or nowhere.
  // A OneDrive placeholder is a reparse point too, but it resolves to itself.
  static boolean isLink(Path p){
    BasicFileAttributes a;
    try{ a= Files.readAttributes(p, BasicFileAttributes.class, NOFOLLOW_LINKS); }
    catch (IOException _){ return false; }
    if (a.isSymbolicLink()){ return true; }
    if (!a.isOther()){ return false; }
    try{ return !p.toRealPath().equals(p.toAbsolutePath().getParent().toRealPath().resolve(p.getFileName())); }
    catch (IOException _){ return true; }
  }
  static RuntimeException invalidAssetDescriptor(String msg){
    throw detErr("Invalid asset descriptor.\n"+msg);
  }
}