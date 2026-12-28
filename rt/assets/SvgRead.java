package _base;

import static java.nio.charset.StandardCharsets.UTF_8;
import static javax.xml.stream.XMLStreamConstants.*;

import java.io.StringReader;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import javax.xml.stream.Location;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;

import io.github.humbleui.skija.Data;
import io.github.humbleui.skija.Image;
import io.github.humbleui.skija.ImageInfo;
import io.github.humbleui.skija.Surface;
import io.github.humbleui.skija.svg.SVGDOM;
import io.github.humbleui.skija.svg.SVGLength;

final class SvgRead{
  record Kind(String accepted, Predicate<String> ok){}
  record Open(String name, String id){}
  private static final int max= 1_000_000;
  private static final Pattern number= Pattern.compile("\\s*,?\\s*([-+]?(?:[0-9]+\\.?[0-9]*|\\.[0-9]+)(?:[eE][-+]?[0-9]+)?)");
  private static final Pattern flag= Pattern.compile("\\s*,?\\s*([01])");
  private static final Pattern command= Pattern.compile("\\s*([mlhvcsqtazMLHVCSQTAZ])([^mlhvcsqtazMLHVCSQTAZ]*)");
  private static final Pattern function= Pattern.compile("\\s*,?\\s*([a-zA-Z]+)\\s*\\(([^()]*)\\)");
  private static final Map<String,Set<Integer>> arguments= Map.ofEntries(
    Map.entry("M", Set.of(2)), Map.entry("L", Set.of(2)), Map.entry("H", Set.of(1)), Map.entry("V", Set.of(1)), Map.entry("C", Set.of(6)),
    Map.entry("S", Set.of(4)), Map.entry("Q", Set.of(4)), Map.entry("T", Set.of(2)), Map.entry("A", Set.of(7)), Map.entry("Z", Set.of(0)),
    Map.entry("translate", Set.of(1, 2)), Map.entry("scale", Set.of(1, 2)), Map.entry("rotate", Set.of(1, 3)),
    Map.entry("skewX", Set.of(1)), Map.entry("skewY", Set.of(1)), Map.entry("matrix", Set.of(6)));
  private static final String colour= "#(?:[0-9a-fA-F]{3}){1,2}";
  private static final String id= "[a-zA-Z_][a-zA-Z0-9_.-]*";
  private static final Kind coordinate= number(-max, max);
  private static final Kind size= number(0, max);
  private static final Kind fraction= number(0, 1);
  private static final Kind rule= words("nonzero", "evenodd");
  private static final Kind paint= new Kind("\"none\", \"#RGB\", \"#RRGGBB\" and \"url(#id)\"", v -> v.matches("none|"+colour+"|url\\(#"+id+"\\)"));
  private static final Kind transform= new Kind("lists of translate(..), scale(..), rotate(..), skewX(..), skewY(..) and matrix(..)", SvgRead::isTransform);
  private static final Kind points= new Kind("lists of points", v -> count(v, false, -max) % 2 == 0);
  private static final Map<String,Kind> kinds= Map.ofEntries(
    Map.entry("id", new Kind("a letter or \"_\", then letters, digits, \"_\", \".\" and \"-\"", v -> v.matches(id))),
    Map.entry("fill", paint), Map.entry("stroke", paint), Map.entry("stop-color", new Kind("\"#RGB\" and \"#RRGGBB\"", v -> v.matches(colour))),
    Map.entry("clip-path", new Kind("\"url(#id)\"", v -> v.matches("url\\(#"+id+"\\)"))), Map.entry("xlink:href", new Kind("\"#id\"", v -> v.matches("#"+id))),
    Map.entry("fill-rule", rule), Map.entry("clip-rule", rule), Map.entry("transform", transform), Map.entry("gradientTransform", transform),
    Map.entry("fill-opacity", fraction), Map.entry("stroke-opacity", fraction), Map.entry("stop-opacity", fraction), Map.entry("opacity", fraction), Map.entry("offset", fraction),
    Map.entry("stroke-width", size), Map.entry("width", size), Map.entry("height", size), Map.entry("r", size), Map.entry("rx", size), Map.entry("ry", size),
    Map.entry("stroke-linecap", words("butt", "round", "square")), Map.entry("stroke-linejoin", words("miter", "round", "bevel")), Map.entry("stroke-miterlimit", number(1, max)),
    Map.entry("stroke-dasharray", new Kind("lists of numbers from 0 to "+max, v -> count(v, false, 0) > 0)),
    Map.entry("gradientUnits", words("userSpaceOnUse", "objectBoundingBox")),
    Map.entry("viewBox", new Kind("four numbers, where the last two are more than 0", v -> count(v, false, -max) == 4 && side(v, 2) > 0 && side(v, 3) > 0)),
    Map.entry("points", points), Map.entry("d", new Kind("the path data of SVG 1.1", SvgRead::isPath)));
  private static final List<String> shapes= List.of("path", "rect", "circle", "polygon", "polyline");
  private static final List<String> inGroup= Stream.concat(shapes.stream(), Stream.of("g", "defs", "use", "clipPath", "linearGradient", "radialGradient")).toList();
  private static final Map<String,List<String>> inside= Map.of("", List.of("svg"), "svg", inGroup, "g", inGroup, "defs", inGroup, "clipPath", shapes, "linearGradient", List.of("stop"), "radialGradient", List.of("stop"));
  private static final String look= "id fill fill-opacity fill-rule stroke stroke-width stroke-opacity stroke-linecap stroke-linejoin stroke-miterlimit clip-path transform ";
  private static final String dashed= look+"opacity stroke-dasharray stroke-dashoffset ";
  private static final String gradient= "id gradientUnits gradientTransform ";
  private static final Map<String,List<String>> attributes= Map.ofEntries(
    list("svg", "viewBox width height"), list("g", look+"opacity"), list("defs", ""), list("use", look+"xlink:href"), list("clipPath", "id"),
    list("path", dashed+"clip-rule d"), list("polygon", dashed+"clip-rule points"), list("polyline", dashed+"clip-rule points"),
    list("circle", dashed+"cx cy r"), list("rect", look+"opacity x y width height rx ry"),
    list("linearGradient", gradient+"x1 y1 x2 y2"), list("radialGradient", gradient+"cx cy r fx fy"), list("stop", "offset stop-color stop-opacity"));
  private static final Map<String,List<String>> needed= Map.ofEntries(
    list("svg", "viewBox"), list("g", ""), list("defs", ""), list("use", "xlink:href"), list("clipPath", "id"), list("path", "d"), list("polygon", "points"), list("polyline", "points"),
    list("circle", "r"), list("rect", "width height"), list("linearGradient", "id"), list("radialGradient", "id"), list("stop", "offset stop-color"));
  private static final Map<String,List<String>> targets= Map.of("fill", List.of("linearGradient", "radialGradient"), "stroke", List.of("linearGradient", "radialGradient"), "clip-path", List.of("clipPath"),
    "xlink:href", Stream.concat(shapes.stream(), Stream.of("g")).toList());

