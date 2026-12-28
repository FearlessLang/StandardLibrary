package _base;

import java.awt.Dimension;
import java.awt.Point;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;

import io.github.humbleui.skija.Bitmap;
import io.github.humbleui.skija.Canvas;
import io.github.humbleui.skija.ColorAlphaType;
import io.github.humbleui.skija.ColorType;
import io.github.humbleui.skija.ImageInfo;
import io.github.humbleui.skija.Paint;
import io.github.humbleui.skija.Path;
import io.github.humbleui.skija.PathBuilder;
import io.github.humbleui.skija.PathOp;
import io.github.humbleui.skija.Surface;
import io.github.humbleui.types.RRect;
import io.github.humbleui.types.Rect;

import static _base.Scopes.*;

// The single Swing component class behind every widget. It never paints its
// own pixels (only the surface of the frame blits the frame image) and never has
// AWT mouse listeners: all mouse input is received by the surface and
// routed by SkMouse. No listeners on children means AWT never synthesizes
// enter/exit/disarm noise for them.
@SuppressWarnings("serial")
final class SkComponent extends JComponent{
  final AWidget w;
  SkComponent(AWidget w){
    this.w= w;
    setOpaque(false);
    setFocusable(false);
  }
  @Override public void doLayout(){ w.placeChildren(); }
}

final class _Button extends ACaption implements Button$2o$0{
  MF$7$1 action;// EDT confined
  // Bevel path cache, used and maintained by sk; EDT confined. The
  // paths depend only on (width, height, radius, bevel depth), so a stable
  // button costs zero path allocations per frame. Stale paths of discarded
  // buttons are reclaimed by Skija's cleaner.
  private Path bevelTl, bevelBr;
  private int bevelW= -1, bevelH= -1, bevelR= -1, bevelD= -1;

  _Button(_Frame frame){
    super(frame);
    background = (Color$1c$0) Color$1c$0.instance.imm$rgb$3(n(190), n(190), n(190));
    bg = Sk.color(background);
  }

  @Override public Object mut$action$1(Object r){
    return onEdt(() -> action = (MF$7$1) r);
  }
  @Override void sk(Canvas cv){
    int w= component.getWidth(), h= component.getHeight();
    if (w <= 0 || h <= 0){ return; }
    boolean down= frame.mouse.down(this);
    boolean over= !down && frame.mouse.over(this);
    float r= Math.min(radius, Math.min(w, h) / 2f);
    int d= bevel(w, h, (int) r);
    int center= baseColor(bg, over, down);
    int light= mix(center, 0xFFFFFFFF, 45);
    int dark= mix(center, 0xFF000000, 45);
    Sk.paint.setColor(center);
    Sk.rrect(cv, 0, 0, w, h, r, Sk.paint);
    if (d > 0){
      // The bevel paths depend only on (w, h, radius, d) and are cached on
      // the button: a stable button costs zero path allocations per frame.
      if (bevelW != w || bevelH != h || bevelR != radius || bevelD != d){
        if (bevelTl != null){ bevelTl.close(); bevelBr.close(); }
        Path o= Path.makeRRect(RRect.makeXYWH(0, 0, w, h, r));
        Path i= Path.makeRRect(RRect.makeXYWH(d, d, w - 2f * d, h - 2f * d, Math.max(0, r - d)));
        var pb= new PathBuilder();
        pb.moveTo(0, h);
        pb.lineTo(w, 0);
        pb.lineTo(0, 0);
        pb.closePath();
        Path diag= pb.build();
        Path ring= Path.makeCombining(o, i, PathOp.DIFFERENCE);
        bevelTl = Path.makeCombining(ring, diag, PathOp.INTERSECT);
        bevelBr = Path.makeCombining(ring, diag, PathOp.DIFFERENCE);
        assert ring != null && bevelTl != null && bevelBr != null;
        for (Path p : new Path[]{ o, i, diag, ring }){ p.close(); }
        bevelW = w;
        bevelH = h;
        bevelR = radius;
        bevelD = d;
      }
      Sk.paint.setColor(down ? dark : light);
      cv.drawPath(bevelTl, Sk.paint);
      Sk.paint.setColor(down ? light : dark);
      cv.drawPath(bevelBr, Sk.paint);
    }
    int shift= down && d > 0 ? Math.max(1, d / 2) : 0;
    skText(cv, shift, shift);
  }
  private int bevel(int w, int h, int r){
    int d= Math.max(3, Math.min(8, Math.min(w, h) / 9));
    d = Math.min(d, Math.min(Math.min(left, right), Math.min(top, bottom)));
    d = Math.min(d, Math.min(w, h) / 2);
    return r > 0 ? Math.min(d, r) : d;
  }
  private static int baseColor(int c, boolean over, boolean down){
    if (over){ c = mix(c, 0xFFFFFFFF, 12); }
    if (down){ c = mix(c, 0xFF000000, 16); }
    return c;
  }
  private static int mix(int a, int b, int p){
    int res= 0;
    for (int s= 0; s < 32; s += 8){ res |= ((a >>> s & 255) * (100 - p) + (b >>> s & 255) * p) / 100 << s; }
    return res;
  }
}

final class _Label extends ACaption implements Label$1c$0{
  _Label(_Frame frame){ super(frame); }

  @Override void sk(Canvas cv){
    Sk.background(cv, this);
    skText(cv, 0, 0);
  }
}

final class _Picture extends AWidget implements Picture$5c$0{
  Drawn image;
  final Sk.Kept kept= new Sk.Kept();
  boolean keepAspect= true;
  boolean byHeight;

  _Picture(_Frame frame){ super(frame); }

  @Override Dimension need(){
    return edged(image == null ? new Dimension() : new Dimension(image.wide(), image.high()));
  }
  @Override void fit(){
    if (!keepAspect || image == null){ return; }
    if (byHeight){ width = extent(edgeW() + Math.round((height - edgeH()) * image.width() / image.height()), "keepAspect width"); return; }
    height = extent(edgeH() + Math.round((width - edgeW()) * image.height() / image.width()), "keepAspect height");
  }
  @Override void sk(Canvas cv){
    Sk.background(cv, this);
    if (image == null){ return; }
    int cw= viewW();
    int ch= viewH();
    float s= Math.min((float) (cw / image.width()), (float) (ch / image.height()));
    float iw= keepAspect ? (float) (image.width() * s) : cw;
    float ih= keepAspect ? (float) (image.height() * s) : ch;
    int save= cv.save();
    Sk.clip(cv, left, top, cw, ch, Math.min(radius, Math.min(cw, ch) / 2f));
    Sk.image(cv, image, kept, Rect.makeXYWH(left + (cw - iw) / 2, top + (ch - ih) / 2, iw, ih), Rect.makeXYWH(left, top, cw, ch));
    cv.restoreToCount(save);
  }
  @Override public Object mut$image$1(Object i){
    var img= (Drawn) i;
    int w= img.wide();
    int h= img.high();
    return reStyle(() -> { image = img; kept.image = null; grow(w + edgeW(), h + edgeH()); });
  }
  @Override public Object mut$keepAspect$1(Object b){ return reStyle(() -> keepAspect = Util.isTrue(b)); }
  @Override public Object mut$keepAspect$0(){ return Util.bool(keepAspect); }
  @Override public Object mut$width$p1$1(Object w){ byHeight = false; return super.mut$width$p1$1(w); }
  @Override public Object mut$height$p1$1(Object h){ byHeight = true; return super.mut$height$p1$1(h); }
}

