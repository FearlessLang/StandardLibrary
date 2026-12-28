package _base;

import io.github.humbleui.skija.Canvas;
import io.github.humbleui.skija.Image;
import io.github.humbleui.types.Rect;

interface Drawn{
  double width();
  double height();
  default int wide(){ return Image$1c$0Instance.side(Math.max(1, Math.round(width())), "image width"); }
  default int high(){ return Image$1c$0Instance.side(Math.max(1, Math.round(height())), "image height"); }
  int side(double own, int goal);
  Image pixels(int w, int h);
  default void drop(Image pixels){ pixels.close(); }
  void draw(Canvas cv, Rect to);
  Image icon();
}