  private static Kind number(int from, int to){ return new Kind("numbers from "+from+" to "+to, v -> count(v, false, from) == 1 && side(v, 0) <= to); }
  private static Kind words(String... ws){ return new Kind(quoted(List.of(ws)), List.of(ws)::contains); }
  private static Map.Entry<String,List<String>> list(String name, String words){ return Map.entry(name, words.isEmpty() ? List.of() : List.of(words.split(" "))); }
  private static String quoted(List<String> ws){ return ws.stream().map(w -> "\""+w+"\"").collect(Collectors.joining(", ")); }
  private static String numbers(String list){ return number.matcher(list).replaceAll(" $1").strip(); }
  private static double side(String list, int i){ return Double.parseDouble(numbers(list).split(" ")[i]); }
  private static String plain(String a, String value){
    return switch (a){
      case "viewBox", "points", "stroke-dasharray" -> numbers(value);
      case "transform", "gradientTransform" -> function.matcher(value).replaceAll(m -> " "+m.group(1)+"("+numbers(m.group(2))+")").strip();
      case "stroke-width" -> side(value, 0) == 0 ? "0.000001" : value;
      default -> value;
    };
  }
  private static int count(String list, boolean arc, int min){
    var m= number.matcher(list);
    for (int n= 0, at= 0; ; n += 1, at = m.end()){
      var isFlag= arc && (n % 7 == 3 || n % 7 == 4);
      if (!m.usePattern(isFlag ? flag : number).region(at, list.length()).lookingAt()){ return list.substring(at).matches("\\s*") ? n : -1; }
      var value= Double.parseDouble(m.group(1));
      if (value < min || value > max || n == 0 && m.group().contains(",")){ return -1; }
    }
  }
  private static boolean isPath(String v){
    var m= command.matcher(v);
    var at= 0;
    for (var first= true; m.find(); first = false){
      var name= m.group(1).toUpperCase(Locale.ROOT);
      var n= count(m.group(2), name.equals("A"), -max);
      var per= arguments.get(name).iterator().next();
      var right= per == 0 ? n == 0 : n > 0 && n % per == 0;
      if (m.start() != at || !right || first && !name.equals("M")){ return false; }
      at = m.end();
    }
    return at == v.length();
  }
  private static boolean isTransform(String v){
    var m= function.matcher(v);
    var at= 0;
    while (m.find()){
      if (m.start() != at || !arguments.getOrDefault(m.group(1), Set.of()).contains(count(m.group(2), false, -max))){ return false; }
      at = m.end();
    }
    return at > 0 && v.substring(at).matches("\\s*");
  }
  private final String subject;
  private final String text;
  private Location before;
  private final XMLStreamReader xml;
  private final ArrayDeque<Open> open= new ArrayDeque<>(List.of(new Open("", "")));
  private final HashSet<String> ids= new HashSet<>();
  private final HashMap<String,String> ended= new HashMap<>();
  private final StringBuilder plain= new StringBuilder();
  private String viewBox;
  private SvgRead(String subject, String text, XMLStreamReader xml){ this.subject= subject; this.text= text; this.xml= xml; }
  private Error refused(String what, String then){
    var at= before.getColumnNumber()-1;
    for (int i= 1, start= 0; i < before.getLineNumber(); i += 1){ at += text.indexOf('\n', start)+1-start; start = text.indexOf('\n', start)+1; }
    if (at > 0 && text.charAt(at-1) == '<'){ at -= 1; }
    while (Character.isWhitespace(text.charAt(at))){ at += 1; }
    var head= text.substring(0, at);
    return Util.detErr(subject+what+" at line "+(head.chars().filter(c -> c == '\n').count()+1)+", column "+(at-head.lastIndexOf('\n'))+" "+then);
  }
  static Svg$c$0Instance read(String subject, String anyText){
    var text= anyText.replace("\r\n", "\n").replace('\r', '\n');
    var factory= XMLInputFactory.newDefaultFactory();
    factory.setProperty(XMLInputFactory.SUPPORT_DTD, false);
    try{
      var res= new SvgRead(subject, text, factory.createXMLStreamReader(new StringReader(text)));
      while (res.xml.hasNext()){ res.next(); }
      return new Svg$c$0Instance(res.plain.toString().getBytes(UTF_8), side(res.viewBox, 2), side(res.viewBox, 3));
    }
    catch (XMLStreamException e){
      throw Util.detErr(subject+"This text is not an SVG image: it is not well formed XML at line "+e.getLocation().getLineNumber()+", column "+e.getLocation().getColumnNumber()+".");
    }
  }
  private void next() throws XMLStreamException{
    before = xml.getLocation();
    switch (xml.next()){
      case START_ELEMENT -> start();
      case END_ELEMENT -> { var e= open.pop(); ended.put(e.id(), e.name()); plain.append("</"+e.name()+">"); }
      case COMMENT, SPACE, END_DOCUMENT -> {}
      case CHARACTERS, CDATA -> { if (!xml.isWhiteSpace()){ throw refused("The text \""+xml.getText().strip()+"\"", "is not accepted: an SVG image of Fearless has no text."); } }
      default -> throw refused("The XML", "is not accepted: an SVG image of Fearless has no DOCTYPE and no processing instruction.");
    }
  }
  private static String name(String prefix, String local){ return prefix == null || prefix.isEmpty() ? local : prefix+":"+local; }
  private void start(){
    var name= name(xml.getPrefix(), xml.getLocalName());
    var parent= open.peek().name();
    var accepted= inside.getOrDefault(parent, List.of());
    if (!accepted.contains(name)){
      var where= parent.isEmpty() ? "as first element" : "inside \"<"+parent+">\"";
      throw refused("The SVG element \"<"+name+">\"", "is not accepted "+where+".\nThe elements accepted "+where+" are: "+quoted(accepted)+".");
    }
    var isSvg= "http://www.w3.org/2000/svg".equals(xml.getNamespaceURI());
    if (!isSvg){ throw refused("The SVG element \"<"+name+">\"", "is not accepted: the element \"<svg>\" needs the attribute xmlns=\"http://www.w3.org/2000/svg\"."); }
    plain.append("<"+name+(name.equals("svg") ? " xmlns=\"http://www.w3.org/2000/svg\" xmlns:xlink=\"http://www.w3.org/1999/xlink\"" : ""));
    var found= new HashSet<String>();
    for (int i= 0; i < xml.getAttributeCount(); i += 1){
      var a= name(xml.getAttributePrefix(i), xml.getAttributeLocalName(i));
      found.add(a);
      attribute(name, a, xml.getAttributeValue(i));
    }
    plain.append(">");
    needed.get(name).stream().filter(a -> !found.contains(a)).findFirst().ifPresent(a -> { throw refused("The SVG element \"<"+name+">\"", "needs the attribute \""+a+"\"."); });
    open.push(new Open(name, found.contains("id") ? xml.getAttributeValue(null, "id") : ""));
  }
  private void attribute(String name, String a, String value){
    var accepted= attributes.get(name).stream().filter(x -> !x.equals("clip-path") || !open.peek().name().equals("clipPath")).toList();
    if (!accepted.contains(a)){ throw refused("The attribute \""+a+"\" of the SVG element \"<"+name+">\"", "is not accepted.\nThe accepted attributes are: "+quoted(accepted)+"."); }
    if (a.equals("viewBox")){ viewBox = value; }
    if (name.equals("svg") && !a.equals("viewBox")){ return; }
    var kind= kinds.getOrDefault(a, coordinate);
    var what= "The value \""+value+"\" of the attribute \""+a+"\" of the SVG element \"<"+name+">\"";
    if (!kind.ok().test(value)){ throw refused(what, "is not accepted.\nThe accepted values are: "+kind.accepted()+"."); }
    if (a.equals("id") && !ids.add(value)){ throw refused(what, "is not accepted: it is the id of another element."); }
    var hash= value.indexOf('#');
    var target= targets.get(a);
    var refers= target != null && (value.startsWith("url") || a.equals("xlink:href"));
    if (!refers || target.contains(ended.getOrDefault(value.substring(hash+1).replace(")", ""), ""))){ plain.append(" "+a+"=\""+plain(a, value)+"\""); return; }
    throw refused(what, "is not accepted: no element with that id ends before it.\nThe accepted elements with that id are: "+quoted(target)+".");
  }
  static Image draw(byte[] text, double width, double height, int w, int h){
    try (var data= Data.makeFromBytes(text); var dom= new SVGDOM(data); var root= dom.getRoot(); var surf= Surface.makeRaster(ImageInfo.makeN32Premul(w, h))){
      root.setWidth(new SVGLength((float)width)).setHeight(new SVGLength((float)height));
      dom.setContainerSize((float)width, (float)height).render(surf.getCanvas().scale((float)(w/width), (float)(h/height)));
      return surf.makeImageSnapshot();
    }
  }
}