// Flow layout with lines centered on the cross axis and the block of lines
// centered on the flow axis. Insets and gaps are read live from the owning
// widget, like MutableBorderLayout. Three independent knobs, all read live
// from `gap` (the _Pane):
//  - gap.vertical: flow axis. false (default) flows left-to-right and
//    stacks rows top-to-bottom; true flows top-to-bottom and stacks columns
//    left-to-right.
//  - gap.minPerLine, gap.maxPerLine: line length. A line breaks after
//    maxPerLine children, and after at least minPerLine children when the
//    next child would overflow the size of the container along the flow axis.
//  - gap.centered: false places the lines, the block of lines and each child
//    in its line at the start (left, top) instead of centering them.
// Every child keeps its own size; a child with fill takes the whole flow
// axis of the container. Laying out never changes the size of the container;
// natural is the size .pack gives it: lines broken only at maxPerLine.
final class _Pane extends AContainer implements Pane$o$0{
  boolean vertical= false;
  long minPerLine= 1;
  long maxPerLine= 0xFFFF_FFFF_FFFF_FFFFL;
  boolean lineScroll;
  boolean stackScroll;
  boolean centered= true;

  _Pane(_Frame frame){ super(frame); }
  @Override Dimension need(){ return edged(size(lines(Integer.MAX_VALUE, 0), 0)); }
  @Override void placeChildren(){
    int avail= vertical ? viewH() : viewW();
    var ls= lines(avail, avail);
    var all= size(ls, avail);
    contentW = all.width;
    contentH = all.height;
    scrollX = Math.clamp(scrollX, 0, maxScrollX());
    scrollY = Math.clamp(scrollY, 0, maxScrollY());
    int x= left - scrollX + half(viewW() - all.width);
    int y= top - scrollY + half(viewH() - all.height);
    for (var l : ls){
      var ln= lineSize(l, avail);
      if (vertical){ y = top - scrollY + half(viewH() - ln.height); }
      else{ x = left - scrollX + half(viewW() - ln.width); }
      for (var c : l){
        var d= size(c, avail);
        c.component.setBounds(vertical ? x + half(ln.width - d.width) : x, vertical ? y : y + half(ln.height - d.height), d.width, d.height);
        if (vertical){ y += d.height + heightGap; }
        else{ x += d.width + widthGap; }
      }
      if (vertical){ x += ln.width + widthGap; }
      else{ y += ln.height + heightGap; }
    }
  }
  private int half(int space){ return centered ? Math.max(0, space) / 2 : 0; }
  // Groups the visible children into lines, greedily: a line breaks before
  // the next child when it holds maxPerLine children, or when it holds at
  // least minPerLine children and the next child would make it longer than
  // availPrimary along the flow axis. A line holding minPerLine children
  // longer than availPrimary clips.
  private List<List<AWidget>> lines(int availPrimary, int fillTo){
    int gap= vertical ? heightGap : widthGap;
    var res= new ArrayList<List<AWidget>>();
    int at= 0;
    for (var c : children()){
      var d= size(c, fillTo);
      int next= at + gap + (vertical ? d.height : d.width);
      int n= res.isEmpty() ? 0 : res.getLast().size();
      boolean full= Long.compareUnsigned(n, maxPerLine) >= 0;
      boolean noRoom= Long.compareUnsigned(n, minPerLine) >= 0 && next > availPrimary;
      if (n == 0 || full || noRoom){ res.add(new ArrayList<>()); next -= at + gap; }
      res.getLast().add(c);
      at = next;
    }
    return res;
  }
  private Dimension size(AWidget c, int fillTo){
    if (!c.fill){ return c.own(); }
    return vertical ? new Dimension(c.width, Math.max(c.height, fillTo)) : new Dimension(Math.max(c.width, fillTo), c.height);
  }
  private Dimension lineSize(List<AWidget> l, int fillTo){ return line(vertical, vertical ? heightGap : widthGap, l.stream().map(c -> size(c, fillTo)).toList()); }
  private Dimension size(List<List<AWidget>> ls, int fillTo){ return line(!vertical, vertical ? widthGap : heightGap, ls.stream().map(l -> lineSize(l, fillTo)).toList()); }
  @Override public Object mut$button$1(Object s){ return add(s, _Button::new); }
  @Override public Object mut$label$1(Object s){ return add(s, _Label::new); }
  @Override public Object mut$picture$1(Object s){ return add(s, _Picture::new); }
  @Override public Object mut$pane$1(Object s){ return add(s, _Pane::new); }
  @Override public Object mut$border$1(Object s){ return add(s, _Border::new); }
  @Override public Object mut$split$0(){ return _RegionFiller.split(frame, this::add); }
  @Override public Object mut$textField$1(Object s){ return add(s, _TextField::new); }
  @Override public Object mut$uTextField$1(Object s){ return add(s, _UTextField::new); }
  @Override public Object mut$textArea$1(Object s){ return add(s, _TextArea::new); }
  @Override public Object mut$uTextArea$1(Object s){ return add(s, _UTextArea::new); }
  @Override public Object mut$sections$1(Object s){ return add(s, _Sections::new); }
  @Override public Object mut$clear$0(){
    return reStyle(() -> {
      // Removed widgets get no Exited events (DOM semantics: removal is not
      // an exit); SkMouse just forgets its references into the subtrees.
      // Handler tasks already queued for removed widgets are skipped.
      for (var c : children()){ detach(c); }
    });
  }
  @Override public Object mut$lineScroll$1(Object b){ return reStyle(() -> lineScroll = Util.isTrue(b)); }
  @Override public Object mut$stackScroll$1(Object b){ return reStyle(() -> stackScroll = Util.isTrue(b)); }
  @Override public Object mut$centered$1(Object b){ return reStyle(() -> centered = Util.isTrue(b)); }
  @Override boolean barRight(){ return vertical ? lineScroll : stackScroll; }
  @Override boolean barBottom(){ return vertical ? stackScroll : lineScroll; }
  @Override Rectangle clip(AWidget k){ return barRight() || barBottom() ? view() : null; }
  @Override public Object mut$horizontal$0(){ return reStyle(() -> vertical = false); }
  @Override public Object mut$vertical$0(){ return reStyle(() -> vertical = true); }
  @Override public Object mut$minPerLine$1(Object n){
    long v= perLine(n, "minPerLine");
    return reStyle(() -> {
      if (Long.compareUnsigned(v, maxPerLine) > 0){ throw Util.detErr("minPerLine " + Long.toUnsignedString(v) + " is more than maxPerLine " + Long.toUnsignedString(maxPerLine) + " of this Pane: no line can hold at least " + Long.toUnsignedString(v) + " children and at most " + Long.toUnsignedString(maxPerLine)); }
      minPerLine = v;
    });
  }
  @Override public Object mut$maxPerLine$1(Object n){
    long v= perLine(n, "maxPerLine");
    return reStyle(() -> {
      if (Long.compareUnsigned(v, minPerLine) < 0){ throw Util.detErr("maxPerLine " + Long.toUnsignedString(v) + " is less than minPerLine " + Long.toUnsignedString(minPerLine) + " of this Pane: no line can hold at least " + Long.toUnsignedString(minPerLine) + " children and at most " + Long.toUnsignedString(v)); }
      maxPerLine = v;
    });
  }
  private static long perLine(Object n, String what){
    long v= Util.natToLong(n);
    if (v == 0){ throw Util.detErr(what + " 0 is too small; it must be >= 1: every line holds at least one child"); }
    return v;
  }
}

final class _Border extends AContainer implements Border$2o$0{
  final HashMap<String,AWidget> slots= new HashMap<>();

