package _base;

import static _base.Util.*;
import static java.nio.charset.StandardCharsets.UTF_8;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;
import java.util.regex.Pattern;

public final class _RunningMain$2dk$0 implements RunningMain$2dk$0{
  private static final Set<_RunningMain$2dk$0> running= ConcurrentHashMap.newKeySet();
  private final String name;
  private final String marker= _CapSync$5k$0.marker();
  private final Process p;
  private final Thread out;
  private final Thread err;
  private final StringBuilder tail= new StringBuilder();
  private volatile Object given;
  private final ProcessLocks.Child child;
  private int markers= 0;
  private boolean lost= false;
  _RunningMain$2dk$0(String name, String names, Optional<String> arg){
    this.name= name;
    System.out.flush();
    System.err.flush();
    try{
      AppLog.start();
      p= new ProcessBuilder(_CapSync$5k$0.command(name, names, marker, arg.isPresent())).start();
      running.add(this);
      p.onExit().thenRun(() -> running.remove(this));
      if (arg.isPresent()){ p.getOutputStream().write((arg.get()+"\n").getBytes(UTF_8)); p.getOutputStream().flush(); }
    }
    catch (IOException|UncheckedIOException _){ throw nonDetErr("The process running "+name+" could not be started."); }
    child= new ProcessLocks.Child(p);
    out= ProcessLocks.daemon("output of "+name, () -> _CapSync$5k$0.forward(p.getInputStream()));
    err= ProcessLocks.daemon("errors of "+name, () -> {
      try{
        var rest= eachLine(p.getErrorStream(), this::heard);
        if (!rest.isEmpty()){ System.err.print(rest.split(Pattern.quote(marker), 2)[0]+"\n"); }
      }
      finally{ ProcessLocks.wasRead(child); }
    });
  }
  ///A line of the error output: a message starts with the marker, and the result is between two lines that are the marker.
  private void heard(String line){
    if (line == null){ lost |= markers == 1; return; }
    var at= line.indexOf(marker);
    if (at < 0 && markers == 1){ keep(line); return; }
    if (at != 0){ System.err.print((at < 0 ? line : line.substring(0, at))+"\n"); }
    if (at < 0){ return; }
    var message= line.substring(at+marker.length());
    if (!message.isEmpty()){ ProcessLocks.hearChild(child, message.substring(1)); return; }
    if (markers == 1){ keep(marker); }
    markers += 1;
  }
  private void keep(String line){
    try{ if (!lost){ tail.append(line+"\n"); } }
    catch (OutOfMemoryError _){
      lost = true;
      tail.setLength(0);
      tail.trimToSize();
    }
  }
  static Optional<Object> infos(LongSupplier left, List<Object> processes){
    var ps= processes.stream().map(x -> (_RunningMain$2dk$0)x).toList();
    if (!ps.stream().allMatch(x -> ProcessLocks.awaitEnd(left, x.child))){ return Optional.empty(); }
    return Optional.of(List$o$1Instance.wrap(ps.stream().map(_RunningMain$2dk$0::outcome).toList()));
  }
  Object book(){
    var lambda= DataFiles.inLambda(".book is called outside of the lambda of a .locked.");
    var res= Bookings$ao$0.instance;
    var b= ProcessLocks.book(lambda, child);
    if (b.isPresent()){ return b.get() ? res.imm$booked$0() : res.imm$notBooked$0(); }
    return res.imm$ended$1(outcome());
  }
  void terminate(Object info){
    if (!ProcessLocks.beforeEnd(child, () -> given = info)){ return; }
    p.toHandle().destroyForcibly();
    ProcessLocks.awaitEnd(ProcessLocks.forever, child);
  }
  private Object outcome(){
    try{ out.join(); err.join(); }
    catch (InterruptedException _){ throw nonDetErr("The wait for the process running "+name+" was interrupted."); }
    if (lost){ throw nonDetErr("The result of the process running "+name+" does not fit in the memory of this program."); }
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
