package edu.info0502.quiz.joueur;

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

public class MenuJoueur {

    private ClientTcp client;
    private Scanner clavier;
    private String urlBroker;
    private ClientMqtt mqtt;
    private String nickname;
    private String sessionId;
    private String topicQuestions;
    private String topicReponses;
    private String topicInfos;

    // modifiés par le thread de Paho, lus par le menu : accès synchronized
    private int numeroQuestion;
    private boolean sortieDeSession;
    private boolean attenteChoix;

    public MenuJoueur(ClientTcp client, Scanner clavier, String urlBroker) {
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
        System.out.println("--- Joueur ---");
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
        if (prendreSortieDeSession()) {
            desabonnerSession();
        }
        System.out.println();
        if (sessionId != null) {
            System.out.println("--- " + nickname + " | session " + sessionId + " ---");
        } else {
            System.out.println("--- " + nickname + " ---");
        }
        System.out.println("1. Voir les sessions");
        System.out.println("2. Rejoindre une session");
        System.out.println("3. Répondre");
        System.out.println("4. Quitter la session");
        System.out.println("5. Scores");
        System.out.println("0. Déconnexion");
        String choix = lireChoix();

        switch (choix) {
            case "1":
                voirSessions();
                break;
            case "2":
                rejoindreSession();
                break;
            case "3":
                repondre();
                break;
            case "4":
                quitterSession();
                break;
            case "5":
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
        donnees.put("role", "JOUEUR");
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
            if (!reponse.getDonnees().getString("role").equals("JOUEUR")) {
                System.out.println("Ce compte est un compte maître : utilisez l'application maître.");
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
            mqtt.abonner(Topics.joueur(nickname));
        } catch (MqttException e) {
            System.out.println("Broker MQTT injoignable (" + urlBroker + ") : " + e.getMessage());
            mqtt = null;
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

    private void rejoindreSession() throws IOException {
        JSONObject donnees = new JSONObject();
        donnees.put("sessionId", lire("Identifiant de la session (ex : s1) : "));
        ReponseTcp reponse = client.envoyer("REJOINDRE_SESSION", donnees);
        afficher(reponse);
        if (reponse.estOk()) {
            sessionId = reponse.getDonnees().getString("sessionId");
            JSONObject topics = reponse.getDonnees().getJSONObject("topics");
            topicQuestions = topics.getString("questions");
            topicReponses = topics.getString("reponses");
            topicInfos = topics.getString("infos");
            try {
                mqtt.abonner(topicQuestions);
                mqtt.abonner(topicInfos);
            } catch (MqttException e) {
                System.out.println("Abonnement impossible : " + e.getMessage());
            }
        }
    }

    private void repondre() {
        int numero = getNumeroQuestion();
        if (sessionId == null || numero == 0) {
            System.out.println("Aucune question en cours.");
            return;
        }
        JSONObject donnees = new JSONObject();
        donnees.put("numero", numero);
        donnees.put("texte", lire("Votre réponse : "));
        try {
            mqtt.publier(topicReponses, "REPONSE", donnees);
        } catch (MqttException e) {
            System.out.println("Envoi impossible : " + e.getMessage());
        }
    }

    private void quitterSession() throws IOException {
        if (sessionId == null) {
            System.out.println("Vous n'êtes dans aucune session.");
            return;
        }
        JSONObject donnees = new JSONObject();
        donnees.put("sessionId", sessionId);
        ReponseTcp reponse = client.envoyer("QUITTER_SESSION", donnees);
        afficher(reponse);
        if (reponse.estOk()) {
            System.out.println("Votre score dans cette session : " + reponse.getDonnees().getInt("score") + " pts");
            desabonnerSession();
        }
    }

    // appelé depuis le menu, jamais depuis Paho
    private void desabonnerSession() {
        try {
            if (topicQuestions != null) {
                mqtt.desabonner(topicQuestions);
                mqtt.desabonner(topicInfos);
            }
        } catch (MqttException e) {
            System.out.println("Désabonnement impossible : " + e.getMessage());
        }
        sessionId = null;
        topicQuestions = null;
        topicReponses = null;
        topicInfos = null;
        setNumeroQuestion(0);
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
            case "QUESTION":
                setNumeroQuestion(d.getInt("numero"));
                encadrer("QUESTION " + d.getInt("numero"),
                        d.getString("enonce"),
                        d.getInt("duree") + " s pour répondre (tapez 3)");
                break;
            case "RESULTAT_REPONSE":
                encadrer("RÉSULTAT", texteResultat(d));
                break;
            case "EVOLUTION":
                encadrer("INFO", d.getInt("nbBonnesReponses") + " bonne(s) réponse(s), dernière : "
                        + d.getJSONObject("dernierGagnant").getString("nickname"));
                break;
            case "FIN_QUESTION":
                setNumeroQuestion(0);
                encadrer("FIN DE LA QUESTION (" + d.getString("raison") + ")",
                        "Bonne réponse : " + d.getString("bonneReponse"),
                        "Gagnants : " + gagnants(d.getJSONArray("gagnants")));
                break;
            case "JOUEUR_ARRIVE":
                encadrer("INFO", d.getString("nickname") + " a rejoint la session");
                break;
            case "JOUEUR_PARTI":
                encadrer("INFO", d.getString("nickname") + " a quitté la session");
                break;
            case "JOUEUR_EJECTE":
                encadrer("INFO", d.getString("nickname") + " a été éjecté");
                break;
            case "EJECTION":
                marquerSortieDeSession();
                encadrer("ÉJECTION",
                        "Vous avez été éjecté (" + d.getString("raison") + ")",
                        "Votre score : " + d.getInt("score") + " pts",
                        "Vous pouvez rejoindre à nouveau la session.");
                break;
            case "SESSION_FERMEE":
                marquerSortieDeSession();
                encadrer("SESSION FERMÉE", "La session a été fermée par le maître du jeu.");
                break;
            default:
                break;
        }
    }

    private static String texteResultat(JSONObject d) {
        if (d.has("statut")) {
            if (d.getString("statut").equals("DEJA_TROUVE")) {
                return "Vous avez déjà trouvé la bonne réponse.";
            }
            return "Trop tard : la question est terminée.";
        }
        if (d.getBoolean("correcte")) {
            return "Bonne réponse, rang " + d.getInt("rang") + " : " + d.getInt("points")
                    + " points (en " + (d.getLong("tempsMs") / 1000.0) + " s)";
        }
        return "Mauvaise réponse, vous pouvez réessayer (tapez 3).";
    }

    private static String gagnants(JSONArray liste) {
        if (liste.length() == 0) {
            return "aucun";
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

    private synchronized void setNumeroQuestion(int numero) {
        numeroQuestion = numero;
    }

    private synchronized int getNumeroQuestion() {
        return numeroQuestion;
    }

    private synchronized void marquerSortieDeSession() {
        sortieDeSession = true;
        numeroQuestion = 0;
    }

    // vrai une seule fois après une éjection ou une fermeture de session
    private synchronized boolean prendreSortieDeSession() {
        boolean sortie = sortieDeSession;
        sortieDeSession = false;
        return sortie;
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