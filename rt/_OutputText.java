package _base;

final class _OutputText implements OutputText$16w$0{
  private final byte[] bytes;
  _OutputText(byte[] bytes){ this.bytes= bytes; }
  @Override public Object imm$readStr$1(Object cleaner){ return TextCleaning.run(false, cleaner, bytes); }
  @Override public Object imm$readUStr$1(Object cleaner){ return TextCleaning.run(true, cleaner, bytes); }
  @Override public Object imm$readBytes$0(){ return Byte$o$0Instance.wrapAll(bytes); }
}
