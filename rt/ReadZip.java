package _base;

import static java.nio.charset.StandardCharsets.ISO_8859_1;
import static java.nio.charset.StandardCharsets.UTF_8;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.CharacterCodingException;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import java.util.zip.CRC32;
import java.util.zip.DataFormatException;
import java.util.zip.Inflater;
import java.util.zip.ZipException;

/// Reads a zip file that shows the same files to every tool.
/// A name is the bytes of that name: each char is one byte.
public final class ReadZip{
  public enum Why{ notAZip, damaged, list, name, twice, fileAsFolder, link, tooBig }
  public static final class BadZip extends ZipException{
    private static final long serialVersionUID= 1L;
    public final Why why;
    public final String name;
    public final String other;
    private BadZip(Why why, String name, String other, String message){ super(message); this.why= why; this.name= name; this.other= other; }
    private BadZip(Why why, String message){ this(why, "", "", message); }
  }
  public static final long maxBytes= 2147483639L;
  private static final int entrySignature= 0x04034b50;
  private static final int listSignature= 0x02014b50;
  private static final int endSignature= 0x06054b50;
  /// The entry is from at to end, with its content at data; the line of the list is from listAt to listEnd.
  public record Entry(String name, boolean link, int method, int time, int date, long crc, long csize, long usize, int at, int data, int end, int listAt, int listEnd){
    public boolean folder(){ return name.endsWith("/"); }
    private String key(){ return folder() ? name.substring(0, name.length()-1) : name; }
    /// A time of a zip entry has no time zone: reading it as UTC gives the same result on every machine.
    public long utc(){
      var day= LocalDate.of(1980+(date>>9), 1, 1).plusMonths((date>>5 & 0xF)-1).plusDays((date & 0x1F)-1);
      return day.atStartOfDay().plusHours(time>>11).plusMinutes(time>>5 & 0x3F).plusSeconds((time & 0x1F)*2).toInstant(ZoneOffset.UTC).toEpochMilli();
    }
  }
  public static String name(String text){ return new String(text.getBytes(UTF_8), ISO_8859_1); }
  public static Optional<String> text(String name){
    try{ return Optional.of(UTF_8.newDecoder().decode(ByteBuffer.wrap(name.getBytes(ISO_8859_1))).toString()); }
    catch (CharacterCodingException _){ return Optional.empty(); }
  }
  private static String shown(String name){ return "\""+text(name).orElse(name)+"\""; }
  /// The entries of zip, in the order of the list of zip.
  public static List<Entry> entries(byte[] zip) throws BadZip{
    var res= list(zip);
    var keys= new HashSet<String>();
    var files= new HashSet<String>();
    for (var e : res){
      var k= e.key();
      var bad= k.indexOf('\0') >= 0 || Stream.of(k.split("/", -1)).anyMatch(List.of("", ".", "..")::contains);
      if (bad){ throw new BadZip(Why.name, e.name, "", "it holds the name "+shown(e.name)); }
      if (!keys.add(k)){ throw new BadZip(Why.twice, k, "", "it holds the name "+shown(k)+" more than once"); }
      if (e.link){ throw new BadZip(Why.link, e.name, "", shown(e.name)+" is a symbolic link"); }
      if (!e.folder()){ files.add(k); }
    }
    for (var e : res){
      for (var i= e.name.indexOf('/'); i >= 0; i = e.name.indexOf('/', i+1)){
        var above= e.name.substring(0, i);
        if (files.contains(above)){ throw new BadZip(Why.fileAsFolder, above, e.name, shown(above)+" is both a file and a folder"); }
      }
    }
    return res;
  }
  /// As entries, with any name and with links.
  public static List<Entry> list(byte[] zip) throws BadZip{
    var b= ByteBuffer.wrap(zip).order(ByteOrder.LITTLE_ENDIAN);
    var start= zip.length < 4 ? 0 : b.getInt(0);
    if (start != entrySignature && start != endSignature){ throw new BadZip(Why.notAZip, "it is not a zip"); }
    try{
      var res= lines(b);
      var next= 0;
      for (var e : res.stream().sorted(Comparator.comparingInt(Entry::at)).toList()){
        if (e.at != next || !agrees(b, e)){ throw notTheList(); }
        reqReadable(b, e);
        next = e.end;
      }
      if (b.getInt(next) == entrySignature){ throw notTheList(); }
      return res;
    }
    catch (IndexOutOfBoundsException | ArithmeticException | IllegalArgumentException _){ throw notTheList(); }
  }
  private static BadZip notTheList(){ return new BadZip(Why.list, "it is cut or damaged: the list at its end does not match its entries"); }
  private static List<Entry> lines(ByteBuffer b) throws BadZip{
    var end= b.limit()-22;
    while (b.getInt(end) != endSignature || (b.getShort(end+20) & 0xFFFF) != b.limit()-end-22){ end -= 1; }
    var total= (long)(b.getShort(end+10) & 0xFFFF);
    var size= b.getInt(end+12) & 0xFFFFFFFFL;
    var first= b.getInt(end+16) & 0xFFFFFFFFL;
    if (end >= 20 && b.getInt(end-20) == 0x07064b50){
      var end64= Math.toIntExact(b.getLong(end-20+8));
      var long64= b.getInt(end64) == 0x06064b50 && b.getLong(end64+4) == end-20-end64-12;
      if (!long64 || !same(total, 0xFFFF, b.getLong(end64+32)) || !same(size, 0xFFFFFFFFL, b.getLong(end64+40)) || !same(first, 0xFFFFFFFFL, b.getLong(end64+48))){ throw notTheList(); }
      total = b.getLong(end64+32);
      size = b.getLong(end64+40);
      first = b.getLong(end64+48);
      end = end64;
    }
    if (first+size != end){ throw notTheList(); }
    var res= new ArrayList<Entry>();
    var p= Math.toIntExact(first);
    for (var i= 0L; i < total; i += 1){
      if (b.getInt(p) != listSignature){ throw notTheList(); }
      var name= b.getShort(p+28) & 0xFFFF;
      var next= p+46+name+(b.getShort(p+30) & 0xFFFF)+(b.getShort(p+32) & 0xFFFF);
      var csize= b.getInt(p+20) & 0xFFFFFFFFL;
      var at= b.getInt(p+42);
      var data= at+30+(b.getShort(at+26) & 0xFFFF)+(b.getShort(at+28) & 0xFFFF);
      var after= Math.toIntExact(data+csize);
      var later= (b.getShort(at+6) & 8) != 0;
      var last= !later ? after : after+(b.getInt(after) == 0x08074b50 ? 16 : 12);
      res.add(new Entry(new String(b.array(), p+46, name, ISO_8859_1), (b.getShort(p+40) & 0xF000) == 0xA000, b.getShort(p+10) & 0xFFFF, b.getShort(p+12) & 0xFFFF, b.getShort(p+14) & 0xFFFF,
        b.getInt(p+16) & 0xFFFFFFFFL, csize, b.getInt(p+24) & 0xFFFFFFFFL, at, data, last, p, next));
      p = next;
    }
    if (p != end){ throw notTheList(); }
    return res;
  }
  private static boolean same(long small, long full, long big){ return small == full || small == big; }
  private static void reqReadable(ByteBuffer b, Entry e) throws BadZip{
    var flags= b.getShort(e.at+6) | b.getShort(e.listAt+8);
    if ((flags & 1) != 0){ throw new BadZip(Why.damaged, e.name, "", shown(e.name)+" is encrypted"); }
    if (e.method != 0 && e.method != 8){ throw new BadZip(Why.damaged, e.name, "", shown(e.name)+" has the compression method "+e.method); }
    if (e.method == 0 ? e.csize != e.usize : e.usize/1100 > e.csize){ throw notTheList(); }
    if (e.usize > maxBytes){ throw new BadZip(Why.tooBig, e.name, "", shown(e.name)+" is too big"); }
  }
  private static boolean agrees(ByteBuffer b, Entry e){
    var at= e.at;
    var later= (b.getShort(at+6) & 8) != 0;
    var sizes= later ? e.end-12 : at+14;
    return b.getInt(at) == entrySignature
      && e.name.equals(new String(b.array(), at+30, b.getShort(at+26) & 0xFFFF, ISO_8859_1))
      && (b.getShort(at+8) & 0xFFFF) == e.method && (b.getShort(at+10) & 0xFFFF) == e.time && (b.getShort(at+12) & 0xFFFF) == e.date
      && (b.getInt(sizes) & 0xFFFFFFFFL) == e.crc && (!later && b.getInt(at+18) == -1 && b.getInt(at+22) == -1 ? longSizes(b, e) : (b.getInt(sizes+4) & 0xFFFFFFFFL) == e.csize && (b.getInt(sizes+8) & 0xFFFFFFFFL) == e.usize);
  }
  /// A tool that does not know the sizes when it starts an entry leaves room for 8 bytes for each size.
  private static boolean longSizes(ByteBuffer b, Entry e){
    for (var p= e.data-(b.getShort(e.at+28) & 0xFFFF); p+4 <= e.data; p += 4+(b.getShort(p+2) & 0xFFFF)){
      if (b.getShort(p) == 1){ return (b.getShort(p+2) & 0xFFFF) >= 16 && b.getLong(p+4) == e.usize && b.getLong(p+12) == e.csize; }
    }
    return false;
  }
  public static byte[] content(byte[] zip, Entry e) throws BadZip{
    try{
      var res= e.method == 0 ? Arrays.copyOfRange(zip, e.data, e.data+(int)e.csize) : inflated(zip, e);
      var crc= new CRC32();
      crc.update(res);
      if (crc.getValue() != e.crc){ throw wrongContent(e); }
      return res;
    }
    catch (DataFormatException _){ throw wrongContent(e); }
    catch (OutOfMemoryError _){ throw new BadZip(Why.tooBig, e.name, "", shown(e.name)+" is too big"); }
  }
  private static BadZip wrongContent(Entry e){ return new BadZip(Why.damaged, e.name, "", "it is cut or damaged: the content of "+shown(e.name)+" is not the content that its checksum declares"); }
  private static byte[] inflated(byte[] zip, Entry e) throws DataFormatException, BadZip{
    var res= new byte[(int)e.usize];
    try (var in= new Inflater(true)){
      in.setInput(zip, e.data, (int)e.csize);
      var n= 0;
      for (var more= -1; n < res.length && more != 0; n += more){ more = in.inflate(res, n, res.length-n); }
      if (n != res.length || in.inflate(new byte[1]) != 0 || !in.finished() || in.getBytesRead() != e.csize){ throw wrongContent(e); }
      return res;
    }
  }
  /// The content of the file name, inside the zip files steps, each inside the one before.
  public static Optional<byte[]> file(byte[] zip, List<String> steps, String name) throws BadZip{
    for (var s : steps){
      var inner= file(zip, s);
      if (inner.isEmpty()){ return inner; }
      zip = inner.get();
    }
    return file(zip, name);
  }
  private static Optional<byte[]> file(byte[] zip, String name) throws BadZip{
    for (var e : entries(zip)){ if (!e.folder() && e.name.equals(name)){ return Optional.of(content(zip, e)); } }
    return Optional.empty();
  }
}
