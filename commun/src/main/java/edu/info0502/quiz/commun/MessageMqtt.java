package edu.info0502.quiz.commun;

import java.nio.charset.StandardCharsets;

import org.json.JSONException;
import org.json.JSONObject;

// Enveloppe commune à tous les messages MQTT : type, emetteur, horodatage, donnees
public final class MessageMqtt {

    
    public static final String EMETTEUR_SERVEUR = "serveur";

   
    public static final int QOS = 1;

    private final String type;
    private final String emetteur;
    private final long horodatage;
    private final JSONObject donnees;

    public MessageMqtt(String type, String emetteur, long horodatage, JSONObject donnees) {
        if (type == null || type.isBlank()) {
            throw new IllegalArgumentException("Type de message absent");
        }
        if (emetteur == null || emetteur.isBlank()) {
            throw new IllegalArgumentException("Émetteur absent");
        }
        if (horodatage <= 0) {
            throw new IllegalArgumentException("Horodatage invalide : " + horodatage);
        }
        this.type = type.trim();
        this.emetteur = emetteur.trim();
        this.horodatage = horodatage;
        this.donnees = (donnees == null) ? new JSONObject() : new JSONObject(donnees.toString());
    }

   
    public static MessageMqtt creer(String type, String emetteur, JSONObject donnees) {
        return new MessageMqtt(type, emetteur, System.currentTimeMillis(), donnees);
    }

    public String getType() {
        return type;
    }

    public String getEmetteur() {
        return emetteur;
    }

    public long getHorodatage() {
        return horodatage;
    }

    // Copie des données
    public JSONObject getDonnees() {
        return new JSONObject(donnees.toString());
    }

    public JSONObject toJson() {
        JSONObject objet = new JSONObject();
        objet.put("type", type);
        objet.put("emetteur", emetteur);
        objet.put("horodatage", horodatage);
        objet.put("donnees", donnees);
        return objet;
    }

    // Contenu à publier avec Paho (le « payload » MQTT est un tableau d'octets)
    public byte[] toOctets() {
        return toJson().toString().getBytes(StandardCharsets.UTF_8);
    }

  
    public static MessageMqtt fromOctets(byte[] octets) {
        if (octets == null || octets.length == 0) {
            throw new IllegalArgumentException("Message MQTT vide");
        }
        return fromTexte(new String(octets, StandardCharsets.UTF_8));
    }

   
    public static MessageMqtt fromTexte(String texte) {
        if (texte == null || texte.isBlank()) {
            throw new IllegalArgumentException("Message MQTT vide");
        }
        try {
            JSONObject objet = new JSONObject(texte);
            return new MessageMqtt(
                    objet.getString("type"),
                    objet.getString("emetteur"),
                    objet.getLong("horodatage"),
                    objet.optJSONObject("donnees"));
        } catch (JSONException e) {
            throw new IllegalArgumentException("Message MQTT illisible : " + e.getMessage(), e);
        }
    }

    @Override
    public String toString() {
        return toJson().toString();
    }
}