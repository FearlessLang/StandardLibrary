package _base;

import static java.lang.foreign.ValueLayout.ADDRESS;
import static java.lang.foreign.ValueLayout.JAVA_BYTE;
import static java.lang.foreign.ValueLayout.JAVA_INT;
import static java.nio.charset.StandardCharsets.ISO_8859_1;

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
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.IntStream;

/// statx also tells which metadata the disk of a path does not have.
@SuppressWarnings("restricted")
final class LinuxInfo{
  private static final Linker linker= Linker.nativeLinker();
  private static final MethodHandle statx= linker.downcallHandle(linker.defaultLookup().findOrThrow("statx"), FunctionDescriptor.of(JAVA_INT, JAVA_INT, ADDRESS, JAVA_INT, JAVA_INT, ADDRESS));
  private static final int noFollowNoMount= 0x900;
  private static final int creationTime= 0x800;
  private static final int mount= 0x1000;
  private static final int basic= 0x7FF;
  private static final Path disks= Path.of("/dev/disk/by-uuid");
  private static final Map<Integer,String> kinds= Map.of(1, "pipe", 2, "characterDevice", 4, "folder", 6, "blockDevice", 8, "file", 10, "link", 12, "socket");
  private static final Map<Integer,String> attributes= Map.of(2, "COMPRESSED", 4, "IMMUTABLE", 5, "APPEND", 6, "NODUMP", 11, "ENCRYPTED", 12, "AUTOMOUNT", 13, "MOUNT_ROOT", 20, "VERITY", 21, "DAX", 22, "WRITE_ATOMIC");
  static Map<String,Object> of(Path path) throws IOException{
    var res= new TreeMap<String,Object>();
    var names= Files.readAttributes(path, PosixFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
    res.put("owner", _FsPathText$1ag$0.tagged(names.owner().getName()));
    res.put("group", _FsPathText$1ag$0.tagged(names.group().getName()));
    var b= stat(path);
    var has= b.getInt(0);
    var mode= b.getShort(28) & 0xFFFF;
    var kind= kinds.get(mode >>> 12);
    res.put("kind", kind);
    res.put("permissions", "%04o".formatted(mode & 07777));
    res.put("ownerId", Integer.toUnsignedString(b.getInt(20)));
    res.put("groupId", Integer.toUnsignedString(b.getInt(24)));
    res.put("device", Integer.toUnsignedString(b.getInt(136))+":"+Integer.toUnsignedString(b.getInt(140)));
    res.put("fileId", Long.toUnsignedString(b.getLong(32)));
    res.put("lastAccessTime", time(b, 64));
    if ((has & creationTime) != 0){ res.put("creationTime", time(b, 80)); }
    res.put("changeTime", time(b, 96));
    res.put("lastModifiedTime", time(b, 112));
    var set= b.getLong(8);
    if (set != 0){ res.put("attributes", IntStream.range(0, 64).filter(i -> (set >>> i & 1) != 0).mapToObj(i -> attributes.getOrDefault(i, "%016X".formatted(1L << i))).toList()); }
    if (!kind.equals("folder")){ res.put("hardLinks", Integer.toUnsignedString(b.getInt(16))); }
    if (kind.equals("file")){ res.put("size", ""+b.getLong(40)); res.put("allocatedSize", ""+512*b.getLong(48)); }
    if (kind.equals("link")){ res.put("target", _NonPortable.str(_NonPortable.target(path))); }
    if ((has & mount) != 0){ volume(b.getLong(144)).ifPresent(v -> res.put("volume", v)); }
    return res;
  }
  private static String time(ByteBuffer b, int at){ return _NonPortable.time(b.getLong(at), b.getInt(at+8)); }
  private static Optional<String> volume(long mountId) throws IOException{
    if (!Files.isDirectory(disks)){ return Optional.empty(); }
    var line= Files.readAllLines(Path.of("/proc/self/mountinfo"), ISO_8859_1).stream().filter(l -> l.startsWith(mountId+" ")).findFirst();
    var source= line.map(l -> Path.of(l.split(" - ")[1].split(" ")[1])).filter(p -> p.isAbsolute() && Files.exists(p));
    if (source.isEmpty()){ return Optional.empty(); }
    try (var all= Files.list(disks)){
      for (var p : all.toList()){ if (Files.isSameFile(p, source.get())){ return Optional.of(p.getFileName().toString()); } }
      return Optional.empty();
    }
  }
  private static ByteBuffer stat(Path path) throws IOException{
    try (var arena= Arena.ofConfined()){
      var name= _NonPortable.units(path);
      var res= arena.allocate(256, 8);
      var error= (int)statx.invokeExact(-100, arena.allocateFrom(JAVA_BYTE, Arrays.copyOf(name, name.length+1)), noFollowNoMount, basic|creationTime|mount, res);
      if (error != 0){ throw new FileSystemException(path.toString()); }
      return ByteBuffer.wrap(res.toArray(JAVA_BYTE)).order(ByteOrder.nativeOrder());
    }
    catch (IOException|RuntimeException|Error e){ throw e; }
    catch (Throwable t){ throw new Error(t); }
  }
}
