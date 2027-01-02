package _base;

import java.awt.Dimension;
import java.awt.Point;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;

import io.github.humbleui.skija.Canvas;
import io.github.humbleui.skija.Paint;
import io.github.humbleui.skija.PaintMode;
import io.github.humbleui.skija.PathBuilder;
import io.github.humbleui.types.Rect;

import static _base.Scopes.*;

final class _Sections extends AContainer implements Sections$ao$0{
  static final int mark= 16;
  static final class Section{
    AWidget title;
    AWidget content;
    Rectangle head= new Rectangle();
    Section(AWidget title, AWidget content){ this.title= title; this.content= content; }
  }
  record Part(Section s, boolean x){}
  final ArrayList<Section> sections= new ArrayList<>();
  Section expanded;
  static final SectionHandler$j0g$0 titleClicked= new SectionHandler$j0g$0(){ @Override public Object mut$$hash$2(Object s, Object i){
    var t= (_Sections) s;
    if (t.collapses(i)){ t.mut$collapse$1(i); return Void$o$0.instance; }
    t.mut$expand$1(i);
    return Void$o$0.instance;
  }};
  boolean tabs;
  SectionHandler$j0g$0 onTitleClick= titleClicked;
  SectionHandler$j0g$0 onClose;
  Rectangle area= new Rectangle();
  Part pressed;

