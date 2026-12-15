# V8.1 — Outbox transactionnelle et inbox persistante

## Adaptation Med-RDV

Les publications de rendez-vous, de validation patient et de reservation de
creneau passent par une outbox dans chacune des trois bases proprietaires.
L'effet externe protege est l'e-mail de confirmation. Les sept topics et leurs
contrats V8 sont conserves ; les ports ne changent pas.

## Tables et transactions

Les entites techniques vivent dans `entity.messaging`, leurs repositories dans
`repository.messaging`, separement du modele metier.

- `outbox_event` : `id`, `event_id` UUID unique, `cle_partition`, `topic`, `payload`
  CLOB, `statut` entier (0 en attente, 1 envoye), `cree_le`, `envoye_le`.
- `processed_event` : `event_id` UUID cle primaire et `traite_le`.

Le publisher serialise UNE fois avec l'ObjectMapper Spring et ecrit cette chaine
dans la transaction metier. Une annulation de transaction annule l'etat et sa
ligne d'outbox. Apres commit, le relais tente immediatement d'envoyer la chaine
stockee avec StringSerializer. Seul un acquittement Kafka marque `statut=1`, via
un service distinct en `REQUIRES_NEW`. Un echec conserve la ligne en 0.

Le balayage programme reprend les 100 premieres lignes 0 dont `cree_le` est
anterieur a `maintenant - app.outbox.min-age-ms`. La periode est configuree par
`app.outbox.relay-delay-ms`. Valeurs de demonstration : 10 s / age minimal 15 s,
superieur au delai de livraison Kafka de 5 s. Le support scheduling est active.

Les producteurs utilisent `acks=1`, `enable.idempotence=false` et
StringSerializer. La chaine en base et la chaine envoyee sont identiques : ni
second encodage JSON, ni re-creation d'eventId au relais.

## Inbox

Chaque service transactionnel commence par verifier/marquer l'eventId. Une marque
existante provoque un retour silencieux avec un log `Deja traite`. Un vrai INSERT
avec cle unique arbitre les rares courses concurrentes. La garde, l'effet et
l'eventuelle outbox partagent la transaction ; un rollback supprime aussi la
marque. Les transitions SQL conditionnelles et contraintes V8 restent actives.

Les listeners deleguent la logique a un service transactionnel. Notification
possede maintenant JPA et une base H2 fichier. Les quatre `processed_event` et
les trois outbox survivent aux redemarrages. Les trois tentatives de consommation
et le log ERROR final sont conserves.

## Validation executee le 15 decembre 2026

- 16 tests Java : aucun echec, aucune erreur, aucun ignore.
- Nominal et deux refus avec Kafka et Mailpit reels.
- Rejeu du meme fait confirme : un seul e-mail ; COUNT processed_event = 1 en SQL.
- Redemarrage notification puis nouveau rejeu : toujours un seul e-mail.
- Kafka arrete : POST 202, echec immediat attendu, outbox en 0 observee en SQL.
- Redemarrage du service rendez-vous et de Kafka : la ligne persistante est
  reprise, passe en 1 en SQL et la saga se termine en CONFIRMEE avec un e-mail.
- Tests Java : rollback metier/outbox, ack dans une nouvelle transaction,
  identite de la chaine JSON, filtre d'age, rollback de l'inbox et echec SMTP.

Preuves : [Java](preuves-v81/tests-java.json), [integration](preuves-v81/integration.json).

```powershell
mvn verify
.\scripts\start-v8.ps1
py .\scripts\validate-v81.py
```

Le script d'integration arrete temporairement Kafka et des services du lanceur.
`scripts/db-query.py` permet de verifier les tables H2, service proprietaire
arrete ; il est utilise par les controles SQL automatiques.

## Garanties et limite SMTP

La livraison est at-least-once ; chaque consommateur rend son traitement
idempotent par une marque persistee dans la meme transaction que l'effet.
SMTP ne participe pas a la transaction JPA : si le serveur accepte l'e-mail puis
que le commit echoue, un doublon reste possible. L'inbox ne promet donc pas un
exactly-once magique sur un effet externe. Les journaux ne sont pas purges
automatiquement dans le TP ; une retention exige une politique metier explicite.
