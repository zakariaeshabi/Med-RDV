$ErrorActionPreference = 'Stop'
$topics = @('commande.cree','commande.client.validee','commande.client.refusee',
    'commande.produit.reservee','commande.produit.refusee','commande.confirmee','commande.annulee')
foreach ($topic in $topics) {
    docker compose exec -T kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server localhost:9092 --create --topic $topic --partitions 3 --replication-factor 1 --if-not-exists
    if ($LASTEXITCODE -ne 0) { throw "Echec de creation du topic $topic" }
}
docker compose exec -T kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server localhost:9092 --list
if ($LASTEXITCODE -ne 0) { throw 'Impossible de lister les topics' }
