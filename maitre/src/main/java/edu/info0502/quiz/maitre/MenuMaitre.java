package edu.info0502.quiz.maitre;

import java.io.IOException;
import java.util.Scanner;

import org.eclipse.paho.client.mqttv3.MqttException;
import org.json.JSONArray;
import org.json.JSONObject;

import edu.info0502.quiz.commun.ClientMqtt;
import edu.info0502.quiz.commun.ClientTcp;
import edu.info0502.quiz.commun.MessageMqtt;
import edu.info0502.quiz.commun.ReponseTcp;
import edu.info0502.quiz.commun.Topics;

public class MenuMaitre {

    private ClientTcp client;
    private Scanner clavier;
    private String urlBroker;
    private ClientMqtt mqtt;
    private String nickname;
    private String sessionId;

    // modifié par le menu, lu par le thread de Paho : accès synchronized
    private boolean attenteChoix;

    public MenuMaitre(ClientTcp client, Scanner clavier, String urlBroker) {
        this.client = client;
        this.clavier = clavier;
        this.urlBroker = urlBroker;
    }

    public void lancer() throws IOException {
        boolean continuer = true;
        while (continuer) {
            if (nickname == null) {
                continuer = menuAccueil();
            } else {
                continuer = menuPrincipal();
            }
        }
        if (mqtt != null) {
            mqtt.fermer();
        }
        System.out.println("Au revoir.");
    }

    private boolean menuAccueil() throws IOException {
        System.out.println();
        System.out.println("--- Maître du jeu ---");
        System.out.println("1. S'inscrire");
        System.out.println("2. Se connecter");
        System.out.println("0. Quitter");
        String choix = lireChoix();

        switch (choix) {
            case "1":
                inscrire();
                break;
            case "2":
                return connecter();
            case "0":
                return false;
            default:
                System.out.println("Choix invalide.");
        }
        return true;
    }

    private boolean menuPrincipal() throws IOException {
        System.out.println();
        if (sessionId != null) {
            System.out.println("--- " + nickname + " | session " + sessionId + " ---");
        } else {
            System.out.println("--- " + nickname + " ---");
        }
        System.out.println("1. Créer une session");
        System.out.println("2. Voir les sessions");
        System.out.println("3. Créer une question");
        System.out.println("4. Lancer une question");
        System.out.println("5. Fermer la session");
        System.out.println("6. Scores");
        System.out.println("0. Déconnexion");
        String choix = lireChoix();

        switch (choix) {
            case "1":
                creerSession();
                break;
            case "2":
                voirSessions();
                break;
            case "3":
                creerQuestion();
                break;
            case "4":
                lancerQuestion();
                break;
            case "5":
                fermerSession();
                break;
            case "6":
                voirScores();
                break;
            case "0":
                afficher(client.envoyer("DECONNEXION", null));
                return false;
            default:
                System.out.println("Choix invalide.");
        }
        return true;
    }

    private void inscrire() throws IOException {
        JSONObject donnees = new JSONObject();
        donnees.put("nickname", lire("Nickname : "));
        donnees.put("motDePasse", lire("Mot de passe : "));
        donnees.put("role", "MAITRE");
        afficher(client.envoyer("INSCRIPTION", donnees));
    }

    private boolean connecter() throws IOException {
        String nom = lire("Nickname : ");
        JSONObject donnees = new JSONObject();
        donnees.put("nickname", nom);
        donnees.put("motDePasse", lire("Mot de passe : "));
        ReponseTcp reponse = client.envoyer("CONNEXION", donnees);
        afficher(reponse);

        if (reponse.estOk()) {
            if (!reponse.getDonnees().getString("role").equals("MAITRE")) {
                System.out.println("Ce compte est un compte joueur : utilisez l'application joueur.");
                client.envoyer("DECONNEXION", null);
                return false;
            }
            nickname = nom;
            demarrerMqtt();
        }
        return true;
    }

