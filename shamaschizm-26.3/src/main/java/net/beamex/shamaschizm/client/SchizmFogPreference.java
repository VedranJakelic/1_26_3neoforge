package net.beamex.shamaschizm.client;
import java.io.IOException;
import java.nio.file.*;
import java.util.Properties;
/** Local preference only: never stored in a world or synchronized to a server. */
public final class SchizmFogPreference {
 private final Path file;
 private volatile boolean enabled;
 public SchizmFogPreference(Path file){
  this.file=file;
  if(Files.isRegularFile(file))try(var reader=Files.newBufferedReader(file)){
   var p=new Properties();p.load(reader);enabled=Boolean.parseBoolean(p.getProperty("enabled","false"));
  }catch(IOException|IllegalArgumentException ex){enabled=false;}
 }
 public boolean enabled(){return enabled;}
 public synchronized void setEnabled(boolean value)throws IOException{
  Files.createDirectories(file.toAbsolutePath().getParent());
  Path temporary=Files.createTempFile(file.toAbsolutePath().getParent(),"schizm-fog-",".tmp");
  try{
   var p=new Properties();p.setProperty("enabled",Boolean.toString(value));
   try(var writer=Files.newBufferedWriter(temporary)){p.store(writer,"Personal Schizm depth fog. Default: false");}
   Files.move(temporary,file,StandardCopyOption.REPLACE_EXISTING);
   enabled=value;
  }finally{Files.deleteIfExists(temporary);}
 }
}