  _Border(_Frame frame){ super(frame); }
  @Override Dimension need(){
    var rows= new ArrayList<>(own("north", "south"));
    var middle= own("west", "center", "east");
    if (!middle.isEmpty()){ rows.add(line(false, widthGap, middle)); }
    return edged(line(true, heightGap, rows));
  }
  private List<Dimension> own(String... where){ return Stream.of(where).map(slots::get).filter(Objects::nonNull).map(AWidget::own).toList(); }
  @Override void placeChildren(){
    var north= slots.get("north");
    var south= slots.get("south");
    var west= slots.get("west");
    var east= slots.get("east");
    var center= slots.get("center");
    int x= left;
    int y= top;
    int r= component.getWidth() - right;
    int b= component.getHeight() - bottom;
    if (north != null){ north.place(new Rectangle(x, y, r - x, north.height), true, false); y += north.height + heightGap; }
    if (south != null){ south.place(new Rectangle(x, b - south.height, r - x, south.height), true, false); b -= south.height + heightGap; }
    if (west != null){ west.place(new Rectangle(x, y, west.width, b - y), false, true); x += west.width + widthGap; }
    if (east != null){ east.place(new Rectangle(r - east.width, y, east.width, b - y), false, true); r -= east.width + widthGap; }
    if (center != null){ center.place(new Rectangle(x, y, r - x, b - y), true, true); }
  }
  private Object slot(String where){ return new _RegionFiller(frame, (s, make) -> put(frame.build(s, make), c -> slots.put(where, c))); }
  @Override public Object mut$north$0(){ return slot("north"); }
  @Override public Object mut$south$0(){ return slot("south"); }
  @Override public Object mut$east$0(){ return slot("east"); }
  @Override public Object mut$west$0(){ return slot("west"); }
  @Override public Object mut$center$0(){ return slot("center"); }
}

@SuppressWarnings("serial")
final class _Split extends AContainer implements Split$1c$0{
  boolean vertical;
  boolean draggable= true;
  int[] positions;

  _Split(_Frame frame, int regions){
    super(frame);
    positions = IntStream.range(0, regions - 1).map(i -> i * bar).toArray();
  }
  @Override void placeChildren(){
    for (var k : children()){ k.place(region(k), true, true); }
  }
  int span(){ return vertical ? viewH() : viewW(); }
  @Override Rectangle region(AWidget k){
    int i= indexOf(k);
    return along(i == 0 ? 0 : positions[i - 1] + bar, i == positions.length ? span() : positions[i]);
  }
  Rectangle along(int from, int to){
    int s= span();
    int a= Math.min(from, s);
    int b= Math.min(to, s);
    return vertical ? new Rectangle(left, top + a, viewW(), b - a) : new Rectangle(left + a, top, b - a, viewH());
  }
  Rectangle divider(int i){ return along(positions[i], positions[i] + bar); }
  int dividerAt(Point p){ return IntStream.range(0, positions.length).filter(i -> divider(i).contains(p)).findFirst().orElse(-1); }
  void drag(int i, int[] from, int want){
    int m= from.length;
    int end= Math.max(span(), from[m - 1] + bar);
    int hi= end - (m - i) * bar;
    int q= Math.clamp(want, i * bar, Math.min(hi, Math.max(from[i], span() - bar)));
    for (int j= 0; j < m; j += 1){
      int tail= end - (m - j) * bar;
      positions[j] = j < i ? j * bar + scale(from[j] - j * bar, q - i * bar, from[i] - i * bar)
        : j == i ? q
        : tail - scale(tail - from[j], hi - q, hi - from[i]);
    }
    relayout();
  }
  static int scale(int v, int to, int from){ return (int) Math.round((double) v * to / from); }
  @Override Dimension need(){ return edged(line(vertical, bar, children().stream().map(AWidget::own).toList())); }
  @Override public Object mut$pack$0(){
    return reStyle(() -> {
      frame.mouse.stopDividing(this);
      int at= 0;
      for (int i= 0; i < positions.length; i += 1){
        var o= child(i).own();
        at += vertical ? o.height : o.width;
        positions[i] = at;
        at += bar;
      }
      super.mut$pack$0();
    });
  }
  @Override void skOver(Canvas cv){
    for (int i= 0; i < positions.length; i += 1){ skDivider(cv, divider(i)); }
  }
  void skDivider(Canvas cv, Rectangle d){
    if (d.isEmpty()){ return; }
    Sk.paint.setColor(fg & 0xFFFFFF | 0x30000000);
    Sk.rect(cv, d.x, d.y, d.width, d.height, Sk.paint);
    if (!draggable){ return; }
    int t= Math.max(1, (vertical ? d.height : d.width) / 3);
    float l= Math.min(vertical ? d.width : d.height, 30);
    Sk.paint.setColor(fg & 0xFFFFFF | 0xA0000000);
    float cx= d.x + d.width / 2f;
    float cy= d.y + d.height / 2f;
    float gw= vertical ? l : t;
    float gh= vertical ? t : l;
    Sk.rrect(cv, cx - gw / 2, cy - gh / 2, gw, gh, t / 2f, Sk.paint);
  }
  @Override void growFor(AWidget k){
    int bars= positions.length * bar;
    grow(k.width + edgeW() + (vertical ? 0 : bars), k.height + edgeH() + (vertical ? bars : 0));
  }
  Object axis(boolean v){
    return reStyle(() -> {
      vertical = v;
      frame.mouse.stopDividing(this);
      for (var c : children()){ growFor(c); }
    });
  }
  @Override public Object mut$horizontal$0(){ return axis(false); }
  @Override public Object mut$vertical$0(){ return axis(true); }
  @Override public Object mut$dividerPositions$1(Object ps){
    long[] l= List$o$1Instance.asJava(ps).stream().mapToLong(Util::natToLong).toArray();
    var shown= "dividerPositions " + Arrays.stream(l).mapToObj(Long::toUnsignedString).collect(Collectors.joining(", ", "[", "]"));
    if (l.length != positions.length){ throw Util.detErr(shown + ": this Split has " + positions.length + (positions.length == 1 ? " divider, so it needs 1 position, not " : " dividers, so it needs " + positions.length + " positions, not ") + l.length); }
    for (int i= 0; i < l.length; i += 1){
      if (Long.compareUnsigned(l[i], maxExtent) > 0){ throw Util.detErr(shown + ": the position at index " + i + " is " + Long.toUnsignedString(l[i]) + ", but it must be at most " + maxExtent); }
      if (i > 0 && l[i] < l[i - 1] + bar){ throw Util.detErr(shown + ": the position at index " + i + " is " + l[i] + ", but it must be at least " + (l[i - 1] + bar) + ": a divider is " + bar + " virtual pixels thick, so each position must be at least " + bar + " more than the position before it"); }
    }
    int[] v= Arrays.stream(l).mapToInt(x -> (int) x).toArray();
    return reStyle(() -> {
      frame.mouse.stopDividing(this);
      positions = v;
    });
  }
  @Override public Object mut$dividerPositions$0(){ return frame.onEdtAndWait(() -> List$o$1Instance.wrap(Arrays.stream(positions).<Object>mapToObj(Scopes::n).toList())); }
  @Override public Object mut$draggable$1(Object b){
    return reStyle(() -> {
      draggable = Util.isTrue(b);
      if (!draggable){ frame.mouse.stopDividing(this); }
    });
  }
  @Override public Object mut$draggable$0(){ return Util.bool(draggable); }
  @Override public Object mut$region$1(Object i){
    long k= Util.natToLong(i);
    int n= positions.length + 1;
    if (Long.compareUnsigned(k, n) >= 0){ throw Util.detErr("There is no region at index " + Long.toUnsignedString(k) + " in this Split: it has " + n + " regions, so the index is at most " + (n - 1)); }
    return new _RegionFiller(frame, (s, make) -> put(frame.build(s, make), _ -> child((int) k)));
  }
  @Override public Object mut$size$0(){ return n(positions.length + 1); }
}