  _Sections(_Frame frame){ super(frame); }
  Section at(long i){
    if (Long.compareUnsigned(i, sections.size()) < 0){ return sections.get((int) i); }
    throw Util.detErr("There is no section at index " + Long.toUnsignedString(i) + " in this Sections: "
      + (sections.isEmpty() ? "it has no sections" : "it has " + sections.size() + (sections.size() == 1 ? " section" : " sections") + ", so the index is at most " + (sections.size() - 1)));
  }
  Object add(AWidget title, AWidget c){
    return reStyle(() -> {
      var s= new Section(title, c);
      sections.add(s);
      attach(null, title);
      attach(null, c);
      grow(s);
    });
  }
  void grow(Section s){
    var t= s.title.own();
    var k= s.content.own();
    grow(Math.max(lead() + t.width + trail(), k.width) + edgeW(), t.height + (tabs ? 0 : heightGap) + k.height + edgeH());
  }
  Object replacer(long i, boolean title){ return new _RegionFiller(frame, (s, make) -> replace(i, title, frame.build(s, make))); }
  Object replace(long i, boolean title, AWidget w){
    return reStyle(() -> {
      var s= at(i);
      attach(title ? s.title : s.content, w);
      if (title){ s.title = w; } else { s.content = w; }
      grow(s);
    });
  }
  int lead(){ return tabs ? 0 : mark + widthGap; }
  int trail(){ return onClose == null ? 0 : widthGap + mark; }
  @Override Dimension need(){
    int n= sections.size();
    var ts= sections.stream().map(s -> s.title.own()).toList();
    var cs= sections.stream().map(s -> s.content.own()).toList();
    int contentW= cs.stream().mapToInt(d -> d.width).max().orElse(0);
    if (tabs){
      int row= ts.stream().mapToInt(d -> d.width + trail()).sum() + widthGap * Math.max(0, n - 1);
      int rowH= ts.stream().mapToInt(d -> d.height).max().orElse(0);
      int contentH= cs.stream().mapToInt(d -> d.height).max().orElse(0);
      return new Dimension(Math.max(row, contentW) + edgeW(), rowH + contentH + edgeH());
    }
    int titleW= ts.stream().mapToInt(d -> lead() + d.width + trail()).max().orElse(0);
    int h= ts.stream().mapToInt(d -> d.height).sum() + cs.stream().mapToInt(d -> d.height).max().orElse(0) + heightGap * n;
    return new Dimension(Math.max(titleW, contentW) + edgeW(), h + edgeH());
  }
  @Override void placeChildren(){
    if (tabs){ layoutTabs(); return; }
    int w= viewW();
    int y= top;
    for (var s : sections){
      var t= s.title.own();
      s.head = new Rectangle(left, y, w, t.height);
      int tw= s.title.fill ? Math.max(t.width, w - lead() - trail()) : t.width;
      s.title.component.setBounds(left + lead(), y, tw, t.height);
      y += t.height + heightGap;
      if (s != expanded){ continue; }
      var c= s.content.own();
      MutableBorderLayout.place(s.content, left, y, w, c.height, true, false);
      y += c.height + heightGap;
    }
  }
  void layoutTabs(){
    int rowH= sections.stream().mapToInt(s -> s.title.own().height).max().orElse(0);
    int x= left;
    for (var s : sections){
      var t= s.title.own();
      s.head = new Rectangle(x, top, t.width + trail(), rowH);
      s.title.component.setBounds(x, top + (rowH - t.height) / 2, t.width, t.height);
      x += t.width + trail() + widthGap;
    }
    area = new Rectangle(left, top + rowH, viewW(), Math.max(0, viewH() - rowH));
    if (expanded != null){ MutableBorderLayout.place(expanded.content, area.x, area.y, area.width, area.height, true, true); }
  }
  @Override boolean hides(AWidget k){
    for (var s : sections){ if (s.content == k){ return s != expanded; } }
    return false;
  }
  @Override Rectangle region(AWidget k){
    if (!tabs){ return null; }
    for (var s : sections){ if (s.content == k){ return area; } }
    return null;
  }
  private void skTabs(Canvas cv){
    float r= 7;
    float x0= area.x + .5f, y0= area.y + .5f, x1= area.x + area.width - .5f, y1= area.y + area.height - .5f;
    int save= cv.save();
    Sk.clip(cv, left, top, viewW(), viewH());
    for (var s : sections){
      if (s == expanded){ continue; }
      var h= s.head;
      int closed= cv.save();
      cv.clipRect(Rect.makeXYWH(h.x, h.y + 3, h.width, h.height - 3));
      Sk.paint.setColor(fg & 0xFFFFFF | 0x22 + shade(s) << 24);
      Sk.rrect(cv, h.x, h.y + 3, h.width, h.height + r, r, Sk.paint);
      cv.restoreToCount(closed);
    }
    var b= new PathBuilder().moveTo(x0, y0);
    if (expanded != null){
      var h= expanded.head;
      float a= h.x + .5f, c= h.x + h.width - .5f, t= h.y + .5f;
      b.lineTo(a, y0).lineTo(a, t + r).quadTo(a, t, a + r, t).lineTo(c - r, t).quadTo(c, t, c, t + r).lineTo(c, y0);
    }
    b.lineTo(x1 - r, y0).quadTo(x1, y0, x1, y0 + r).lineTo(x1, y1 - r).quadTo(x1, y1, x1 - r, y1).lineTo(x0 + r, y1).quadTo(x0, y1, x0, y1 - r).closePath();
    Sk.paint.setColor(bg);
    try (var p= b.build(); var line= new Paint().setAntiAlias(true).setMode(PaintMode.STROKE).setStrokeWidth(1).setColor(fg & 0xFFFFFF | 0x70000000)){
      cv.drawPath(p, Sk.paint);
      cv.drawPath(p, line);
    }
    if (onClose != null){ for (var s : sections){ skHead(cv, s); } }
    cv.restoreToCount(save);
  }
  private int shade(Section s){
    var under= frame.mouse.over(this) ? part(frame.mouse.at(this)) : null;
    if (under == null || under.s != s){ return 0; }
    return frame.mouse.pressing() && under.equals(pressed) ? 0x30 : 0x12;
  }
  @Override void sk(Canvas cv){
    if (tabs){ skTabs(cv); return; }
    super.sk(cv);
    int save= cv.save();
    Sk.clip(cv, left, top, viewW(), viewH());
    for (var s : sections){ skHead(cv, s); }
    cv.restoreToCount(save);
  }
  void skHead(Canvas cv, Section s){
    var h= s.head;
    Sk.paint.setColor(fg & 0xFFFFFF | (s == expanded ? 0x60 : 0x30) + shade(s) << 24);
    if (!tabs){ Sk.rrect(cv, h.x, h.y, h.width, h.height, 4, Sk.paint); }
    Sk.stroke.setColor(fg & 0xFFFFFF | 0xA0000000);
    float y= h.y + h.height / 2f;
    if (!tabs){
      float x= h.x + mark / 2f;
      if (s == expanded){ cv.drawLine(x - 4, y - 2, x, y + 2, Sk.stroke); cv.drawLine(x, y + 2, x + 4, y - 2, Sk.stroke); }
      else{ cv.drawLine(x - 2, y - 4, x + 2, y, Sk.stroke); cv.drawLine(x + 2, y, x - 2, y + 4, Sk.stroke); }
    }
    if (onClose == null){ return; }
    float x= h.x + h.width - mark / 2f;
    cv.drawLine(x - 3, y - 3, x + 3, y + 3, Sk.stroke);
    cv.drawLine(x - 3, y + 3, x + 3, y - 3, Sk.stroke);
  }
  Part part(Point p){
    if (!view().contains(p)){ return null; }
    for (var s : sections){
      if (s.head.contains(p)){ return new Part(s, onClose != null && p.x >= s.head.x + s.head.width - mark); }
    }
    return null;
  }
  boolean click(Point release){
    var p= part(release);
    if (p == null || !p.equals(pressed)){ return false; }
    handle(p.x() ? onClose : onTitleClick, p.s());
    return true;
  }
  void handle(SectionHandler$j0g$0 h, Section s){
    var self= this;
    frame.guiRun.queue.submit(SkMouse.whileShown(s.title, new MF$7$1(){ @Override public Object mut$$hash$0(){
      return h.mut$$hash$2(self, frame.onEdtAndWait(() -> n(sections.indexOf(s))));
    }}));
  }
  void expand(Section s){
    if (s == expanded){ return; }
    if (expanded != null){ frame.mouse.hidden(expanded.content); }
    expanded = s;
  }
  @Override public Object mut$section$0(){ return new _RegionFiller(frame, (t, mt) -> _RegionFiller.and(frame, (s, make) -> add(frame.build(t, mt), frame.build(s, make)))); }
  @Override public Object mut$tabs$1(Object b){ return reStyle(() -> tabs = Util.isTrue(b)); }
  @Override public Object mut$expand$1(Object i){
    long k= Util.natToLong(i);
    return reStyle(() -> expand(at(k)));
  }
  @Override public Object mut$collapse$1(Object i){
    long k= Util.natToLong(i);
    return reStyle(() -> { if (at(k) == expanded){ expand(null); } });
  }
  @Override public Object mut$remove$1(Object i){
    long k= Util.natToLong(i);
    return reStyle(() -> {
      var s= at(k);
      sections.remove(s);
      if (s == expanded){ expanded = null; }
      for (var w : List.of(s.title, s.content)){ detach(w); }
    });
  }
  @Override public Object mut$title$1(Object i){ return replacer(Util.natToLong(i), true); }
  @Override public Object mut$content$1(Object i){ return replacer(Util.natToLong(i), false); }
  @Override public Object mut$onTitleClick$1(Object h){ return onEdt(() -> onTitleClick = (SectionHandler$j0g$0) h); }
  @Override public Object mut$onClose$1(Object h){
    return reStyle(() -> {
      onClose = (SectionHandler$j0g$0) h;
      sections.forEach(this::grow);
    });
  }
  @Override public Object mut$size$0(){ return frame.onEdtAndWait(() -> n(sections.size())); }
  boolean collapses(Object i){
    long k= Util.natToLong(i);
    return frame.onEdtAndWait(() -> !tabs && at(k) == expanded);
  }
  @Override public Object mut$isExpanded$1(Object i){
    long k= Util.natToLong(i);
    return frame.onEdtAndWait(() -> Util.bool(at(k) == expanded));
  }
}
