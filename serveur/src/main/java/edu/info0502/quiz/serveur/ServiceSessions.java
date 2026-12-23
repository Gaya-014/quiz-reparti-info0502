package edu.info0502.quiz.serveur;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONObject;

import edu.info0502.quiz.commun.ReponseTcp;
import edu.info0502.quiz.commun.Role;
import edu.info0502.quiz.commun.Topics;
import edu.info0502.quiz.commun.Utilisateur;

// Création, liste, entrée, sortie et fermeture des sessions de jeu
public class ServiceSessions {

    private final Persistance persistance;
    private final ServiceUtilisateurs utilisateurs;
    private final ServiceScores scores;

    private final Map<String, Session> sessions = new LinkedHashMap<>();
    // nickname du joueur -> identifiant de la session où il se trouve
    private final Map<String, String> sessionDuJoueur = new HashMap<>();
    private int dernierNumero;

    public ServiceSessions(Persistance persistance, ServiceUtilisateurs utilisateurs, ServiceScores scores) {
        this.persistance = persistance;
        this.utilisateurs = utilisateurs;
        this.scores = scores;

        boolean modifie = false;
        for (JSONObject objet : persistance.lire(Persistance.SESSIONS, "sessions")) {
            Session session = Session.fromJson(objet);
            // Après un redémarrage, plus personne n'est connecté : on ferme les sessions ouvertes.
            if (session.estOuverte()) {
                session.fermer();
                modifie = true;
            }
            sessions.put(session.getId(), session);
            dernierNumero = Math.max(dernierNumero, numero(session.getId()));
        }
        if (modifie) {
            sauvegarder();
        }
    }

    // CREER_SESSION {nom} -> {sessionId, topics}
    public synchronized ReponseTcp creerSession(String nickname, JSONObject donnees) {
        if (!aLeRole(nickname, Role.MAITRE)) {
            return ReponseTcp.erreur(CodesErreur.ROLE_INTERDIT, "Seul un maître du jeu peut créer une session");
        }
        String nom = donnees.optString("nom").trim();
        if (nom.isEmpty()) {
            return ReponseTcp.erreur(CodesErreur.DONNEES_INVALIDES, "Il faut un nom de session");
        }
        Session dejaOuverte = sessionOuverteDuMaitre(nickname);
        if (dejaOuverte != null) {
            return ReponseTcp.erreur(CodesErreur.SESSION_DEJA_OUVERTE,
                    "Vous animez déjà la session " + dejaOuverte.getId());
        }

        String id = "s" + (++dernierNumero);
        sessions.put(id, new Session(id, nom, nickname, LocalDateTime.now()));
        sauvegarder();
        ServeurTcp.journal("Session " + id + " « " + nom + " » créée par " + nickname);
        return ReponseTcp.ok("Session " + nom + " créée", new JSONObject()
                .put("sessionId", id)
                .put("topics", Topics.topicsMaitre(id, nickname)));
    }

    // FERMER_SESSION {sessionId}
    public synchronized ReponseTcp fermerSession(String nickname, JSONObject donnees) {
        Session session = sessions.get(donnees.optString("sessionId"));
        if (session == null) {
            return ReponseTcp.erreur(CodesErreur.SESSION_INCONNUE, "Session inconnue");
        }
        if (!session.getMaitre().equals(nickname)) {
            return ReponseTcp.erreur(CodesErreur.ROLE_INTERDIT, "Seul le maître de la session peut la fermer");
        }
        if (!session.estOuverte()) {
            return ReponseTcp.erreur(CodesErreur.SESSION_FERMEE, "Cette session est déjà fermée");
        }
        fermer(session);
        return ReponseTcp.ok("Session " + session.getNom() + " fermée", new JSONObject());
    }

    // LISTER_SESSIONS -> {sessions: [{id, nom, maitre, nbJoueurs}]} (sessions ouvertes)
    public synchronized ReponseTcp listerSessions() {
        JSONArray liste = new JSONArray();
        for (Session session : sessions.values()) {
            if (session.estOuverte()) {
                liste.put(new JSONObject()
                        .put("id", session.getId())
                        .put("nom", session.getNom())
                        .put("maitre", session.getMaitre())
                        .put("nbJoueurs", session.nombreJoueurs()));
            }
        }
        return ReponseTcp.ok(liste.length() + " session(s) ouverte(s)",
                new JSONObject().put("sessions", liste));
    }

