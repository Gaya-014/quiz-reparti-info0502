package edu.info0502.quiz.commun;

import org.json.JSONException;
import org.json.JSONObject;

// Requête envoyée par un client au serveur sur la connexion TCP
public final class RequeteTcp {

    private final String type;
    private final JSONObject donnees;

    public RequeteTcp(String type, JSONObject donnees) {
        if (type == null || type.isBlank()) {
            throw new IllegalArgumentException("Type de requête absent");
        }
        this.type = type.trim();
        this.donnees = (donnees == null) ? new JSONObject() : new JSONObject(donnees.toString());
    }

    public String getType() {
        return type;
    }

    // Copie des données : modifier l'objet renvoyé ne change pas la requête
    public JSONObject getDonnees() {
        return new JSONObject(donnees.toString());
    }

    public JSONObject toJson() {
        JSONObject objet = new JSONObject();
        objet.put("type", type);
        objet.put("donnees", donnees);
        return objet;
    }

    // Texte à envoyer dans la socket (sans retour à la ligne à l'intérieur)
    public String toLigne() {
        return toJson().toString();
    }

    // Ligne reçue -> RequeteTcp
    public static RequeteTcp fromLigne(String ligne) {
        if (ligne == null || ligne.isBlank()) {
            throw new IllegalArgumentException("Ligne vide");
        }
        try {
            JSONObject objet = new JSONObject(ligne);
            return new RequeteTcp(objet.getString("type"), objet.optJSONObject("donnees"));
        } catch (JSONException e) {
            throw new IllegalArgumentException("Requête illisible : " + e.getMessage(), e);
        }
    }

    @Override
    public String toString() {
        return toLigne();
    }
}