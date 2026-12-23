package edu.info0502.quiz.serveur;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken;
import org.eclipse.paho.client.mqttv3.MqttCallback;
import org.eclipse.paho.client.mqttv3.MqttClient;
import org.eclipse.paho.client.mqttv3.MqttMessage;
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import edu.info0502.quiz.commun.Config;
import edu.info0502.quiz.commun.MessageMqtt;
import edu.info0502.quiz.commun.Topics;

// Nécessite le broker Mosquitto indiqué dans config/quiz.properties
@Tag("integration")
class PontMqttIntegrationTest {

    private static PontMqtt pont;
    private static MqttClient testeur;
    private static List<String> recusParLePont = new ArrayList<>();
    private static List<String> recusParLeTesteur = new ArrayList<>();

    @BeforeAll
    static void demarrer() throws Exception {
        String url = Config.charger(Path.of("..", "config", "quiz.properties")).getMqttUrl();

        pont = new PontMqtt(url, "test-pont-" + System.currentTimeMillis(), (sessionId, canal, message) -> {
            synchronized (recusParLePont) {
                recusParLePont.add(sessionId + "|" + canal + "|" + message.getType() + "|" + message.getEmetteur());
            }
        });
        pont.connecter();

        testeur = new MqttClient(url, "test-client-" + System.currentTimeMillis(), new MemoryPersistence());
        testeur.setCallback(new MqttCallback() {
            @Override
            public void messageArrived(String topic, MqttMessage message) {
                synchronized (recusParLeTesteur) {
                    recusParLeTesteur.add(topic + "|" + new String(message.getPayload(), StandardCharsets.UTF_8));
                }
            }

            @Override
            public void connectionLost(Throwable cause) {
            }

            @Override
            public void deliveryComplete(IMqttDeliveryToken token) {
            }
        });
        testeur.connect();
        testeur.subscribe(Topics.sessionQuestions("s99"), MessageMqtt.QOS);
    }

    @AfterAll
    static void arreter() throws Exception {
        pont.fermer();
        testeur.disconnect();
        testeur.close();
    }

    // Attend jusqu'à 3 secondes qu'un message contenant le texte arrive
    private static boolean attendre(List<String> liste, String texte) throws InterruptedException {
        for (int essai = 0; essai < 30; essai++) {
            synchronized (liste) {
                for (String ligne : liste) {
                    if (ligne.contains(texte)) {
                        return true;
                    }
                }
            }
            Thread.sleep(100);
        }
        return false;
    }

    private static void publierCommeClient(String topic, MessageMqtt message) throws Exception {
        testeur.publish(topic, new MqttMessage(message.toOctets()));
    }

    @Test
    void lePontRecoitUneReponseDeJoueur() throws Exception {
        JSONObject donnees = new JSONObject().put("numero", 1).put("texte", "1492");
        publierCommeClient(Topics.sessionReponses("s99"), MessageMqtt.creer("REPONSE", "alice", donnees));

        assertTrue(attendre(recusParLePont, "s99|reponses|REPONSE|alice"));
    }

    @Test
    void lePontRecoitUnMessageDuMaitre() throws Exception {
        JSONObject donnees = new JSONObject().put("questionId", "q2");
        publierCommeClient(Topics.sessionMaitre("s99"), MessageMqtt.creer("POSER_QUESTION", "prof", donnees));

        assertTrue(attendre(recusParLePont, "s99|maitre|POSER_QUESTION|prof"));
    }

    @Test
    void lePontPublieUneQuestion() throws Exception {
        JSONObject donnees = new JSONObject().put("numero", 1).put("enonce", "Quelle est la capitale de l'Australie ?");
        pont.publier(Topics.sessionQuestions("s99"), MessageMqtt.creer("QUESTION", MessageMqtt.EMETTEUR_SERVEUR, donnees));

        assertTrue(attendre(recusParLeTesteur, "Australie"));
    }

    @Test
    void messageIllisibleIgnoreSansPlanter() throws Exception {
        testeur.publish(Topics.sessionReponses("s99"), new MqttMessage("bonjour".getBytes(StandardCharsets.UTF_8)));
        publierCommeClient(Topics.sessionReponses("s99"),
                MessageMqtt.creer("REPONSE", "bob", new JSONObject().put("numero", 1).put("texte", "x")));

        assertTrue(attendre(recusParLePont, "s99|reponses|REPONSE|bob"));
    }
}