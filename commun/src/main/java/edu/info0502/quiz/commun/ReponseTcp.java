package edu.info0502.quiz.commun;

import org.json.JSONException;
import org.json.JSONObject;

// Réponse du serveur à une requête TCP
public final class ReponseTcp {

    public static final String STATUT_OK = "OK";
    public static final String STATUT_ERREUR = "ERREUR";

    private final String statut;
    private final String code;
    private final String message;
    private final JSONObject donnees;

    private ReponseTcp(String statut, String code, String message, JSONObject donnees) {
        if (!STATUT_OK.equals(statut) && !STATUT_ERREUR.equals(statut)) {
            throw new IllegalArgumentException("Statut inconnu : " + statut);
        }
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("Code absent");
        }
        this.statut = statut;
        this.code = code;
        this.message = (message == null) ? "" : message;
        this.donnees = (donnees == null) ? new JSONObject() : new JSONObject(donnees.toString());
    }

    // Réponse positive : statut OK, code OK
    public static ReponseTcp ok(String message, JSONObject donnees) {
        return new ReponseTcp(STATUT_OK, "OK", message, donnees);
    }

    // Réponse d'erreur : le code précise l'erreur (NICKNAME_PRIS, SESSION_INCONNUE...)
    public static ReponseTcp erreur(String code, String message) {
        return new ReponseTcp(STATUT_ERREUR, code, message, null);
    }

    public boolean estOk() {
        return STATUT_OK.equals(statut);
    }

    public String getStatut() {
        return statut;
    }

    public String getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }

    // Copie des données
    public JSONObject getDonnees() {
        return new JSONObject(donnees.toString());
    }

    public JSONObject toJson() {
        JSONObject objet = new JSONObject();
        objet.put("statut", statut);
        objet.put("code", code);
        objet.put("message", message);
        objet.put("donnees", donnees);
        return objet;
    }

    // Texte à envoyer dans la socket
    public String toLigne() {
        return toJson().toString();
    }

    // Ligne reçue par le client -> ReponseTcp
    public static ReponseTcp fromLigne(String ligne) {
        if (ligne == null || ligne.isBlank()) {
            throw new IllegalArgumentException("Ligne vide");
        }
        try {
            JSONObject objet = new JSONObject(ligne);
            return new ReponseTcp(
                    objet.getString("statut"),
                    objet.getString("code"),
                    objet.optString("message", ""),
                    objet.optJSONObject("donnees"));
        } catch (JSONException e) {
            throw new IllegalArgumentException("Réponse illisible : " + e.getMessage(), e);
        }
    }

    @Override
    public String toString() {
        return toLigne();
    }
}