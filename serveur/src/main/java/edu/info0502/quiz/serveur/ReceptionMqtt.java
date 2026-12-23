package edu.info0502.quiz.serveur;

import edu.info0502.quiz.commun.MessageMqtt;

public interface ReceptionMqtt {

    // canal = "maitre" ou "reponses" (dernière partie du topic)
    void messageRecu(String sessionId, String canal, MessageMqtt message);
}