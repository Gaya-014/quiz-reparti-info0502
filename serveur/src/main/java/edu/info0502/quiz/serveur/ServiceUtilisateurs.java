package edu.info0502.quiz.serveur;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import org.json.JSONObject;

import edu.info0502.quiz.commun.MessageMqtt;
import edu.info0502.quiz.commun.ReponseTcp;
import edu.info0502.quiz.commun.Role;
import edu.info0502.quiz.commun.Utilisateur;

// Inscription, connexion et déconnexion des utilisateurs
public class ServiceUtilisateurs {

    private final Persistance persistance;
    private final Map<String, Utilisateur> utilisateurs = new LinkedHashMap<>();
    private final Set<String> connectes = new HashSet<>();

    public ServiceUtilisateurs(Persistance persistance) {
        this.persistance = persistance;
        for (Utilisateur u : persistance.chargerUtilisateurs()) {
            utilisateurs.put(u.getNickname(), u);
        }
    }

    // Requête INSCRIPTION : {nickname, motDePasse, role}
    public synchronized ReponseTcp inscrire(JSONObject donnees) {
        if (!donnees.has("nickname") || !donnees.has("motDePasse") || !donnees.has("role")) {
            return ReponseTcp.erreur(CodesErreur.DONNEES_INVALIDES,
                    "Il faut un nickname, un mot de passe et un rôle");
        }
        String nickname = donnees.optString("nickname");
        String motDePasse = donnees.optString("motDePasse");
        String texteRole = donnees.optString("role");

        if (!Utilisateur.nicknameValide(nickname)
                || MessageMqtt.EMETTEUR_SERVEUR.equalsIgnoreCase(nickname)) {
            return ReponseTcp.erreur(CodesErreur.NICKNAME_INVALIDE,
                    "Nickname invalide : 3 à 20 caractères (lettres sans accent, chiffres, _ ou -)");
        }
        if (motDePasse.isEmpty()) {
            return ReponseTcp.erreur(CodesErreur.DONNEES_INVALIDES, "Mot de passe vide");
        }
        Role role;
        try {
            role = Role.valueOf(texteRole);
        } catch (IllegalArgumentException e) {
            return ReponseTcp.erreur(CodesErreur.DONNEES_INVALIDES,
                    "Rôle inconnu : " + texteRole + " (JOUEUR ou MAITRE)");
        }
        if (utilisateurs.containsKey(nickname)) {
            return ReponseTcp.erreur(CodesErreur.NICKNAME_PRIS, "Ce nickname est déjà utilisé");
        }

        Utilisateur nouveau = Utilisateur.inscrire(nickname, motDePasse, role, LocalDateTime.now());
        utilisateurs.put(nickname, nouveau);
        persistance.sauvegarderUtilisateurs(utilisateurs.values());
        return ReponseTcp.ok("Inscription réussie", new JSONObject());
    }

    // Requête CONNEXION : {nickname, motDePasse}
    public synchronized ReponseTcp connecter(JSONObject donnees) {
        String nickname = donnees.optString("nickname");
        String motDePasse = donnees.optString("motDePasse");

        Utilisateur utilisateur = utilisateurs.get(nickname);
        if (utilisateur == null || !utilisateur.verifierMotDePasse(motDePasse)) {
            return ReponseTcp.erreur(CodesErreur.IDENTIFIANTS_INCORRECTS,
                    "Nickname ou mot de passe incorrect");
        }
        if (connectes.contains(nickname)) {
            return ReponseTcp.erreur(CodesErreur.DEJA_CONNECTE, "Cet utilisateur est déjà connecté");
        }
        connectes.add(nickname);
        return ReponseTcp.ok("Connexion réussie",
                new JSONObject().put("role", utilisateur.getRole().name()));
    }

    // DECONNEXION ou coupure de la connexion TCP
    public synchronized void deconnecter(String nickname) {
        connectes.remove(nickname);
    }

    public synchronized boolean estConnecte(String nickname) {
        return connectes.contains(nickname);
    }

    // null si le nickname n'existe pas
    public synchronized Utilisateur getUtilisateur(String nickname) {
        return utilisateurs.get(nickname);
    }

    public synchronized int nombreUtilisateurs() {
        return utilisateurs.size();
    }
}