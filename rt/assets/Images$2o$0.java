package _base;

public interface Images$2o$0{
  default Object imm$$hash$3(Object width, Object height, Object background){ return Image$1c$0Instance.builder(width, height, background); }
  default Object imm$fromBytes$2(Object bytes, Object maxPixels){
    var bs= Byte$o$0Instance.unwrapAll(bytes);
    return new Image$1c$0Instance(AssetImageRead.decode("A list of "+bs.length+" bytes", bs, AssetBytesRead.nat(maxPixels)));
  }
  Images$2o$0 instance= new Images$2o$0(){};
}