    private void demarrerMqtt() {
        try {
            mqtt = new ClientMqtt(urlBroker, nickname, (topic, message) -> afficherMessage(message));
            mqtt.connecter();
            mqtt.abonner(Topics.maitre(nickname));
        } catch (MqttException e) {
            System.out.println("Broker MQTT injoignable (" + urlBroker + ") : " + e.getMessage());
            mqtt = null;
        }
    }

    private void creerSession() throws IOException {
        JSONObject donnees = new JSONObject();
        donnees.put("nom", lire("Nom de la session : "));
        ReponseTcp reponse = client.envoyer("CREER_SESSION", donnees);
        afficher(reponse);
        if (reponse.estOk()) {
            sessionId = reponse.getDonnees().getString("sessionId");
            try {
                mqtt.abonner(Topics.sessionInfos(sessionId));
            } catch (MqttException e) {
                System.out.println("Abonnement impossible : " + e.getMessage());
            }
        }
    }

    private void voirSessions() throws IOException {
        ReponseTcp reponse = client.envoyer("LISTER_SESSIONS", null);
        if (!reponse.estOk()) {
            afficher(reponse);
            return;
        }
        JSONArray sessions = reponse.getDonnees().getJSONArray("sessions");
        if (sessions.length() == 0) {
            System.out.println("Aucune session ouverte.");
        }
        for (int i = 0; i < sessions.length(); i++) {
            JSONObject s = sessions.getJSONObject(i);
            System.out.println("  " + s.getString("id") + " - " + s.getString("nom")
                    + " (maître : " + s.getString("maitre") + ", " + s.getInt("nbJoueurs") + " joueur(s))");
        }
    }

    private void creerQuestion() {
        if (sessionId == null) {
            System.out.println("Créez d'abord une session.");
            return;
        }
        String enonce = lire("Énoncé : ");
        String texte = lire("Réponses acceptées, séparées par ; (ex : 6;six;Six) : ");
        JSONArray reponses = new JSONArray();
        for (String reponse : texte.split(";")) {
            if (!reponse.trim().isEmpty()) {
                reponses.put(reponse.trim());
            }
        }
        JSONObject donnees = new JSONObject();
        donnees.put("enonce", enonce);
        donnees.put("reponses", reponses);
        envoyerMqtt("CREER_QUESTION", donnees);
    }

    private void lancerQuestion() {
        if (sessionId == null) {
            System.out.println("Créez d'abord une session.");
            return;
        }
        JSONObject donnees = new JSONObject();
        donnees.put("questionId", lire("Identifiant de la question (ex : q1) : "));
        envoyerMqtt("POSER_QUESTION", donnees);
    }

    private void envoyerMqtt(String type, JSONObject donnees) {
        try {
            mqtt.publier(Topics.sessionMaitre(sessionId), type, donnees);
            System.out.println("Envoyé.");
        } catch (MqttException e) {
            System.out.println("Envoi MQTT impossible : " + e.getMessage());
        }
    }

    private void fermerSession() throws IOException {
        if (sessionId == null) {
            System.out.println("Vous n'avez pas de session ouverte.");
            return;
        }
        String confirmation = lire("Fermer la session " + sessionId + " ? (o/n) : ");
        if (!confirmation.equals("o")) {
            System.out.println("Session conservée.");
            return;
        }
        JSONObject donnees = new JSONObject();
        donnees.put("sessionId", sessionId);
        ReponseTcp reponse = client.envoyer("FERMER_SESSION", donnees);
        afficher(reponse);
        if (reponse.estOk()) {
            try {
                mqtt.desabonner(Topics.sessionInfos(sessionId));
            } catch (MqttException e) {
                System.out.println("Désabonnement impossible : " + e.getMessage());
            }
            sessionId = null;
        }
    }

    private void voirScores() throws IOException {
        String id = lire("Session (Entrée pour le classement général) : ");
        JSONObject donnees = new JSONObject();
        if (!id.isEmpty()) {
            donnees.put("sessionId", id);
        }
        ReponseTcp reponse = client.envoyer("CONSULTER_SCORES", donnees);
        afficher(reponse);
        if (reponse.estOk()) {
            JSONArray classement = reponse.getDonnees().getJSONArray("classement");
            for (int i = 0; i < classement.length(); i++) {
                JSONObject ligne = classement.getJSONObject(i);
                System.out.println("  " + (i + 1) + ". " + ligne.getString("nickname") + " : " + ligne.getInt("points") + " pts");
            }
        }
    }

