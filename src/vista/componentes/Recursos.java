package vista.componentes;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/** Abre archivos de recursos/, tanto desde el programa compilado como desde la carpeta src. */
final class Recursos {
    private Recursos() {}

    static InputStream abrir(String ruta) throws IOException {
        InputStream in = Recursos.class.getResourceAsStream("/recursos/" + ruta);
        if (in != null) return in;
        Path p = Paths.get("src/recursos", ruta);
        if (Files.exists(p)) return Files.newInputStream(p);
        throw new FileNotFoundException(ruta);
    }
}
