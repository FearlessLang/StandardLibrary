package _base;

import static _base.Util.*;
import static java.nio.charset.StandardCharsets.UTF_8;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;

public final class _RunningMain$2dk$0 implements RunningMain$2dk$0{
  private static final Set<_RunningMain$2dk$0> running= ConcurrentHashMap.newKeySet();
  private final String name;
  private final Path file= Waits.child();
  private final String marker= _CapProcess$18g$0.marker();
  private final Process p;
  private final Thread out;
  private final Thread err;
  private final StringBuilder tail= new StringBuilder();
  private Object given;
  private Object result;
  private Error failure;
  _RunningMain$2dk$0(String name, String names, Optional<String> arg){
    this.name= name;
    System.out.flush();
    System.err.flush();
    try{
      p= new ProcessBuilder(_CapProcess$18g$0.command(name, names, marker, file, arg.isPresent())).start();
      running.add(this);
      p.onExit().thenRun(() -> running.remove(this));
      if (arg.isPresent()){ p.getOutputStream().write((arg.get()+"\n").getBytes(UTF_8)); p.getOutputStream().flush(); }
    }
    catch (IOException _){ throw nonDetErr("The process running "+name+" could not be started."); }
    out= Thread.startVirtualThread(() -> _CapProcess$18g$0.forward(p.getInputStream()));
    err= Thread.startVirtualThread(() -> _CapProcess$18g$0.forward(p.getErrorStream(), marker, tail));
  }
  static Optional<Object> infos(BooleanSupplier passed, List<Object> processes){
    var ps= processes.stream().map(x -> (_RunningMain$2dk$0)x).toList();
    for (var x : ps){
      if (!x.awaitEnd(passed)){ Waits.gaveUp("process", x.file.getFileName().toString()); return Optional.empty(); }
    }
    return Optional.of(List$o$1Instance.wrap(ps.stream().map(_RunningMain$2dk$0::outcome).toList()));
  }
  private boolean awaitEnd(BooleanSupplier passed){
    if (ended() || passed.getAsBoolean()){ return ended(); }
    try (var _= Waits.on("process", file.getFileName().toString())){
      while (!ended() && !passed.getAsBoolean()){ Waits.pause(); }
    }
    return ended();
  }
  Object book(){
    DataFiles.inLambda("sys.book is called outside of the lambda of a sys.locked.");
    var res= Bookings$ao$0.instance;
    while (!ended()){
      var s= Waits.stuck(file);
      if (s.isPresent()){ return DataFiles.book(s.get()) ? res.imm$booked$0() : res.imm$notBooked$0(); }
      Waits.pause();
    }
    return res.imm$ended$1(outcome());
  }
  void terminate(Object info){
    if (ended()){ return; }
    given = info;
    p.toHandle().destroyForcibly();
    while (!ended()){ Waits.pause(); }
  }
  private boolean ended(){ return !p.isAlive() && Waits.ended(file); }
  private synchronized Object outcome(){
    if (result == null && failure == null){
      try{ result = settled(); }
      catch (Error e){ failure = e; }
    }
    if (failure != null){ throw failure; }
    return result;
  }
  private Object settled(){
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
