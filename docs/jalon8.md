# Jalon 8 - EDA et saga choregraphiee dans Med-RDV

Le POST de rendez-vous enregistre une demande et repond **202 Accepted** avec
`Location`. Seul le GET permet de savoir si elle est confirmee ou annulee.
Les appels Feign ne servent plus qu'a `GET /api/rendezvous/{id}/detail`.

## Adaptation du TP e-commerce

Le projet conserve son domaine medical et ses quatre services metier. Les noms
exacts des sept topics et des quatre statuts du TP sont conserves pour la verification.

| TP | Med-RDV |
|---|---|
| Commande | Rendez-vous |
| Client | Patient actif |
| Catalogue / produit / stock | Praticien actif / creneau de 30 minutes disponible |
| Stock debite | Reservation de creneau ACQUISE |
| Stock rendu | Reservation LIBEREE, le creneau peut etre reserve a nouveau |
| EN_ATTENTE_CLIENT | En attente de validation du patient |
| EN_ATTENTE_STOCK | En attente de reservation du creneau |
| CONFIRMEE / ANNULEE | Rendez-vous confirme / annule |

Le contrat metier partage est `RendezvousPayload` : `id`, `patientId`,
`praticienId`, `emailPatient`, `dateCreation`, `dateHeure`, `statut`,
`reservationId`, `nomPraticien`. Les prix et lignes de produits du sujet
e-commerce n'ont pas d'equivalent dans cette application. L'e-mail et les
informations de reservation sont nuls au depart, puis enrichis par copie immuable.

## Contrats et flux

`contrat-event` est le premier module Maven et une dependance des quatre services.
Il contient uniquement du Java, sans Spring ni JPA. Chaque evenement contient
`eventId`, `eventVersion=1`, `occurredAt` UTC, `correlationId`, `causationId` et
le snapshot `rendezvous`. Le premier `causationId` est nul ; les suivants
reprennent l'`eventId` du fait declencheur. `correlationId` est l'`idempotencyKey`
HTTP. La cle Kafka est l'identifiant du rendez-vous.

| Topic exact | Producteur | Consommateurs |
|---|---|---|
| commande.cree | service-rendezvous | service-patients |
| commande.client.validee | service-patients | service-praticiens, service-rendezvous |
| commande.client.refusee | service-patients | service-rendezvous |
| commande.produit.reservee | service-praticiens | service-rendezvous |
| commande.produit.refusee | service-praticiens | service-rendezvous |
| commande.confirmee | service-rendezvous | service-notifications |
| commande.annulee | service-rendezvous / injection de compensation | service-praticiens, service-rendezvous |

Chaque topic a trois partitions, un replica et aucune auto-creation. Chaque
service a son propre groupe, portant son nom. Le JSON est lisible sans en-tete
Java : les services de saga resolvent le type depuis le topic et la notification
utilise explicitement `spring.json.value.default.type`.
L'ancien POST `/notifications/email` est retire : seul `commande.confirmee`
peut declencher un e-mail dans ce parcours.

## Transactions, concurrence et rejeux

Les transitions de rendez-vous sont des UPDATE conditionnels en base :

| Fait | Etats sources | Cible |
|---|---|---|
| patient valide | EN_ATTENTE_CLIENT | EN_ATTENTE_STOCK |
| patient refuse | EN_ATTENTE_CLIENT | ANNULEE |
| creneau reserve | EN_ATTENTE_CLIENT, EN_ATTENTE_STOCK | CONFIRMEE |
| creneau refuse | EN_ATTENTE_CLIENT, EN_ATTENTE_STOCK | ANNULEE |
| annulation | EN_ATTENTE_STOCK, CONFIRMEE | ANNULEE, sans republication |

Zero ligne modifiee signifie rejeu ou evenement tardif : journalisation, aucune
publication. Le resultat de reservation peut arriver avant la validation du
patient, car Kafka ne garantit pas l'ordre entre topics.

Le service praticiens verifie la disponibilite et insere la reservation dans
une seule transaction. Un verrou de praticien serialise les acquisitions et
liberations. Les contraintes SQL garantissent une reservation par rendez-vous
et un seul rendez-vous actif par praticien ou patient sur un creneau.
L'annulation ne libere qu'une reservation ACQUISE ; une reservation deja LIBEREE
ne change plus. Les identifiants de creneau actif sont remis a null, permettant
une nouvelle reservation tout en conservant l'historique. Une trace d'annulation
interdit aussi une acquisition tardive apres compensation.

