package edu.info0502.quiz.commun;

public interface EcouteMqtt {

    void messageRecu(String topic, MessageMqtt message);
}