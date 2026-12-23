package edu.info0502.quiz.commun;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

// Adresses et ports du projet, lus dans config/quiz.properties
public final class Config {

    public static final String FICHIER_PAR_DEFAUT = "config/quiz.properties";

    private final String serveurHote;
    private final int serveurPort;
    private final String mqttHote;
    private final int mqttPort;
    private final String dossierDonnees;

    public Config(Properties proprietes) {
        this.serveurHote = texte(proprietes, "serveur.hote", "localhost");
        this.serveurPort = port(proprietes, "serveur.port", 5000);
        this.mqttHote = texte(proprietes, "mqtt.hote", "localhost");
        this.mqttPort = port(proprietes, "mqtt.port", 1883);
        this.dossierDonnees = texte(proprietes, "donnees.dossier", "data");
    }

    // Lit le fichier de configuration
    public static Config charger(Path chemin) {
        Properties proprietes = new Properties();
        try (Reader lecteur = Files.newBufferedReader(chemin, StandardCharsets.UTF_8)) {
            proprietes.load(lecteur);
        } catch (IOException e) {
            throw new IllegalStateException("Impossible de lire la configuration "
                    + chemin.toAbsolutePath() + " : " + e.getMessage(), e);
        }
        return new Config(proprietes);
    }

    public String getServeurHote() {
        return serveurHote;
    }

    public int getServeurPort() {
        return serveurPort;
    }

    public String getMqttHote() {
        return mqttHote;
    }

    public int getMqttPort() {
        return mqttPort;
    }

    public String getDossierDonnees() {
        return dossierDonnees;
    }

    // Adresse du broker au format attendu par Paho : tcp://10.11.16.117:1883
    public String getMqttUrl() {
        return "tcp://" + mqttHote + ":" + mqttPort;
    }

    private static String texte(Properties proprietes, String cle, String defaut) {
        String valeur = proprietes.getProperty(cle);
        return (valeur == null || valeur.isBlank()) ? defaut : valeur.trim();
    }

    private static int port(Properties proprietes, String cle, int defaut) {
        String valeur = proprietes.getProperty(cle);
        if (valeur == null || valeur.isBlank()) {
            return defaut;
        }
        int numero;
        try {
            numero = Integer.parseInt(valeur.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Port invalide pour " + cle + " : " + valeur, e);
        }
        if (numero < 1 || numero > 65535) {
            throw new IllegalArgumentException("Port hors limites pour " + cle + " : " + numero);
        }
        return numero;
    }

    @Override
    public String toString() {
        return "serveur " + serveurHote + ":" + serveurPort
                + ", broker " + getMqttUrl() + ", données dans " + dossierDonnees;
    }
}