final class _RegionFiller implements RegionFiller$4rk$1{
  interface Sink{ Object add(Object scope, Function<_Frame,? extends AWidget> make); }
  private final _Frame frame;
  private final Sink sink;
  _RegionFiller(_Frame frame, Sink sink){ this.frame= frame; this.sink= sink; }
  @Override public Object mut$pane$1(Object s){ return sink.add(s, _Pane::new); }
  @Override public Object mut$border$1(Object s){ return sink.add(s, _Border::new); }
  @Override public Object mut$split$0(){ return split(frame, sink); }
  @Override public Object mut$sections$1(Object s){ return sink.add(s, _Sections::new); }
  @Override public Object mut$button$1(Object s){ return sink.add(s, _Button::new); }
  @Override public Object mut$label$1(Object s){ return sink.add(s, _Label::new); }
  @Override public Object mut$picture$1(Object s){ return sink.add(s, _Picture::new); }
  @Override public Object mut$textField$1(Object s){ return sink.add(s, _TextField::new); }
  @Override public Object mut$uTextField$1(Object s){ return sink.add(s, _UTextField::new); }
  @Override public Object mut$textArea$1(Object s){ return sink.add(s, _TextArea::new); }
  @Override public Object mut$uTextArea$1(Object s){ return sink.add(s, _UTextArea::new); }
  static Object and(_Frame frame, Sink sink){
    return new And$c$1(){ @Override public Object mut$and$0(){ return new _RegionFiller(frame, sink); } };
  }
  static Consumer<AWidget> fill(Object s, Function<_Frame,? extends AWidget> m){ return w -> w.add(s, m); }
  static Object split(_Frame frame, Sink sink){
    return new _RegionFiller(frame, (s1, m1) -> and(frame, (s2, m2) -> more(frame, sink, 2, fill(s1, m1).andThen(fill(s2, m2)))));
  }
  private static Object more(_Frame frame, Sink sink, int n, Consumer<AWidget> fills){
    return new SplitAnd$as$1(){
      @Override public Object mut$and$0(){ return new _RegionFiller(frame, (s, m) -> more(frame, sink, n + 1, fills.andThen(fill(s, m)))); }
      @Override public Object mut$with$1(Object s){
        return sink.add(new Scope$1c$1(){ @Override public Object mut$run$1(Object w){
          fills.accept((AWidget) w);
          return ((Scope$1c$1) s).mut$run$1(w);
        }}, f -> new _Split(f, n));
      }
    };
  }
}

abstract class AWidget implements Widget$2o$1{
  int left= 6;
  int top= 6;
  int right= 6;
  int bottom= 6;
  int radius= 12;
  int width= 24;
  int height= 24;
  boolean fill;
  Color$1c$0 foreground= (Color$1c$0) Color$1c$0.instance;
  Color$1c$0 background= (Color$1c$0) Color$1c$0.instance.imm$transparent$0();
  int fg= Sk.color(foreground);
  int bg= Sk.color(background);
  Sk.TextSettings textSettings= Sk.TextSettings.label;
  static final int bar= 5;
  int scrollX;
  int scrollY;
  int contentW;
  int contentH;
  String tooltip= "";
  Object contextMenu;

  final _Frame frame;
  final SkComponent component= new SkComponent(this);
  // Fearless mouse handlers per event kind; EDT confined, read by SkMouse.
  EnumMap<MouseKind,MouseHandler$4sg$0> handlers= new EnumMap<>(MouseKind.class);
  boolean changeable= true;// EDT confined
  enum Warning{ textClipped, outsideParent, overlapping, paintedOutside }
  final EnumSet<Warning> warned= EnumSet.noneOf(Warning.class);

  AWidget(_Frame frame){ this.frame= frame; }

  boolean canChange(){
    return changeable || this == frame.top || parent() instanceof AWidget p && p.canChange();
  }

  void change(){
    if (frame.guiRun.completed()){ throw Util.detErr("This " + kind() + " is in a closed window: the CapGui.run that showed the window has returned, so changing it would have no visible effect"); }
    if (canChange()){ return; }
    throw Util.detErr("This " + kind()
      + " is not in the window any more: .clear, a refilled region, a removed section or a new .content removed it,"
      + " so changing it would have no visible effect. Change a widget that is not in the window inside .changeDetached{...}");
  }

  @Override public Object mut$changeDetached$1(Object s){
    boolean was= frame.changeOnEdt(() -> { var c= changeable; changeable = true; return c; });
    ((Scope$1c$1) s).mut$run$1(mut$self$0());
    frame.changeOnEdt(() -> changeable = was);
    return mut$self$0();
  }

  abstract void sk(Canvas cv);
  String kind(){ return getClass().getSimpleName().substring(1); }
  String describe(){ return "a " + kind(); }
  boolean textClipped(){ return false; }
  String textClippedWarning(){ throw new AssertionError(); }
  boolean starts(Warning w, boolean holds){
    if (!holds){ warned.remove(w); return false; }
    return warned.add(w);
  }
  abstract Dimension need();
  void fit(){}
  void placeChildren(){}
  AWidget parent(){ return component.getParent() instanceof SkComponent p ? p.w : null; }
  int childCount(){ return component.getComponentCount(); }
  AWidget child(int i){ return ((SkComponent) component.getComponent(i)).w; }
  List<AWidget> children(){ return IntStream.range(0, childCount()).mapToObj(this::child).toList(); }
  int indexOf(AWidget k){ return component.getComponentZOrder(k.component); }
  boolean hides(AWidget k){ return false; }
  Rectangle region(AWidget k){ return null; }
  Rectangle clip(AWidget k){ return region(k); }
  boolean barRight(){ return false; }
  boolean barBottom(){ return false; }
  int edgeW(){ return left + right + (barRight() ? bar : 0); }
  int edgeH(){ return top + bottom + (barBottom() ? bar : 0); }
  int viewW(){ return Math.max(0, component.getWidth() - edgeW()); }
  int viewH(){ return Math.max(0, component.getHeight() - edgeH()); }
  Rectangle view(){ return new Rectangle(left, top, viewW(), viewH()); }
  int maxScrollX(){ return barBottom() ? Math.max(0, contentW - viewW()) : 0; }
  int maxScrollY(){ return barRight() ? Math.max(0, contentH - viewH()) : 0; }
  boolean scrollTo(int x, int y){
    x = Math.clamp(x, 0, maxScrollX());
    y = Math.clamp(y, 0, maxScrollY());
    if (x == scrollX && y == scrollY){ return false; }
    scrollX = x;
    scrollY = y;
    relayout();
    return true;
  }
  Rectangle track(boolean vert){
    return vert
      ? new Rectangle(component.getWidth() - right - bar, top, bar, viewH())
      : new Rectangle(left, component.getHeight() - bottom - bar, viewW(), bar);
  }
  Rectangle thumb(boolean vert){ return vert ? thumb(track(true), true, viewH(), contentH, scrollY) : thumb(track(false), false, viewW(), contentW, scrollX); }
  static Rectangle thumb(Rectangle t, boolean vert, int view, int content, int scroll){
    int length= vert ? t.height : t.width;
    content = Math.max(view, content);
    int size= Math.min(length, Math.max(Math.min(4 * bar, length / 2), (int) ((long) length * view / Math.max(1, content))));
    int at= (int) ((long) (length - size) * scroll / Math.max(1, content - view));
    return vert ? new Rectangle(t.x, t.y + at, t.width, size) : new Rectangle(t.x + at, t.y, size, t.height);
  }
  static int scrollFor(Rectangle t, Rectangle m, boolean vert, int thumbAt, int max){
    int free= vert ? t.height - m.height : t.width - m.width;
    return (int) ((long) thumbAt * max / Math.max(1, free));
  }
  void skOver(Canvas cv){}
  Dimension own(){ return new Dimension(width, height); }
  void grow(int w, int h){
    width = Math.min(maxExtent, Math.max(width, w));
    height = Math.min(maxExtent, Math.max(height, h));
  }
  void growFor(AWidget k){ grow(k.width + edgeW(), k.height + edgeH()); }
  Dimension edged(Dimension d){ return new Dimension(d.width + edgeW(), d.height + edgeH()); }
  static Dimension line(boolean vertical, int gap, List<Dimension> parts){
    int along= gap * Math.max(0, parts.size() - 1);
    int across= 0;
    for (var d : parts){
      along += vertical ? d.height : d.width;
      across = Math.max(across, vertical ? d.width : d.height);
    }
    return vertical ? new Dimension(across, along) : new Dimension(along, across);
  }
  void place(Rectangle r, boolean fillsWidth, boolean fillsHeight){
    int cw= fill && fillsWidth ? Math.max(width, r.width) : width;
    int ch= fill && fillsHeight ? Math.max(height, r.height) : height;
    component.setBounds(r.x + Math.max(0, r.width - cw) / 2, r.y + Math.max(0, r.height - ch) / 2, cw, ch);
  }
  Object add(Object scope, Function<_Frame,? extends AWidget> make){ return put(frame.build(scope, make), _ -> null); }
  Object put(AWidget c, UnaryOperator<AWidget> replaced){
    return reStyle(() -> {
      // Border slots are replaceable: a second .north evicts the first. The
      // model is the single mutator, so this removal cannot race any gesture
      // dispatch; SkMouse just forgets its references into the old subtree
      // (no Exited events for removed widgets: removal is not an exit).
      attach(replaced.apply(c), c);
      growFor(c);
    });
  }
  void attach(AWidget replaced, AWidget c){
    int at= -1;
    if (replaced != null){ at = indexOf(replaced); detach(replaced); }
    component.add(c.component, at);
    c.changeable = false;
  }
  void detach(AWidget c){
    frame.mouse.detached(c);
    component.remove(c.component);
  }
  void insetsFit(String setter, int l, int r, int t, int b, int w, int h){
    if (l + r > w){ throw Util.detErr(setter + " would make the insets of this " + kind() + " larger than the " + kind() + ": leftInset " + l + " + rightInset " + r + " is more than width " + w); }
    if (t + b > h){ throw Util.detErr(setter + " would make the insets of this " + kind() + " larger than the " + kind() + ": topInset " + t + " + bottomInset " + b + " is more than height " + h); }
  }

