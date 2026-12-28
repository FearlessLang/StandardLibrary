package _base;

import static _base.Util.*;

import java.io.IOException;
import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.Optional;

final class _NonPortable implements CapNonPortable$juo$0, CapWindows$18g$0, CapLinux$b4$0, CapMacOs$b6$0, WholeFsAccess$9ls$0, WholeFsAccessInsteadOf$3slxe$0, CapWholeFsRead$js8$0, CapWholeFsEdit$js8$0{
  private interface Op<T>{ Object apply(T path) throws IOException; }
  @Override public Object mut$iso$0(){ return this; }
  @Override public Object mut$close$0(){ return this; }
  @Override public Object mut$windows$0(){ return on("Windows", "windows"); }
  @Override public Object mut$linux$0(){ return on("Linux", "linux"); }
  @Override public Object mut$macOs$0(){ return on("Mac", "macOs"); }
  @Override public Object mut$wholeFsAccess$0(){ return this; }
  @Override public Object mut$insteadOf$0(){ return this; }
  @Override public Object mut$dataRead$0(){ return this; }
  @Override public Object mut$dataEdit$0(){ return this; }
  @Override public Object mut$readBytes$1(Object path){ return act(path, "read", p -> bytes(WindowsFile.read(p)), p -> bytes(Files.readAllBytes(p))); }
  @Override public Object mut$writeBytes$2(Object path, Object content){
    var bs= Byte$o$0Instance.unwrapAll(content);
    act(path, "written", p -> WindowsFile.write(p, bs), p -> Files.write(p, bs));
    return Void$o$0.instance;
  }
  private Object on(String os, String method){
    if (System.getProperty("os.name").startsWith(os)){ return this; }
    throw nonDetErr("CapNonPortable."+method+": this program runs on another system.");
  }
  private static Object act(Object path, String done, Op<String> onWindows, Op<Path> elsewhere){
    try{
      if (isWindows()){ return onWindows.apply(windowsText(path).filter(WindowsFile::isPath).orElseThrow(() -> notOfThisSystem(path))); }
      return elsewhere.apply(path(path).orElseThrow(() -> notOfThisSystem(path)));
    }
    catch (IOException e){ throw nonDetErr("The file with path "+toS(path)+"\ncannot be "+done+": "+e.getClass().getSimpleName()+"."); }
  }
  private static Error notOfThisSystem(Object path){ return detErr("The path "+toS(path)+"\nis not a path of the system running this program."); }
  static Object bytes(byte[] bs){
    var res= new ArrayList<Object>(bs.length);
    for (var b : bs){ res.add(Byte$o$0Instance.instance(b)); }
    return List$o$1Instance.wrap(res);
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
    return bs[0] != '/' ? Optional.empty() : Optional.of(Path.of(URI.create("file:///"+HexFormat.of().withPrefix("%").formatHex(bs, 1, bs.length))));
  }
}
