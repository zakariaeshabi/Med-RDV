![Med-RDV](docs/assets/banner.svg)

# Med-RDV — Rendez-vous médicaux en microservices

Backend pédagogique de gestion des patients, des praticiens et des rendez-vous.
La version **v8.2** met en œuvre une architecture événementielle (EDA) avec une
**saga chorégraphiée** : la demande est enregistrée immédiatement, puis validée et
confirmée par les événements Kafka.

**Java 17 · Spring Boot 3.5.6 · Spring Cloud 2025.0.0 · Kafka · H2 · Mailpit**

[Guide V8.2](docs/jalon82.md) · [Collection Postman V8.2](postman/jalon82.postman_collection.json) · [Versions et jalons](#versions-et-jalons)

## Fonctionnement actuel — v8.2

- Gestion des patients et des praticiens dans des services distincts.
- Création d'un rendez-vous avec **HTTP 202 Accepted** et un en-tête `Location` vers sa consultation.
- Validation asynchrone du patient, puis réservation du créneau par le service praticiens.
- Confirmation ou annulation du rendez-vous selon les faits reçus.
- Envoi d'un e-mail via Mailpit uniquement après le fait de confirmation.
- Compensation idempotente : une annulation libère une réservation acquise et rend le créneau disponible.
- Idempotence, contraintes SQL et gestion des demandes concurrentes.
- Trois lectures locales CQRS : liste, ressource et detail enrichi, sans appel aux autres services.
- Configuration centralisée, découverte Eureka et routage par la Gateway.

Un `202` signifie **demande enregistrée**. Lire ensuite le rendez-vous avec `GET`
pour connaître son état final. La création ne fait plus d'appel Feign ; les
lectures enrichies restent synchrones.

## Lecture autonome V8.2 — CQRS

Le service rendez-vous possede deux tables de lecture : `rendezvous_vue` et
`praticien_rendezvous_vue`. Leur naissance est atomique avec le POST ; une
projection Kafka dans un groupe dedie les enrichit ensuite. Les noms/e-mail du
patient et la specialite du praticien sont publies par leurs proprietaires.
Les trois GET restent disponibles avec les services patients et praticiens
arretes. Feign et le chemin de resilience du detail sont retires.

[Guide CQRS](docs/jalon82.md) · [Preuves Java](docs/preuves-v82/tests-java.json) · [Preuves integration](docs/preuves-v82/integration.json)

## Fiabilisation V8.1

Chaque fait sortant est enregistre dans `outbox_event` dans la transaction metier,
puis envoye apres commit. Un relais reprend les lignes non acquittees apres une
panne. Les quatre consommateurs dedoublonnent avec `processed_event`, dans la
transaction de leur effet. Toutes ces tables utilisent les bases H2 fichiers.

[Guide V8.1](docs/jalon81.md) · [Preuves Java](docs/preuves-v81/tests-java.json) · [Preuves integration](docs/preuves-v81/integration.json)

## Architecture

```mermaid
flowchart LR
    U[Client / Postman] --> G[Gateway : 8080]
    G --> PA[Patients : 8082]
    G --> PR[Praticiens : 8081]
    G --> R[Rendez-vous : 8083]
    R --> RD[(Modele ecriture rendez-vous)]
    R --> RV[(Vues locales CQRS)]
    PA --> PD[(Base patients)]
    PR --> PRD[(Base praticiens et réservations)]
    R -->|Faits métier| K[Kafka : 9092]
    K --> PA
    PA -->|Patient validé ou refusé| K
    K --> PR
    PR -->|Créneau réservé ou refusé| K
    K --> R
    K -->|Rendez-vous confirmé| N[Notifications : 8084]
    N -->|SMTP : 1025| M[Mailpit : 8025]
    E[Eureka : 8761] -.-> G
    E -.-> PA
    E -.-> PR
    E -.-> R
    C[Config Server : 8888] -.-> G
    C -.-> PA
    C -.-> PR
    C -.-> R
    C -.-> N
```

Chaque service est le seul écrivain de ses données. Le service praticiens possède
les réservations ; le service rendez-vous possède l'état du rendez-vous. Le
service notifications consomme un fait terminal et envoie l'e-mail.

Le module Maven **`contrat-event`** partage les sept événements et le snapshot
immuable `RendezvousPayload` entre les quatre services métier. Il ne dépend ni de
Spring ni de JPA ; l'analyse `jdeps` ne relève que `java.base`.

<details>
<summary>Modèle métier initial et schéma historique</summary>

Ces schémas illustrent la conception et les premières étapes du projet. Le flux
Kafka actuel est représenté ci-dessus.

![Modèle métier initial](diagramme-class.png)
![Architecture historique](architecture-app.png)

</details>

## Modules, infrastructure et ports

| Composant | Port | Rôle |
|---|---:|---|
| `contrat-event` | — | Bibliothèque Java des contrats d'événements |
| `config-server` | 8888 | Configuration centralisée depuis `config-repo/` |
| `eureka-server` | 8761 | Annuaire des services |
| `api-gateway` | 8080 | Point d'entrée et routage dynamique |
| `service-praticiens` | 8081 | Praticiens, réservation et libération des créneaux |
| `service-patients` | 8082 | Patients et validation du patient |
| `service-rendezvous` | 8083 | Demandes, transitions d'état et consultation enrichie |
| `service-notifications` | 8084 | Consommation de la confirmation et envoi SMTP |
| Kafka | 9092 | Bus d'événements, un broker KRaft |
| Kafka UI | 8090 | Inspection des topics et des messages |
| Mailpit | 1025 / 8025 | Serveur SMTP / consultation des e-mails de test |

La composition Docker fournit Kafka, Kafka UI et Mailpit avec le profil `mail`.
Les sept applications Java démarrent sur la machine hôte. RabbitMQ appartient au
jalon 5 et n'est pas nécessaire à la version 8.

## Démarrage local sous Windows

### Prérequis

- JDK **17**.
- Maven **3.9 ou ultérieur**, ou le support Maven d'IntelliJ IDEA.
- Docker Desktop démarré avec le moteur Linux.
- Python 3 pour le script de validation d'intégration.
- Les ports indiqués ci-dessus disponibles.

### Cloner et compiler

```powershell
git clone https://github.com/zakariaeshabi/Med-RDV.git
cd Med-RDV
git switch --detach v8.2
mvn clean verify
```

Dans IntelliJ IDEA, ouvrir le `pom.xml` racine, recharger Maven et exécuter
**Med-RDV → Lifecycle → verify**. Le build construit d'abord `contrat-event`,
puis les sept applications exécutables et lance les tests Java.

### Démarrer la pile

Depuis la racine du projet :

```powershell
.\scripts\start-v8.ps1
```

Le lanceur démarre Kafka et Kafka UI, crée explicitement les sept topics, réutilise
Mailpit s'il écoute déjà sur 1025 ou lance le service Docker du profil `mail`, puis
démarre les applications Java dans l'ordre requis. Il utilise `JAVA_HOME` ou un
JDK 17 installé dans le dossier `.jdks` de l'utilisateur.

Le Config Server utilise le profil **`native`** par défaut : les changements du
`config-repo/` local sont visibles sans publication Git. L'emplacement par défaut
est `$HOME/Med-RDV/config-repo/`. Si le clone se trouve ailleurs, préciser le
dossier avant le lancement :

```powershell
$env:MEDRDV_CONFIG_DIR = 'file:C:/chemin/vers/Med-RDV/config-repo/'
.\scripts\start-v8.ps1
```

`MEDRDV_CONFIG_PROFILE=git` réactive le backend Git des versions précédentes.

Les fichiers H2 sont conservés sous **`data/`** et les journaux du lanceur sous
**`logs/v8/`**. Utiliser la racine du projet comme répertoire de travail pour
retrouver les mêmes bases après un redémarrage.

### Lancer depuis IntelliJ

Les configurations partagées **`V8 - ...`**, dans `.run/`, fixent le répertoire
de travail. Adapter leur chemin de JDK 17 à l'installation de la machine.

Ordre de lancement : **Config Server**, **Eureka**, **patients**, **praticiens**,
**rendez-vous**, **notifications**, puis **Gateway**. Attendre que le Config Server
réponde avant de lancer les services qui chargent sa configuration.

Si le lanceur a déjà démarré les jars, les arrêter avant de lancer les mêmes
applications depuis l'IDE :

```powershell
.\scripts\stop-v8.ps1
```

Ce script arrête uniquement les processus suivis par le lanceur, après vérification
de leur chemin de jar. Les conteneurs Docker restent disponibles.

### Interfaces locales

| Interface | Adresse |
|---|---|
| Eureka | http://localhost:8761/ |
| Kafka UI | http://localhost:8090/ |
| Mailpit | http://localhost:8025/ |
| API rendez-vous via Gateway | http://localhost:8080/service-rendezvous/api/rendezvous |

Le nom de composition Docker `medrdv-v7` est conservé pour réutiliser le volume
Kafka existant. Le code, les contrats et le parcours livré sont ceux du jalon 8.

## Essayer l'API avec Postman

Importer **[postman/jalon82.postman_collection.json](postman/jalon82.postman_collection.json)**.
La collection permet de créer un patient actif et un praticien actif, puis
renseigne leurs identifiants pour demander le rendez-vous.

| Action | Route via la Gateway |
|---|---|
| Créer / lister les patients | `POST / GET /service-patients/api/patients` |
| Créer / lister les praticiens | `POST / GET /service-praticiens/api/praticiens` |
| Demander un rendez-vous | `POST /service-rendezvous/api/rendezvous` |
| Lire le rendez-vous et son état | `GET /service-rendezvous/api/rendezvous/{id}` |
| Lire le détail enrichi | `GET /service-rendezvous/api/rendezvous/{id}/detail` |
| Lire sa réservation | `GET /service-praticiens/api/reservations/rendezvous/{id}` |

Exemple de demande, avec des identifiants fictifs existants :

```http
POST http://localhost:8080/service-rendezvous/api/rendezvous
Content-Type: application/json
idempotencyKey: rdv-v8-exemple-001
```

```json
{
  "patientId": 1,
  "praticienId": 1,
  "dateHeure": "2099-01-10T10:00:00"
}
```

La date doit être future et le créneau commencer à `:00` ou `:30`, sans secondes
ni fractions de seconde. La réponse initiale est `202 Accepted`, avec le statut
`EN_ATTENTE_CLIENT`. Suivre `Location` ou relire la ressource jusqu'à l'état final.

Une même clé et un même corps renvoient le rendez-vous existant sans nouvelle
publication. Une clé réutilisée avec un autre corps produit un conflit HTTP 409.
Les refus métier asynchrones se lisent ensuite dans l'état `ANNULEE`.

Les collections des jalons 5 et 6 décrivent leurs versions historiques : leurs
attentes `201` ou de validation synchrone ne correspondent plus à V8. L'ancien
endpoint `POST /notifications/email` a été retiré.

## Saga et contrat Kafka

Le sujet pédagogique e-commerce est adapté au domaine médical : **client = patient**,
**stock = créneau disponible**, **réservation de stock = réservation de créneau**.
Les sept noms de topics et les quatre noms d'états imposés par le TP sont conservés.

| Topic exact | Producteur | Consommateur(s) |
|---|---|---|
| `commande.cree` | Rendez-vous | Patients |
| `commande.client.validee` | Patients | Praticiens, rendez-vous |
| `commande.client.refusee` | Patients | Rendez-vous |
| `commande.produit.reservee` | Praticiens | Rendez-vous |
| `commande.produit.refusee` | Praticiens | Rendez-vous |
| `commande.confirmee` | Rendez-vous | Notifications |
| `commande.annulee` | Rendez-vous / injection de compensation | Praticiens, rendez-vous |

Chaque topic utilise **3 partitions** et **1 replica**. L'auto-création est
désactivée. La création peut être rejouée sans doublon de topic :

```powershell
.\scripts\create-topics.ps1
```

La clé Kafka est le `rendezvousId`. Chaque événement transporte `eventId`,
`eventVersion`, `occurredAt` en UTC, `correlationId`, `causationId` et le snapshot
`rendezvous`. La corrélation reprend l'`idempotencyKey` HTTP ; la causalité reprend
l'identifiant de l'événement déclencheur.

| État | Sens dans Med-RDV |
|---|---|
| `EN_ATTENTE_CLIENT` | Attente de validation du patient |
| `EN_ATTENTE_STOCK` | Attente de réservation du créneau |
| `CONFIRMEE` | Créneau réservé et rendez-vous confirmé |
| `ANNULEE` | Refus ou annulation |

Les transitions utilisent des mises à jour SQL conditionnées par l'état courant.
Un événement tardif ou rejoué ne republie rien si aucune ligne ne change. Le
résultat de réservation peut être traité avant le fait de validation du patient,
car l'ordre n'est pas garanti entre deux topics.

La réservation est transactionnelle, avec une contrainte d'unicité sur le
rendez-vous et sur les créneaux actifs. Une annulation passe une réservation
`ACQUISE` à `LIBEREE`. Répéter cette annulation ne libère pas deux fois le créneau.
Le service rendez-vous consomme aussi l'annulation sans la republier.

Pour la démonstration de compensation, publier dans Kafka UI un fait sur
`commande.annulee` en conservant la clé, la corrélation et le snapshot du rendez-vous
confirmé. Le [guide V8](docs/jalon8.md) détaille la procédure.

## Tests et résultats de validation

Validation du **15 décembre 2026** : **23 tests Java réussis**, sans échec, erreur
ou test ignoré. Les contrôles réels de V8.1 ont prouvé la reprise Outbox et
l'inbox persistante. Ceux de V8.2 vérifient la lecture enrichie, les refus avec
motif, la garde d'ordre, l'autonomie avec les voisins arrêtés et la reconstruction
des vues par réinitialisation du seul groupe de projection.

```powershell
mvn verify
py .\scripts\validate-v81.py
py .\scripts\validate-v82.py
```

Preuves : [V8.1](docs/preuves-v81/) et [V8.2](docs/preuves-v82/). Ces scripts
arrêtent temporairement des composants du lanceur ; le test de reconstruction
efface uniquement les tables de lecture, puis rejoue les événements conservés.
Le workflow GitHub Repository hygiene reste distinct des tests métier.

## Limites et garanties

La livraison est **at-least-once** ; les consommateurs métier dédoublonnent leurs
effets par une inbox transactionnelle. SMTP reste externe à JPA : une acceptation
SMTP suivie d'un échec de commit peut encore produire un doublon.

Les vues sont cohérentes à terme et conservent les noms au moment des faits.
Un fait moins avancé ne les fait pas reculer. La reconstruction dépend de la
rétention Kafka et ne restitue que les données effectivement publiées. Une demande
encore en attente initiale, sans fait suivant sa naissance par le POST, ne peut
pas être reconstruite après suppression de sa vue. Les deux modèles partagent H2.

## Versions et jalons

| Version | Contenu principal | Référence |
|---|---|---|
| v1.0 | Présentation, découpage métier et diagramme de classes | [Tag v1.0](https://github.com/zakariaeshabi/Med-RDV/tree/v1.0) |
| v2.0 | Eureka et API Gateway | [Tag v2.0](https://github.com/zakariaeshabi/Med-RDV/tree/v2.0) |
| v3.0 | Spring Cloud Config et configuration centralisée | [Tag v3.0](https://github.com/zakariaeshabi/Med-RDV/tree/v3.0) |
| v4.0 | API métier, DTO validés et OpenFeign | [Tag v4.0](https://github.com/zakariaeshabi/Med-RDV/tree/v4.0) |
| v5.0 | Notifications asynchrones RabbitMQ et Mailpit | [Guide V5](docs/jalon5.md) · [Tag v5.0](https://github.com/zakariaeshabi/Med-RDV/tree/v5.0) |
| v6.0 | Résilience, erreurs et idempotence | [Guide V6](docs/jalon6.md) · [Tag v6.0](https://github.com/zakariaeshabi/Med-RDV/tree/v6.0) |
| v7.0 | Migration des notifications vers Kafka | [Tag v7.0](https://github.com/zakariaeshabi/Med-RDV/tree/v7.0) |
| **v8.0** | **EDA, saga chorégraphiée et compensation idempotente** | [Guide V8](docs/jalon8.md) · [Tag v8.0](https://github.com/zakariaeshabi/Med-RDV/tree/v8.0) |
| **v8.1** | **Outbox transactionnelle, relais et inbox persistante** | [Guide V8.1](docs/jalon81.md) · [Tag v8.1](https://github.com/zakariaeshabi/Med-RDV/tree/v8.1) |
| **v8.2** | **CQRS, lectures autonomes et reconstruction événementielle** | [Guide V8.2](docs/jalon82.md) · [Tag v8.2](https://github.com/zakariaeshabi/Med-RDV/tree/v8.2) |

Les cinq étapes d'implémentation V8 sont conservées dans des commits distincts :
contrat partagé, topics, notification terminale, chorégraphie puis compensation.
Les guides et collections historiques restent associés à leurs jalons.

## Structure du dépôt

```text
contrat-event/            Contrats Java purs et snapshot immuable
api-gateway/              Routage et découverte des services
eureka-server/            Annuaire Eureka
config-server/            Serveur de configuration
config-repo/              Propriétés partagées et par service
service-patients/         Patients et validation événementielle
service-praticiens/       Praticiens, réservations et compensation
service-rendezvous/       Ecriture, transitions SQL et vues de lecture CQRS
service-notifications/    Consommation de la confirmation et SMTP
scripts/                  Création des topics, lancement, arrêt et validation
.run/                     Configurations de lancement IntelliJ
docs/                     Guides, schémas et preuves de validation
postman/                  Collections de requêtes par jalon
docker-compose.yml        Kafka, Kafka UI et Mailpit optionnel
```

`data/`, `logs/`, les sorties Maven et les configurations locales sensibles sont
exclus du dépôt.

## Sécurité et contribution

Consulter [SECURITY.md](SECURITY.md) pour la configuration locale et les signalements.
Utiliser des données fictives dans les tests et captures. Pour proposer une
modification, ouvrir une branche et une pull request décrivant le problème, les
changements et les vérifications effectuées.

## Autres projets

[SmartRecruit IA](https://github.com/zakariaeshabi/SmartRecruitIA) · [SmartParking Android](https://github.com/zakariaeshabi/SmartParking-project) · [API SmartParking](https://github.com/zakariaeshabi/smartparking-backend) · [EMSI Connect](https://github.com/zakariaeshabi/EMSI_Connect_Supabase) · [Prototype Flutter](https://github.com/zakariaeshabi/Trying_flutter)
