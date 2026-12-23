package edu.info0502.quiz.commun;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.json.JSONObject;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

@Tag("unitaire")
class MessageMqttTest {

    @Test
    void enveloppeRespecteLeFormat() {
        JSONObject donnees = new JSONObject().put("numero", 1).put("duree", 30);
        JSONObject objet = MessageMqtt.creer("QUESTION", MessageMqtt.EMETTEUR_SERVEUR, donnees).toJson();

        assertEquals("QUESTION", objet.getString("type"));
        assertEquals("serveur", objet.getString("emetteur"));
        assertTrue(objet.getLong("horodatage") > 0);
        assertEquals(30, objet.getJSONObject("donnees").getInt("duree"));
    }

    @Test
    void horodatageEnMillisecondes() {
        long avant = System.currentTimeMillis();
        MessageMqtt message = MessageMqtt.creer("REPONSE", "alice", null);
        long apres = System.currentTimeMillis();

        assertTrue(message.getHorodatage() >= avant && message.getHorodatage() <= apres);
    }

    @Test
    void allerRetourEnOctetsAvecAccents() {
        JSONObject donnees = new JSONObject()
                .put("numero", 1)
                .put("enonce", "En quelle année Christophe Colomb a-t-il découvert l'Amérique ?");
        MessageMqtt envoye = new MessageMqtt("QUESTION", "serveur", 1765184400000L, donnees);

        MessageMqtt recu = MessageMqtt.fromOctets(envoye.toOctets());

        assertEquals("QUESTION", recu.getType());
        assertEquals("serveur", recu.getEmetteur());
        assertEquals(1765184400000L, recu.getHorodatage());
        assertEquals("En quelle année Christophe Colomb a-t-il découvert l'Amérique ?",
                recu.getDonnees().getString("enonce"));
    }

    @ParameterizedTest(name = "message refusé : [{0}]")
    @NullAndEmptySource
    @ValueSource(strings = {"bonjour", "{\"type\":\"REPONSE\",\"horodatage\":1765184400000}"})
    void messagesInvalidesRefuses(String texte) {
        assertThrows(IllegalArgumentException.class, () -> MessageMqtt.fromTexte(texte));
    }

    @Test
    void emetteurVideRefuse() {
        assertThrows(IllegalArgumentException.class,
                () -> MessageMqtt.creer("REPONSE", " ", null));
    }
}