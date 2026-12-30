package _base;

import static _base.Util.*;
import static java.nio.charset.StandardCharsets.ISO_8859_1;
import static java.nio.charset.StandardCharsets.UTF_8;
import static java.nio.file.LinkOption.NOFOLLOW_LINKS;
import static java.nio.file.StandardCopyOption.ATOMIC_MOVE;
import static java.nio.file.StandardOpenOption.CREATE;
import static java.nio.file.StandardOpenOption.CREATE_NEW;
import static java.nio.file.StandardOpenOption.READ;
import static java.nio.file.StandardOpenOption.WRITE;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.charset.Charset;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipException;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

final class DataFiles{
  static final Map<String,Path> mounts= linked("fearlessData.");
  static final Map<String,Path> locks= linked("fearlessDataLock.");
  private static final Map<Path,FileChannel> channels= new ConcurrentHashMap<>();
  private static final Object gate= new Object();
  private static Map<Path,Boolean> current= null;
  private static final InheritableThreadLocal<Map<Path,Boolean>> mine= new InheritableThreadLocal<>();
  private static final List<Waits.Stuck> booked= new ArrayList<>();
  private static final ArrayList<FileLock> taken= new ArrayList<>();
  private static final ArrayList<FileLock> kept= new ArrayList<>();
  private static final Pattern tmpName= Pattern.compile("\\.[0-9a-f-]{36}\\.tmp");
  private static final Set<String> reserved= Set.of("con", "prn", "aux", "nul", "com1", "com2", "com3", "com4", "com5", "com6", "com7", "com8", "com9", "lpt1", "lpt2", "lpt3", "lpt4", "lpt5", "lpt6", "lpt7", "lpt8", "lpt9");
  private static final Set<String> multiDot= Set.of("tar.gz", "tar.bz2", "tar.xz", "tar.zst", "tar.lz", "tar.lz4", "d.ts", "d.ts.map", "js.map", "css.map", "min.js", "min.css");
  sealed interface Node{}
  record Dir(Path path) implements Node{}
  record ZipDir(Path zip, List<String> steps, String prefix, LinkedHashMap<String,Item> items) implements Node{}
  record Resource(Path path, List<String> steps, String entry) implements Node{}
  /// A file of zip, at head, with its content bytes.
  record Item(byte[] zip, ZipList.Head head, byte[] bytes){}
  record Root(String name, Path path, Path lock){}
  interface Op{ Object apply(Root root, List<String> path) throws IOException; }
  interface Locked<T>{ T run() throws IOException; }
  private static Map<String,Path> linked(String prefix){
    var res= new TreeMap<String,Path>();
    for (var k : System.getProperties().stringPropertyNames()){
      if (k.startsWith(prefix)){ res.put(k.substring(prefix.length()), pathProperty(k)); }
    }
    return Collections.unmodifiableMap(res);
  }
  static Root root(String kind, Object data){
    var name= AssetBytesRead.str(((Named$1c$0)data).read$name$0());
    var res= mounts.get(name);
    if (res == null){ throw nonDetErr("No "+kind+" is mounted on \""+name+"\"."); }
    return new Root(name, res, Objects.requireNonNull(locks.get(name)));
  }
  static Object paths(Root root, Object path){ return act(root, path, false, (r, p) -> list(r.name(), r.path(), p)); }
  static Object read(Root root, Object path){ return act(root, path, false, DataFiles::open); }
  static Object writeBytes(Root root, Object path, byte[] bytes){ return act(root, path, true, (r, p) -> write(r.name(), r.path(), p, bytes)); }
  static Object writeText(Root root, Object path, Object content, Charset cs){
    var cps= ((UStr$s$0Instance)content).val();
    return writeBytes(root, path, new String(cps, 0, cps.length).getBytes(cs));
  }
  static Object writeLossy(Root root, Object path, Object content, Object recover, int max){
    var out= new ByteArrayOutputStream();
    var cps= ((UStr$s$0Instance)content).val();
    for (var i= 0; i < cps.length; i += 1){
      if (cps[i] <= max){ out.write(cps[i]); continue; }
      out.writeBytes(Byte$o$0Instance.unwrapAll(((UnencodableRecover$8fgg$0)recover).mut$$hash$2(Nat$c$0Instance.instance(cps[i]), Nat$c$0Instance.instance(i))));
    }
    return writeBytes(root, path, out.toByteArray());
  }
  static Object delete(Root root, Object path){ return act(root, path, true, (r, p) -> delete(r.name(), r.path(), p)); }
  private static byte[] bytes(Root root, List<String> path) throws IOException{
    reachable(root);
    if (!(resolve(root.path(), path).orElse(null) instanceof Resource f)){ throw new NoSuchFileException(root.name()+"/"+String.join("/", path)); }
    if (f.entry().isEmpty()){ return Files.readAllBytes(f.path()); }
    return item(items(Files.readAllBytes(f.path()), f.steps(), UTF_8), f.entry()).bytes();
  }
  static void reachable(Root root){
    if (!Files.isDirectory(root.path())){ throw nonDetErr("The root folder of the data project mounted on \""+root.name()+"\" cannot be reached."); }
  }
  static Error lost(String msg, IOException e){ return e instanceof NoSuchFileException ? detErr(msg) : nonDetErr(msg); }
  private static Object act(Root root, Object path, boolean write, Op op){
    var p= List$o$1Instance.asJava(path).stream().map(AssetBytesRead::str).toList();
    reachable(root);
    try{ return held(root, write, () -> op.apply(root, p)); }
    catch (IOException e){ throw failed(root.name(), p, write, e); }
    catch (UncheckedIOException e){ throw failed(root.name(), p, write, e.getCause()); }
  }
  private interface Attempt<T>{ Optional<T> run(Waits.Wait w) throws IOException; }
  private static boolean inside(){ return current != null && mine.get() == current; }
  private static <T> Optional<T> until(BooleanSupplier passed, Map<Path,Boolean> want, Attempt<T> a) throws IOException{
    try (var w= new Waits.Wait("locks", Waits.text(want))){
      for (var res= a.run(w);; res = a.run(w)){
        if (res.isPresent() || passed.getAsBoolean()){ return res; }
        if (w.others){ w.show(); }
        else{ w.hide(); }
        Waits.pause();
      }
    }
  }
  private static <T> T held(Root root, boolean edit, Locked<T> body) throws IOException{
    var want= Map.of(root.lock(), edit);
    return until(() -> false, want, w -> {
      synchronized (gate){
        if (inside()){ return Optional.of(covered(root, edit, body)); }
        if (!take(want, w)){ return Optional.empty(); }
        try{ return Optional.of(body.run()); }
        finally{ release(taken); }
      }
    }).orElseThrow();
  }
  private static boolean take(Map<Path,Boolean> want, Waits.Wait w) throws IOException{
    w.others = current == null || want.keySet().stream().noneMatch(current::containsKey);
    if (!w.others){ return false; }
    var ok= false;
    try{
      release(taken);
      for (var e : want.entrySet()){
        var l= channels.computeIfAbsent(e.getKey(), DataFiles::channel).tryLock(0, Long.MAX_VALUE, !e.getValue());
        if (l != null){ taken.add(l); }
        if (l == null || !Waits.free(e.getKey(), e.getValue(), w.id)){ return false; }
      }
      for (var m : mounts.entrySet()){ if (want.containsKey(locks.get(m.getKey())) && want.get(locks.get(m.getKey()))){ dropTmps(m.getKey(), m.getValue()); } }
      w.hide();
      ok = true;
      return true;
    }
    finally{ if (!ok){ release(taken); } }
  }
  private static void release(ArrayList<FileLock> ls) throws IOException{
    while (!ls.isEmpty()){
      ls.getLast().release();
      ls.removeLast();
    }
  }
  private static <T> T covered(Root root, boolean edit, Locked<T> body) throws IOException{
    var locked= current.get(root.lock());
    if (locked == null){ throw detErr("The data project mounted on \""+root.name()+"\" is used in the lambda of a .locked that holds no lock of it: it is not in the reads or in the edits."); }
    if (edit && !locked){ throw detErr("The data project mounted on \""+root.name()+"\" is changed in the lambda of a .locked that holds only a read lock of it: it is in the reads, not in the edits."); }
    return body.run();
  }
  static void notInLambda(String msg){
    synchronized (gate){ if (inside()){ throw detErr(msg); } }
  }
  static void inLambda(String msg){
    synchronized (gate){ if (!inside()){ throw detErr(msg); } }
  }
  static Optional<Object> locked(BooleanSupplier passed, Object processes, Object reads, Object edits, Function<Object,Object> f){
    notInLambda(".locked is called in the lambda of another .locked.");
    var want= new TreeMap<Path,Boolean>();
    List$o$1Instance.asJava(reads).forEach(d -> want.put(reached("data project", d), false));
    List$o$1Instance.asJava(edits).forEach(d -> want.put(reached("dataEdit project", d), true));
    var infos= _RunningMain$2dk$0.infos(passed, List$o$1Instance.asJava(processes));
    if (infos.isEmpty()){ return Optional.empty(); }
    try{
      if (until(passed, want, w -> hold(want, w)).isEmpty()){
        Waits.gaveUp("locks", Waits.text(want));
        return Optional.empty();
      }
    }
    catch (IOException e){ throw nonDetErr("The locks of a .locked cannot be taken: "+e.getClass().getSimpleName()); }
    try{
      mine.set(want);
      Waits.started();
      return Optional.of(f.apply(infos.get()));
    }
    finally{
      mine.remove();
      synchronized (gate){
        try{ booked.stream().filter(b -> Waits.still(b.file(), b.id())).forEach(b -> Waits.reserve(want.firstKey().getParent(), b)); }
        finally{
          booked.clear();
          current = null;
          try{ release(kept); }
          catch (IOException e){ throw new UncheckedIOException(e); }
        }
      }
    }
  }
  private static Path reached(String kind, Object data){
    var res= root(kind, data);
    reachable(res);
    return res.lock();
  }
  private static Optional<Boolean> hold(Map<Path,Boolean> want, Waits.Wait w) throws IOException{
    synchronized (gate){
      if (current != null){ w.others = false; return Optional.empty(); }
      if (!take(want, w)){ return Optional.empty(); }
      kept.addAll(taken);
      taken.clear();
      current = want;
      return Optional.of(true);
    }
  }
  static boolean book(Waits.Stuck s){
    synchronized (gate){
      booked.removeIf(b -> !Waits.still(b.file(), b.id()));
      if (booked.stream().anyMatch(b -> b.id().equals(s.id()))){ return true; }
      var ok= !s.locks().isEmpty() && s.locks().entrySet().stream().allMatch(e -> lent(e.getKey(), e.getValue()));
      if (ok){ booked.add(s); }
      return ok;
    }
  }
  private static boolean lent(String lock, boolean edit){
    var held= current.entrySet().stream().filter(e -> e.getKey().getFileName().toString().equals(lock)).map(Map.Entry::getValue).findFirst();
    return held.isPresent() && (held.get() || !edit) && booked.stream().noneMatch(b -> b.locks().containsKey(lock) && (edit || b.locks().get(lock)));
  }
  private static FileChannel channel(Path lock){
    try{ return FileChannel.open(lock, CREATE, READ, WRITE); }
    catch (IOException e){ throw new UncheckedIOException(e); }
  }
  private static void dropTmps(String name, Path root) throws IOException{
    try (var s= Files.list(root)){
      for (var p : s.filter(p -> tmpName.matcher(p.getFileName().toString()).matches()).toList()){
        try{ deleteTree(p); }
        catch (IOException _){ throw nonDetErr("The data project mounted on \""+name+"\" is not valid.\nIts root folder holds \""+p.getFileName()+"\", which is left by a write or a delete that did not finish, and which cannot be deleted."); }
      }
    }
  }
  private static Path tmp(Path root){ return root.resolve("."+UUID.randomUUID()+".tmp"); }
  private static Error failed(String name, List<String> path, boolean write, IOException e){
    return lost("The "+at(name, path)+"\ncannot be "+(write ? "changed" : "read")+".", e);
  }
  private static String at(String name, List<String> path){ return "path "+name+"/"+String.join("/", path); }
  private static Error refused(String name, List<String> path, String why){ return detErr("The "+at(name, path)+"\n"+why); }
  private static Error invalid(String name, List<String> path, String why){ return detErr("The "+at(name, path)+"\nis not valid: "+why); }
  private static boolean atom(String s){ return s.length() <= 191 && s.matches("[a-z_][a-z0-9_]*") && !reserved.contains(s); }
  private static boolean fileName(String s){
    var dot= s.indexOf('.');
    if (dot < 0){ return false; }
    var ext= s.substring(dot+1);
    return atom(s.substring(0, dot)) && !ext.equals("zip") && (multiDot.contains(ext) || ext.matches("[a-z0-9]{1,16}"));
  }
  private static void folders(String name, List<String> path, List<String> folders){
    for (var s : folders){
      if (!atom(s)){ throw invalid(name, path, "\""+s+"\" is not a valid folder name. A folder name uses only lowercase letters, digits and underscores, starts with a letter or an underscore, has at most 191 characters, and is not \"con\", \"prn\", \"aux\", \"nul\", \"com1\" to \"com9\" or \"lpt1\" to \"lpt9\"."); }
    }
  }
  private static void resource(String name, List<String> path){
    if (path.isEmpty()){ throw refused(name, path, "names the root folder, not a file."); }
    folders(name, path, path.subList(0, path.size()-1));
    if (!fileName(path.getLast()) || path.size() == 1 && path.getLast().endsWith(".fearless")){ throw notFileName(name, path); }
  }
  private static Error notFileName(String name, List<String> path){
    return invalid(name, path, "\""+path.getLast()+"\" is not a valid file name.\n"
      +"A file name is a name, a dot and an extension.\n"
      +"The name uses only lowercase letters, digits and underscores, starts with a letter or an underscore, has at most 191 characters, and is not \"con\", \"prn\", \"aux\", \"nul\", \"com1\" to \"com9\" or \"lpt1\" to \"lpt9\".\n"
      +"The extension is 1 to 16 lowercase letters or digits, other than \"zip\" and, in the root folder, \"fearless\", or one of "+quoted(multiDot)+".");
  }
  private static String quoted(Set<String> names){ return String.join(", ", names.stream().sorted().map(n -> "\""+n+"\"").toList()); }
  private static void writable(String name, List<String> path){
    resource(name, path);
    if (String.join("/", path).length() > 200){ throw invalid(name, path, "a path is at most 200 characters long."); }
  }
  private static Object list(String name, Path root, List<String> path) throws IOException{
    folders(name, path, path);
    var at= resolve(root, path);
    if (at.isEmpty()){ throw refused(name, path, "names no resource."); }
    if (at.get() instanceof Resource){ throw refused(name, path, "names a file, not a folder."); }
    var names= names(at.get());
    if (path.isEmpty()){ names.removeIf(n -> n.endsWith(".fearless")); }
    names.stream().filter(n -> !atom(n) && !fileName(n)).findFirst().ifPresent(n -> { throw nonDetErr("The folder at the "+at(name, path)+"\nholds \""+n+"\", which is not a valid resource name: the data project changed while this program runs."); });
    return List$o$1Instance.wrap(names.stream().<Object>map(Str$c$0Instance::instance).toList());
  }
  private static Object open(Root r, List<String> path) throws IOException{
    var name= r.name();
    resource(name, path);
    var at= resolve(r.path(), path);
    if (!(at.orElse(null) instanceof Resource f)){ throw refused(name, path, at.isEmpty() ? "names no resource." : "names a folder, not a file."); }
    return new InputFile("Resource with path "+name+"/"+String.join("/", path), f.path(), f.entry().isEmpty() ? List.of() : Stream.concat(f.steps().stream(), Stream.of(f.entry())).toList(), () -> held(r, false, () -> bytes(r, path)));
  }
  private static Object write(String name, Path root, List<String> path, byte[] bytes) throws IOException{
    writable(name, path);
    var at= top(root);
    var i= 0;
    for (; i < path.size()-1; i += 1){
      var next= child(at, path.get(i));
      if (next.isEmpty()){ break; }
      if (next.get() instanceof Resource){ throw refused(name, path, "is not valid: \""+path.get(i)+"\" is a file, not a folder."); }
      at = next.get();
    }
    if (i == path.size()-1){ clash(name, path, at); }
    put(at, path.subList(i, path.size()), bytes, root);
    return Void$o$0.instance;
  }
  private static void clash(String name, List<String> path, Node at) throws IOException{
    if (child(at, path.getLast()).filter(n -> !(n instanceof Resource)).isPresent()){ throw refused(name, path, "names a folder, not a file."); }
  }
  private static void put(Node at, List<String> rest, byte[] bytes, Path root) throws IOException{
    switch (at){
      case Dir d -> {
        var tmp= tmp(root);
        var file= tmp;
        for (var s : rest.subList(1, rest.size())){ file = file.resolve(s); }
        Files.createDirectories(file.getParent());
        Files.write(file, bytes, CREATE_NEW);
        Files.move(tmp, d.path().resolve(rest.getFirst()), ATOMIC_MOVE);
      }
      case ZipDir z -> editZip(z.zip(), z.steps(), m -> m.put(z.prefix()+String.join("/", rest), newItem(z.prefix()+String.join("/", rest), bytes, UTF_8)), root);
      case Resource _ -> throw new AssertionError(at);
    }
  }
  private static Object delete(String name, Path root, List<String> path) throws IOException{
    if (path.isEmpty()){ throw refused(name, path, "names the root folder, which cannot be deleted."); }
    if (atom(path.getLast())){ folders(name, path, path); }
    else{ writable(name, path); }
    var at= resolve(root, path);
    if (at.isEmpty()){ throw refused(name, path, "names no resource."); }
    switch (at.get()){
      case Resource f when f.entry().isEmpty() -> remove(f.path(), root);
      case Resource f -> editZip(f.path(), f.steps(), m -> m.remove(f.entry()), root);
      case Dir d -> remove(d.path(), root);
      case ZipDir z when !z.prefix().isEmpty() -> editZip(z.zip(), z.steps(), m -> m.keySet().removeIf(k -> k.startsWith(z.prefix())), root);
      case ZipDir z when z.steps().isEmpty() -> remove(z.zip(), root);
      case ZipDir z -> editZip(z.zip(), z.steps().subList(0, z.steps().size()-1), m -> m.remove(z.steps().getLast()), root);
    }
    return Void$o$0.instance;
  }
  private static void deleteTree(Path p) throws IOException{
    if (isDir(p)){ try (var s= Files.list(p)){ for (var c : s.toList()){ deleteTree(c); } } }
    Files.delete(p);
  }
  private static boolean isDir(Path p){ return Files.isDirectory(p, NOFOLLOW_LINKS) && !isLink(p); }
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
  private static Node top(Path root) throws IOException{
    var zip= AssetBytesRead.zippedProject(root);
    return zip.isEmpty() ? new Dir(root) : new ZipDir(zip.get(), List.of(), "", items(Files.readAllBytes(zip.get()), UTF_8));
  }
  private static Optional<Node> resolve(Path root, List<String> path) throws IOException{
    Optional<Node> at= Optional.of(top(root));
    for (var s : path){
      if (at.isEmpty()){ return at; }
      at = child(at.get(), s);
    }
    return at;
  }
  private static Optional<Node> child(Node at, String s) throws IOException{
    switch (at){
      case Dir d -> {
        var p= d.path().resolve(s);
        if (isDir(p)){ return Optional.of(new Dir(p)); }
        if (Files.isRegularFile(p, NOFOLLOW_LINKS)){ return Optional.of(new Resource(p, List.of(), "")); }
        var zip= d.path().resolve(s+".zip");
        return Files.isRegularFile(zip, NOFOLLOW_LINKS) ? Optional.of(new ZipDir(zip, List.of(), "", items(Files.readAllBytes(zip), UTF_8))) : Optional.empty();
      }
      case ZipDir z -> {
        var items= z.items();
        var name= z.prefix()+s;
        if (items.containsKey(name)){ return Optional.of(new Resource(z.zip(), z.steps(), name)); }
        if (items.containsKey(name+".zip")){ return Optional.of(new ZipDir(z.zip(), Stream.concat(z.steps().stream(), Stream.of(name+".zip")).toList(), "", items(items.get(name+".zip").bytes(), UTF_8))); }
        return items.keySet().stream().anyMatch(k -> k.startsWith(name+"/")) ? Optional.of(new ZipDir(z.zip(), z.steps(), name+"/", items)) : Optional.empty();
      }
      case Resource _ -> { return Optional.empty(); }
    }
  }
  private static TreeSet<String> names(Node folder) throws IOException{
    var res= new TreeSet<String>();
    switch (folder){
      case Dir d -> {
        try (var s= Files.list(d.path())){
          for (var p : s.toList()){ res.add(unzipped(p.getFileName().toString(), Files.isRegularFile(p, NOFOLLOW_LINKS))); }
        }
      }
      case ZipDir z -> {
        for (var k : z.items().keySet()){
          if (!k.startsWith(z.prefix())){ continue; }
          var rest= k.substring(z.prefix().length());
          var slash= rest.indexOf('/');
          res.add(slash < 0 ? unzipped(rest, true) : rest.substring(0, slash));
        }
      }
      case Resource _ -> throw new AssertionError(folder);
    }
    res.removeIf(n -> n.startsWith("."));
    return res;
  }
  private static String unzipped(String name, boolean regular){ return regular && name.endsWith(".zip") ? name.substring(0, name.length()-4) : name; }
  /// With names ISO_8859_1, a name is the bytes of that name: each char is one byte.
  static LinkedHashMap<String,Item> items(byte[] zip, List<String> steps, Charset names) throws IOException{
    var res= items(zip, names);
    for (var s : steps){ res = items(item(res, s).bytes(), names); }
    return res;
  }
  private static LinkedHashMap<String,Item> items(byte[] all, Charset names) throws IOException{
    var zip= names == UTF_8 ? all : ZipList.marked(all, _ -> false);
    var files= new ReadZip(
      n -> bad("it holds the name \""+n+"\""),
      n -> bad("it holds the name \""+n+"\" more than once"),
      n -> bad("\""+n+"\" is too big")
      ).readAll(() -> new ZipInputStream(new ByteArrayInputStream(zip), names));
    var heads= ZipList.heads(zip, names).orElseThrow(() -> new ZipException("not a zip, or a zip that is cut or damaged"));
    var res= new LinkedHashMap<String,Item>();
    for (var e : files.entrySet()){
      var n= e.getKey();
      var head= heads.get(n);
      if (head.link()){ throw new ZipException("\""+n+"\" is a symbolic link"); }
      for (var i= n.indexOf('/'); i >= 0; i = n.indexOf('/', i+1)){
        if (files.containsKey(n.substring(0, i))){ throw new ZipException("\""+n.substring(0, i)+"\" is both a file and a folder"); }
      }
      res.put(n, new Item(all, head, e.getValue()));
    }
    if (names == UTF_8){ return res; }
    heads.keySet().stream().filter(n -> n.endsWith("/") && heads.keySet().stream().noneMatch(o -> o.startsWith(n) && !o.equals(n))).forEach(n -> res.put(n, new Item(all, heads.get(n), new byte[0])));
    return res;
  }
  private static UncheckedIOException bad(String msg){ return new UncheckedIOException(new ZipException(msg)); }
  static Item item(Map<String,Item> items, String name) throws NoSuchFileException{
    var res= items.get(name);
    if (res == null){ throw new NoSuchFileException(name); }
    return res;
  }
  private static void editZip(Path zip, List<String> steps, Consumer<LinkedHashMap<String,Item>> op, Path root) throws IOException{
    var bytes= edit(Files.readAllBytes(zip), steps, op);
    if (bytes == null){ remove(zip, root); return; }
    var tmp= tmp(root);
    Files.write(tmp, bytes, CREATE_NEW);
    Files.move(tmp, zip, ATOMIC_MOVE);
  }
  private static byte[] edit(byte[] zip, List<String> steps, Consumer<LinkedHashMap<String,Item>> op) throws IOException{
    var items= items(zip, UTF_8);
    if (steps.isEmpty()){ op.accept(items); }
    else{
      var inner= edit(item(items, steps.getFirst()).bytes(), steps.subList(1, steps.size()), op);
      if (inner == null){ items.remove(steps.getFirst()); }
      else{ items.put(steps.getFirst(), newItem(steps.getFirst(), inner, UTF_8)); }
    }
    return items.isEmpty() ? null : zip(items.values());
  }
  /// zip with content at names, where each name is in the zip file before: every missing zip file is made.
  static byte[] written(Optional<byte[]> zip, List<String> names, byte[] content) throws IOException{
    var name= names.getLast();
    return edited(zip, names, items -> { reqNoFolder(items, name); items.put(name, newItem(name, content, ISO_8859_1)); });
  }
  /// The files at names, where each name is in the zip file before; each key is what follows names: empty for a file, "/a" for the file "a" of a folder.
  static Map<String,Item> filesAt(byte[] zip, List<String> names) throws IOException{
    var name= names.getLast();
    var res= new LinkedHashMap<String,Item>();
    items(zip, names.subList(0, names.size()-1), ISO_8859_1).forEach((k, i) -> { if (isAt(k, name)){ res.put(k.substring(name.length()), i); } });
    if (res.isEmpty()){ throw new NoSuchFileException(name); }
    return res;
  }
  static byte[] added(Optional<byte[]> zip, List<String> names, Map<String,Item> files) throws IOException{ return edited(zip, names, items -> add(items, names.getLast(), files)); }
  static byte[] removed(byte[] zip, List<String> names) throws IOException{ return edited(Optional.of(zip), names, items -> items.keySet().removeIf(k -> isAt(k, names.getLast()))); }
  private static boolean isAt(String file, String name){ return file.equals(name) || file.startsWith(name+"/"); }
  private static void add(Map<String,Item> items, String name, Map<String,Item> files) throws IOException{
    reqNoFolder(items, name);
    if (items.containsKey(name)){ throw new FileAlreadyExistsException(name); }
    for (var f : files.entrySet()){ items.put(name+f.getKey(), renamed(f.getValue(), name+f.getKey())); }
  }
  private static void reqNoFolder(Map<String,Item> items, String name) throws IOException{
    if (items.keySet().stream().anyMatch(k -> k.startsWith(name+"/") || name.startsWith(k+"/"))){ throw new FileAlreadyExistsException(name); }
  }
  private interface ZipOp{ void on(LinkedHashMap<String,Item> items) throws IOException; }
  /// zip after op on the files of the zip file that holds the last of names: each name is in the zip file before, and every missing zip file is made.
  private static byte[] edited(Optional<byte[]> zip, List<String> names, ZipOp op) throws IOException{
    var items= zip.isEmpty() ? new LinkedHashMap<String,Item>() : items(zip.get(), ISO_8859_1);
    if (names.size() == 1){ op.on(items); return zip(items.values()); }
    var name= names.getFirst();
    reqNoFolder(items, name);
    items.put(name, newItem(name, edited(Optional.ofNullable(items.get(name)).map(Item::bytes), names.subList(1, names.size()), op), ISO_8859_1));
    return zip(items.values());
  }
  /// The same content, time and permissions with another name.
  private static Item renamed(Item i, String name) throws ZipException{
    if (name.isEmpty() || name.startsWith("/") || name.length() > 0xFFFF){ throw new ZipException("a zip can not hold the name \""+name+"\""); }
    var h= i.head;
    var entry= renamed(Arrays.copyOfRange(i.zip, h.at(), h.end(littleEndian(i.zip))), 26, 30, name);
    var line= renamed(Arrays.copyOfRange(i.zip, h.line(), lineEnd(i)), 28, 46, name);
    var all= Arrays.copyOf(entry, entry.length+line.length);
    System.arraycopy(line, 0, all, entry.length, line.length);
    return new Item(all, new ZipList.Head(name, h.link(), h.method(), h.time(), h.date(), h.crc(), h.csize(), h.usize(), 0, entry.length), i.bytes);
  }
  private static byte[] renamed(byte[] header, int lengthAt, int nameAt, String name){
    var b= littleEndian(header);
    var rest= nameAt+(b.getShort(lengthAt) & 0xFFFF);
    var flagsAt= lengthAt-20;
    b.putShort(flagsAt, (short)(b.getShort(flagsAt) & ~0x800 | (isUtf8(name) ? 0x800 : 0))).putShort(lengthAt, (short)name.length());
    var out= new ByteArrayOutputStream();
    out.write(header, 0, nameAt);
    out.writeBytes(name.getBytes(ISO_8859_1));
    out.write(header, rest, header.length-rest);
    return out.toByteArray();
  }
  private static int lineEnd(Item i){
    var b= littleEndian(i.zip);
    var line= i.head.line();
    return line+46+(b.getShort(line+28) & 0xFFFF)+(b.getShort(line+30) & 0xFFFF)+(b.getShort(line+32) & 0xFFFF);
  }
  private static Item newItem(String name, byte[] bytes, Charset names){
    var out= new ByteArrayOutputStream();
    return Fs.of(() -> {
      try (var z= new ZipOutputStream(out, names)){
        z.putNextEntry(new ZipEntry(name));
        z.write(bytes);
      }
      return items(names == UTF_8 ? out.toByteArray() : ZipList.marked(out.toByteArray(), DataFiles::isUtf8), names).get(name);
    });
  }
  /// Each file is copied with all its bytes, so with its name, its time and its permissions.
  private static byte[] zip(Collection<Item> items){
    var out= new ByteArrayOutputStream();
    var list= new ByteArrayOutputStream();
    for (var i : items){
      var b= littleEndian(i.zip);
      list.writeBytes(littleEndian(Arrays.copyOfRange(i.zip, i.head.line(), lineEnd(i))).putInt(42, out.size()).array());
      out.write(i.zip, i.head.at(), i.head.end(b)-i.head.at());
    }
    var at= out.size();
    var n= items.size();
    out.writeBytes(list.toByteArray());
    if (n >= 0xFFFF){
      out.writeBytes(littleEndian(new byte[76]).putInt(0x06064b50).putLong(44).putInt(45<<16 | 45).putLong(0).putLong(n).putLong(n).putLong(list.size()).putLong(at)
        .putInt(0x07064b50).putInt(0).putLong(at+list.size()).putInt(1).array());
    }
    var small= (short)Math.min(n, 0xFFFF);
    out.writeBytes(littleEndian(new byte[22]).putInt(0x06054b50).putInt(0).putShort(small).putShort(small).putInt(list.size()).putInt(at).array());
    return out.toByteArray();
  }
  private static ByteBuffer littleEndian(byte[] bytes){ return ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN); }
  private static boolean isUtf8(String name){ return new String(new String(name.getBytes(ISO_8859_1), UTF_8).getBytes(UTF_8), ISO_8859_1).equals(name); }
  private static void remove(Path p, Path root) throws IOException{
    while (!p.getParent().equals(root) && only(p.getParent())){ p = p.getParent(); }
    var tmp= tmp(root);
    Files.move(p, tmp, ATOMIC_MOVE);
    deleteTree(tmp);
  }
  private static boolean only(Path dir) throws IOException{
    try (var s= Files.list(dir)){ return s.limit(2).count() == 1; }
  }
}
