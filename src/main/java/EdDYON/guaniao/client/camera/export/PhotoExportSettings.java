package EdDYON.guaniao.client.camera.export;

import EdDYON.guaniao.GuaniaoMod;
import com.google.gson.*;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import net.minecraft.client.Minecraft;

/** Client-local preferences; no server configuration or world data is changed. */
final class PhotoExportSettings {
    private static PhotoExportSettings instance;
    PhotoExports.Mode mode=PhotoExports.Mode.ORIGINAL;
    Path directory;
    private final Path file;

    private PhotoExportSettings(){
        Path game=Minecraft.getInstance().gameDirectory.toPath().toAbsolutePath().normalize();
        directory=game.resolve("guaniao_photos");file=game.resolve("config/guaniao-photo-export.json");
        if(Files.isRegularFile(file))try(var reader=Files.newBufferedReader(file,StandardCharsets.UTF_8)){
            var data=JsonParser.parseReader(reader).getAsJsonObject();
            var loadedMode=PhotoExports.Mode.valueOf(data.get("mode").getAsString());
            var loadedDirectory=Path.of(data.get("directory").getAsString()).toAbsolutePath().normalize();
            mode=loadedMode;directory=loadedDirectory;
        }catch(IOException|RuntimeException error){GuaniaoMod.LOGGER.warn("Could not read photo-export preferences; using defaults",error);}
    }
    static PhotoExportSettings get(){if(instance==null)instance=new PhotoExportSettings();return instance;}
    void save(PhotoExports.Mode selected,Path destination) throws IOException {
        var data=new JsonObject();data.addProperty("mode",selected.name());data.addProperty("directory",destination.toString());
        Files.createDirectories(file.getParent());Path temporary=Files.createTempFile(file.getParent(),"guaniao-photo-export-",".tmp");
        try{
            Files.writeString(temporary,new GsonBuilder().setPrettyPrinting().create().toJson(data),StandardCharsets.UTF_8);
            try{Files.move(temporary,file,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
            catch(AtomicMoveNotSupportedException ignored){Files.move(temporary,file,StandardCopyOption.REPLACE_EXISTING);}
        }finally{Files.deleteIfExists(temporary);}
    }
}
