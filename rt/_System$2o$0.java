package _base;
import java.security.SecureRandom;
import java.util.*;

public final class _System$2o$0 implements System$2o$0{
  private static final SecureRandom seeds= new SecureRandom();
  @Override public Object mut$randomSeed$0(){ return Nat$c$0Instance.instance(seeds.nextLong()); }
  @Override public Object mut$iso$0(){ return this; }
  @Override public Object mut$close$0(){ return this; }
  @Override public Object mut$try$0(){ return new _CapTry$2s$0(); }
  @Override public Object mut$floatMath$0(){ return new _CapFloatMath$4y0$0(); }
  @Override public Object mut$out$0(){ return new _CapOutput$m8$0(); }
  @Override public Object mut$inputCursor$0(){ return new _CapInputCursor$js0$0(); }
  @Override public Object mut$readLog$1(Object inMemLog){
    return new _CapLogReader$4yo$1((InMemoryLog$2kk$1)inMemLog); }
  @Override public Object mut$assetRead$0(){ return new _CapAssetRead$4y0$0(); }
  @Override public Object mut$download$0(){ return new _CapDownload$2gw$0(); }
  @Override public Object mut$dataRead$1(Object data){ return new _CapDataRead$2h4$0(data); }
  @Override public Object mut$dataEdit$1(Object data){ return new _CapDataEdit$2h4$0(data); }
  @Override public Object mut$manager$0(){ return new _CapManager$18g$0(); }
  @Override public Object mut$process$0(){ return new _CapProcess$18g$0(); }
  @Override public Object mut$nonPortable$0(){ return new _NonPortable(); }

  @Override public Object mut$gui$0(){ return new _FluentGUI(); }
  @Override public Object mut$revocation$0(){ return new _CapRevocationRoot$4e14$0(); }
  @Override public Object mut$locked$3(Object reads, Object edits, Object f){ return DataFiles.locked(() -> false, List$o$1.instance, reads, edits, _ -> Util.callMF$1(f)).orElseThrow(); }
  @Override public Object mut$locked$4(Object processes, Object reads, Object edits, Object f){ return DataFiles.locked(() -> false, processes, reads, edits, is -> Util.callMF$2(f, is)).orElseThrow(); }
  @Override public Object mut$lockedUpTo$5(Object time, Object processes, Object reads, Object edits, Object f){
    var micros= _CapFollowCursor$13j4$0.micros(time);
    var start= System.nanoTime();
    return DataFiles.locked(() -> micros >= 0 && System.nanoTime()-start >= micros*1000, processes, reads, edits, is -> Util.callMF$2(f, is)).<Object>map(Util::optSome).orElse(Util.optEmpty());
  }
  @Override public Object mut$book$1(Object process){ return ((_RunningMain$2dk$0)process).book(); }

}