  Object onEdt(Runnable r){
    frame.changeOnEdt(() -> { change(); r.run(); });
    return mut$self$0();
  }

  void relayout(){
    // Invalidate only this component: invalidation propagates upward on its
    // own, and _Frame.tick re-lays-out just the invalid path, so unchanged
    // widgets keep their exact bounds.
    component.invalidate();
    frame.layoutDirty = true;
  }

  Object reStyle(Runnable r){
    return onEdt(() -> {
      r.run();
      fit();
      relayout();
    });
  }

  Object reStyle(int n, IntConsumer set){ return reStyle(() -> set.accept(n)); }

  Object reText(Runnable r){ return reStyle(r); }

  @Override public Object mut$topInset$p1$1(Object v){ return reStyle(extent((HeightNat$lg$0) v, "top inset"), n -> { insetsFit("topInset " + n, left, right, n, bottom, width, height); top = n; }); }
  @Override public Object mut$bottomInset$p1$1(Object v){ return reStyle(extent((HeightNat$lg$0) v, "bottom inset"), n -> { insetsFit("bottomInset " + n, left, right, top, n, width, height); bottom = n; }); }
  @Override public Object mut$leftInset$p1$1(Object v){ return reStyle(extent((WidthNat$as$0) v, "left inset"), n -> { insetsFit("leftInset " + n, n, right, top, bottom, width, height); left = n; }); }
  @Override public Object mut$rightInset$p1$1(Object v){ return reStyle(extent((WidthNat$as$0) v, "right inset"), n -> { insetsFit("rightInset " + n, left, n, top, bottom, width, height); right = n; }); }
  @Override public Object mut$width$p1$1(Object w){ return reStyle(extent((WidthNat$as$0) w, "width"), n -> { insetsFit("width " + n, left, right, top, bottom, n, height); width = n; }); }
  @Override public Object mut$height$p1$1(Object h){ return reStyle(extent((HeightNat$lg$0) h, "height"), n -> { insetsFit("height " + n, left, right, top, bottom, width, n); height = n; }); }
  @Override public Object mut$pack$0(){
    return reStyle(() -> {
      var n= need();
      width = Math.min(maxExtent, n.width);
      height = Math.min(maxExtent, n.height);
    });
  }
  @Override public Object mut$fill$0(){ return reStyle(() -> fill = true); }
  @Override public Object mut$noFill$0(){ return reStyle(() -> fill = false); }
  @Override public Object mut$radius$1(Object r){ return reStyle(extent(r, "radius"), n -> radius = n); }
  public Object mut$textHeight$p1$1(Object t){
    int n= extent((HeightNat$lg$0) t, "text height");
    return reText(() -> textSettings = new Sk.TextSettings(n, textSettings.above(), textSettings.below()));
  }
  public Object mut$textHeight$0(){ return h(textSettings.size()); }
  public Object mut$aboveBaseline$p1$1(Object r){ return reText(() -> textSettings = new Sk.TextSettings(textSettings.size(), ratio(r), textSettings.below())); }
  public Object mut$belowBaseline$p1$1(Object r){ return reText(() -> textSettings = new Sk.TextSettings(textSettings.size(), textSettings.above(), ratio(r))); }
  public Object mut$aboveBaseline$0(){ return ratio(textSettings.above()); }
  public Object mut$belowBaseline$0(){ return ratio(textSettings.below()); }
  public Object mut$foreground$1(Object c){ return onEdt(() -> fg = Sk.color(foreground = (Color$1c$0) c)); }
  @Override public Object mut$background$1(Object c){ return onEdt(() -> bg = Sk.color(background = (Color$1c$0) c)); }
  @Override public Object mut$uTooltip$1(Object t){
    var s= ustr(t);
    return onEdt(() -> tooltip = s);
  }
  @Override public Object mut$uTooltip$0(){ return UStr$s$0Instance.instance(tooltip); }
  @Override public Object mut$contextMenu$1(Object s){ return onEdt(() -> contextMenu = s); }
  @Override public Object mut$openMenu$1(Object s){
    var m= CMenu.build(s);
    frame.changeOnEdt(() -> {
      if (frame.guiRun.completed()){ throw Util.detErr("This " + kind() + " is in a closed window: the CapGui.run that showed the window has returned, so .openMenu has no window to open a menu in"); }
      if (!frame.started){ throw Util.detErr(".openMenu opens a menu in the open window, and this window is not open yet: the consumer given to CapGui.run has not returned"); }
      if (!SwingUtilities.isDescendingFrom(component, frame.top.component)){ throw Util.detErr("This " + kind() + " is not in the window, so .openMenu has no place below it to open a menu: .clear, a refilled region, a removed section or a new .content removed it, or the scope that adds it has not returned"); }
      for (var k= this; k != frame.top; k = k.parent()){
        if (k.parent().hides(k)){ throw Util.detErr("This " + kind() + " is in the content of a collapsed section, so .openMenu has no place below it to open a menu: the content of a collapsed section is not drawn"); }
      }
      var at= SwingUtilities.convertPoint(component, 0, 0, frame.top.component);
      frame.menus.show(m, new Rectangle(at.x, at.y, component.getWidth(), component.getHeight()));
    });
    return Void$o$0.instance;
  }
  @Override public Object mut$topInset$0(){ return h(top); }
  @Override public Object mut$bottomInset$0(){ return h(bottom); }
  @Override public Object mut$leftInset$0(){ return w(left); }
  @Override public Object mut$rightInset$0(){ return w(right); }
  @Override public Object mut$width$0(){ return w(width); }
  @Override public Object mut$height$0(){ return h(height); }
  @Override public Object mut$fills$0(){ return Util.bool(fill); }
  @Override public Object mut$radius$0(){ return n(radius); }
  public Object mut$foreground$0(){ return foreground; }
  @Override public Object mut$background$0(){ return background; }
}

