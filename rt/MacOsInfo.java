package _base;

import static java.lang.foreign.ValueLayout.ADDRESS;
import static java.lang.foreign.ValueLayout.JAVA_BYTE;
import static java.lang.foreign.ValueLayout.JAVA_INT;
import static java.lang.foreign.ValueLayout.JAVA_LONG;

import java.io.IOException;
import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.invoke.MethodHandle;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFileAttributes;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.IntStream;

/// getattrlist also tells which metadata the disk of a path does not have.
@SuppressWarnings("restricted")
final class MacOsInfo{
  private static final Linker linker= Linker.nativeLinker();
  private static final MethodHandle getAttributes= linker.downcallHandle(linker.defaultLookup().findOrThrow("getattrlist"), FunctionDescriptor.of(JAVA_INT, ADDRESS, ADDRESS, ADDRESS, JAVA_LONG, JAVA_INT));
  private static final int returned= 0x80000000;
  private static final int creationTime= 0x200;
  private static final int addedTime= 0x10000000;
  private static final int common= returned|addedTime|creationTime|0x02079C02;
  private static final int file= 0x205;
  private static final int uuid= 0x40000;
  private static final int volume= 0x80020000|uuid;
  private static final Map<Integer,String> kinds= Map.of(1, "pipe", 2, "characterDevice", 4, "folder", 6, "blockDevice", 8, "file", 10, "link", 12, "socket");
  private static final List<String> flagNames= List.of(
    "UF_NODUMP", "UF_IMMUTABLE", "UF_APPEND", "UF_OPAQUE", "00000010", "UF_COMPRESSED", "UF_TRACKED", "UF_DATAVAULT",
    "00000100", "00000200", "00000400", "00000800", "00001000", "00002000", "00004000", "UF_HIDDEN",
    "SF_ARCHIVED", "SF_IMMUTABLE", "SF_APPEND", "SF_RESTRICTED", "SF_NOUNLINK", "00200000", "00400000", "SF_FIRMLINK",
    "01000000", "02000000", "04000000", "08000000", "10000000", "20000000", "SF_DATALESS", "80000000");
  private final TreeMap<String,Object> res= new TreeMap<>();
  static Map<String,Object> of(Path path) throws IOException{
    var info= new MacOsInfo();
    var names= Files.readAttributes(path, PosixFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
    info.res.put("owner", names.owner().getName());
    info.res.put("group", names.group().getName());
    info.itself(attributes(path, common, 0, file));
    info.volume(attributes(path, returned, volume, 0));
    if (info.is("link")){ info.res.put("target", _NonPortable.str(target(path))); }
    return info.res;
  }
  private void itself(ByteBuffer b){
    var has= b.getInt(4);
    res.put("device", Integer.toUnsignedString(b.getInt()));
    time((has & creationTime) != 0, "creationTime", b);
    time(true, "lastModifiedTime", b);
    time(true, "changeTime", b);
    time(true, "lastAccessTime", b);
    res.put("ownerId", Integer.toUnsignedString(b.getInt()));
    res.put("groupId", Integer.toUnsignedString(b.getInt()));
    var mode= b.getInt();
    res.put("kind", kinds.get(mode >>> 12));
    res.put("permissions", "%04o".formatted(mode & 07777));
    var flags= b.getInt();
    if (flags != 0){ res.put("flags", IntStream.range(0, 32).filter(i -> (flags >>> i & 1) != 0).mapToObj(flagNames::get).toList()); }
    res.put("fileId", Long.toUnsignedString(b.getLong()));
    time((has & addedTime) != 0, "addedTime", b);
    if (is("folder")){ return; }
    res.put("hardLinks", Integer.toUnsignedString(b.getInt()));
    var allocated= b.getLong();
    if (is("file")){ res.put("allocatedSize", ""+allocated); res.put("size", ""+b.getLong()); }
  }
  private void volume(ByteBuffer b){
    if (is("folder")){ res.put("caseSensitive", ""+((b.getInt(24) & 0x100) != 0)); }
    if ((b.getInt(8) & uuid) == 0){ return; }
    b.order(ByteOrder.BIG_ENDIAN);
    res.put("volume", new UUID(b.getLong(56), b.getLong(64)).toString().toUpperCase());
  }
  private boolean is(String kind){ return kind.equals(res.get("kind")); }
  private void time(boolean has, String key, ByteBuffer b){
    var time= _NonPortable.time(b.getLong(), b.getLong());
    if (has){ res.put(key, time); }
  }
  private static ByteBuffer attributes(Path path, int common, int volume, int file) throws IOException{
    try (var arena= Arena.ofConfined()){
      var name= _NonPortable.units(path);
      var res= arena.allocate(256, 8);
      var error= (int)getAttributes.invokeExact(arena.allocateFrom(JAVA_BYTE, Arrays.copyOf(name, name.length+1)), arena.allocateFrom(JAVA_INT, 5, common, volume, 0, file, 0), res, res.byteSize(), 1|8);
      if (error != 0){ throw new FileSystemException(path.toString()); }
      return ByteBuffer.wrap(res.toArray(JAVA_BYTE)).order(ByteOrder.nativeOrder()).position(24);
    }
    catch (IOException|RuntimeException|Error e){ throw e; }
    catch (Throwable t){ throw new Error(t); }
  }
  /// The target of a link can start from the folder of that link: the real folder, when the path of the link goes through other links.
  /// After a name, ".." is not removed: that name can be a link to another folder.
  private static Path target(Path link) throws IOException{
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
}
