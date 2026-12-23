package edu.info0502.quiz.serveur;

import java.io.IOException;
import java.nio.file.Path;

import org.eclipse.paho.client.mqttv3.MqttException;

import edu.info0502.quiz.commun.Config;

public class ServeurQuiz {

    public static void main(String[] args) throws IOException, MqttException {
        String fichier = Config.FICHIER_PAR_DEFAUT;
        if (args.length > 0) {
            fichier = args[0];
        }
        Config config = Config.charger(Path.of(fichier));
        System.out.println("Configuration : " + config);

        Persistance persistance = new Persistance(Path.of(config.getDossierDonnees()));
        ServiceUtilisateurs utilisateurs = new ServiceUtilisateurs(persistance);
        ServiceScores scores = new ServiceScores(persistance);
        ServiceSessions sessions = new ServiceSessions(persistance, utilisateurs, scores);
        ServiceQuestions questions = new ServiceQuestions(persistance);
        System.out.println(utilisateurs.nombreUtilisateurs() + " utilisateur(s), "
                + questions.nombreQuestions() + " question(s) chargé(s)");

        ServiceJeu jeu = new ServiceJeu(sessions, questions, scores);
        PontMqtt pont = new PontMqtt(config.getMqttUrl(), "serveur-quiz", jeu);
        jeu.setPublieur(pont);
        try {
            pont.connecter();
        } catch (MqttException e) {
            System.out.println("Broker MQTT injoignable (" + config.getMqttUrl() + ") : " + e.getMessage());
        }

        ServeurTcp serveurTcp = new ServeurTcp(config.getServeurPort(), utilisateurs, sessions, scores);
        serveurTcp.setJeu(jeu);
        serveurTcp.demarrer();

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            serveurTcp.arreter();
            pont.fermer();
        }));
    }
}