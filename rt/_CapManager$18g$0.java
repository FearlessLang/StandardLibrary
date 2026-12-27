package _base;

import static _base.Util.*;
import static java.nio.charset.StandardCharsets.UTF_8;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.Charset;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.HexFormat;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class _CapManager$18g$0 implements CapManager$18g$0{
  private static final Pattern projectName= Pattern.compile("(?!(?:con|prn|aux|nul|com[1-9]|lpt[1-9])$)[a-z_][a-z0-9_]{0,190}");
  private static final Pattern packageName= Pattern.compile("(?!(?:con|prn|aux|nul|com[1-9]|lpt[1-9])$)[a-z][a-z0-9_]*");
  private static final Pattern typeName= Pattern.compile("(?!(?:con|prn|aux|nul|com[1-9]|lpt[1-9])[.])[a-z][a-z0-9_]*[.]_*[A-Z][A-Za-z0-9_]*'*");
  static Process start(String message){
    if (System.getProperty("fearlessMessage.program") == null){ throw nonDetErr("The message \""+verb(message)+"\" is not sent: this program was not started by the Fearless manager."); }
    try{ return new ProcessBuilder(pathProperty("fearlessMessage.program").toString(), argument(message)).start(); }
    catch (IOException _){ throw nonDetErr("The message \""+verb(message)+"\" is not sent: the program fearlessMessage could not be started."); }
  }
  /// On Windows the JDK does not write the double quotes inside an argument as the rules for the arguments of a program ask, and passes an argument that starts and ends with a double quote as it is.
  private static String argument(String message){
    if (!System.getProperty("os.name").startsWith("Windows")){ return message; }
    var res= new StringBuilder("\"");
    var slashes= 0;
    for (var c : message.toCharArray()){
      if (c == '\\'){ slashes += 1; continue; }
      res.append("\\".repeat(c == '"' ? 2*slashes + 1 : slashes)).append(c);
      slashes = 0;
    }
    return res.append("\\".repeat(2*slashes)).append('"').toString();
  }
  static String verb(String message){ return message.split(" ", 2)[0]; }
  static Error ended(Process p, String message){
    try{
      var error= new String(p.getErrorStream().readAllBytes(), UTF_8).strip();
      return nonDetErr(error.isEmpty() ? "The Fearless manager ended the answer of the message \""+verb(message)+"\" without saying whether it applied it." : InputFile.portable(error));
    }
    catch (IOException _){ return nonDetErr("The answer of the message \""+verb(message)+"\" could not be read."); }
  }
  static _ManagerAnswer applied(Process p, String message){
    var in= new _ManagerAnswer(p.getInputStream());
    if (!(in.next() instanceof _ManagerAnswer.Word(var w))){ throw ended(p, message); }
    if (w.equals("Refused\n")){ throw nonDetErr(InputFile.portable(text(in))); }
    if (!w.equals("Applied\n")){ throw ended(p, message); }
    return in;
  }
  private static String text(_ManagerAnswer in){
    var text= new java.io.ByteArrayOutputStream();
    for (var t= in.next(); t instanceof _ManagerAnswer.Text(var b); t = in.next()){ text.writeBytes(b); }
    return text.toString(UTF_8);
  }
  private static String answer(String message){ return text(applied(start(message), message)); }
  private static Object send(String message){ answer(message); return Void$o$0.instance; }
  private static Object starts(String message){
    if (DataFiles.locked()){ throw detErr("The message \""+verb(message)+"\" is not sent: a sys.locked runs, and the main that this message starts could wait for a lock of that sys.locked."); }
    return send(message);
  }
  private static Object info(String message){ return Infos$1c$0.instance.imm$fromStr$1(strOf(answer(message), "The answer of the message \""+verb(message)+"\"")); }
  private static String word(String verb, Object word, Pattern p, String what){
    var w= AssetBytesRead.str(word);
    if (p.matcher(w).matches()){ return w; }
    throw detErr("The message \""+verb+"\" is not sent: \""+InputFile.portable(w)+"\" is not "+what+".");
  }
  private static String target(String verb, Object name){ return "Name("+word(verb, name, projectName, "a project name")+")"; }
  private static String type(String verb, Object type){ return word(verb, type, typeName, "a qualified type name, like \"hello.Main\""); }
  private static String base16(String verb, Object path){
    var bytes= Byte$o$0Instance.unwrapAll(path);
    var text= pathText(verb, bytes);
    if (!absolute(text)){ throw detErr("The message \""+verb+"\" is not sent: the path \""+InputFile.portable(text)+"\"\nis not an absolute path of this system other than the root of a drive."); }
    return "Base16:"+HexFormat.of().withUpperCase().formatHex(bytes);
  }
  private static String pathText(String verb, byte[] bytes){
    if (!System.getProperty("os.name").startsWith("Windows")){ return new String(bytes, Charset.forName(System.getProperty("sun.jnu.encoding"))); }
    if (bytes.length % 2 != 0){ throw detErr("The message \""+verb+"\" is not sent: a path of Windows is 16 bit units, so its bytes are an even number."); }
    return ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asCharBuffer().toString();
  }
  private static boolean absolute(String path){
    try{ var p= Path.of(path); return p.isAbsolute() && p.normalize().getFileName() != null; }
    catch (InvalidPathException _){ return false; }
  }
  private static String on(String verb, Object name, String... rest){ return Stream.concat(Stream.of(verb, target(verb, name)), Stream.of(rest)).collect(Collectors.joining(" ")); }
  @Override public Object mut$iso$0(){ return this; }
  @Override public Object mut$close$0(){ return this; }
  @Override public Object mut$metadata$0(){ return info("Metadata"); }
  @Override public Object mut$editMetadata$1(Object metadata){ return send("EditMetadata "+toS(metadata)); }
  @Override public Object mut$editMetadataFile$1(Object path){ return send("EditMetadata "+base16("EditMetadata", path)); }
  @Override public Object mut$names$0(){ return info("Names"); }
  @Override public Object mut$register$1(Object path){ return send("Register "+base16("Register", path)); }
  @Override public Object mut$forget$1(Object name){ return send(on("Forget", name)); }
  @Override public Object mut$forgetPath$1(Object path){ return send("Forget "+base16("Forget", path)); }
  @Override public Object mut$kindIdle$1(Object name){ return send(on("Kind", name, "idle")); }
  @Override public Object mut$kindCode$1(Object name){ return send(on("Kind", name, "code")); }
  @Override public Object mut$kindData$1(Object name){ return send(on("Kind", name, "data")); }
  @Override public Object mut$mount$3(Object name, Object type, Object data){ return send(on("Mount", name, type("Mount", type), target("Mount", data))); }
  @Override public Object mut$unmount$2(Object name, Object type){ return send(on("Unmount", name, type("Unmount", type))); }
  @Override public Object mut$attenuate$3(Object name, Object main, Object attenuators){
    List<Object> as= List$o$1Instance.asJava(attenuators);
    return send(on("Attenuate", name, type("Attenuate", main), as.stream().map(a -> type("Attenuate", a)).collect(Collectors.joining(" "))));
  }
  @Override public Object mut$compile$1(Object name){ return send(on("Compile", name)); }
  @Override public Object mut$run$2(Object name, Object main){ return starts(on("Run", name, type("Run", main), "NoFile")); }
  @Override public Object mut$run$3(Object name, Object main, Object path){ return starts(on("Run", name, type("Run", main), base16("Run", path))); }
  @Override public Object mut$terminate$1(Object name){ return send(on("Terminate", name)); }
  @Override public Object mut$terminatePath$1(Object path){ return send("Terminate "+base16("Terminate", path)); }
  @Override public Object mut$deleteCache$1(Object name){ return send(on("DeleteCache", name)); }
  @Override public Object mut$packages$1(Object name){ return info(on("Packages", name)); }
  @Override public Object mut$packageInfo$2(Object name, Object pkg){ return info(on("PackageInfo", name, word("PackageInfo", pkg, packageName, "a package name"))); }
  @Override public Object mut$open$1(Object path){ return starts("Open "+base16("Open", path)); }
  @Override public Object mut$refreshCache$0(){ return send("RefreshCache"); }
  @Override public Object mut$quit$0(){ send("Quit"); throw new EndedByManager(); }
  @Override public Object mut$follow$1(Object name){ return new _CapFollowCursor$13j4$0(on("Follow", name)); }
  @Override public Object mut$changes$0(){ return new _CapChangesCursor$271c$0("Changes"); }
}
