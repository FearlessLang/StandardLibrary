package _base;

public interface _TxtRead$5k$0{
  default Object imm$consumeStr$4(Object requestId, Object path, Object diskPath, Object cleaner){
    AssetBytesRead.consumeOnce(AssetBytesRead.str(requestId), "Str", AssetBytesRead.str(path), AssetBytesRead.str(diskPath));
    return TextCleaning.run(false, cleaner, AssetBytesRead.bytes(AssetBytesRead.str(path), AssetBytesRead.str(diskPath)));
  }
  default Object imm$consumeUStr$4(Object requestId, Object path, Object diskPath, Object cleaner){
    AssetBytesRead.consumeOnce(AssetBytesRead.str(requestId), "UStr", AssetBytesRead.str(path), AssetBytesRead.str(diskPath));
    return TextCleaning.run(true, cleaner, AssetBytesRead.bytes(AssetBytesRead.str(path), AssetBytesRead.str(diskPath)));
  }
  _TxtRead$5k$0 instance= new _TxtRead$5k$0(){};
}