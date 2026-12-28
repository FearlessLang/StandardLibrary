package _base;

import java.awt.Window;
import java.io.File;
import java.lang.reflect.InvocationTargetException;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.swing.JFileChooser;
import javax.swing.SwingUtilities;
import javax.swing.filechooser.FileFilter;

final class PickDialog{
  static File show(List<String> extensions){
    _FluentGUI.needsScreen();
    Desk.nonReparenting();
    var shown= new FutureTask<>(() -> shown(extensions));
    try{ SwingUtilities.invokeAndWait(shown); return shown.get(); }
    catch (InterruptedException _){ throw Util.nonDetErr("The wait for the person to pick was interrupted."); }
    catch (InvocationTargetException|ExecutionException e){ throw new Error(e); }
  }
  private static File shown(List<String> extensions){
    var chooser= new JFileChooser();
    chooser.setFileSelectionMode(extensions.isEmpty() ? JFileChooser.DIRECTORIES_ONLY : JFileChooser.FILES_AND_DIRECTORIES);
    chooser.setAcceptAllFileFilterUsed(false);
    chooser.setFileFilter(filter(extensions));
    var window= Stream.of(Window.getWindows()).filter(w -> w instanceof Stage.Win && w.isShowing()).findFirst().orElse(null);
    return chooser.showOpenDialog(window) == JFileChooser.APPROVE_OPTION ? chooser.getSelectedFile() : null;
  }
  private static FileFilter filter(List<String> extensions){
    return new FileFilter(){
      @Override public boolean accept(File f){ return f.isDirectory() || extensions.stream().anyMatch(e -> f.getName().toLowerCase(Locale.ROOT).endsWith("."+e)); }
      @Override public String getDescription(){ return Stream.concat(Stream.of("Folders"), extensions.stream().map(e -> "."+e)).collect(Collectors.joining(", ")); }
    };
  }
}
