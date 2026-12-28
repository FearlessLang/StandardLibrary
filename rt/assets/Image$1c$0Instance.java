package _base;

import java.util.function.Consumer;

import io.github.humbleui.skija.Bitmap;
import io.github.humbleui.skija.Canvas;
import io.github.humbleui.skija.Image;
import io.github.humbleui.skija.ImageInfo;
import io.github.humbleui.skija.Paint;
import io.github.humbleui.skija.Surface;
import io.github.humbleui.types.IRect;
import io.github.humbleui.types.Rect;

final class Image$1c$0Instance implements Image$1c$0, Drawn{
  final Image image;
  Image$1c$0Instance(Image image){ this.image= image; }

  @Override public Object read$width$0(){ return width(image.getWidth()); }
  @Override public Object read$height$0(){ return height(image.getHeight()); }

  @Override public double width(){ return image.getWidth(); }
  @Override public double height(){ return image.getHeight(); }
  @Override public int side(double own, int goal){ return Sk.halvedSide((int)own, goal); }
  @Override public Image pixels(int w, int h){ return Sk.halved(image, w, h); }
  @Override public void drop(Image pixels){ if (pixels != image){ pixels.close(); } }
  @Override public void draw(Canvas cv, Rect to){
    var k= new Sk.Kept();
    Sk.image(cv, this, k, to, to);
    drop(k.image);
    k.paint.close();
  }
  @Override public Image icon(){
    int w= image.getWidth();
    int h= image.getHeight();
    if (w != h || w < 64 || w > 1024){ throw Util.detErr("Frame.icon is given an image of " + w + "x" + h + " pixels: the icon of a window is a square image with a side from 64 to 1024 pixels. Image.scale gives an image of another size"); }
    return image;
  }

  @Override public Object imm$scale$2(Object w, Object h){
    return scaled(widthVal(w), heightVal(h));
  }
  @Override public Object imm$scaleToWidth$p1$1(Object w){
    var newW= widthVal(w);
    return scaled(newW, side(proportional(image.getHeight(), newW, image.getWidth()), "image height"));
  }
  @Override public Object imm$scaleToHeight$p1$1(Object h){
    var newH= heightVal(h);
    return scaled(side(proportional(image.getWidth(), newH, image.getHeight()), "image width"), newH);
  }
  @Override public Object read$color$2(Object x, Object y){
    try (var b= new Bitmap()){
      b.allocN32Pixels(1, 1);
      image.readPixels(b, pixel(((XInt$s$0) x).read$get$0(), image.getWidth(), "x"), pixel(((YInt$s$0) y).read$get$0(), image.getHeight(), "y"));
      int c= b.getColor(0, 0);
      return Color$1c$0.instance.imm$$hash$4(Red$c$0.instance.read$$hash$1(byt(c >>> 16)), Green$1c$0.instance.read$$hash$1(byt(c >>> 8)), Blue$o$0.instance.read$$hash$1(byt(c)), Alpha$1c$0.instance.read$$hash$1(byt(c >>> 24)));
    }
  }
  @Override public Object imm$crop$4(Object x, Object y, Object w, Object h){
    var cw= cropSide(Util.natToLong(((WidthNat$as$0) w).read$get$0()), image.getWidth(), "width");
    var ch= cropSide(Util.natToLong(((HeightNat$lg$0) h).read$get$0()), image.getHeight(), "height");
    var cx= cropStart(((XInt$s$0) x).read$get$0(), cw, image.getWidth(), "x", "width");
    var cy= cropStart(((YInt$s$0) y).read$get$0(), ch, image.getHeight(), "y", "height");
    return new Image$1c$0Instance(image.makeSubset(IRect.makeXYWH(cx, cy, cw, ch)));
  }
  private static int cropSide(long n, int side, String what){
    if (Long.compareUnsigned(n, side) > 0){ throw Util.detErr("crop " + what + " " + Long.toUnsignedString(n) + " is too large; it must be <= " + side); }
    return side(n, "crop " + what);
  }
  private static int cropStart(Object c, int extent, int side, String what, String extentName){
    long v= Util.intToLong(c);
    if (v < 0 || v > side - extent){ throw Util.detErr("crop " + what + " " + v + " is out of range; with " + extentName + " " + extent + " it must be between 0 and " + (side - extent)); }
    return (int) v;
  }
  private static Object byt(int c){ return Byte$o$0Instance.instance((byte) c); }
  private static int pixel(Object c, int side, String what){
    long v= Util.intToLong(c);
    if (v < 0 || v >= side){ throw Util.detErr("pixel " + what + " " + v + " is out of range; it must be between 0 and " + (side - 1)); }
    return (int) v;
  }
  @Override public Object imm$paint$1(Object p){ return painted(image.getWidth(), image.getHeight(), cv -> cv.drawImage(image, 0, 0), p); }
  private static Image$1c$0Instance painted(int w, int h, Consumer<Canvas> start, Object p){
    try (var paint= new Paint().setAntiAlias(true); var surf= Surface.makeRaster(ImageInfo.makeN32Premul(w, h))){
      var cv= surf.getCanvas();
      start.accept(cv);
      var g= new CGraphicsCtx(cv, Scopes.time(0), width(w), height(h), paint, (Color$1c$0) Color$1c$0.instance);
      ((Painter$5c$0) p).imm$run$1(g);
      return new Image$1c$0Instance(surf.makeImageSnapshot());
    }
  }
  static ImageBuilder$4sg$0 builder(Object w, Object h, Object background){
    var iw= widthVal(w);
    var ih= heightVal(h);
    checkPixels(iw, ih);
    var bg= Sk.color((Color$1c$0) background);
    return new ImageBuilder$4sg$0(){ @Override public Object imm$paint$1(Object p){ return painted(iw, ih, cv -> cv.clear(bg), p); } };
  }

  private Image$1c$0Instance scaled(int w, int h){
    checkPixels(w, h);
    return new Image$1c$0Instance(Sk.scaled(image, w, h));
  }
  static void checkPixels(int w, int h){
    long pixels= (long)w*h;
    if (pixels > Scopes.maxImagePixels){ throw Util.detErr("image "+w+" x "+h+" has "+pixels+" pixels; it must have <= "+Scopes.maxImagePixels); }
  }
  private static long proportional(int oldOther, int newMain, int oldMain){
    return Math.max(1, ((long)oldOther*newMain + oldMain/2L)/oldMain);
  }
  static WidthNat$as$0 width(int n){
    return (WidthNat$as$0)WidthNat$as$0.instance.read$$hash$1(Nat$c$0Instance.instance(n));
  }
  static HeightNat$lg$0 height(int n){
    return (HeightNat$lg$0)HeightNat$lg$0.instance.read$$hash$1(Nat$c$0Instance.instance(n));
  }
  static int widthVal(Object o){
    return side(Util.natToLong(((WidthNat$as$0)o).read$get$0()), "image width");
  }
  static int heightVal(Object o){
    return side(Util.natToLong(((HeightNat$lg$0)o).read$get$0()), "image height");
  }
  static int side(long n, String what){
    if (n == 0){ throw Util.detErr(what+" 0 is too small; it must be >= 1"); }
    return Scopes.extent(n, what);
  }
}
