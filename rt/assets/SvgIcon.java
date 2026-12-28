package _base;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.util.function.IntFunction;

import io.github.humbleui.skija.EncoderPNG;

public final class SvgIcon{
  /// The width and the height of the viewBox, then the PNG image of a side.
  /// Coordinator calls this method through a class loader: its types are types of the JDK.
  public static Object[] of(byte[] bytes){
    try{
      var svg= SvgRead.read("", new String(bytes, UTF_8));
      return new Object[]{svg.width(), svg.height(), (IntFunction<byte[]>)side -> png(svg, side)};
    }
    catch (Deterministic e){ throw new IllegalArgumentException(((Str$c$0Instance)e.i.imm$softMsg$0()).val()); }
  }
  private static byte[] png(Svg$c$0Instance svg, int side){
    try (var pixels= svg.pixels(side, side); var png= EncoderPNG.encode(pixels)){ return png.getBytes(); }
  }
}
