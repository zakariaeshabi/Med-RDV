![Med-RDV](docs/assets/banner.svg)

# Med-RDV — Rendez-vous médicaux en microservices

Backend pédagogique de gestion des patients, praticiens et rendez-vous. Le projet explore la découverte de services, la configuration centralisée, les appels synchrones, la résilience et les notifications asynchrones.

**Java 17 · Spring Boot 3.5.6 · Spring Cloud 2025.0.0 · OpenFeign · Resilience4j · Kafka · H2**

## Fonctionnalités et conception

- Gestion des patients et des praticiens par services distincts.
- Création et suivi des rendez-vous avec validation distante du patient et du praticien.
- Protection des appels Feign : timeouts, retry, circuit breaker et bulkhead.
- Idempotence des demandes de rendez-vous et erreurs centralisées.
- Publication de demandes de notification dans Kafka ; consommation et envoi SMTP vers Mailpit.
- Configuration Spring Cloud Config et routage dynamique par Eureka/Gateway.

## Architecture actuelle

~~~mermaid
flowchart LR
  U[Client / Postman] --> G[Gateway : 8080]
  G --> P[Praticiens : 8081]
  G --> PA[Patients : 8082]
  G --> R[Rendez-vous : 8083]
  R -->|OpenFeign| P
  R -->|OpenFeign| PA
  R --> K[Kafka : notification.email.requested]
  K --> N[Notifications : 8084]
  N --> M[Mailpit SMTP : 1025]
  C[Config Server : 8888] -.-> G
  C -.-> R
  E[Eureka : 8761] -.-> G
  E -.-> R
~~~

Les guides [jalon 5](docs/jalon5.md) et [jalon 6](docs/jalon6.md) documentent les étapes précédentes, dont RabbitMQ. **Le code courant du producteur et du consommateur utilise Kafka.** Les captures et schémas historiques sont conservés comme documents d'évolution.

<details><summary>Modèle métier et schéma historique</summary>

![Modèle métier](diagramme-class.png)
![Architecture historique](architecture-app.png)

</details>

## Modules et ports

| Module | Port | Rôle |
|---|---:|---|
| eureka-server | 8761 | Annuaire des services |
| config-server | 8888 | Configuration centralisée depuis config-repo |
| api-gateway | 8080 | Point d'entrée et découverte dynamique |
| service-praticiens | 8081 | Praticiens |
| service-patients | 8082 | Patients |
| service-rendezvous | 8083 | Rendez-vous et publication Kafka |
| service-notifications | 8084 | Consommation et envoi d'email |
| Kafka / Kafka UI | 9092 / 8090 | Bus et observation locale |

## Démarrage local

Prérequis : JDK 17, Maven 3.9 ou le wrapper d'un module, Docker Desktop. La composition Docker fournit **Kafka et Kafka UI**, pas les applications Java ni Mailpit.

~~~bash
git clone https://github.com/zakariaeshabi/Med-RDV.git
cd Med-RDV
docker compose up -d
mvn install -DskipTests
~~~

Préparer aussi un SMTP de test Mailpit sur **1025**, avec son interface web habituellement sur **8025**. Utiliser une instance existante ou une instance isolée ; aucune boîte réelle n'est nécessaire pour la démonstration.

Lancer chaque application Spring Boot dans un terminal ou une configuration IntelliJ :

1. **eureka-server**, puis **config-server**.
2. **service-patients** et **service-praticiens**.
3. **service-rendezvous** et **service-notifications**.
4. **api-gateway**.

Exemple pour un module :

~~~bash
mvn -pl eureka-server spring-boot:run
~~~

Les autres modules se lancent avec la même commande en remplaçant le nom. Vérifier les inscriptions sur **http://localhost:8761** et les topics sur **http://localhost:8090**. L'auto-création des topics est désactivée dans Kafka ; préparer le topic configuré avant d'envoyer un rendez-vous :

~~~bash
docker compose exec kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server localhost:29092 --create --if-not-exists --topic notification.email.requested --partitions 1 --replication-factor 1
~~~

Le Config Server lit ce dépôt et le dossier config-repo. Les modifications de configuration doivent être accessibles à son backend Git pour être prises en compte.

## API et vérification

Les contrôleurs exposent les ressources sous **/api**. Le routage de découverte permet notamment **/service-patients/api/ping** via la Gateway. Les collections existantes sont dans [postman/](postman/).

~~~http
POST http://localhost:8083/api/rendezvous
Content-Type: application/json
idempotencyKey: une-valeur-unique-par-demande
~~~

~~~json
{
  "patientId": 1,
  "praticienId": 1,
  "dateHeure": "2027-01-15T14:30:00"
}
~~~

Adapter les identifiants à des données fictives existantes et choisir un créneau futur valide.

~~~bash
mvn verify
~~~

Les tests de contexte et les collections ne remplacent pas une validation complète des pannes distribuées. Les données H2 en mémoire disparaissent au redémarrage ; le volume Kafka conserve les messages selon la rétention configurée. Le producteur journalise les échecs de publication et ne fournit pas d'outbox transactionnelle. Les données médicales utilisées pour les exemples doivent rester entièrement fictives.

## Structure

~~~text
api-gateway/              Routage
eureka-server/            Découverte
config-server/            Serveur de configuration
config-repo/              Propriétés partagées et par service
service-patients/         Domaine patients
service-praticiens/       Domaine praticiens
service-rendezvous/       Domaine rendez-vous et producteur Kafka
service-notifications/    Consommateur Kafka et SMTP
docs/ postman/            Guides historiques et collections
docker-compose.yml       Infrastructure Kafka locale
~~~

## Sécurité et contribution

Consulter [SECURITY.md](SECURITY.md) pour la configuration locale et les signalements. Pour proposer une modification, ouvrir une branche avec une description du problème, les changements et les vérifications effectuées. Utiliser uniquement des données fictives dans les exemples et captures.

## Autres projets

[SmartRecruit IA](https://github.com/zakariaeshabi/SmartRecruitIA) · [SmartParking Android](https://github.com/zakariaeshabi/SmartParking-project) · [API SmartParking](https://github.com/zakariaeshabi/smartparking-backend) · [Med-RDV](https://github.com/zakariaeshabi/Med-RDV) · [EMSI Connect](https://github.com/zakariaeshabi/EMSI_Connect_Supabase) · [Prototype Flutter](https://github.com/zakariaeshabi/Trying_flutter)
