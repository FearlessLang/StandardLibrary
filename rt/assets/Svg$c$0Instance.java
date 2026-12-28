package _base;

import io.github.humbleui.skija.Canvas;
import io.github.humbleui.skija.Image;
import io.github.humbleui.types.Rect;

final class Svg$c$0Instance implements Svg$c$0, Drawn{
  private static final int largest= 2048;
  private final byte[] text;
  private final double width;
  private final double height;
  private Sk.Kept kept;
  Svg$c$0Instance(byte[] text, double width, double height){ this.text= text; this.width= width; this.height= height; }
  @Override public Object read$width$0(){ return Image$1c$0Instance.width(wide()); }
  @Override public Object read$height$0(){ return Image$1c$0Instance.height(high()); }
  @Override public Object imm$image$2(Object w, Object h){ return image(Image$1c$0Instance.widthVal(w), Image$1c$0Instance.heightVal(h)); }
  @Override public Object imm$imageToWidth$1(Object w){
    var newW= Image$1c$0Instance.side(AssetBytesRead.nat(w), "image width");
    return image(newW, Image$1c$0Instance.side(Math.max(1, Math.round(newW*height/width)), "image height"));
  }
  private Object image(int w, int h){
    Image$1c$0Instance.checkPixels(w, h);
    return new Image$1c$0Instance(SvgRead.draw(text, w, h, w, h));
  }
  @Override public double width(){ return width; }
  @Override public double height(){ return height; }
  @Override public int side(double own, int goal){ return Math.min(goal, largest); }
  @Override public Image pixels(int w, int h){ return SvgRead.draw(text, width, height, side(width, w), side(height, h)); }
  @Override public synchronized void draw(Canvas cv, Rect to){
    if (kept == null){ kept = new Sk.Kept(); }
    Sk.image(cv, this, kept, to, to);
  }
  @Override public Image icon(){
    if (width != height){ throw Util.detErr("Frame.icon is given an SVG with a viewBox of "+number(width)+" x "+number(height)+": the icon of a window is square"); }
    return pixels(256, 256);
  }
  private static String number(double d){ return d == Math.rint(d) ? ""+(long)d : ""+d; }
}
