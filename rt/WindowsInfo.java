package _base;

import static java.lang.foreign.MemorySegment.NULL;
import static java.lang.foreign.ValueLayout.ADDRESS;
import static java.lang.foreign.ValueLayout.JAVA_CHAR;
import static java.lang.foreign.ValueLayout.JAVA_INT;
import static java.lang.foreign.ValueLayout.JAVA_LONG;
import static java.lang.foreign.ValueLayout.JAVA_LONG_UNALIGNED;

import java.io.IOException;
import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.lang.invoke.MethodHandle;
import java.nio.file.FileSystemException;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.IntStream;

@SuppressWarnings("restricted")
final class WindowsInfo{
  private static final int openFolder= 0x02000000;
  private static final int openLink= 0x00200000;
  private static final int symbolicLink= 0xA000000C;
  private static final int junction= 0xA0000003;
  private static final MethodHandle getInfo= WindowsFile.call("GetFileInformationByHandleEx", JAVA_INT, ADDRESS, JAVA_INT, ADDRESS, JAVA_INT);
  private static final MethodHandle control= WindowsFile.call("DeviceIoControl", JAVA_INT, ADDRESS, JAVA_INT, ADDRESS, JAVA_INT, ADDRESS, JAVA_INT, ADDRESS, ADDRESS);
  private static final MethodHandle finalPath= WindowsFile.call("GetFinalPathNameByHandleW", JAVA_INT, ADDRESS, ADDRESS, JAVA_INT, JAVA_INT);
  private static final DateTimeFormatter utc= DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ss.SSSSSSSSS'Z'", Locale.ROOT).withZone(ZoneOffset.UTC);
  private static final List<String> attributeNames= List.of(
    "READONLY", "HIDDEN", "SYSTEM", "00000008", "DIRECTORY", "ARCHIVE", "DEVICE", "NORMAL",
    "TEMPORARY", "SPARSE_FILE", "REPARSE_POINT", "COMPRESSED", "OFFLINE", "NOT_CONTENT_INDEXED", "ENCRYPTED", "INTEGRITY_STREAM",
    "VIRTUAL", "NO_SCRUB_DATA", "RECALL_ON_OPEN", "PINNED", "UNPINNED", "00200000", "RECALL_ON_DATA_ACCESS", "00800000",
    "01000000", "02000000", "04000000", "08000000", "10000000", "STRICTLY_SEQUENTIAL", "40000000", "80000000");
  private final TreeMap<String,Object> res= new TreeMap<>();
  static Map<String,Object> of(String path) throws IOException{
    var info= new WindowsInfo();
    try{ return WindowsFile.use(path, 0x80, 3, openFolder|openLink, (arena, state, file) -> info.opened(path, arena, state, file)); }
    catch (FileSystemException e){
      if (!"Windows error 32".equals(e.getReason())){ throw e; }
      WindowsFile.find(path, path, info::locked);
      return info.res;
    }
  }
  private Map<String,Object> opened(String path, Arena arena, MemorySegment state, MemorySegment file) throws Throwable{
    var basic= arena.allocate(40, 8);
    WindowsFile.check(path, state, get(state, file, 0, basic));
    var standard= arena.allocate(24, 8);
    WindowsFile.check(path, state, get(state, file, 1, standard));
    var attributes= basic.get(JAVA_INT, 32);
    var tag= arena.allocate(8, 4);
    if ((attributes & 0x400) != 0){ WindowsFile.check(path, state, get(state, file, 9, tag)); }
    shared(attributes, tag.get(JAVA_INT, 4), standard.get(JAVA_LONG, 8), basic.get(JAVA_LONG, 0), basic.get(JAVA_LONG, 8), basic.get(JAVA_LONG, 16));
    time("changeTime", basic.get(JAVA_LONG, 24));
    res.put("hardLinks", Integer.toUnsignedString(standard.get(JAVA_INT, 16)));
    if (is("file")){ res.put("allocatedSize", ""+standard.get(JAVA_LONG, 0)); }
    var id= arena.allocate(24, 8);
    if (get(state, file, 18, id) != 0){
      res.put("volume", "%016X".formatted(id.get(JAVA_LONG, 0)));
      res.put("fileId", "%016X%016X".formatted(id.get(JAVA_LONG, 16), id.get(JAVA_LONG, 8)));
    }
    var sensitive= arena.allocate(4, 4);
    if (is("folder") && get(state, file, 23, sensitive) != 0){ res.put("caseSensitive", ""+((sensitive.get(JAVA_INT, 0) & 1) != 0)); }
    if (tag.get(JAVA_INT, 4) == symbolicLink || tag.get(JAVA_INT, 4) == junction){ res.put("target", _NonPortable.str(target(path, arena, state, file))); }
    return res;
  }
  private void locked(MemorySegment entry){
    var size= (entry.get(JAVA_INT, 28) & 0xFFFFFFFFL) << 32 | entry.get(JAVA_INT, 32) & 0xFFFFFFFFL;
    shared(entry.get(JAVA_INT, 0), 0, size, entry.get(JAVA_LONG_UNALIGNED, 4), entry.get(JAVA_LONG_UNALIGNED, 12), entry.get(JAVA_LONG_UNALIGNED, 20));
  }
  private void shared(int attributes, int tag, long size, long creation, long lastAccess, long lastModified){
    var folder= (attributes & 0x10) != 0;
    res.put("kind", (tag & 0x20000000) != 0 ? "link" : tag == 0x80000023 ? "socket" : folder ? "folder" : "file");
    res.put("attributes", IntStream.range(0, 32).filter(i -> (attributes >>> i & 1) != 0).mapToObj(attributeNames::get).toList());
    if (tag != 0){ res.put("reparseTag", "%08X".formatted(tag)); }
    if (is("file")){ res.put("size", ""+size); }
    time("creationTime", creation);
    time("lastAccessTime", lastAccess);
    time("lastModifiedTime", lastModified);
  }
  private boolean is(String kind){ return res.get("kind").equals(kind); }
  private void time(String key, long units){
    if (units != 0){ res.put(key, utc.format(Instant.ofEpochSecond(units/10_000_000-11_644_473_600L, units%10_000_000*100))); }
  }
  private static int get(MemorySegment state, MemorySegment file, int what, MemorySegment to) throws Throwable{
    return (int)getInfo.invokeExact(state, file, what, to, (int)to.byteSize());
  }
  /// The target of a link can start from the folder of that link: the real folder, when the path of the link goes through other links.
  private static String target(String path, Arena arena, MemorySegment state, MemorySegment file) throws Throwable{
    var data= arena.allocate(16384, 4);
    WindowsFile.check(path, state, (int)control.invokeExact(state, file, 0x000900A8, NULL, 0, data, 16384, arena.allocate(JAVA_INT), NULL));
    var symbolic= data.get(JAVA_INT, 0) == symbolicLink;
    var text= text(data.asSlice((symbolic ? 20 : 16)+data.get(JAVA_CHAR, 8), data.get(JAVA_CHAR, 10)));
    if (!symbolic || data.get(JAVA_INT, 16) == 0){ return shown(text); }
    var name= WindowsFile.use(path+"\\..", 0, 3, openFolder, (_, _, folder) -> {
      var to= arena.allocate(JAVA_CHAR, 32768);
      var length= (int)finalPath.invokeExact(state, folder, to, 32768, 0);
      WindowsFile.check(path, state, length);
      return to.asSlice(0, 2L*length);
    });
    var folder= shown(text(name));
    return WindowsFile.clean(text.startsWith("\\") ? WindowsFile.root(folder)+text : folder+"\\"+text);
  }
  private static String text(MemorySegment units){ return new String(units.toArray(JAVA_CHAR)); }
  /// Windows gives these paths after "\??\" or "\\?\".
  private static String shown(String path){
    var res= path.substring(4);
    if (res.startsWith("UNC\\")){ return "\\\\"+res.substring(4); }
    return res.startsWith(":", 1) ? res : "\\\\?\\"+res;
  }
}
