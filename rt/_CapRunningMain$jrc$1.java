package _base;

import static _base.Util.*;
import static java.nio.charset.StandardCharsets.UTF_8;

import java.io.IOException;
import java.lang.ref.Cleaner;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

public final class _CapRunningMain$jrc$1 implements CapRunningMain$jrc$1{
  private final String name;
  private final Process p;
  private final Thread out;
  private final Thread err;
  private final StringBuilder tail= new StringBuilder();
  private boolean settled= false;
  private Object result;
  private Error failure;
  _CapRunningMain$jrc$1(String name, String names, Optional<String> arg){
    this.name= name;
    var marker= _CapProcess$18g$0.marker();
    System.out.flush();
    System.err.flush();
    try{
      p= new ProcessBuilder(_CapProcess$18g$0.command(name, names, marker, arg.isPresent())).start();
      DataFiles.started(p);
      if (arg.isPresent()){ p.getOutputStream().write((arg.get()+"\n").getBytes(UTF_8)); p.getOutputStream().flush(); }
    }
    catch (IOException _){ throw nonDetErr("The process running "+name+" could not be started."); }
    var proc= p;
    var t= tail;
    out= Thread.startVirtualThread(() -> _CapProcess$18g$0.forward(proc.getInputStream()));
    err= Thread.startVirtualThread(() -> _CapProcess$18g$0.forward(proc.getErrorStream(), marker, t));
    dropped.register(this, proc.toHandle()::destroyForcibly);
  }
  private static final Cleaner dropped= Cleaner.create();
  @Override public Object mut$iso$0(){ return this; }
  @Override public Object mut$close$0(){ return this; }
  @Override public Object mut$$hash$0(){ return p.isAlive() ? optEmpty() : optSome(outcome()); }
  @Override public Object mut$await$0(){
    try{ p.waitFor(); }
    catch (InterruptedException e){ throw interrupted(); }
    return outcome();
  }
  @Override public Object mut$awaitUpTo$1(Object time){
    boolean done;
    long t= natToLong(((Duration$ao$0)time).read$get$0());
    try{ done= p.waitFor(t < 0 ? Long.MAX_VALUE : t, TimeUnit.MICROSECONDS); }
    catch (InterruptedException e){ throw interrupted(); }
    if (!done){ return optEmpty(); }
    return optSome(outcome());
  }
  @Override public Object mut$terminate$0(){
    if (!p.isAlive()){ return Void$o$0.instance; }
    p.toHandle().destroyForcibly();
    try{ p.waitFor(); }
    catch (InterruptedException e){ throw interrupted(); }
    joined();
    return Void$o$0.instance;
  }
  ///The result of the main, or the error that the main threw: the same at every call.
  private Object outcome(){
    if (!settled){
      try{ result = ended(); }
      catch (Error e){ failure = e; }
      settled = true;
    }
    if (failure != null){ throw failure; }
    return result;
  }
  private void joined(){
    try{ out.join(); err.join(); }
    catch (InterruptedException e){ throw interrupted(); }
    finally{
      try{ p.getOutputStream().close(); }
      catch (IOException _){}
    }
  }
  private Error interrupted(){ return nonDetErr("The process running "+name+" was interrupted."); }
  private Object ended(){
    joined();
    var text= tail.toString();
    var nl= text.indexOf('\n');
    if (nl < 0){ throw nonDetErr("The process running "+name+" ended with "+p.exitValue()+" before its main ended."); }
    var kind= text.substring(0, nl);
    var rest= text.substring(nl+1).stripTrailing();
    if (kind.equals("ok") && rest.isEmpty()){ return Void$o$0.instance; }
    var info= (Info$o$0)Infos$1c$0.instance.imm$fromStr$1(strOf(rest, "The result of the process running "+name));
    if (kind.equals("ok")){ return info; }
    if (kind.equals("det")){ throw deterministic(info); }
    assert kind.equals("nondet");
    throw nonDeterministic(info);
  }
}
