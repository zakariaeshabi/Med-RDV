# V8.2 — CQRS pour la lecture composee des rendez-vous

## Decision par service et adaptation medicale

| Service | Besoin de lecture | Decision |
|---|---|---|
| Rendez-vous | Le detail compose les noms/e-mail du patient et les noms/specialite du praticien, auparavant via Feign | CQRS justifie : vue denormalisee et GET locaux |
| Patients | CRUD sur ses propres donnees | Pas de modele de lecture supplementaire |
| Praticiens | CRUD et reservations de ses propres creneaux | Pas de CQRS complet ; aucun appel de jointure a retirer |
| Notifications | Consommation pure, pas de GET metier | Aucun CQRS |

Dans le sujet e-commerce, les lignes produit portent nom/description/SKU. Dans
Med-RDV, l'equivalent utile est le praticien du rendez-vous : nom, prenom,
specialite et activite. Le patient publie nom, prenom, e-mail et activite.
Ce sont les donnees effectivement affichees par le detail de ce projet.

## Deux modeles, une base

Les tables d'ecriture V8.1 ne changent pas. Deux nouvelles entites et deux
repositories vivent dans `query.entity` / `query.repository` :

- `rendezvous_vue` : identifiants, date, etat, motif, reservation et snapshot patient.
- `praticien_rendezvous_vue` : snapshot du praticien, cle par rendez-vous.

Elles partagent la base H2 du service rendez-vous, sans association JPA vers les
entites d'ecriture. C'est une separation de modeles, pas deux bases physiques.
Les GET liste, ressource et detail lisent exclusivement ces tables. Une vue
absente renvoie 404, meme si une ligne d'ecriture existe : aucun repli cache.

## Naissance et evolution

Le POST cree le rendez-vous, les deux lignes de lecture et l'outbox dans sa
transaction. Le rollback annule les quatre ecritures ensemble. Sa reponse 202
reste un acquittement construit depuis l'ecriture.

Ensuite un listener dedie consomme les cinq faits dans le groupe
`service-rendezvous-projection`, distinct du groupe des transitions d'ecriture.
Chaque projection possede sa transaction et ne modifie que les deux vues.
`commande.cree` n'est pas consomme pour la naissance de la vue.

| Topic | Etat applique |
|---|---|
| commande.client.validee | EN_ATTENTE_STOCK |
| commande.client.refusee | ANNULEE avec motif |
| commande.produit.reservee | CONFIRMEE |
| commande.produit.refusee | ANNULEE avec motif |
| commande.annulee | ANNULEE avec motif |

Le topic determine la cible, jamais le statut du snapshot. La garde de rang
`EN_ATTENTE_CLIENT < EN_ATTENTE_STOCK < CONFIRMEE < ANNULEE` refuse un recul,
y compris avec un nouvel eventId. Un verrou de ligne serialise les mises a jour
de la vue existante. Un upsert est idempotent par construction ; la projection
n'inscrit aucune marque dans `processed_event`. L'inbox V8.1 reste reservee aux
effets des consommateurs metier.

## Contrat cumulatif

Le payload gagne deux records Java purs : `PatientSnapshot` et
`PraticienSnapshot`. Les proprietaires les publient eux-memes : patient accepte,
puis praticien reserve ou refuse. Les copies et les faits terminaux conservent
les enrichissements anterieurs. Les ajouts sont optionnels pour accepter les
anciens JSON ; l'ancien constructeur est conserve. Les faits V8/V8.1 historiques
ne contiennent pas tous les nouveaux champs et ne peuvent pas les inventer.

Le refus patient n'ajoute pas ses noms : le detail le represente par son id.
Un praticien inexistant est egalement represente par son id. Les autres refus
conservent le motif et les snapshots connus.

## Lecture autonome, pas BFF

Un BFF compose les reponses des voisins a chaque requete. Ici, l'assemblage est
persiste au fil des faits et le lecteur en possede la copie. Le GET n'appelle
personne. Les clients Feign, anciens DTO de transport, annotations, exceptions,
dependances et proprietes de resilience correspondantes sont retires du service
rendez-vous. Aucun circuit breaker ou cache n'est necessaire pour ces GET locaux.

## Verification

```powershell
mvn verify
.\scripts\start-v8.ps1
py .\scripts\validate-v82.py
```

Le script verifie le nominal enrichi, les deux refus avec motif, le rejeu d'un
fait anterieur avec un nouvel eventId, puis les trois GET avec les voisins
arretes. Il arrete ensuite rendez-vous, vide seulement les deux tables de
lecture, remet seulement le groupe de projection a earliest et redemarre.
Le detail doit etre reconstruit depuis Kafka.

Les preuves sont dans [preuves-v82/](preuves-v82/). Les tests Java couvrent aussi
le rollback de naissance, l'absence de repli vers l'ecriture, l'idempotence sans
inbox et la reconstruction sans modification du modele d'ecriture.

Collection : [Postman V8.2](../postman/jalon82.postman_collection.json).

## Limites du choix

- Coherence a terme : une vue peut etre momentanement en retard sur la saga.
- Les noms sont des snapshots au moment des faits, pas des consultations live.
- Les deux modeles partagent une base ; pas d'isolation de panne de stockage.
- La naissance n'est pas projetee depuis un fait : apres effacement, une demande
  encore EN_ATTENTE_CLIENT sans aucun fait suivant ne peut pas etre reconstruite.
- La reconstruction depend de la retention Kafka et des champs presents dans
  les anciens contrats. Elle ne reconstruit pas des informations jamais publiees.
- Les garanties Outbox/Inbox et la fenetre residuelle SMTP de V8.1 restent valables.
