package _base;

public interface _SvgRead$5k$0{
  default Object imm$$hash$2(Object path, Object text){
    var p= AssetBytesRead.str(path);
    var t= ((UStr$s$0Instance)text).val();
    return SvgRead.read(p.isEmpty() ? "" : "Resource with path "+p.substring("fear:".length())+"\n", new String(t, 0, t.length));
  }
  _SvgRead$5k$0 instance= new _SvgRead$5k$0(){};
}
