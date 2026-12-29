package _base;

import static _base.Util.*;
import static java.nio.charset.StandardCharsets.UTF_8;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;

public final class _RunningMain$2dk$0 implements RunningMain$2dk$0{
  private static final Set<_RunningMain$2dk$0> running= ConcurrentHashMap.newKeySet();
  private final String name;
  private final long number= LockTable.child();
  private final String marker= _CapSync$5k$0.marker();
  private final Process p;
  private final Thread out;
  private final Thread err;
  private final StringBuilder tail= new StringBuilder();
  private volatile Object given;
  private volatile boolean ended= false;
  _RunningMain$2dk$0(String name, String names, Optional<String> arg){
    this.name= name;
    System.out.flush();
    System.err.flush();
    try{
      AppLog.start();
      p= new ProcessBuilder(_CapSync$5k$0.command(name, names, marker, number, arg.isPresent())).start();
      running.add(this);
      p.onExit().thenRun(() -> running.remove(this));
      if (arg.isPresent()){ p.getOutputStream().write((arg.get()+"\n").getBytes(UTF_8)); p.getOutputStream().flush(); }
    }
    catch (IOException|UncheckedIOException _){ throw nonDetErr("The process running "+name+" could not be started."); }
    out= Thread.startVirtualThread(() -> _CapSync$5k$0.forward(p.getInputStream()));
    err= Thread.startVirtualThread(() -> _CapSync$5k$0.forward(p.getErrorStream(), marker, tail));
  }
  static Optional<Object> infos(BooleanSupplier passed, LockTable.Wait w, List<Object> processes){
    var ps= processes.stream().map(x -> (_RunningMain$2dk$0)x).toList();
    if (!ps.stream().allMatch(x -> x.ended || LockTable.awaitEnd(passed, w, x.number, x::over))){ return Optional.empty(); }
    return Optional.of(List$o$1Instance.wrap(ps.stream().map(_RunningMain$2dk$0::outcome).toList()));
  }
  private boolean over(){ return !p.isAlive(); }
  Object book(){
    var held= DataFiles.inLambda(".book is called outside of the lambda of a .locked.");
    var res= Bookings$ao$0.instance;
    while (!ended()){
      var b= LockTable.bookIn(held, number);
      if (b.isPresent()){ return b.get() == LockTable.Booked.booked ? res.imm$booked$0() : res.imm$notBooked$0(); }
      LockTable.pause();
    }
    return res.imm$ended$1(outcome());
  }
  void terminate(Object info){
    if (ended()){ return; }
    given = info;
    LockTable.close(number);
    p.toHandle().destroyForcibly();
    while (!ended()){ LockTable.pause(); }
  }
  private boolean ended(){
    ended = ended || LockTable.hasEnded(number, this::over);
    return ended;
  }
  private Object outcome(){
    try{ out.join(); err.join(); }
    catch (InterruptedException _){ throw nonDetErr("The wait for the process running "+name+" was interrupted."); }
    var text= tail.toString();
    if (!text.endsWith(marker+"\n")){
      if (given != null){ return given; }
      throw nonDetErr("The process running "+name+" ended with "+p.exitValue()+" before its main ended.");
    }
    var nl= text.indexOf('\n');
    var kind= text.substring(0, nl);
    var rest= text.substring(nl+1, text.length()-marker.length()-1).stripTrailing();
    var info= (Info$o$0)(rest.isEmpty() ? Infos$1c$0.instance.imm$msg$1(new Str$c$0Instance("")) : Infos$1c$0.instance.imm$fromStr$1(strOf(rest, "The result of the process running "+name)));
    if (kind.equals("ok")){ return info; }
    if (kind.equals("det")){ throw deterministic(info); }
    assert kind.equals("nondet");
    throw nonDeterministic(info);
  }
}
