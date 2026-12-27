package _base;

record Svg$c$0Instance(byte[] text, double width, double height) implements Svg$c$0{
  @Override public Object imm$image$2(Object w, Object h){ return image(Image$1c$0Instance.widthVal(w), Image$1c$0Instance.heightVal(h)); }
  @Override public Object imm$imageToWidth$1(Object w){
    var newW= Image$1c$0Instance.side(AssetBytesRead.nat(w), "image width");
    return image(newW, Image$1c$0Instance.side(Math.max(1, Math.round(newW*height/width)), "image height"));
  }
  private Object image(int w, int h){
    Image$1c$0Instance.checkPixels(w, h);
    return new Image$1c$0Instance(SvgRead.draw(text, w, h));
  }
}