Les bases H2 sont des fichiers sous `data/`, avec `ddl-auto=update`, pour
conserver les gardes d'idempotence apres redemarrage. Les tests utilisent des
bases H2 en memoire isolees. Utiliser la racine du projet comme working directory.

Les evenements sont construits dans la transaction et envoyes apres commit.
Chaque consommateur applique trois tentatives au total espacees d'une seconde,
puis log ERROR avec topic, partition, offset et eventId et passe au suivant.
Les erreurs de publication sont aussi journalisees. Les delais producteur sont
bornes et son idempotence activee.

## Demarrage sous Windows / IntelliJ IDEA

1. Recharger le projet Maven racine dans IntelliJ ; utiliser le JDK 17.
2. Depuis la racine, compiler avec Maven : `mvn clean verify` (ou la fenetre Maven
   IntelliJ : racine Med-RDV, Lifecycle, verify).
3. Executer `./scripts/start-v8.ps1` dans PowerShell. Ce script lance Kafka,
   Kafka UI, cree les topics, reutilise Mailpit s'il ecoute deja sur 1025, et
   lance les sept applications avec leurs jars. Les logs sont dans `logs/v8/`.
4. Pour demarrer dans IntelliJ a la place du script, les configurations partagees
   `V8 - ...` fixent le working directory. Ordre : config-server, Eureka,
   patients, praticiens, rendezvous, notifications, gateway. Attendre le demarrage
   du config-server avant les autres applications.

Le config-server utilise le profil `native` par defaut pour servir `config-repo/`
du projet local. `MEDRDV_CONFIG_DIR` permet de choisir un autre emplacement ;
`MEDRDV_CONFIG_PROFILE=git` permet de retrouver la source Git precedente.

| Interface | Adresse |
|---|---|
| Eureka | http://localhost:8761/ |
| Kafka UI | http://localhost:8090/ |
| Mailpit | http://localhost:8025/ |
| API via Gateway | http://localhost:8080/service-rendezvous/api/rendezvous |

Arreter les processus lances par le script : `./scripts/stop-v8.ps1`.
L'arret ne touche que les PID suivis et verifie le chemin du jar avant d'agir.

## Verification

Importer `postman/jalon8.postman_collection.json`, creer un patient et un praticien,
demander un rendez-vous futur, puis relire son statut et sa reservation.

```powershell
# Depuis la racine du projet, applications demarrees :
py ./scripts/validate-v8.py
# Inclut les tests avec arret/reprise des services et de Kafka :
py ./scripts/validate-v8.py --faults
```

Le jeu de validation cree ses propres patients actifs/inactifs et praticiens
actifs/inactifs. Il verifie le 202, le Location via Gateway, la confirmation,
l'e-mail Mailpit, les deux refus, le conflit de creneau, le rejeu apres reprise,
la liberation deux fois et la reutilisation du creneau. Il verifie aussi
l'absence de faits produit pour un patient refuse.

Pour le test de compensation manuel, copier un JSON de `commande.confirmee`
dans Kafka UI et le publier sur `commande.annulee`, avec la meme cle Kafka
et le meme snapshot. Le service rendez-vous ne republie aucune annulation.
Republier le meme message : la reservation reste LIBEREE.

Les six nouveaux tests Java couvrent les decisions et gardes de concurrence en
base : creation sans Feign, rejeu HTTP, transition reservee recue avant validee,
rejeux tardifs, refus patient, deux acquisitions concurrentes, liberation et
annulation recue avant acquisition. Trois tests existants de contexte sont
egalement conserves.

## Limite volontaire illustree par T4

Il n'y a pas d'outbox dans ce jalon. Kafka arrete apres le commit, le POST repond
202, une erreur de publication est journalisee et la demande reste en attente.
Redemarrer Kafka apres cette erreur ne recree pas l'evenement perdu. Le script
de validation attend effectivement cette erreur avant de relancer Kafka.
Le SMTP reste une livraison au moins une fois : un rejeu explicite du fait
terminal peut renvoyer un e-mail. Les rejeux de validation ne republient pas de
confirmation lorsque la transition a deja eu lieu.
