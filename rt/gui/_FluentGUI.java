package _base;

import java.awt.GraphicsEnvironment;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.stream.Stream;
import javax.swing.SwingUtilities;

import io.github.humbleui.skija.Bitmap;
import io.github.humbleui.skija.ColorAlphaType;
import io.github.humbleui.skija.ColorType;
import io.github.humbleui.skija.Image;
import io.github.humbleui.skija.ImageInfo;

public final class _FluentGUI implements CapGui$2s$0, Cloneable{
  static final List<String> desktops= Stream.of(Objects.requireNonNullElse(System.getenv("XDG_CURRENT_DESKTOP"), "").split(":")).map(d -> d.toLowerCase(Locale.ROOT)).toList();
  static final boolean gnome= desktops.contains("gnome");
  static final boolean iconSlots= gnome || desktops.contains("cosmic");
  static String mainName= "Fearless";
  static Object defaultIcon= IconsFearless$9kw$0.instance;
  String name= "Fearless App";
  enum Start{ window, maximised, undecorated, fullScreen }
  Start start= Start.window;
  double initialArea= 0.3;
  double minArea= 0.02;
  int opacityFloor= 255;
  String closeKey= "ESCAPE";
  String fullScreenKey= "CONTROL+SHIFT+F";

  private _FluentGUI set(Consumer<_FluentGUI> r){
    var res= copy();
    r.accept(res);
    return res;
  }
  private _FluentGUI copy(){
    try{ return (_FluentGUI) clone(); }
    catch (CloneNotSupportedException e){ throw new Error(e); }
  }
  private static String key(Object k){ return ((Str$c$0Instance)((KeyChord$b4$0) k).read$get$0()).val(); }
  private static List<Integer> parsed(String chord){
    var ks= chord.split("\\+");
    int mods= Arrays.stream(ks, 0, ks.length - 1).mapToInt(_FluentGUI::mask).sum();
    return List.of(_KeyNames$b4$0.codes.get(ks[ks.length - 1]), mods);
  }
  private static int mask(String modifier){
    return switch (modifier){
      case "CONTROL" -> InputEvent.CTRL_DOWN_MASK;
      case "ALT" -> InputEvent.ALT_DOWN_MASK;
      case "SHIFT" -> InputEvent.SHIFT_DOWN_MASK;
      default -> throw new AssertionError();
    };
  }
  static boolean chord(String chord, KeyEvent e){
    int all= InputEvent.CTRL_DOWN_MASK | InputEvent.ALT_DOWN_MASK | InputEvent.SHIFT_DOWN_MASK | InputEvent.META_DOWN_MASK | InputEvent.ALT_GRAPH_DOWN_MASK;
    return parsed(chord).equals(List.of(e.getKeyCode(), e.getModifiersEx() & all));
  }
  private static double area(Object f, String what){
    double v= ((Float$1c$0Instance) f).val();
    if (v > 0 && v <= 1){ return v; }
    throw Util.detErr(what+"("+v+") is out of range: it is a fraction of the screen area, so it must be more than 0.0 and at most 1.0");
  }
  @Override public Object mut$iso$0(){ return this; }
  @Override public Object mut$close$0(){ return this; }
  @Override public Object mut$screenWidth$0(){ return Scopes.w(screen().width); }
  @Override public Object mut$screenHeight$0(){ return Scopes.h(screen().height); }
  private static void needsScreen(){ if (GraphicsEnvironment.isHeadless()){ throw Util.nonDetErr("This system has no screen."); } }
  private static java.awt.Rectangle screen(){
    needsScreen();
    return GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice().getDefaultConfiguration().getBounds();
  }
  @Override public Object mut$uName$1(Object u){
    var s= Scopes.ustr(u);
    var b= Scopes.newline(s);
    if (b != null){ throw Util.detErr("The new name of this CapGui has "+b+": the name of a CapGui is what the title bar, the taskbar and the task switcher show, on one line"); }
    if (!s.codePoints().allMatch(_FluentGUI::invisible)){ return set(g -> g.name = s); }
    var shown= ((Str$c$0Instance)((UStr$s$0Instance) u).imm$escape$0()).val();
    throw Util.detErr("The name "+shown+" is blank: the name of a CapGui is what the title bar, the taskbar and the task switcher show, so it needs a visible character");
  }
  private static boolean invisible(int c){
    var t= Character.getType(c);
    return Character.isSpaceChar(c) || t == Character.FORMAT || t == Character.CONTROL;
  }
  @Override public Object mut$startAsWindow$1(Object f){ return start(f, Start.window, "CapGui.startAsWindow"); }
  @Override public Object mut$startMaximised$0(){ return set(g -> g.start = Start.maximised); }
  @Override public Object mut$startUndecorated$1(Object f){ return start(f, Start.undecorated, "CapGui.startUndecorated"); }
  @Override public Object mut$startFullScreen$0(){ return set(g -> g.start = Start.fullScreen); }
  private _FluentGUI start(Object f, Start s, String what){
    double v= area(f, what);
    if (v < minArea){ throw Util.detErr(what+"("+v+") is less than CapGui.minArea("+minArea+") of this CapGui: the picture always covers at least minArea of the screen area, so the window cannot open covering only "+v+" of it. Lower CapGui.minArea first"); }
    var res= set(g -> g.start = s);
    res.initialArea = v;
    return res;
  }
  @Override public Object mut$minArea$1(Object f){
    double v= area(f, "CapGui.minArea");
    var sized= start == Start.window || start == Start.undecorated;
    if (sized && v > initialArea){ throw Util.detErr("CapGui.minArea("+v+") is more than the initial area "+initialArea+" of this CapGui: the picture always covers at least minArea of the screen area, so the window could not open covering only "+initialArea+" of it. Raise the initial area with CapGui.startAsWindow or CapGui.startUndecorated first"); }
    return set(g -> g.minArea = v);
  }
  @Override public Object mut$opacityFloor$1(Object a){ return set(g -> g.opacityFloor = Scopes.alpha(a)); }
  @Override public Object mut$closeKey$1(Object k){
    var v= key(k);
    if (parsed(v).equals(parsed(fullScreenKey))){ throw Util.detErr("CapGui.closeKey("+v+") is the full screen key of this CapGui: one key press cannot both ask to close the window and toggle full screen. Change CapGui.fullScreenKey first"); }
    return set(g -> g.closeKey = v);
  }
  @Override public Object mut$fullScreenKey$1(Object k){
    var v= key(k);
    if (parsed(v).equals(parsed(closeKey))){ throw Util.detErr("CapGui.fullScreenKey("+v+") is the close key of this CapGui: one key press cannot both ask to close the window and toggle full screen. Change CapGui.closeKey first"); }
    return set(g -> g.fullScreenKey = v);
  }
  @Override public Object mut$run$1(Object o){
    var f= (Consumer$ao$1) o;
    needsScreen();
    if (SwingUtilities.isEventDispatchThread()){
      throw new IllegalStateException("FluentGUI.run must not be called from the EDT");
    }
    Desk.nonReparenting();
    var done= new CompletableFuture<Void>();
    var fb= new _Frame(done, this);
    try{
      f.mut$accept$1(fb);
      fb.changeOnEdt(fb::start);
    }
    catch (Throwable e){ fb.guiRun.abortBeforeStart(e); }// Throwable: sneaky throws exist
    try{ done.join(); }
    catch (Throwable e){ throw Util.asFearlessError(e); }
    return Void$o$0.instance;
  }
  public static void startMain(String name, Object icon){
    mainName = name.substring(name.lastIndexOf('.')+1);
    defaultIcon = icon;
    if (gnome){ IconSlots.refill(); }
  }
  static String defaultIconPath(){ return (defaultIcon instanceof SvgFile$5k$0 f ? AssetBytesRead.str(f.imm$path$0()) : AssetBytesRead.str(((ImageFile$lk$0) defaultIcon).imm$path$0())).substring("fear:/".length()); }
  static BufferedImage defaultAwtIcon(){
    var icon= drawn(defaultIcon);
    var pixels= icon.icon();
    try{ return awtIcon(pixels); }
    finally{ icon.drop(pixels); }
  }
  static Drawn drawn(Object i){
    if (i instanceof SvgFile$5k$0 f){
      var path= AssetBytesRead.str(f.imm$path$0());
      return SvgRead.read("Resource with path "+path.substring("fear:".length())+"\n", new String(AssetBytesRead.bytes(path, AssetBytesRead.str(f.imm$diskPath$0()), AssetBytesRead.str(f.imm$zipSteps$0()), AssetBytesRead.str(f.imm$zipEntry$0())), StandardCharsets.UTF_8));
    }
    var f= (ImageFile$lk$0) i;
    return (Drawn) AssetImageRead.readImage(AssetBytesRead.str(f.imm$path$0()), AssetBytesRead.str(f.imm$diskPath$0()), AssetBytesRead.str(f.imm$zipSteps$0()), AssetBytesRead.str(f.imm$zipEntry$0()), Scopes.maxImagePixels);
  }
  static BufferedImage awtIcon(Image image){
    try (var bm= new Bitmap()){
      bm.allocPixels(new ImageInfo(image.getWidth(), image.getHeight(), ColorType.BGRA_8888, ColorAlphaType.PREMUL));
      image.readPixels(bm);
      var res= new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_ARGB_PRE);
      bm.peekPixels().getBuffer().order(ByteOrder.LITTLE_ENDIAN).asIntBuffer().get(((DataBufferInt) res.getRaster().getDataBuffer()).getData());
      return res;
    }
  }
}
