package _base;

import java.awt.Component;
import java.awt.Window;
import java.io.File;
import java.lang.reflect.InvocationTargetException;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.SwingUtilities;
import javax.swing.filechooser.FileFilter;
import javax.swing.plaf.basic.BasicFileChooserUI;

final class PickDialog{
  static File show(List<String> extensions){
    _FluentGUI.needsScreen();
    Desk.nonReparenting();
    var shown= new FutureTask<>(() -> shown(extensions));
    try{ SwingUtilities.invokeAndWait(shown); return shown.get(); }
    catch (InterruptedException _){ throw Util.nonDetErr("The wait for the person to pick was interrupted."); }
    catch (InvocationTargetException|ExecutionException e){ throw Util.asFearlessError(e.getCause()); }
  }
  private static File shown(List<String> extensions){
    var window= Stream.of(Window.getWindows()).filter(w -> w instanceof Stage.Win && w.isShowing()).map(w -> (Stage.Win)w).findFirst();
    var chooser= new JFileChooser(){
      @Override protected JDialog createDialog(Component parent){
        var res= super.createDialog(parent);
        if (Desk.x11){ Desk.windowClass(res, window.map(w -> w.stage().windowClass()).orElse(_FluentGUI.mainName)); }
        return res;
      }
    };
    chooser.setFileSelectionMode(extensions.isEmpty() ? JFileChooser.DIRECTORIES_ONLY : JFileChooser.FILES_AND_DIRECTORIES);
    chooser.setAcceptAllFileFilterUsed(false);
    chooser.setFileFilter(filter(extensions));
    picksTheOpenFolder(chooser);
    if (chooser.showOpenDialog(window.orElse(null)) != JFileChooser.APPROVE_OPTION){ return null; }
    return chooser.getSelectedFile() == null ? chooser.getCurrentDirectory() : chooser.getSelectedFile();
  }
  private static void picksTheOpenFolder(JFileChooser chooser){
    var button= chooser.getUI().getDefaultButton(chooser);
    button.addChangeListener(_ -> button.setEnabled(true));
    button.setEnabled(true);
    if (!(chooser.getUI() instanceof BasicFileChooserUI ui)){ return; }
    button.addActionListener(_ -> { if (ui.getFileName() == null || ui.getFileName().isEmpty()){ chooser.approveSelection(); } });
  }
  static boolean accepts(File f, List<String> extensions){ return f.isDirectory() || extensions.stream().anyMatch(e -> f.getName().toLowerCase(Locale.ROOT).endsWith("."+e.toLowerCase(Locale.ROOT))); }
  private static FileFilter filter(List<String> extensions){
    return new FileFilter(){
      @Override public boolean accept(File f){ return accepts(f, extensions); }
      @Override public String getDescription(){ return Stream.concat(Stream.of("Folders"), extensions.stream().map(e -> "."+e)).collect(Collectors.joining(", ")); }
    };
  }
}
