# Quiz réparti (Java, TCP, MQTT)

Application de quiz en réseau : un serveur, des maîtres du jeu qui créent et lancent des questions, et des joueurs qui répondent en temps réel.
Projet universitaire (L3 Informatique, Université de Reims Champagne-Ardenne), réalisé en binôme.

## Fonctionnalités

- Inscription et connexion (mots de passe hachés en SHA-256)
- Sessions de jeu créées par un maître du jeu, que les joueurs rejoignent
- Questions avec plusieurs réponses acceptées (ex : `1492;mille quatre cent quatre-vingt-douze`)
- 30 secondes par question ; points selon le rang (1er, 2e, 3e) et le temps de réponse
- Fin du tour après 30 s ou 3 bonnes réponses ; éjection après 5 questions sans réponse
- Scores conservés (fichiers JSON) et classement par session ou général
- Simulateur de joueurs automatiques pour tester à plusieurs

## Technologies

Java 25, Gradle, sockets TCP, MQTT (Mosquitto + Eclipse Paho), org.json, JUnit 5.

| Canal | Usage |
|---|---|
| TCP (port 5000) | comptes, sessions, scores |
| MQTT (port 1883) | questions, réponses, déroulement des tours |

## Structure

- `commun` : modèle, messages JSON, clients TCP et MQTT
- `serveur` : serveur du quiz
- `maitre`, `joueur` : applications console
- `simulateur` : joueurs automatiques
- `config/quiz.properties` : adresses et ports
- `rapport` : compte rendu du projet et diagrammes

## Lancer le projet (une seule machine, Ubuntu)

    sudo apt install openjdk-25-jdk mosquitto
    git clone https://github.com/Gaya-014/quiz-reparti-info0502.git
    cd quiz-reparti-info0502
    ./gradlew build installDist

`config/quiz.properties` utilise `localhost` : tout tourne sur la même machine.

Puis, dans trois terminaux, depuis le dossier du projet :

    serveur/build/install/serveur/bin/serveur
    maitre/build/install/maitre/bin/maitre
    joueur/build/install/joueur/bin/joueur

Au premier lancement : s'inscrire (1), se connecter (2). Le maître crée une session, puis une question, puis la lance. Le joueur rejoint la session et répond avec le choix 3.

Simulateur (10 joueurs dans la session s1, réponses au hasard parmi celles données) :

    simulateur/build/install/simulateur/bin/simulateur s1 10 six huit sept

## Tests

    ./gradlew test

179 tests (unitaires et d'intégration). Les tests d'intégration ont besoin de Mosquitto lancé.

## Limites

- Mosquitto sans authentification (pas d'ACL ni de TLS)
- Mot de passe visible pendant la saisie dans la console
- Interface en mode console uniquement

## Auteurs

Gaya Aouanouk, Mounir Serraye

## Licence

MIT (voir le
fichier LICENSE)