    // REJOINDRE_SESSION {sessionId} -> {sessionId, topics}
    public synchronized ReponseTcp rejoindreSession(String nickname, JSONObject donnees) {
        if (!aLeRole(nickname, Role.JOUEUR)) {
            return ReponseTcp.erreur(CodesErreur.ROLE_INTERDIT, "Seul un joueur peut rejoindre une session");
        }
        Session session = sessions.get(donnees.optString("sessionId"));
        if (session == null) {
            return ReponseTcp.erreur(CodesErreur.SESSION_INCONNUE, "Session inconnue");
        }
        if (!session.estOuverte()) {
            return ReponseTcp.erreur(CodesErreur.SESSION_FERMEE, "Cette session est fermée");
        }
        String actuelle = sessionDuJoueur.get(nickname);
        if (actuelle != null) {
            return ReponseTcp.erreur(CodesErreur.DEJA_EN_SESSION, "Vous êtes déjà dans la session " + actuelle);
        }

        session.ajouterJoueur(nickname);
        sessionDuJoueur.put(nickname, session.getId());
        scores.inscrireDansSession(nickname, session.getId());
        ServeurTcp.journal(nickname + " rejoint la session " + session.getId());
        return ReponseTcp.ok("Bienvenue dans la session " + session.getNom(), new JSONObject()
                .put("sessionId", session.getId())
                .put("topics", Topics.topicsJoueur(session.getId(), nickname)));
    }

    // QUITTER_SESSION {sessionId} -> {score}
    public synchronized ReponseTcp quitterSession(String nickname, JSONObject donnees) {
        String id = donnees.optString("sessionId");
        if (!id.equals(sessionDuJoueur.get(nickname))) {
            return ReponseTcp.erreur(CodesErreur.PAS_DANS_LA_SESSION, "Vous n'êtes pas dans cette session");
        }
        retirerJoueur(nickname);
        ServeurTcp.journal(nickname + " quitte la session " + id);
        return ReponseTcp.ok("Vous avez quitté la session",
                new JSONObject().put("score", scores.points(nickname, id)));
    }

    // Retire un joueur de sa session (départ, éjection ou déconnexion)
    public synchronized String retirerJoueur(String nickname) {
        String id = sessionDuJoueur.remove(nickname);
        if (id != null) {
            sessions.get(id).retirerJoueur(nickname);
        }
        return id;
    }

    // Déconnexion d'un maître : sa session ouverte est fermée
    public synchronized String fermerSessionDuMaitre(String nickname) {
        Session session = sessionOuverteDuMaitre(nickname);
        if (session == null) {
            return null;
        }
        fermer(session);
        return session.getId();
    }

    public synchronized boolean existe(String sessionId) {
        return sessions.containsKey(sessionId);
    }

    // Copie des joueurs présents dans une session (liste vide si inconnue)
    public synchronized List<String> joueursDe(String sessionId) {
        Session session = sessions.get(sessionId);
        return (session == null) ? List.of() : session.getJoueurs();
    }

    // Maître d'une session ouverte, ou null si la session est inconnue ou fermée
    public synchronized String maitreDe(String sessionId) {
        Session session = sessions.get(sessionId);
        if (session == null || !session.estOuverte()) {
            return null;
        }
        return session.getMaitre();
    }

    // Historique des questions posées, sauvegardé dans sessions.json
    public synchronized void noterQuestionPosee(String sessionId, String questionId) {
        Session session = sessions.get(sessionId);
        if (session != null) {
            session.ajouterQuestionPosee(questionId);
            sauvegarder();
        }
    }

    // ---------- outils internes ----------

    private void fermer(Session session) {
        for (String joueur : session.getJoueurs()) {
            sessionDuJoueur.remove(joueur);
        }
        session.fermer();
        sauvegarder();
        ServeurTcp.journal("Session " + session.getId() + " fermée");
    }

    private Session sessionOuverteDuMaitre(String nickname) {
        for (Session session : sessions.values()) {
            if (session.estOuverte() && session.getMaitre().equals(nickname)) {
                return session;
            }
        }
        return null;
    }

    private boolean aLeRole(String nickname, Role role) {
        Utilisateur utilisateur = utilisateurs.getUtilisateur(nickname);
        return utilisateur != null && utilisateur.getRole() == role;
    }

    private void sauvegarder() {
        List<JSONObject> liste = new ArrayList<>();
        for (Session session : sessions.values()) {
            liste.add(session.toJson());
        }
        persistance.ecrire(Persistance.SESSIONS, "sessions", liste);
    }

    // "s12" -> 12
    private static int numero(String id) {
        try {
            return Integer.parseInt(id.substring(1));
        } catch (RuntimeException e) {
            return 0;
        }
    }
}