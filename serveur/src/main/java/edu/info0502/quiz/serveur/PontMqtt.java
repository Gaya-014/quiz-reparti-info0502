package edu.info0502.quiz.serveur;

import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken;
import org.eclipse.paho.client.mqttv3.MqttCallback;
import org.eclipse.paho.client.mqttv3.MqttClient;
import org.eclipse.paho.client.mqttv3.MqttConnectOptions;
import org.eclipse.paho.client.mqttv3.MqttException;
import org.eclipse.paho.client.mqttv3.MqttMessage;
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence;

import edu.info0502.quiz.commun.MessageMqtt;
import edu.info0502.quiz.commun.Topics;

public class PontMqtt implements MqttCallback, Publieur {

    private MqttClient client;
    private String urlBroker;
    private ReceptionMqtt recepteur;

    public PontMqtt(String urlBroker, String identifiant, ReceptionMqtt recepteur) throws MqttException {
        this.urlBroker = urlBroker;
        this.recepteur = recepteur;
        this.client = new MqttClient(urlBroker, identifiant, new MemoryPersistence());
    }

    public void connecter() throws MqttException {
        MqttConnectOptions options = new MqttConnectOptions();
        options.setCleanSession(true);
        options.setMaxInflight(100);
        client.setCallback(this);
        client.connect(options);
        client.subscribe(Topics.TOUTES_SESSIONS_MAITRE, MessageMqtt.QOS);
        client.subscribe(Topics.TOUTES_SESSIONS_REPONSES, MessageMqtt.QOS);
        ServeurTcp.journal("Connecté au broker MQTT " + urlBroker);
    }

    @Override
    public void publier(String topic, MessageMqtt message) {
        MqttMessage mqttMessage = new MqttMessage(message.toOctets());
        mqttMessage.setQos(MessageMqtt.QOS);
        try {
            // getTopic(...).publish n'attend pas l'accusé de réception : on peut publier depuis messageArrived
            client.getTopic(topic).publish(mqttMessage);
        } catch (MqttException e) {
            ServeurTcp.journal("Erreur de publication sur " + topic + " : " + e.getMessage());
        }
    }

    @Override
    public void messageArrived(String topic, MqttMessage mqttMessage) {
        try {
            String sessionId = Topics.sessionIdDepuisTopic(topic);
            String canal = topic.substring(topic.lastIndexOf('/') + 1);
            MessageMqtt message = MessageMqtt.fromOctets(mqttMessage.getPayload());
            recepteur.messageRecu(sessionId, canal, message);
        } catch (IllegalArgumentException e) {
            ServeurTcp.journal("Message MQTT ignoré sur " + topic + " : " + e.getMessage());
        }
    }

    @Override
    public void connectionLost(Throwable cause) {
        ServeurTcp.journal("Connexion au broker MQTT perdue : " + cause.getMessage());
    }

    @Override
    public void deliveryComplete(IMqttDeliveryToken token) {
    }

    public void fermer() {
        try {
            if (client.isConnected()) {
                client.disconnect();
            }
            client.close();
        } catch (MqttException e) {
            ServeurTcp.journal("Erreur à la fermeture MQTT : " + e.getMessage());
        }
    }
}