abstract class AContainer extends AWidget implements _Container$lc$1{
  int widthGap= 6;
  int heightGap= 6;
  Painter$5c$0 paint= Scopes.idP;

  AContainer(_Frame frame){ super(frame); }

  @Override void sk(Canvas cv){
    Sk.background(cv, this);
    if (paint == Scopes.idP){ return; }
    try (var p= new Paint().setAntiAlias(true)){
      var g= new CGraphicsCtx(
        cv,
        frame.elapsed,
        Scopes.w(component.getWidth()),
        Scopes.h(component.getHeight()),
        p,
        foreground
      );
      paint.imm$run$1(g);
      if (starts(Warning.paintedOutside, g.outside(component.getWidth(), component.getHeight()))){ frame.guiRun.warn(g.outsideWarning(describe(), component.getWidth(), component.getHeight())); }
    }
  }

  @Override public Object mut$heightGap$p1$1(Object v){ return reStyle(extent((HeightNat$lg$0) v, "height gap"), n -> heightGap = n); }
  @Override public Object mut$widthGap$p1$1(Object v){ return reStyle(extent((WidthNat$as$0) v, "width gap"), n -> widthGap = n); }
  @Override public Object mut$heightGap$0(){ return h(heightGap); }
  @Override public Object mut$widthGap$0(){ return w(widthGap); }
  @Override public Object mut$mouse$1(Object s){
    var b= new CMouseBuilder(this);
    ((Scope$1c$1) s).mut$run$1(b);
    return onEdt(() -> {
      handlers = b.handlers;// .mouse replaces earlier handlers
      b.installed = true;
    });
  }

  @Override public Object mut$paint$1(Object p){ return onEdt(() -> paint = (Painter$5c$0) p); }
}

abstract class ACaption extends AWidget{
  String text= "";
  Sk.Line line;

  ACaption(_Frame frame){ super(frame); }

  Sk.Line line(){
    if (line == null){ line = Sk.shape(text, textSettings); }
    return line;
  }
  @Override Dimension need(){ return edged(Sk.need(line())); }
  @Override String describe(){ return super.describe() + (text.isEmpty() ? "" : " \"" + text + "\""); }
  @Override boolean textClipped(){
    if (text.isEmpty()){ return false; }
    var need= need();
    return need.width > component.getWidth() || need.height > component.getHeight();
  }
  @Override String textClippedWarning(){
    var need= need();
    return "the text of " + describe() + " needs " + need.width + "x" + need.height + " insets included, but the widget is " + component.getWidth() + "x" + component.getHeight() + ": the text is clipped";
  }
  void skText(Canvas cv, float dx, float dy){
    var l= line();
    int cw= component.getWidth() - left - right;
    int ch= component.getHeight() - top - bottom;
    if (cw <= 0 || ch <= 0){ return; }
    int save= cv.save();
    Sk.clip(cv, left + dx, top + dy, cw, ch);
    Sk.paint.setColor(fg);
    Sk.draw(cv, l, left + dx, top + dy, cw, ch, Sk.paint);
    cv.restoreToCount(save);
  }
  @Override Object reText(Runnable r){
    return reStyle(() -> {
      r.run();
      line = null;
      var n= need();
      grow(n.width, n.height);
    });
  }
  public Object mut$uText$1(Object t){
    var s= ustr(t);
    var b= newline(s);
    if (b != null){ throw Util.detErr("The new text of this " + kind() + " has " + b + ": the text of a " + kind() + " is one line"); }
    return reText(() -> text = s);
  }
  public Object mut$uText$0(){ return UStr$s$0Instance.instance(text); }
}

final class _Frame implements Frame$1c$0{
  final GuiRun guiRun;
  final _FluentGUI gui;
  final SkMouse mouse= new SkMouse(this);
  final CTextKeys textKeys= new CTextKeys(this);
  CKeyManager keys= new CKeyManager(this);
  final SkMenus menus= new SkMenus(this);
  @SuppressWarnings("serial")
  final JComponent surface= new JComponent(){
    @Override protected void paintComponent(java.awt.Graphics g){ blit(g); }
    @Override protected void paintChildren(java.awt.Graphics g){}
    @Override public java.awt.im.InputMethodRequests getInputMethodRequests(){ return textKeys; }
  };
  AEditText focus;// EDT confined
  boolean keyboard;// EDT confined
  // Written by the repaint tick on the EDT, read by painters on the EDT and
  // by the model (read .elapsed) on the queue thread with no ordering between
  // the two: volatile makes the reference handoff safe. The Time object
  // itself is immutable.
  volatile Instant$5c$0 elapsed= time(0);
  AWidget top;
  Stage stage;
  private long startNanos= System.nanoTime();// re-based in start(): game time zero = warmup end
  private int fps= 30;
  private long modelPeriodNs;
  private ArrayList<MF$7$1> modelTickActions= new ArrayList<>();// live, EDT confined
  float opacity= 1f;
  java.awt.image.BufferedImage icon= _FluentGUI.defaultAwtIcon();
  private String title= "";
  int canvasW= 1000;
  int canvasH= 1000;
  private int bands= 0xFF000000;
  private Consumer$ao$1 onResize;
  private MF$7$1 onClose;
  private final AtomicReference<ResizeRequest$9j4$0> pendingRequest= new AtomicReference<>();
  // True once start() completed. Written on the EDT at the end of start().
  // Pre-start readers run on the launcher thread strictly before start() is
  // scheduled; post-start readers are queue tasks whose submission (from the
  // EDT) happens after the write, so the queue handoff gives the
  // happens-before. Single mutator at every point in time: no volatile.
  boolean started;
  boolean layoutDirty;
  private Bitmap bitmap;
  private Surface gpu;
  private Canvas canvas;
  private java.awt.image.BufferedImage bimg;
  private java.nio.IntBuffer pixels;
  private int renderLogicalW;
  private int renderLogicalH;

  _Frame(CompletableFuture<Void> done, _FluentGUI gui){
    guiRun= new GuiRun(done, this);
    this.gui= gui;
    surface.setLayout(null);
    surface.setOpaque(true);
    surface.setFocusable(true);
    surface.setFocusTraversalKeysEnabled(false);
    surface.addKeyListener(textKeys);
    surface.addFocusListener(textKeys);
    surface.addInputMethodListener(textKeys);
    surface.enableInputMethods(false);
  }

  void pressed(AWidget d){
    if (focus == null){ return; }
    endComposition();
    if (focus == d){ return; }
    focus.commit();
    focus(null);
  }
  void focus(AEditText t){
    if (t == focus){ return; }
    if (focus != null){ focus.composing = ""; }
    surface.enableInputMethods(t != null);
    focus = t;
    textKeys.focusMoved();
  }

