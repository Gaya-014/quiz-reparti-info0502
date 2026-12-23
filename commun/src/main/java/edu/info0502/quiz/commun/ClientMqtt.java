package edu.info0502.quiz.commun;

import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken;
import org.eclipse.paho.client.mqttv3.MqttCallback;
import org.eclipse.paho.client.mqttv3.MqttClient;
import org.eclipse.paho.client.mqttv3.MqttConnectOptions;
import org.eclipse.paho.client.mqttv3.MqttException;
import org.eclipse.paho.client.mqttv3.MqttMessage;
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence;
import org.json.JSONObject;

// Connexion MQTT d'un client (maître, joueur) : s'abonner, publier, recevoir
public class ClientMqtt implements MqttCallback {

    private MqttClient client;
    private String nickname;
    private EcouteMqtt ecoute;

    public ClientMqtt(String urlBroker, String nickname, EcouteMqtt ecoute) throws MqttException {
        this.nickname = nickname;
        this.ecoute = ecoute;
        this.client = new MqttClient(urlBroker, nickname + "-" + System.currentTimeMillis(), new MemoryPersistence());
    }

    public void connecter() throws MqttException {
        MqttConnectOptions options = new MqttConnectOptions();
        options.setCleanSession(true);
        client.setCallback(this);
        client.connect(options);
    }

    public void abonner(String topic) throws MqttException {
        client.subscribe(topic, MessageMqtt.QOS);
    }

    public void desabonner(String topic) throws MqttException {
        client.unsubscribe(topic);
    }

    // L'émetteur du message est toujours le nickname du client
    public void publier(String topic, String type, JSONObject donnees) throws MqttException {
        MqttMessage message = new MqttMessage(MessageMqtt.creer(type, nickname, donnees).toOctets());
        message.setQos(MessageMqtt.QOS);
        client.publish(topic, message);
    }

    @Override
    public void messageArrived(String topic, MqttMessage message) {
        try {
            ecoute.messageRecu(topic, MessageMqtt.fromOctets(message.getPayload()));
        } catch (IllegalArgumentException e) {
            System.out.println("Message MQTT illisible ignoré sur " + topic);
        }
    }

    @Override
    public void connectionLost(Throwable cause) {
        System.out.println("Connexion MQTT perdue : " + cause.getMessage());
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
            System.out.println("Erreur à la fermeture MQTT : " + e.getMessage());
        }
    }
}