package edu.info0502.quiz.commun;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@Tag("unitaire")
class ConfigTest {

    @TempDir
    Path dossierTemporaire;

    private Path ecrire(String contenu) throws IOException {
        Path fichier = dossierTemporaire.resolve("quiz.properties");
        Files.writeString(fichier, contenu, StandardCharsets.UTF_8);
        return fichier;
    }

    @Test
    void lectureDuFichier() throws IOException {
        Path fichier = ecrire("""
                # commentaire avec accents : éàç
                serveur.hote=10.11.16.117
                serveur.port=5000
                mqtt.hote=10.11.16.117
                mqtt.port=1883
                donnees.dossier=data
                """);

        Config config = Config.charger(fichier);

        assertEquals("10.11.16.117", config.getServeurHote());
        assertEquals(5000, config.getServeurPort());
        assertEquals(1883, config.getMqttPort());
        assertEquals("data", config.getDossierDonnees());
    }

    @Test
    void adresseDuBrokerPourPaho() throws IOException {
        Config config = Config.charger(ecrire("mqtt.hote=10.11.16.117\nmqtt.port=1883\n"));
        assertEquals("tcp://10.11.16.117:1883", config.getMqttUrl());
    }

    @Test
    void valeursParDefaut() {
        Config config = new Config(new Properties());

        assertEquals("localhost", config.getServeurHote());
        assertEquals(5000, config.getServeurPort());
        assertEquals("tcp://localhost:1883", config.getMqttUrl());
        assertEquals("data", config.getDossierDonnees());
    }

    @ParameterizedTest(name = "port refusé : {0}")
    @ValueSource(strings = {"abc", "0", "70000"})
    void portInvalideRefuse(String port) {
        Properties proprietes = new Properties();
        proprietes.setProperty("serveur.port", port);
        assertThrows(IllegalArgumentException.class, () -> new Config(proprietes));
    }

    @Test
    void fichierAbsentRefuse() {
        Path inexistant = dossierTemporaire.resolve("absent.properties");
        assertThrows(IllegalStateException.class, () -> Config.charger(inexistant));
    }

    @Test
    void fichierDuProjetValide() {
        // Les tests de commun tournent dans le dossier commun/ : le fichier est dans ../config/
        Config config = Config.charger(Path.of("..", "config", "quiz.properties"));

        assertEquals(5000, config.getServeurPort());
        assertEquals(1883, config.getMqttPort());
        assertEquals(config.getServeurHote(), config.getMqttHote());
    }
}