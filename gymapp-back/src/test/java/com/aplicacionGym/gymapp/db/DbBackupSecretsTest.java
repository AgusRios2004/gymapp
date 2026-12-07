package com.aplicacionGym.gymapp.db;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Spec 0021: el repo es público y los logs de Actions también. Ningún paso del backup puede
 * imprimir las credenciales de la base de producción.
 */
class DbBackupSecretsTest {

    private static final Path RAIZ = Path.of("..");

    @Test
    @DisplayName("AC-0021-08: el workflow y los scripts de backup no imprimen credenciales")
    void ac_0021_08_elBackupNoImprimeCredenciales() throws IOException {
        List<Path> archivos = new ArrayList<>();
        archivos.add(RAIZ.resolve(".github/workflows/db-backup.yml"));
        try (Stream<Path> scripts = Files.list(RAIZ.resolve("scripts/db"))) {
            scripts.filter(p -> p.toString().endsWith(".sh")).forEach(archivos::add);
        }
        assertThat(archivos).allMatch(Files::exists);

        List<Pattern> prohibidos = List.of(
                Pattern.compile("set\\s+-[a-wyz]*x"),                                        // trazas: imprimen cada comando con sus valores
                Pattern.compile("(echo|printf)[^\\n]*\\$\\{?(DB_PASSWORD|PROD_DB_\\w+|DB_USER|DB_HOST)"),
                Pattern.compile("-p\\$\\{?DB_PASSWORD"),                                     // contraseña en la línea de comandos
                Pattern.compile("--password=\\$"));
        Pattern secretoEnRun = Pattern.compile("run:[^\\n]*\\$\\{\\{\\s*secrets\\.");      // secretos solo por env:

        List<String> hallazgos = new ArrayList<>();
        for (Path archivo : archivos) {
            List<String> lineas = Files.readAllLines(archivo);
            for (int i = 0; i < lineas.size(); i++) {
                String linea = lineas.get(i);
                if (linea.trim().startsWith("#")) {
                    continue;
                }
                for (Pattern p : prohibidos) {
                    if (p.matcher(linea).find()) {
                        hallazgos.add(archivo.getFileName() + ":" + (i + 1) + " → " + linea.trim());
                    }
                }
                if (secretoEnRun.matcher(linea).find()) {
                    hallazgos.add(archivo.getFileName() + ":" + (i + 1) + " (secreto dentro de run:) → " + linea.trim());
                }
            }
        }

        assertThat(hallazgos).isEmpty();
    }
}
