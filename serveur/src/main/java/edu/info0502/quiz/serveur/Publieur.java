package edu.info0502.quiz.serveur;

import edu.info0502.quiz.commun.MessageMqtt;

public interface Publieur {

    void publier(String topic, MessageMqtt message);
}