  void tab(boolean back){
    var all= new ArrayList<AEditText>();
    edits(top, all);
    int i= all.indexOf(focus);
    assert i >= 0;
    var next= all.get(Math.floorMod(i + (back ? -1 : 1), all.size()));
    if (next == focus){ return; }
    endComposition();
    focus.commit();
    focus(next);
    scrollToShow(next, new Rectangle(next.component.getSize()));
  }
  void scrollToShow(AWidget w, Rectangle r){
    for (AWidget k= w; k.parent() instanceof AWidget p; k = p){
      r.translate(k.component.getX(), k.component.getY());
      int sx= p.scrollX;
      int sy= p.scrollY;
      p.scrollTo(into(sx, r.x - p.left + sx, r.width, p.viewW()), into(sy, r.y - p.top + sy, r.height, p.viewH()));
      r.translate(sx - p.scrollX, sy - p.scrollY);
    }
  }
  private static int into(int scroll, int at, int size, int view){ return Math.min(Math.max(scroll, at + size - view), at); }
  void endComposition(){
    var t= focus;
    if (t.composing.isEmpty()){ return; }
    t.input(t.composing);
    t.composing = "";
    textKeys.dropping = true;
    surface.getInputContext().endComposition();
    SwingUtilities.invokeLater(() -> textKeys.dropping = false);
  }

  private static void edits(AWidget w, ArrayList<AEditText> all){
    if (w instanceof AEditText t){ all.add(t); }
    for (var k : w.children()){
      if (!w.hides(k)){ edits(k, all); }
    }
  }

  AWidget build(Object scope, Function<_Frame,? extends AWidget> make){
    var c= onEdtAndWait(() -> make.apply(this));
    ((Scope$1c$1) scope).mut$run$1(c);
    return c;
  }

  <T> T onEdtAndWait(Supplier<T> s){
    if (SwingUtilities.isEventDispatchThread()){ return s.get(); }
    var task= new FutureTask<>(s::get);
    SwingUtilities.invokeLater(task);
    try{ return task.get(); }
    catch (InterruptedException e){
      Thread.currentThread().interrupt();
      throw new Error(e);
    }
    catch (ExecutionException e){
      var c= e.getCause();
      c.setStackTrace(Stream.concat(Stream.of(c.getStackTrace()), Stream.of(new Throwable().getStackTrace())).limit(1024).toArray(StackTraceElement[]::new));
      if (c instanceof RuntimeException re){ throw re; }
      if (c instanceof Error er){ throw er; }
      throw new RuntimeException(c);
    }
  }

  void onEdtAndWait(Runnable r){
    onEdtAndWait(() -> {
      r.run();
      return null;
    });
  }

  <T> T changeOnEdt(Supplier<T> s){
    if (started){ guiRun.queue.midTask().set(true); }
    return onEdtAndWait(s);
  }

  void changeOnEdt(Runnable r){
    if (started){ guiRun.queue.midTask().set(true); }
    onEdtAndWait(r);
  }

  void tick(Instant$5c$0 elapsed){
    this.elapsed = elapsed;
    stage.tick();
    if (guiRun.queue.midTask().get()){ return; }
    // Never relayout while a press/release is already queued behind this
    // tick: the user made it on the pixels on screen, so it is interpreted
    // against the bounds those pixels show. The dirty flag stays set, so the
    // pending layout runs on a later tick.
    if (layoutDirty && !mouseEventPending()){
      layoutDirty = false;
      // Only the invalid path (marked by reStyle/add) is re-laid-out.
      top.component.validate();
      mouse.rehover();
    }
    if (surface.getWidth() != renderLogicalW || surface.getHeight() != renderLogicalH){ mouse.rehover(); }
    render();
    // Paint synchronously: after this tick the pixels on screen and the
    // bounds used for hit testing agree for every subsequent mouse event.
    if (surface.getWidth() > 0 && surface.getHeight() > 0){
      surface.paintImmediately(0, 0, surface.getWidth(), surface.getHeight());
    }
  }

  private boolean mouseEventPending(){
    var q= java.awt.Toolkit.getDefaultToolkit().getSystemEventQueue();
    return q.peekEvent(java.awt.event.MouseEvent.MOUSE_PRESSED) != null
      || q.peekEvent(java.awt.event.MouseEvent.MOUSE_RELEASED) != null;
  }

  private void render(){
    int w= surface.getWidth();
    int h= surface.getHeight();
    if (w <= 0 || h <= 0){ return; }

    var tx= stage.f.getGraphicsConfiguration().getDefaultTransform();
    double sx= tx.getScaleX();
    double sy= tx.getScaleY();
    int pw= Math.max(1, (int) Math.ceil(w * sx));
    int ph= Math.max(1, (int) Math.ceil(h * sy));

    boolean resized= bimg == null || bimg.getWidth() != pw || bimg.getHeight() != ph;
    if (resized){
      if (bimg != null){ gpu.close(); bitmap.close(); }
      var info= new ImageInfo(pw, ph, ColorType.BGRA_8888, ColorAlphaType.PREMUL);
      bitmap = new Bitmap();
      bitmap.allocPixels(info);
      gpu = Vk.surface(info);
      canvas = gpu.getCanvas();
      bimg = new java.awt.image.BufferedImage(pw, ph, java.awt.image.BufferedImage.TYPE_INT_ARGB_PRE);
      pixels = bitmap.peekPixels().getBuffer().order(java.nio.ByteOrder.LITTLE_ENDIAN).asIntBuffer();
    }
    renderLogicalW = w;
    renderLogicalH = h;

    canvas.clear(bands);
    int save= canvas.save();
    canvas.scale((float) sx, (float) sy);
    int picture= canvas.save();
    double s= stage.scale();
    var o= stage.offset(s);
    Sk.at(canvas, o.x, o.y, (float) s);
    var c= top.component;
    Sk.clip(canvas, 0, 0, c.getWidth(), c.getHeight());
    canvas.clear(top.bg >>> 24 == 0 ? 0xFFA0A0A0 : top.bg | 0xFF000000);
    Sk.paintNode(top, canvas);
    menus.paint(canvas);
    mouse.paintTip(canvas);
    canvas.restoreToCount(picture);
    stage.paintCorner(canvas);
    canvas.restoreToCount(save);
    Vk.read(gpu, bitmap);
    pixels.get(0, ((java.awt.image.DataBufferInt) bimg.getRaster().getDataBuffer()).getData());
  }

  void blit(java.awt.Graphics g){
    if (bimg == null){ return; }
    g.drawImage(bimg, 0, 0, renderLogicalW, renderLogicalH, null);
  }

  void start(){
    assert SwingUtilities.isEventDispatchThread();
    if (top == null){ install(new _Pane(this)); }
    Desk.watchKeyboards();
    top.component.setBounds(0, 0, canvasW, canvasH);
    top.component.validate();
    layoutDirty = false;
    stage= new Stage(this);
    stage.f.validate();
    render();
    // Nothing after startRuntime may throw: abortBeforeStart asserts the
    // runtime timer never started. Both timers begin firing WarmupMillis
    // from now (Timer.setInitialDelay), skipping the worst-case first EDT
    // second (JIT, first rasterization, window-manager events); the window
    // is already visible showing the frame rendered above. Game time zero
    // is warmup end, so elapsed, the model tick deadlines and warning
    // timestamps agree, and the first tick behaves like every later one.
    startNanos = System.nanoTime() + GuiRun.WarmupMillis * 1_000_000L;
    guiRun.startRuntime(
      Math.round(1000.0f / fps),
      () -> tick(timeNanos(System.nanoTime() - startNanos))
    );
    if (modelPeriodNs != 0){
      guiRun.restartModelTimer(modelPeriodNs, GuiRun.WarmupMillis, modelTickActions);
    }
    started = true;
  }

