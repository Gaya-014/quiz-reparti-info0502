package edu.info0502.quiz.serveur;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

import org.json.JSONObject;

import edu.info0502.quiz.commun.ReponseTcp;
import edu.info0502.quiz.commun.RequeteTcp;

// Dialogue avec UN client, dans son propre thread
public class GestionnaireClient implements Runnable {

    private final Socket socket;
    private final ServiceUtilisateurs utilisateurs;
    private final ServiceSessions sessions;
    private final ServiceScores scores;
    private final ServiceJeu jeu;
    private final ServeurTcp serveur;

    // null tant que le client n'est pas connecté
    private String nickname;
    private boolean terminer;

    public GestionnaireClient(Socket socket, ServiceUtilisateurs utilisateurs, ServiceSessions sessions,
                              ServiceScores scores, ServiceJeu jeu, ServeurTcp serveur) {
        this.socket = socket;
        this.utilisateurs = utilisateurs;
        this.sessions = sessions;
        this.scores = scores;
        this.jeu = jeu;
        this.serveur = serveur;
    }

    @Override
    public void run() {
        String adresse = socket.getRemoteSocketAddress().toString();
        ServeurTcp.journal("Nouvelle connexion de " + adresse);
        try (Socket s = socket;
             BufferedReader entree = new BufferedReader(
                     new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
             PrintWriter sortie = new PrintWriter(
                     new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8), true)) {

            String ligne;
            while (!terminer && (ligne = entree.readLine()) != null) {
                ReponseTcp reponse = traiter(ligne);
                sortie.println(reponse.toLigne());
            }
        } catch (IOException e) {
            // Connexion coupée brutalement (terminal fermé, réseau perdu) : on nettoie.
        } finally {
            nettoyer(adresse);
        }
    }

    // Traite une ligne reçue et renvoie la réponse à envoyer
    ReponseTcp traiter(String ligne) {
        RequeteTcp requete;
        try {
            requete = RequeteTcp.fromLigne(ligne);
        } catch (IllegalArgumentException e) {
            return ReponseTcp.erreur(CodesErreur.FORMAT_INVALIDE,
                    "Requête illisible : il faut un objet JSON avec un champ type");
        }
        String type = requete.getType();
        JSONObject donnees = requete.getDonnees();

        // Requêtes possibles sans être connecté
        if (type.equals("INSCRIPTION")) {
            return utilisateurs.inscrire(donnees);
        }
        if (type.equals("CONNEXION")) {
            return connecter(donnees);
        }

        switch (type) {
            case "DECONNEXION":
            case "CREER_SESSION":
            case "FERMER_SESSION":
            case "LISTER_SESSIONS":
            case "REJOINDRE_SESSION":
            case "QUITTER_SESSION":
            case "CONSULTER_SCORES":
                break;
            default:
                return ReponseTcp.erreur(CodesErreur.TYPE_INCONNU, "Type de requête inconnu : " + type);
        }
        if (nickname == null) {
            return ReponseTcp.erreur(CodesErreur.NON_CONNECTE, "Il faut d'abord se connecter");
        }

        ReponseTcp reponse;
        switch (type) {
            case "DECONNEXION":
                return deconnecter();
            case "CREER_SESSION":
                return sessions.creerSession(nickname, donnees);
            case "FERMER_SESSION":
                reponse = sessions.fermerSession(nickname, donnees);
                if (reponse.estOk()) {
                    prevenirSessionFermee(donnees.optString("sessionId"));
                }
                return reponse;
            case "LISTER_SESSIONS":
                return sessions.listerSessions();
            case "REJOINDRE_SESSION":
                reponse = sessions.rejoindreSession(nickname, donnees);
                if (reponse.estOk() && jeu != null) {
                    jeu.joueurArrive(reponse.getDonnees().getString("sessionId"), nickname);
                }
                return reponse;
            case "QUITTER_SESSION":
                reponse = sessions.quitterSession(nickname, donnees);
                if (reponse.estOk()) {
                    prevenirJoueurParti(donnees.optString("sessionId"), nickname);
                }
                return reponse;
            default: // CONSULTER_SCORES
                return consulterScores(donnees);
        }
    }

    private ReponseTcp connecter(JSONObject donnees) {
        if (nickname != null) {
            return ReponseTcp.erreur(CodesErreur.DEJA_CONNECTE, "Vous êtes déjà connecté en tant que " + nickname);
        }
        ReponseTcp reponse = utilisateurs.connecter(donnees);
        if (reponse.estOk()) {
            nickname = donnees.optString("nickname");
            ServeurTcp.journal(nickname + " est connecté");
        }
        return reponse;
    }

    // CONSULTER_SCORES {sessionId facultatif} -> {classement: [{nickname, points}]}
    private ReponseTcp consulterScores(JSONObject donnees) {
        String sessionId = donnees.optString("sessionId", "").trim();
        if (!sessionId.isEmpty() && !sessions.existe(sessionId)) {
            return ReponseTcp.erreur(CodesErreur.SESSION_INCONNUE, "Session inconnue");
        }
        String titre = sessionId.isEmpty() ? "Classement général" : "Classement de la session " + sessionId;
        return ReponseTcp.ok(titre, new JSONObject()
                .put("classement", scores.classement(sessionId.isEmpty() ? null : sessionId)));
    }

    private ReponseTcp deconnecter() {
        ServeurTcp.journal(nickname + " se déconnecte");
        quitterTout();
        terminer = true;
        return ReponseTcp.ok("Au revoir", new JSONObject());
    }

    // Le client part : il quitte sa session (joueur) ou sa session est fermée (maître)
    private void quitterTout() {
        String sessionQuittee = sessions.retirerJoueur(nickname);
        if (sessionQuittee != null) {
            prevenirJoueurParti(sessionQuittee, nickname);
        }
        String sessionFermee = sessions.fermerSessionDuMaitre(nickname);
        if (sessionFermee != null) {
            prevenirSessionFermee(sessionFermee);
        }
        utilisateurs.deconnecter(nickname);
        nickname = null;
    }

    // Messages MQTT JOUEUR_PARTI et SESSION_FERMEE (si le jeu est branché)
    private void prevenirJoueurParti(String sessionId, String joueur) {
        if (jeu != null) {
            jeu.joueurParti(sessionId, joueur);
        }
    }

    private void prevenirSessionFermee(String sessionId) {
        if (jeu != null) {
            jeu.sessionFermee(sessionId);
        }
    }

    // Appelé à la fin, que la fin soit normale ou brutale
    private void nettoyer(String adresse) {
        if (nickname != null) {
            ServeurTcp.journal(nickname + " : connexion coupée");
            quitterTout();
        }
        serveur.retirer(this);
        ServeurTcp.journal("Fin de la connexion " + adresse);
    }

    // Ferme la socket (arrêt du serveur)
    void fermer() {
        try {
            socket.close();
        } catch (IOException e) {
            // déjà fermée
        }
    }
}