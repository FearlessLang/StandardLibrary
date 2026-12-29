package _base;

public interface _ImageRead$lk$0{
  default Object imm$consumeImage$4(Object requestId, Object path, Object diskPath, Object maxPixels){
    AssetBytesRead.consumeOnce(
      AssetBytesRead.str(requestId),
      "Image",
      AssetBytesRead.str(path),
      AssetBytesRead.str(diskPath)
      );
    return AssetImageRead.readImage(path, diskPath, maxPixels);
  }
  _ImageRead$lk$0 instance= new _ImageRead$lk$0(){};
}