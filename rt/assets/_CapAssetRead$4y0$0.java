package _base;

public final class _CapAssetRead$4y0$0 implements CapAssetRead$4y0$0{
  @Override public Object mut$iso$0(){ return this; }
  @Override public Object mut$close$0(){ return this; }
  @Override public Object mut$readStr$3(Object path, Object diskPath, Object cleaner){
    return TextCleaning.run(false, cleaner, AssetBytesRead.bytes(AssetBytesRead.str(path), AssetBytesRead.str(diskPath)));
  }
  @Override public Object mut$readUStr$3(Object path, Object diskPath, Object cleaner){
    return TextCleaning.run(true, cleaner, AssetBytesRead.bytes(AssetBytesRead.str(path), AssetBytesRead.str(diskPath)));
  }
  @Override public Object mut$readImage$3(Object path, Object diskPath, Object maxPixels){
    return AssetImageRead.readImage(path, diskPath, maxPixels);
  }
}
