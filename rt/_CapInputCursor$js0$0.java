package _base;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static _base.Util.*;

public final class _CapInputCursor$js0$0 implements CapInputCursor$js0$0{
  private static final ArrayList<Path> files= opened();
  private static ArrayList<Path> opened(){
    var res= new ArrayList<Path>();
    if (System.getProperty("fearlessInput.file") != null){ res.add(pathProperty("fearlessInput.file")); }
    return res;
  }
  static void add(List<Path> more){ synchronized (files){ files.addAll(more); files.notifyAll(); } }
  private int at= 0;
  @Override public Object mut$iso$0(){ return this; }
  @Override public Object mut$close$0(){ return this; }
  @Override public Object mut$$hash$0(){ synchronized (files){ return at < files.size() ? optSome(new Input(files.get(at))) : optEmpty(); } }
  @Override public Object mut$next$0(){ at += 1; return Void$o$0.instance; }
  @Override public Object mut$await$0(){ return arrived(-1); }
  @Override public Object mut$awaitUpTo$1(Object time){
    var file= arrived(_CapFollowCursor$13j4$0.micros(time));
    return file == null ? optEmpty() : optSome(file);
  }
  private Object arrived(long micros){
    var end= System.nanoTime()+micros*1000;
    synchronized (files){
      try{
        while (at >= files.size()){
          if (micros < 0){ files.wait(); continue; }
          var left= end-System.nanoTime();
          if (left <= 0){ return null; }
          files.wait(left/1_000_000, (int)(left%1_000_000));
        }
      }
      catch (InterruptedException _){ throw nonDetErr("The wait for an input file was interrupted."); }
      return new Input(files.get(at));
    }
  }
  private record Input(Path at) implements CapInput$b4$0{
    @Override public Object mut$iso$0(){ return this; }
    @Override public Object mut$close$0(){ return this; }
    @Override public Object mut$path$0(){ return _NonPortable.fsPath(at.toAbsolutePath()); }
    @Override public Object mut$content$0(){ return Files.isDirectory(at) ? optEmpty() : optSome(new InputFile(at)); }
  }
}