  String windowTitle(){ return title.isEmpty() ? gui.name : gui.name + "    " + title; }
  void closeRequest(){
    guiRun.queue.submit(new MF$7$1(){ @Override public Object mut$$hash$0(){
      if (onClose == null){ return mut$close$0(); }
      return onClose.mut$$hash$0();
    }});
  }
  void resizeRequest(double aspect){
    var r= new CResizeRequest(elapsed, Float$1c$0Instance.instance(aspect), w(canvasW), h(canvasH));
    if (pendingRequest.getAndSet(r) != null){ return; }
    guiRun.queue.submit(new MF$7$1(){ @Override public Object mut$$hash$0(){
      var q= pendingRequest.getAndSet(null);
      if (onResize != null){ onResize.mut$accept$1(q); }
      return Void$o$0.instance;
    }});
  }
  @Override public Object mut$virtualPixelSpace$2(Object w, Object h){
    int ww= extent((WidthNat$as$0) w, "virtual pixel space width");
    int hh= extent((HeightNat$lg$0) h, "virtual pixel space height");
    if (ww == 0 || hh == 0){ throw Util.detErr("The virtual pixel space " + ww + "x" + hh + " is empty: a virtual pixel space has at least one virtual pixel in each direction"); }
    return onEdt(() -> {
      if (ww == canvasW && hh == canvasH){ return; }
      canvasW = ww;
      canvasH = hh;
      if (!started){ return; }
      stage.canvas();
      top.component.setBounds(0, 0, ww, hh);
      top.relayout();
    });
  }
  @Override public Object mut$virtualWidth$0(){ return w(canvasW); }
  @Override public Object mut$virtualHeight$0(){ return h(canvasH); }
  @Override public Object mut$bands$1(Object c){
    int b= Sk.color((Color$1c$0) c) | 0xFF000000;
    return onEdt(() -> bands = b);
  }
  @Override public Object mut$opacity$1(Object a){
    int v= alpha(a);
    if (v < gui.opacityFloor){ throw Util.detErr("Frame.opacity(Alpha[" + v + "]) is below the opacity floor Alpha[" + gui.opacityFloor + "] of this CapGui: the window cannot be more transparent than CapGui.opacityFloor allows"); }
    return onEdt(() -> {
      opacity = v / 255f;
      if (started){ stage.opacity(); }
    });
  }
  @Override public Object mut$icon$1(Object i){
    var icons= (Drawn) i;
    var pixels= icons.icon();
    var awt= _FluentGUI.awtIcon(pixels);
    icons.drop(pixels);
    return onEdt(() -> {
      icon = awt;
      if (started){ stage.icon(); }
    });
  }
  private void requireOpen(){ if (guiRun.completed()){ throw Util.detErr("This Frame is closed: the CapGui.run that showed it has returned, so changing it would have no effect"); } }
  private Object onEdt(Runnable r){
    changeOnEdt(() -> { requireOpen(); r.run(); });
    return this;
  }
  @Override public Object mut$onResize$1(Object c){ return onEdt(() -> onResize = (Consumer$ao$1) c); }
  @Override public Object mut$onClose$1(Object a){ return onEdt(() -> onClose = (MF$7$1) a); }
  @Override public Object mut$close$0(){
    onEdt(() -> {
      if (!started){ throw Util.detErr("Frame.close closes the open window, and this window is not open yet: the consumer given to CapGui.run has not returned"); }
      guiRun.closed();
    });
    return Void$o$0.instance;
  }
  @Override public Object mut$onKey$1(Object scope){
    requireOpen();
    var keys= new CKeyManager(this);
    ((Scope$1c$1) scope).mut$run$1(keys);
    return onEdt(() -> {
      textKeys.releaseFrameKeys();
      this.keys = keys;
      keys.installed = true;
    });
  }
  @Override public Object mut$uTitle$1(Object t){
    var s= ustr(t);
    var b= newline(s);
    if (b != null){ throw Util.detErr("The new title of this Frame has " + b + ": the title bar shows the title on one line"); }
    return onEdt(() -> {
      title = s;
      if (started){ stage.f.setTitle(windowTitle()); }
    });
  }
  @Override public Object mut$fps$1(Object f){
    int v= (int) fpsOf(f, "fps");
    return onEdt(() -> {
      fps = v;
      if (started){ guiRun.setTickDelay(Math.round(1000.0f / v)); }
    });
  }
  // Getters. All safe from the queue thread: title/fps are read under the
  // single-mutator model, elapsed is volatile.
  @Override public Object mut$uTitle$0(){ return UStr$s$0Instance.instance(title); }
  @Override public Object mut$fps$0(){ return n(fps); }
  @Override public Object mut$elapsed$0(){ return elapsed; }
  @Override public Object mut$modelFps$2(Object f, Object scope){
    requireOpen();
    long nn= fpsOf(f, "modelFps");
    var actions= new ArrayList<MF$7$1>();
    var b= new ModelFps$as$0(){
      boolean installed;
      @Override public Object mut$action$1(Object r){
        changeOnEdt(() -> {
          if (guiRun.completed()){ throw Util.detErr("This ModelFps belongs to a closed window: the CapGui.run that showed the window has returned, so an action set now would never run"); }
          if (installed && modelTickActions != actions){
            throw Util.detErr("This ModelFps was replaced by a later .modelFps, so an action set now would never run");
          }
          actions.clear();
          actions.add((MF$7$1) r);
        });
        return this;
      }
    };
    ((Scope$1c$1) scope).mut$run$1(b);
    return onEdt(() -> {
      modelPeriodNs = Math.round(1e9 / nn);
      modelTickActions = actions;// replace semantics, like .mouse and .onKey
      b.installed = true;
      // Live change: fixed-rate deadlines restart from now, no warmup.
      if (started){ guiRun.restartModelTimer(modelPeriodNs, 0, actions); }
    });
  }
  @Override public Object mut$content$0(){ return new _RegionFiller(this, this::newContent); }

  private Object newContent(Object scope, Function<_Frame,? extends AWidget> make){
    requireOpen();
    // Post start: configure the new tree while detached (ticks keep painting
    // the old tree), then swap in one EDT block so no tick or mouse event
    // ever sees a half-built tree. The new tree takes the current virtual pixel space.
    var t= build(scope, make);
    onEdt(() -> {
      if (top != null){ uninstall(top); }// a later .content replaces an earlier one
      install(t);
      t.component.setBounds(0, 0, canvasW, canvasH);
      // The old tree is gone: no Exited events for it, and a gesture in
      // progress is forgotten (an in-flight release finds no press target,
      // like a release over empty space).
      mouse.reset();
      t.relayout();
    });
    return Void$o$0.instance;
  }

  // Only the surface listens for mouse events: the widgets have no AWT
  // listeners, so AWT routes everything to the surface, and Stage hands the
  // events in virtual pixels to SkMouse.
  private void install(AWidget t){
    top = t;
    t.changeable = false;
    surface.add(t.component);
  }

  private void uninstall(AWidget t){ surface.remove(t.component); }
}

record CResizeRequest(Instant$5c$0 elapsed, Float$1c$0 aspectRatio, WidthNat$as$0 panelWidth, HeightNat$lg$0 panelHeight) implements ResizeRequest$9j4$0{
  @Override public Object read$elapsed$0(){ return elapsed; }
  @Override public Object read$aspectRatio$0(){ return aspectRatio; }
  @Override public Object read$panelWidth$0(){ return panelWidth; }
  @Override public Object read$panelHeight$0(){ return panelHeight; }
}
