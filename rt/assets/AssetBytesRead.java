package _base;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;
import java.util.zip.ZipInputStream;

import static _base.Util.*;

final class AssetBytesRead{
  static final Set<Key> seen= ConcurrentHashMap.newKeySet();


  record Key(
    String requestId,
    String method,
    String path,
    String diskPath,
    String zipSteps,
    String zipEntry
    ){}

  static void consumeOnce(
    String requestId, String method, String path, String diskPath, String zipSteps, String zipEntry
    ){
    if (seen.add(new Key(requestId, method, path, diskPath, zipSteps, zipEntry))){ return; }
    throw nonDetErr(
      "Asset read consumed more than once.\n"
      +"requestId: "+requestId+"\n"
      +"method: "+method+"\n"
      +"path: "+path
      );
  }

  static String str(Object o){ return ((Str$c$0Instance)o).val(); }

  static long nat(Object o){ return ((Nat$c$0Instance)o).val(); }

  static byte[] bytes(String path, String diskPath, String zipSteps, String zipEntry){
    checkAutoloaded(path, diskPath, zipSteps, zipEntry);
    try{
      var res= Files.readAllBytes(localAssetPath(path, diskPath));
      for (var name : (zipSteps+";"+zipEntry).split(";")){ if (!name.isEmpty()){ res = unzipped(res, name); } }
      return res;
    }
    catch (IOException _){ throw unreadable(path); }
  }
  private static byte[] unzipped(byte[] zip, String name) throws IOException{
    try (var in= new ZipInputStream(new ByteArrayInputStream(zip), StandardCharsets.UTF_8)){
      for (var e= in.getNextEntry(); e != null; e = in.getNextEntry()){ if (e.getName().equals(name)){ return in.readAllBytes(); } }
      throw new NoSuchFileException(name);
    }
  }
  static Error unreadable(String path){ return nonDetErr("Resource with path "+path.substring("fear:".length())+"\ncannot be read as bytes"); }

  static final ConcurrentHashMap<String,List<List<String>>> autoloadCache= new ConcurrentHashMap<>();

  /** this.path/diskPath/zipSteps/zipEntry are plain Str fields any Fearless type can override
   * with an arbitrary literal, so they cannot be trusted on their own: this checks the exact
   * triple against the compiler's own compiled-in record of which files it auto-imported for
   * the package path claims to come from (base.<pkg>.Main.autoloadedAssets), rejecting anything
   * that is not literally one of those files. */
  static void checkAutoloaded(String path, String diskPath, String zipSteps, String zipEntry){
    var javaPkg= autoloadJavaPackage(path);
    var triple= List.of(diskPath, zipSteps, zipEntry);
    if (autoloadCache.computeIfAbsent(javaPkg, AssetBytesRead::loadAutoloaded).contains(triple)){ return; }
    throw invalidAssetDescriptor(
      "This file was not recognized by the compiler as auto-imported.\n"
      +"package: "+javaPkg+"\ndiskPath: "+diskPath
      );
  }

  static String autoloadJavaPackage(String path){
    var prefix= "fear:/";
    if (!path.startsWith(prefix)){ throw invalidAssetDescriptor("path does not start with "+prefix+"\npath: "+path); }
    var names= path.split("/");
    return Stream.of(names).limit(names.length-1).filter(n -> n.startsWith("_")).findFirst()
      .orElseThrow(() -> invalidAssetDescriptor("path has no valid package folder: "+path));
  }

  static List<List<String>> loadAutoloaded(String javaPkg){
    try{
      var cls= Class.forName(javaPkg+".Main", true, AssetBytesRead.class.getClassLoader());
      var field= cls.getField("autoloadedAssets");
      return Stream.of(((String)field.get(null)).split(" ")).map(row -> List.of(row.split(",", -1))).toList();
    }
    catch (ClassNotFoundException e){ return List.of(); }
    catch (ReflectiveOperationException e){ throw new Error(e); }
  }

  static Optional<Path> zippedProject(Path root) throws IOException{
    try (var s= Files.list(root)){
      return Optional.of(s.filter(p -> !p.getFileName().toString().startsWith(".")).toList()).filter(v -> v.size() == 1).map(List::getFirst)
        .filter(p -> p.getFileName().toString().endsWith(".zip") && Files.isRegularFile(p, NOFOLLOW_LINKS));
    }
  }

  static Path localAssetPath(String path, String diskPath) throws IOException{
    var dirKey= autoloadJavaPackage(path).equals("_base") ? "fearlessBase.dir" : "fearlessUser.dir";
    var root= pathProperty(dirKey).toAbsolutePath().normalize();
    if (diskPath.isEmpty()){ return zippedProject(root).orElseThrow(() -> unreadable(path)); }
    var res= root;
    for (var s : diskPath.split("/")){
      res = res.resolve(s);
      if (isLink(res)){ throw invalidAssetDescriptor("asset path contains symbolic link/junction: "+diskPath); }
    }
    return res;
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