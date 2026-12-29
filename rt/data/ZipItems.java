package _base;

import static java.nio.charset.StandardCharsets.ISO_8859_1;
import static java.nio.charset.StandardCharsets.UTF_8;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/// The files of a zip file, to make a new zip file with some of them changed.
/// Every other file keeps all its bytes, so also its name, its time and its permissions.
final class ZipItems{
  record Item(byte[] zip, ReadZip.Entry entry){
    byte[] bytes() throws IOException{ return ReadZip.content(zip, entry); }
  }
  static LinkedHashMap<String,Item> of(byte[] zip) throws IOException{
    var res= new LinkedHashMap<String,Item>();
    for (var e : ReadZip.entries(zip)){ if (!e.folder()){ res.put(e.name(), new Item(zip, e)); } }
    return res;
  }
  static Item item(String name, byte[] content) throws IOException{
    var out= new ByteArrayOutputStream();
    var text= ReadZip.text(name);
    try (var z= new ZipOutputStream(out, text.isPresent() ? UTF_8 : ISO_8859_1)){
      z.putNextEntry(new ZipEntry(text.orElse(name)));
      z.write(content);
    }
    var zip= out.toByteArray();
    return new Item(zip, ReadZip.entries(zip).getFirst());
  }
  static byte[] zip(Collection<Item> items) throws IOException{
    var out= new ByteArrayOutputStream();
    var ats= new ArrayList<Integer>();
    for (var i : items){
      ats.add(out.size());
      out.write(i.zip, i.entry.at(), i.entry.end()-i.entry.at());
    }
    var list= out.size();
    var at= ats.iterator();
    for (var i : items){ out.writeBytes(littleEndian(Arrays.copyOfRange(i.zip, i.entry.listAt(), i.entry.listEnd())).putInt(42, at.next()).array()); }
    var size= out.size()-list;
    var n= items.size();
    if (n >= 0xFFFF){
      out.writeBytes(littleEndian(new byte[76]).putInt(0x06064b50).putLong(44).putInt(45<<16 | 45).putLong(0).putLong(n).putLong(n).putLong(size).putLong(list)
        .putInt(0x07064b50).putInt(0).putLong(list+size).putInt(1).array());
    }
    var small= (short)Math.min(n, 0xFFFF);
    out.writeBytes(littleEndian(new byte[22]).putInt(0x06054b50).putInt(0).putShort(small).putShort(small).putInt(size).putInt(list).array());
    var res= out.toByteArray();
    assert ReadZip.entries(res).size() == n;
    return res;
  }
  private static ByteBuffer littleEndian(byte[] bytes){ return ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN); }
}
