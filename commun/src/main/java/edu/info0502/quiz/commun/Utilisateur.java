package edu.info0502.quiz.commun;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.Objects;

import org.json.JSONException;
import org.json.JSONObject;

// Un utilisateur inscrit (joueur ou maître du jeu)
public final class Utilisateur {

 
    private static final String FORMAT_NICKNAME = "[A-Za-z0-9_-]{3,20}";

    private final String nickname;
    private final String hashMotDePasse;
    private final Role role;
    private final LocalDateTime dateInscription;

    private Utilisateur(String nickname, String hashMotDePasse, Role role, LocalDateTime dateInscription) {
        if (!nicknameValide(nickname)) {
            throw new IllegalArgumentException("Nickname invalide : " + nickname);
        }
        if (hashMotDePasse == null || hashMotDePasse.isBlank()) {
            throw new IllegalArgumentException("Empreinte du mot de passe absente");
        }
        if (role == null) {
            throw new IllegalArgumentException("Rôle absent");
        }
        if (dateInscription == null) {
            throw new IllegalArgumentException("Date d'inscription absente");
        }
        this.nickname = nickname;
        this.hashMotDePasse = hashMotDePasse;
        this.role = role;
        this.dateInscription = dateInscription.truncatedTo(ChronoUnit.SECONDS);
    }

    // Crée un nouvel utilisateur à partir du mot de passe en clair (qui est haché ici)
    public static Utilisateur inscrire(String nickname, String motDePasse, Role role, LocalDateTime date) {
        if (motDePasse == null || motDePasse.isEmpty()) {
            throw new IllegalArgumentException("Mot de passe vide");
        }
        return new Utilisateur(nickname, hacher(motDePasse), role, date);
    }

    // Vrai si le nickname respecte la règle (sert pour l'erreur NICKNAME_INVALIDE)
    public static boolean nicknameValide(String nickname) {
        return nickname != null && nickname.matches(FORMAT_NICKNAME);
    }

    // Empreinte SHA-256 d'un mot de passe, en hexadécimal (64 caractères)
    public static String hacher(String motDePasse) {
        try {
            MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
            byte[] empreinte = sha256.digest(motDePasse.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(empreinte);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponible", e);
        }
    }

    // Vrai si le mot de passe donné a la même empreinte que celle enregistrée
    public boolean verifierMotDePasse(String motDePasse) {
        return motDePasse != null && hashMotDePasse.equals(hacher(motDePasse));
    }

    public String getNickname() {
        return nickname;
    }

    public String getHashMotDePasse() {
        return hashMotDePasse;
    }

    public Role getRole() {
        return role;
    }

    public LocalDateTime getDateInscription() {
        return dateInscription;
    }

    
    public JSONObject toJson() {
        JSONObject objet = new JSONObject();
        objet.put("nickname", nickname);
        objet.put("motDePasse", hashMotDePasse);
        objet.put("role", role.name());
        objet.put("dateInscription", Dates.versTexte(dateInscription));
        return objet;
    }

   
    public static Utilisateur fromJson(JSONObject objet) {
        try {
            return new Utilisateur(
                    objet.getString("nickname"),
                    objet.getString("motDePasse"),
                    Role.valueOf(objet.getString("role")),
                    Dates.depuisTexte(objet.getString("dateInscription")));
        } catch (JSONException | DateTimeParseException e) {
            throw new IllegalArgumentException("JSON d'utilisateur invalide : " + e.getMessage(), e);
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Utilisateur)) {
            return false;
        }
        Utilisateur autre = (Utilisateur) o;
        return nickname.equals(autre.nickname);
    }

    @Override
    public int hashCode() {
        return Objects.hash(nickname);
    }

    
    @Override
    public String toString() {
        return nickname + " (" + role + ")";
    }
}