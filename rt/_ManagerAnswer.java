package _base;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

/// What fearlessMessage prints, as the words and the text between them: a zero byte followed by a zero byte is one zero byte of the text,
/// and a zero byte followed by another byte starts a word, which ends at the next zero byte.
final class _ManagerAnswer{
  sealed interface Token{}
  record Word(String text) implements Token{}
  record Text(byte[] bytes) implements Token{}
  private final InputStream in;
  _ManagerAnswer(InputStream in){ this.in= new BufferedInputStream(in){
    /// BufferedInputStream asks the system each time, also when its buffer is not empty: this is slow on Windows.
    @Override public synchronized int available() throws IOException{ return pos < count ? count - pos : super.available(); }
  }; }
  private int read(){
    try{ return in.read(); }
    catch (IOException _){ return -1; }
  }
  private int available(){
    try{ return in.available(); }
    catch (IOException _){ return 0; }
  }
  /// null at the end of the answer; a word that the end of the answer cuts is not a word
  Token next(){
    var first= read();
    if (first < 0){ return null; }
    var res= new ByteArrayOutputStream();
    if (first != 0){ return text(res, first); }
    var second= read();
    if (second == 0){ return text(res, 0); }
    var b= second;
    for (; b > 0; b = read()){ res.write(b); }
    return b == 0 ? new Word(res.toString(UTF_8)) : null;
  }
  private Text text(ByteArrayOutputStream res, int first){
    res.write(first);
    while (available() > 0 && res.size() < 8192){
      in.mark(2);
      var b= read();
      if (b != 0){ res.write(b); continue; }
      if (read() == 0){ res.write(0); continue; }
      reset();
      break;
    }
    return new Text(res.toByteArray());
  }
  private void reset(){
    try{ in.reset(); }
    catch (IOException e){ throw new java.io.UncheckedIOException(e); }
  }
}
