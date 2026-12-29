package _base;

import static _base.Util.*;
import static java.nio.charset.StandardCharsets.ISO_8859_1;
import static java.nio.charset.StandardCharsets.UTF_16LE;
import static java.nio.charset.StandardCharsets.UTF_8;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.CharacterCodingException;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public interface _FsPathText$1ag$0{
  Pattern start= Pattern.compile("/|(?:[A-Za-z]:|\\\\\\\\[^\\\\/\0]+\\\\[^\\\\/\0]+)\\\\");
  Pattern token= Pattern.compile("\\.u\"([^\"]*)\"|\"([^\"]*)\"|`([^`]*)`|\\|");
  HexFormat hex= HexFormat.of().withUpperCase();
  default Object imm$str$1(Object bytes){
    var bs= Byte$o$0Instance.unwrapAll(bytes);
    return Str$c$0Instance.instance(text(bs).orElseThrow(() -> detErr("""
      FsPaths.fromBytes: the bytes %s are not an absolute path.
      The bytes of an absolute path of Windows are UTF-16 little endian; that path starts with a letter and ":\\", or with "\\\\", a server, "\\", a share and "\\".
      The bytes of an absolute path of the other systems start with 2F, the byte of "/".
      No name in a path is empty, "." or "..". A path of Windows has no "/" before the first "//". No path has the character .u"0000".""".formatted(hex.formatHex(bs)))));
  }
  default Object imm$bytes$1(Object str){
    var s= toS(str);
    var bs= bytes(s).filter(b -> text(b).equals(Optional.of(s))).orElseThrow(() -> detErr("FsPaths.fromStr: "+Str$c$0Instance.strExpr(s)+" is not the .str of an FsPath.\nNo name in an FsPath is empty, \".\" or \"..\". A path of Windows has no \"/\" before the first \"//\"."));
    return _NonPortable.bytes(bs);
  }
  private static Optional<String> text(byte[] bs){
    var windows= bs.length == 0 || bs[0] != '/';
    if (windows && bs.length % 2 != 0){ return Optional.empty(); }
    var units= windows ? ByteBuffer.wrap(bs).order(ByteOrder.LITTLE_ENDIAN).asCharBuffer() : ISO_8859_1.decode(ByteBuffer.wrap(bs));
    if (!isPath(units.toString(), windows ? "\\" : "/")){ return Optional.empty(); }
    try{
      var t= (windows ? UTF_16LE : UTF_8).newDecoder().decode(ByteBuffer.wrap(bs)).toString();
      return Optional.of(tagged(t));
    }
    catch (CharacterCodingException _){ return Optional.of("Base16:"+hex.formatHex(bs)); }
  }
  private static boolean isPath(String units, String separator){
    var parts= units.split("//", -1);
    var m= start.matcher(parts[0]);
    if (!m.lookingAt() || units.indexOf('\0') >= 0){ return false; }
    var names= parts[0].substring(m.end());
    if (separator.equals("\\") && names.contains("/")){ return false; }
    return (names.isEmpty() ? parts.length == 1 : areNames(names, separator)) && Stream.of(parts).skip(1).allMatch(p -> areNames(p, "/"));
  }
  private static boolean areNames(String names, String separator){ return Stream.of(names.split(Pattern.quote(separator), -1)).noneMatch(List.of("", ".", "..")::contains); }
  static String tagged(String t){ return t.matches("[ -~\n]*") ? "Str:"+Str$c$0Instance.strExpr(t) : "UStr:"+toS(UStr$s$0Instance.instance(t).imm$escape$0()); }
  private static Optional<byte[]> bytes(String s){
    try{
      if (s.startsWith("Base16:")){ return Optional.of(hex.parseHex(s.substring("Base16:".length()))); }
      var text= token.matcher(s).results().map(_FsPathText$1ag$0::decoded).collect(Collectors.joining());
      return Optional.of(text.getBytes(text.startsWith("/") ? UTF_8 : UTF_16LE));
    }
    catch (IllegalArgumentException _){ return Optional.empty(); }
  }
  private static String decoded(MatchResult m){
    if (m.group(1) != null){ return Stream.of(m.group(1).split(" ")).map(h -> Character.toString(Integer.parseInt(h, 16))).collect(Collectors.joining()); }
    return m.group(2) != null ? m.group(2) : m.group(3) != null ? m.group(3) : "\n";
  }
  _FsPathText$1ag$0 instance= new _FsPathText$1ag$0(){};
}
