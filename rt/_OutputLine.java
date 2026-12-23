package _base;

final class _OutputLine implements OutputLine$16w$0{
  private final byte[] bytes;
  _OutputLine(byte[] bytes){ this.bytes= bytes; }
  @Override public Object imm$readStr$1(Object cleaner){ return TextCleaning.run(false, cleaner, bytes); }
  @Override public Object imm$readUStr$1(Object cleaner){ return TextCleaning.run(true, cleaner, bytes); }
  @Override public Object imm$readBytes$0(){
    var l= new java.util.ArrayList<Object>(bytes.length);
    for (var b : bytes){ l.add(Byte$o$0Instance.instance(b)); }
    return List$o$1Instance.wrap(l);
  }
}
