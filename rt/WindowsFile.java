package _base;

import static java.lang.foreign.MemorySegment.NULL;
import static java.lang.foreign.ValueLayout.ADDRESS;
import static java.lang.foreign.ValueLayout.JAVA_BYTE;
import static java.lang.foreign.ValueLayout.JAVA_CHAR;
import static java.lang.foreign.ValueLayout.JAVA_INT;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemoryLayout;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.VarHandle;
import java.nio.file.AccessDeniedException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.FileSystemException;
import java.nio.file.NoSuchFileException;
import java.nio.file.NotDirectoryException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/// At the path "a." Java opens the file "a", and Java refuses the path "a ".
/// Windows takes each name of a path as it is when that path starts with "\\?\".
@SuppressWarnings("restricted")
final class WindowsFile{
  interface Use<T>{ T apply(Arena arena, MemorySegment state, MemorySegment file) throws Throwable; }
  private interface Change{ int apply(Arena arena, MemorySegment state) throws Throwable; }
  private static final Linker linker= Linker.nativeLinker();
  private static final SymbolLookup kernel32= SymbolLookup.libraryLookup("kernel32.dll", Arena.global());
  private static final VarHandle lastError= Linker.Option.captureStateLayout().varHandle(MemoryLayout.PathElement.groupElement("GetLastError"));
  private static final MethodHandle open= call("CreateFileW", ADDRESS, ADDRESS, JAVA_INT, JAVA_INT, ADDRESS, JAVA_INT, JAVA_INT, ADDRESS);
  private static final MethodHandle read= call("ReadFile", JAVA_INT, ADDRESS, ADDRESS, JAVA_INT, ADDRESS, ADDRESS);
  private static final MethodHandle write= call("WriteFile", JAVA_INT, ADDRESS, ADDRESS, JAVA_INT, ADDRESS, ADDRESS);
  private static final MethodHandle setEnd= call("SetEndOfFile", JAVA_INT, ADDRESS);
  private static final MethodHandle makeFolder= call("CreateDirectoryW", JAVA_INT, ADDRESS, ADDRESS);
  private static final MethodHandle move= call("MoveFileExW", JAVA_INT, ADDRESS, ADDRESS, JAVA_INT);
  private static final MethodHandle finalPath= call("GetFinalPathNameByHandleW", JAVA_INT, ADDRESS, ADDRESS, JAVA_INT, JAVA_INT);
  private static final MethodHandle close= call("CloseHandle", JAVA_INT, ADDRESS);
  private static final MethodHandle findFirst= call("FindFirstFileW", ADDRESS, ADDRESS, ADDRESS);
  private static final MethodHandle findNext= call("FindNextFileW", JAVA_INT, ADDRESS, ADDRESS);
  private static final MethodHandle findClose= call("FindClose", JAVA_INT, ADDRESS);
  static MethodHandle call(String name, MemoryLayout res, MemoryLayout... args){
    return linker.downcallHandle(kernel32.findOrThrow(name), FunctionDescriptor.of(res, args), Linker.Option.captureCallState("GetLastError"));
  }
  static boolean isPath(String path){ return !path.startsWith("\\\\.\\") && path.chars().skip(2).noneMatch(c -> c < ' ' || "<>:\"|?*".indexOf(c) >= 0); }
  static byte[] read(String path) throws IOException{
    return use(path, 0x80000000, 3, 0, (arena, state, file) -> {
      var res= new ByteArrayOutputStream();
      var part= arena.allocate(1<<16);
      var size= arena.allocate(JAVA_INT);
      do{
        check(path, state, (int)read.invokeExact(state, file, part, 1<<16, size, NULL));
        res.write(part.asSlice(0, size.get(JAVA_INT, 0)).toArray(JAVA_BYTE));
      } while (size.get(JAVA_INT, 0) != 0);
      return res.toByteArray();
    });
  }
  static byte[] write(String path, byte[] content) throws IOException{
    return use(path, 0x40000000, 4, 0, (arena, state, file) -> {
      check(path, state, (int)setEnd.invokeExact(state, file));
      check(path, state, (int)write.invokeExact(state, file, arena.allocateFrom(JAVA_BYTE, content), content.length, arena.allocate(JAVA_INT), NULL));
      return content;
    });
  }
  static String makeFolder(String path) throws IOException{ return change(path, (arena, state) -> (int)makeFolder.invokeExact(state, wide(arena, exact(path)), NULL)); }
  /// Makes every missing folder that holds path.
  static void makeFolders(String path) throws IOException{
    for (var i= path.indexOf('\\', root(path).length()+1); i >= 0; i = path.indexOf('\\', i+1)){
      try{ makeFolder(path.substring(0, i)); }
      catch (FileAlreadyExistsException _){}
    }
  }
  static String move(String from, String to) throws IOException{
    use(from, 0, 3, 0x02200000, (_, _, _) -> from);
    if (listed(to)){ throw new FileAlreadyExistsException(to); }
    try{ return moved(from, to); }
    catch (NoSuchFileException _){
      makeFolders(to);
      return moved(from, to);
    }
  }
  /// Windows moves a file to its own path, and to another name of that file, with no error.
  private static boolean listed(String path) throws IOException{
    var res= new ArrayList<String>();
    try{ find(path, path, entry -> res.add(name(entry))); }
    catch (NoSuchFileException _){}
    return res.contains(path.substring(path.lastIndexOf('\\')+1));
  }
  private static String moved(String from, String to) throws IOException{ return change(to, (arena, state) -> (int)move.invokeExact(state, wide(arena, exact(from)), wide(arena, exact(to)), 0)); }
  static String real(String path) throws IOException{
    return use(path, 0, 3, 0x02000000, (arena, state, file) -> {
      var to= arena.allocate(JAVA_CHAR, 32768);
      var length= (int)finalPath.invokeExact(state, file, to, 32768, 0);
      check(path, state, length);
      return shown(new String(to.asSlice(0, 2L*length).toArray(JAVA_CHAR)));
    });
  }
  /// Windows gives these paths after "\??\" or "\\?\".
  static String shown(String path){
    var res= path.substring(4);
    if (res.startsWith("UNC\\")){ return "\\\\"+res.substring(4); }
    return res.startsWith(":", 1) ? res : "\\\\?\\"+res;
  }
  private static String change(String path, Change change) throws IOException{
    try (var arena= Arena.ofConfined()){
      var state= arena.allocate(Linker.Option.captureStateLayout());
      check(path, state, change.apply(arena, state));
      return path;
    }
    catch (IOException|RuntimeException|Error e){ throw e; }
    catch (Throwable t){ throw new Error(t); }
  }
  static List<String> list(String folder) throws IOException{
    var start= folder.replaceAll("[\\\\/]+$", "")+"\\";
    var res= new ArrayList<String>();
    find(folder, start+"*", entry -> res.add(start+name(entry)));
    res.removeAll(List.of(start+".", start+".."));
    return res;
  }
  private static String name(MemorySegment entry){ return new String(entry.asSlice(44, 520).toArray(JAVA_CHAR)).split("\0", 2)[0]; }
  static void find(String path, String pattern, Consumer<MemorySegment> each) throws IOException{
    try (var arena= Arena.ofConfined()){
      var state= arena.allocate(Linker.Option.captureStateLayout());
      var entry= arena.allocate(592, 4);
      var found= (MemorySegment)findFirst.invokeExact(state, wide(arena, exact(pattern)), entry);
      if (found.address() == -1L && error(state) == 2){ return; }
      check(path, state, found.address() == -1L ? 0 : 1);
      try{
        do{ each.accept(entry); } while ((int)findNext.invokeExact(state, found, entry) != 0);
        check(path, state, error(state) == 18 ? 1 : 0);
      }
      finally{ var _= (int)findClose.invokeExact(state, found); }
    }
    catch (IOException|RuntimeException|Error e){ throw e; }
    catch (Throwable t){ throw new Error(t); }
  }
  static <T> T use(String path, int access, int creation, int flags, Use<T> use) throws IOException{
    try (var arena= Arena.ofConfined()){
      var state= arena.allocate(Linker.Option.captureStateLayout());
      var file= (MemorySegment)open.invokeExact(state, wide(arena, exact(path)), access, 7, NULL, creation, flags, NULL);
      check(path, state, file.address() == -1L ? 0 : 1);
      try{ return use.apply(arena, state, file); }
      finally{ var _= (int)close.invokeExact(state, file); }
    }
    catch (IOException|RuntimeException|Error e){ throw e; }
    catch (Throwable t){ throw new Error(t); }
  }
  private static MemorySegment wide(Arena arena, String s){ return arena.allocateFrom(JAVA_CHAR, (s+"\0").toCharArray()); }
  private static int error(MemorySegment state){ return (int)lastError.get(state, 0L); }
  static void check(String path, MemorySegment state, int ok) throws IOException{
    if (ok != 0){ return; }
    var code= error(state);
    if (code == 2 || code == 3){ throw new NoSuchFileException(path); }
    if (code == 5){ throw new AccessDeniedException(path); }
    if (code == 183){ throw new FileAlreadyExistsException(path); }
    if (code == 267){ throw new NotDirectoryException(path); }
    throw new FileSystemException(path, null, "Windows error "+code);
  }
  /// After "\\?\" also "." and ".." are plain names, and "C:" with no "\" is the whole disk.
  private static String exact(String path){
    var res= clean(path);
    return res.startsWith("\\\\") ? "\\\\?\\UNC"+res.substring(1) : "\\\\?\\"+res;
  }
  static String clean(String path){
    var unc= path.startsWith("\\\\");
    var names= new ArrayList<String>();
    for (var n : path.split("[\\\\/]+")){
      if (n.equals(".")){ continue; }
      if (!n.equals("..")){ names.add(n); continue; }
      if (names.size() > (unc ? 3 : 1)){ names.removeLast(); }
    }
    return (unc ? "\\" : "")+String.join("\\", names)+(names.size() == (unc ? 3 : 1) ? "\\" : "");
  }
  static String root(String path){ return path.replaceFirst("(?s)^(\\\\\\\\[^\\\\]+\\\\[^\\\\]+|..).*$", "$1"); }
}
