package edu.info0502.quiz.simulateur;

import java.io.IOException;
import java.util.Random;

import org.eclipse.paho.client.mqttv3.MqttException;
import org.json.JSONArray;
import org.json.JSONObject;

import edu.info0502.quiz.commun.ClientMqtt;
import edu.info0502.quiz.commun.ClientTcp;
import edu.info0502.quiz.commun.MessageMqtt;
import edu.info0502.quiz.commun.ReponseTcp;
import edu.info0502.quiz.commun.Topics;

// Joueur automatique : se connecte, rejoint la session et répond au hasard aux questions
public class JoueurAutomatique implements Runnable {

    private static final String MOT_DE_PASSE = "bot123";

    private final String nickname;
    private final String sessionId;
    private final String[] reponsesPossibles;
    private final String hote;
    private final int port;
    private final String urlBroker;
    private final Random hasard = new Random();

    private ClientTcp client;
    private ClientMqtt mqtt;
    private String topicReponses;

    public JoueurAutomatique(String nickname, String sessionId, String[] reponsesPossibles,
                             String hote, int port, String urlBroker) {
        this.nickname = nickname;
        this.sessionId = sessionId;
        this.reponsesPossibles = reponsesPossibles;
        this.hote = hote;
        this.port = port;
        this.urlBroker = urlBroker;
    }

    // connexion TCP, entrée dans la session, puis abonnement MQTT
    @Override
    public void run() {
        try {
            client = new ClientTcp(hote, port);

            JSONObject compte = new JSONObject();
            compte.put("nickname", nickname);
            compte.put("motDePasse", MOT_DE_PASSE);
            compte.put("role", "JOUEUR");
            client.envoyer("INSCRIPTION", compte); // refusée si le compte existe déjà : ce n'est pas grave
            compte.remove("role");

            ReponseTcp connexion = client.envoyer("CONNEXION", compte);
            if (!connexion.estOk()) {
                afficher("connexion refusée : " + connexion.getMessage());
                return;
            }

            JSONObject donnees = new JSONObject();
            donnees.put("sessionId", sessionId);
            ReponseTcp entree = client.envoyer("REJOINDRE_SESSION", donnees);
            if (!entree.estOk()) {
                afficher("impossible de rejoindre " + sessionId + " : " + entree.getMessage());
                return;
            }
            JSONObject topics = entree.getDonnees().getJSONObject("topics");
            topicReponses = topics.getString("reponses");

            mqtt = new ClientMqtt(urlBroker, nickname, (topic, message) -> messageRecu(message));
            mqtt.connecter();
            mqtt.abonner(Topics.joueur(nickname));
            mqtt.abonner(topics.getString("questions"));
            afficher("prêt dans la session " + sessionId);
        } catch (IOException | MqttException e) {
            afficher("erreur : " + e.getMessage());
        }
    }

    // appelé par Paho (autre thread) à chaque message reçu
    private void messageRecu(MessageMqtt message) {
        JSONObject d = message.getDonnees();
        switch (message.getType()) {
            case "QUESTION":
                lancerReponse(d.getInt("numero"));
                break;
            case "RESULTAT_REPONSE":
                if (d.has("statut")) {
                    afficher("réponse refusée (" + d.getString("statut") + ")");
                } else if (d.getBoolean("correcte")) {
                    afficher("bonne réponse : rang " + d.getInt("rang") + ", " + d.getInt("points") + " pts");
                } else {
                    afficher("mauvaise réponse");
                }
                break;
            case "EJECTION":
                afficher("éjecté de la session");
                break;
            default:
                break;
        }
    }

    // on ne bloque pas le thread de Paho : la réponse part d'un nouveau thread
    private void lancerReponse(int numero) {
        Thread reponse = new Thread(() -> repondreApresUnDelai(numero));
        reponse.start();
    }

    private void repondreApresUnDelai(int numero) {
        int delai = 1000 + hasard.nextInt(24000); // entre 1 et 25 secondes
        String texte = reponsesPossibles[hasard.nextInt(reponsesPossibles.length)];
        try {
            Thread.sleep(delai);
            JSONObject donnees = new JSONObject();
            donnees.put("numero", numero);
            donnees.put("texte", texte);
            mqtt.publier(topicReponses, "REPONSE", donnees);
            afficher("répond « " + texte + " » après " + (delai / 1000) + " s");
        } catch (InterruptedException | MqttException e) {
            afficher("réponse impossible : " + e.getMessage());
        }
    }

    public void afficherClassement() {
        try {
            JSONObject donnees = new JSONObject();
            donnees.put("sessionId", sessionId);
            ReponseTcp reponse = client.envoyer("CONSULTER_SCORES", donnees);
            JSONArray classement = reponse.getDonnees().getJSONArray("classement");
            System.out.println("Classement de la session " + sessionId + " :");
            for (int i = 0; i < classement.length(); i++) {
                JSONObject ligne = classement.getJSONObject(i);
                System.out.println("  " + (i + 1) + ". " + ligne.getString("nickname") + " : " + ligne.getInt("points") + " pts");
            }
        } catch (IOException e) {
            System.out.println("Classement impossible : " + e.getMessage());
        }
    }

    public void arreter() {
        try {
            if (client != null) {
                client.envoyer("DECONNEXION", null);
                client.close();
            }
        } catch (IOException e) {
            // connexion déjà coupée
        }
        if (mqtt != null) {
            mqtt.fermer();
        }
    }

    private void afficher(String texte) {
        System.out.println("[" + nickname + "] " + texte);
    }
}