    // appelé par Paho (autre thread) à chaque message MQTT reçu
    private void afficherMessage(MessageMqtt message) {
        JSONObject d = message.getDonnees();
        switch (message.getType()) {
            case "QUESTION_ENREGISTREE":
                encadrer("QUESTION ENREGISTRÉE",
                        "Identifiant : " + d.getString("questionId"),
                        "Lancez-la avec le choix 4");
                break;
            case "QUESTION_LANCEE":
                encadrer("QUESTION LANCÉE",
                        "Question " + d.getString("questionId") + ", tour " + d.getInt("numero"));
                break;
            case "EVOLUTION":
                encadrer("INFO", d.getInt("nbBonnesReponses") + " bonne(s) réponse(s), dernière : "
                        + d.getJSONObject("dernierGagnant").getString("nickname"));
                break;
            case "TOUR_TERMINE":
                encadrer("FIN DU TOUR " + d.getInt("numero") + " (" + d.getString("raison") + ")",
                        "Gagnants : " + gagnants(d.getJSONArray("gagnants")));
                break;
            case "JOUEUR_ARRIVE":
                encadrer("INFO", d.getString("nickname") + " a rejoint la session");
                break;
            case "JOUEUR_PARTI":
                encadrer("INFO", d.getString("nickname") + " a quitté la session");
                break;
            case "JOUEUR_EJECTE":
                encadrer("INFO", d.getString("nickname") + " a été éjecté (" + d.getString("raison") + ")");
                break;
            case "ERREUR":
                encadrer("ERREUR", d.getString("code") + " : " + d.getString("message"));
                break;
            default:
                // FIN_QUESTION et SESSION_FERMEE : déjà affichés autrement
                break;
        }
    }

    private static String gagnants(JSONArray liste) {
        if (liste.length() == 0) {
            return "aucune bonne réponse";
        }
        String texte = "";
        for (int i = 0; i < liste.length(); i++) {
            JSONObject g = liste.getJSONObject(i);
            texte += g.getString("nickname") + " " + g.getInt("points") + " pts";
            if (i < liste.length() - 1) {
                texte += ", ";
            }
        }
        return texte;
    }

    // affiche un message du serveur dans un cadre de tirets
    private synchronized void encadrer(String titre, String... lignes) {
        int largeur = titre.length();
        for (String ligne : lignes) {
            if (ligne.length() > largeur) {
                largeur = ligne.length();
            }
        }
        String bord = " " + repeter('-', largeur + 2);

        System.out.println();
        System.out.println();
        System.out.println(bord);
        System.out.println("| " + completer(titre, largeur) + " |");
        for (String ligne : lignes) {
            System.out.println("| " + completer(ligne, largeur) + " |");
        }
        System.out.println(bord);
        System.out.println();
        if (attenteChoix) {
            System.out.print("Votre choix : ");
        }
    }

    private static String repeter(char c, int n) {
        String texte = "";
        for (int i = 0; i < n; i++) {
            texte += c;
        }
        return texte;
    }

    private static String completer(String texte, int largeur) {
        return texte + repeter(' ', largeur - texte.length());
    }

    private String lireChoix() {
        setAttenteChoix(true);
        String choix = lire("Votre choix : ");
        setAttenteChoix(false);
        return choix;
    }

    private synchronized void setAttenteChoix(boolean attente) {
        attenteChoix = attente;
    }

    private void afficher(ReponseTcp reponse) {
        if (reponse.estOk()) {
            System.out.println(reponse.getMessage());
        } else {
            System.out.println("Erreur (" + reponse.getCode() + ") : " + reponse.getMessage());
        }
    }

    private String lire(String question) {
        System.out.print(question);
        return clavier.nextLine().trim();
    }
}