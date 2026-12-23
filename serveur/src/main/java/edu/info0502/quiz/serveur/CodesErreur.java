package edu.info0502.quiz.serveur;

// Codes d'erreur renvoyés par le serveur (réponses TCP et messages ERREUR)
public final class CodesErreur {

    // Communs à toutes les requêtes TCP
    public static final String FORMAT_INVALIDE = "FORMAT_INVALIDE";
    public static final String TYPE_INCONNU = "TYPE_INCONNU";
    public static final String NON_CONNECTE = "NON_CONNECTE";

    // Inscription et connexion
    public static final String DONNEES_INVALIDES = "DONNEES_INVALIDES";
    public static final String NICKNAME_INVALIDE = "NICKNAME_INVALIDE";
    public static final String NICKNAME_PRIS = "NICKNAME_PRIS";
    public static final String IDENTIFIANTS_INCORRECTS = "IDENTIFIANTS_INCORRECTS";
    public static final String DEJA_CONNECTE = "DEJA_CONNECTE";

    // Sessions et scores
    public static final String ROLE_INTERDIT = "ROLE_INTERDIT";
    public static final String SESSION_DEJA_OUVERTE = "SESSION_DEJA_OUVERTE";
    public static final String SESSION_INCONNUE = "SESSION_INCONNUE";
    public static final String SESSION_FERMEE = "SESSION_FERMEE";
    public static final String DEJA_EN_SESSION = "DEJA_EN_SESSION";
    public static final String PAS_DANS_LA_SESSION = "PAS_DANS_LA_SESSION";

    // Tour de question (messages ERREUR vers le maître, en MQTT)
    public static final String TOUR_EN_COURS = "TOUR_EN_COURS";
    public static final String QUESTION_INCONNUE = "QUESTION_INCONNUE";
    public static final String QUESTION_INVALIDE = "QUESTION_INVALIDE";
    public static final String PAS_DE_JOUEUR = "PAS_DE_JOUEUR";

    private CodesErreur() {
    }
}