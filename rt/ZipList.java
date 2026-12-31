package _base;

import static java.nio.charset.StandardCharsets.ISO_8859_1;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.Charset;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.zip.ZipInputStream;

/// The list at the end of a zip file, when that list matches the entries of that zip file.
public final class ZipList{
  public static final long maxBytes= 2147483639L;
  public record Head(String name, boolean link, int method, int time, int date, long crc, long csize, long usize, int at, int line){
    boolean agrees(ByteBuffer b, java.util.zip.ZipEntry e, Charset names){
      var sameHeader= b.getInt(at)==0x04034b50 && name.equals(new String(b.array(), at+30, b.getShort(at+26) & 0xFFFF, names));
      var sameFields= (b.getShort(at+8) & 0xFFFF)==method && (b.getShort(at+10) & 0xFFFF)==time && (b.getShort(at+12) & 0xFFFF)==date;
      return sameHeader && sameFields && e.getMethod()==method && e.getCrc()==crc && e.getCompressedSize()==csize && e.getSize()==usize && usize<=maxBytes;
    }
    int end(ByteBuffer b){
      var data= Math.toIntExact(at+30L+(b.getShort(at+26) & 0xFFFF)+(b.getShort(at+28) & 0xFFFF)+csize);
      if ((b.getShort(at+6) & 8) == 0){ return data; }
      return data+(b.getInt(data)==0x08074b50 ? 16 : 12);
    }
    public long utc(){
      var day= LocalDate.of(1980+(date>>9), 1, 1).plusMonths((date>>5 & 0xF)-1).plusDays((date & 0x1F)-1);
      return day.atStartOfDay().plusHours(time>>11).plusMinutes(time>>5 & 0x3F).plusSeconds((time & 0x1F)*2).toInstant(ZoneOffset.UTC).toEpochMilli();
    }
  }
  public static Optional<Map<String,Head>> heads(byte[] all, Charset names){
    var local= new ArrayList<java.util.zip.ZipEntry>();
    try{
      try (var zin= stream(all, names)){ for (var e= zin.getNextEntry(); e != null; e = zin.getNextEntry()){ local.add(e); } }
      var b= ByteBuffer.wrap(all).order(ByteOrder.LITTLE_ENDIAN);
      var central= new LinkedHashMap<String,Head>();
      var heads= central(b, names);
      heads.forEach(c -> central.put(c.name, c));
      var ok= heads.size()==local.size() && central.size()==local.size() && local.stream().allMatch(e -> central.containsKey(e.getName()) && central.get(e.getName()).agrees(b, e, names));
      var next= 0;
      for (var c : heads.stream().sorted(Comparator.comparingInt(Head::at)).toList()){
        if (!ok || c.at!=next){ return Optional.empty(); }
        next = c.end(b);
      }
      return Optional.<Map<String,Head>>of(central).filter(_ -> ok);
    }
    catch (IOException|IllegalArgumentException|IndexOutOfBoundsException|ArithmeticException _){ return Optional.empty(); }
  }
  /// The Finder of macOS writes a data descriptor after each empty file, and ZipInputStream refuses a stored entry with one: in this stream, that data descriptor is part of the extra field of that entry.
  public static ZipInputStream stream(byte[] zip, Charset names){
    var res= zip.clone();
    var b= ByteBuffer.wrap(res).order(ByteOrder.LITTLE_ENDIAN);
    try{
      for (var h : central(b, names)){
        var extra= b.getShort(h.at+28) & 0xFFFF;
        var data= h.at+30+(b.getShort(h.at+26) & 0xFFFF)+extra;
        var empty= h.method==0 && h.csize==0 && (b.getShort(h.at+6) & 8)!=0 && b.getLong(data)==0x08074b50L && b.getLong(data+8)==0;
        if (!empty){ continue; }
        b.putShort(h.at+6, (short)(b.getShort(h.at+6) & ~8));
        b.putShort(h.at+28, (short)(extra+16));
      }
    }
    catch (IndexOutOfBoundsException|ArithmeticException _){ res = zip; }
    return new ZipInputStream(new ByteArrayInputStream(res), names);
  }
  /// The same zip file, where only the names that utf8 accepts have the mark that says UTF-8.
  /// utf8 gets the bytes of a name: each char is one byte.
  public static byte[] marked(byte[] zip, Predicate<String> utf8){
    var res= zip.clone();
    var b= ByteBuffer.wrap(res).order(ByteOrder.LITTLE_ENDIAN);
    try{
      for (var h : central(b, ISO_8859_1)){
        for (var flags : List.of(h.at+6, h.line+8)){ b.putShort(flags, (short)(b.getShort(flags) & ~0x800 | (utf8.test(h.name) ? 0x800 : 0))); }
      }
      return res;
    }
    catch (IndexOutOfBoundsException|ArithmeticException _){ return zip; }
  }
  private static List<Head> central(ByteBuffer b, Charset names){
    var end= b.limit()-22;
    while (b.getInt(end)!=0x06054b50 || (b.getShort(end+20) & 0xFFFF)!=b.limit()-end-22){ end -= 1; }
    var total= (long)(b.getShort(end+10) & 0xFFFF);
    var at= b.getInt(end+16) & 0xFFFFFFFFL;
    if (total==0xFFFF || at==0xFFFFFFFFL){
      var end64= Math.toIntExact(b.getLong(end-20+8));
      if (b.getInt(end-20)!=0x07064b50 || b.getInt(end64)!=0x06064b50){ throw new IndexOutOfBoundsException(); }
      total = b.getLong(end64+32);
      at = b.getLong(end64+48);
    }
    var res= new ArrayList<Head>();
    var p= Math.toIntExact(at);
    for (var i= 0L; i<total; i += 1){
      if (b.getInt(p) != 0x02014b50){ throw new IndexOutOfBoundsException(); }
      var name= b.getShort(p+28) & 0xFFFF;
      var u= new long[]{b.getInt(p+16), b.getInt(p+20), b.getInt(p+24), b.getInt(p+42)};
      res.add(new Head(new String(b.array(), p+46, name, names), (b.getShort(p+40) & 0xF000) == 0xA000, b.getShort(p+10) & 0xFFFF, b.getShort(p+12) & 0xFFFF, b.getShort(p+14) & 0xFFFF, u[0] & 0xFFFFFFFFL, u[1] & 0xFFFFFFFFL, u[2] & 0xFFFFFFFFL, Math.toIntExact(u[3] & 0xFFFFFFFFL), p));
      p += 46+name+(b.getShort(p+30) & 0xFFFF)+(b.getShort(p+32) & 0xFFFF);
    }
    return res;
  }
}
