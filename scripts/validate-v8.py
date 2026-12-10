"""Validation locale avec Kafka et Mailpit reels. Lancer apres scripts/start-v8.ps1.
--faults execute aussi les arrets/reprises de notification, praticiens et Kafka du TP.
"""
import argparse
import json
import pathlib
import shutil
import subprocess
import time
import urllib.error
import urllib.request
import uuid

REPO = pathlib.Path(__file__).resolve().parents[1]
RUN = 'v8-' + uuid.uuid4().hex[:10]
RESULTS = []


def http(port, path, body=None, key=None):
    headers = {'Content-Type': 'application/json'}
    if key:
        headers['idempotencyKey'] = key
    req = urllib.request.Request(f'http://localhost:{port}{path}',
        data=json.dumps(body).encode() if body is not None else None, headers=headers)
    try:
        with urllib.request.urlopen(req, timeout=15) as r:
            data = r.read()
            return r.status, dict(r.headers), json.loads(data) if data else None
    except urllib.error.HTTPError as e:
        return e.code, dict(e.headers), e.read().decode()


def attendre(fn, timeout=60):
    end = time.monotonic() + timeout
    last = None
    while time.monotonic() < end:
        try:
            last = fn()
            if last:
                return last
        except (urllib.error.URLError, ConnectionError, TimeoutError):
            pass
        time.sleep(0.5)
    raise AssertionError(f'Delai depasse ({timeout}s), dernier resultat={last!r}')


def ok(name, details):
    RESULTS.append({'test': name, 'resultat': 'OK', 'details': details})
    print(f'OK - {name}: {details}', flush=True)


def command(*args, stdin=None, timeout=90):
    r = subprocess.run(args, cwd=REPO, input=stdin, text=True, encoding='utf-8',
        errors='replace', capture_output=True, timeout=timeout)
    if r.returncode:
        raise RuntimeError(f'{args}: {r.stdout}\n{r.stderr}')
    return r.stdout


def ps(script, *args):
    exe = shutil.which('pwsh') or shutil.which('powershell')
    # Des fichiers evitent d'attendre la fermeture de pipes herites par les JVM de fond.
    log = REPO/'logs/v8'/('launcher-'+uuid.uuid4().hex[:8]+'.log')
    with log.open('w', encoding='utf-8') as stream:
        r = subprocess.run([exe, '-NoProfile', '-ExecutionPolicy', 'Bypass', '-File',
            str(REPO/'scripts'/script), *args], cwd=REPO, stdout=stream,
            stderr=subprocess.STDOUT, timeout=240)
    output = log.read_text(encoding='utf-8', errors='replace')
    if r.returncode:
        raise RuntimeError(output)
    return output


def messages(topic):
    r = subprocess.run(['docker', 'compose', 'exec', '-T', 'kafka',
        '/opt/kafka/bin/kafka-console-consumer.sh', '--bootstrap-server', 'localhost:9092',
        '--topic', topic, '--from-beginning', '--timeout-ms', '5000'], cwd=REPO,
        text=True, encoding='utf-8', errors='replace', capture_output=True, timeout=60)
    return [json.loads(line) for line in r.stdout.splitlines() if line.startswith('{')]


def publier(topic, event):
    command('docker', 'compose', 'exec', '-T', 'kafka',
        '/opt/kafka/bin/kafka-console-producer.sh', '--bootstrap-server', 'localhost:9092',
        '--topic', topic, '--property', 'parse.key=true', '--property', 'key.separator=|',
        stdin=str(event['rendezvous']['id'])+'|'+json.dumps(event)+'\n')


def patient(actif=True):
    status, _, data = http(8082, '/api/patients',
        {'nom': 'Validation V8', 'prenom': RUN, 'email': f'{RUN}@example.test', 'actif': actif})
    assert status == 201, data
    return data['id']


def praticien(actif=True):
    status, _, data = http(8081, '/api/praticiens',
        {'nom': 'Validation V8', 'prenom': 'Docteur', 'specialite': 'Generaliste', 'actif': actif})
    assert status == 201, data
    return data['id']


def creer(patient_id, praticien_id, heure, label, gateway=False):
    body = {'patientId': patient_id, 'praticienId': praticien_id, 'dateHeure': f'2099-01-10T{heure}:00'}
    port, path = (8080, '/service-rendezvous/api/rendezvous') if gateway else (8083, '/api/rendezvous')
    status, headers, data = http(port, path, body, RUN+'-'+label)
    assert status == 202, (status, data)
    location = headers.get('Location') or headers.get('location')
    assert location, headers
    if gateway:
        assert location.startswith('http://localhost:8080/service-rendezvous/api/rendezvous/'), location
    return data, body, location


def statut(rdv_id, attendu):
    def lire():
        d = http(8083, f'/api/rendezvous/{rdv_id}')[2]
        return d if isinstance(d, dict) and d.get('statut') == attendu else None
    return attendre(lire)


def reservation(rdv_id, attendu):
    def lire():
        d = http(8081, f'/api/reservations/rendezvous/{rdv_id}')[2]
        return d if isinstance(d, dict) and d.get('statut') == attendu else None
    return attendre(lire)


def emails(rdv_id):
    return [m for m in http(8025, '/api/v1/messages?limit=1000')[2]['messages']
        if m.get('Subject') == f'Med-RDV - Rendez-vous n° {rdv_id} confirme']


def main(faults):
    p1, p2, bloque = patient(), patient(), patient(False)
    doc, inactif = praticien(), praticien(False)
    # Gateway + Location + etat immediat + confirmation, reservation et e-mail.
    attendre(lambda: http(8080, '/service-rendezvous/api/ping')[0] == 200, timeout=100)
    rdv, body, location = creer(p1, doc, '10:00', 'nominal', gateway=True)
    assert rdv['statut'] == 'EN_ATTENTE_CLIENT', rdv
    statut(rdv['id'], 'CONFIRMEE')
    acquired = reservation(rdv['id'], 'ACQUISE')
    attendre(lambda: emails(rdv['id']))
    with urllib.request.urlopen(location, timeout=10) as r:
        assert json.load(r)['id'] == rdv['id']
    ok('1 nominal', {'rendezvousId': rdv['id'], 'http': 202, 'statut': 'CONFIRMEE',
        'reservation': acquired['id'], 'email': len(emails(rdv['id'])), 'location': location})

    status, _, replay = http(8083, '/api/rendezvous', body, RUN+'-nominal')
    assert status == 202 and replay['id'] == rdv['id']
    refused, _, _ = creer(p2, inactif, '10:30', 'praticien-inactif')
    statut(refused['id'], 'ANNULEE')
    assert http(8081, f"/api/reservations/rendezvous/{refused['id']}")[0] == 404
    assert not emails(refused['id'])
    ok('2 creneau refuse', {'rendezvousId': refused['id'], 'reservation': 0, 'email': 0})

    refused_patient, _, _ = creer(bloque, doc, '11:00', 'patient-inactif')
    statut(refused_patient['id'], 'ANNULEE')
    assert http(8081, f"/api/reservations/rendezvous/{refused_patient['id']}")[0] == 404
    assert not emails(refused_patient['id'])
    ok('3 patient refuse', {'rendezvousId': refused_patient['id'], 'reservation': 0, 'email': 0})

    busy, _, _ = creer(p2, doc, '10:00', 'creneau-occupe')
    statut(busy['id'], 'ANNULEE')
    assert not emails(busy['id'])
    ok('conflit de creneau', {'rendezvousId': busy['id'], 'statut': 'ANNULEE'})

    validated = messages('commande.client.validee')
    event = next(e for e in validated if e['correlationId'] == RUN+'-nominal')
    confirmed = messages('commande.confirmee')
    terminal = next(e for e in confirmed if e['correlationId'] == RUN+'-nominal')
    assert terminal['rendezvous']['emailPatient'] == f'{RUN}@example.test'
    assert event['correlationId'] == terminal['correlationId']
    assert event['eventId'] and event['causationId'] and terminal['causationId']

    if faults:
        ps('stop-v8.ps1', '-Services', 'service-praticiens')
        ps('start-v8.ps1', '-SkipInfrastructure')
    publier('commande.client.validee', event)
    time.sleep(3)
    assert reservation(rdv['id'], 'ACQUISE')['id'] == acquired['id']
    assert len(emails(rdv['id'])) == 1
    ok('T1 rejeu client valide'+(' apres redemarrage' if faults else ''),
        {'reservation': acquired['id'], 'email': 1})

    cancelled = dict(terminal, eventId=str(uuid.uuid4()), causationId=terminal['eventId'], motif='Test liberation V8')
    cancelled['rendezvous'] = dict(terminal['rendezvous'], statut='ANNULEE')
    publier('commande.annulee', cancelled)
    statut(rdv['id'], 'ANNULEE')
    reservation(rdv['id'], 'LIBEREE')
    publier('commande.annulee', cancelled)
    time.sleep(2)
    assert reservation(rdv['id'], 'LIBEREE')['id'] == acquired['id']
    reused, _, _ = creer(p2, doc, '10:00', 'reutilisation')
    statut(reused['id'], 'CONFIRMEE')
    reservation(reused['id'], 'ACQUISE')
    ok('4 compensation et double rejeu', {'ancien': rdv['id'], 'reservation': 'LIBEREE',
        'nouveauSurLeMemeCreneau': reused['id']})

    # Un patient refuse ne doit jamais parvenir au service praticiens.
    product_events = messages('commande.produit.reservee') + messages('commande.produit.refusee')
    assert not any(e['correlationId'] == RUN+'-patient-inactif' for e in product_events)
    ok('absence de fait produit pour patient refuse', {'correlationId': RUN+'-patient-inactif'})

    if faults:
        fault_tests()


def fault_tests():
    p1, doc = patient(), praticien()
    suffix = uuid.uuid4().hex[:8]
    ps('stop-v8.ps1', '-Services', 'service-notifications')
    pending_mail, _, _ = creer(p1, doc, '12:00', 'reprise-notification-'+suffix)
    statut(pending_mail['id'], 'CONFIRMEE')
    assert not emails(pending_mail['id'])
    ps('start-v8.ps1', '-SkipInfrastructure')
    attendre(lambda: emails(pending_mail['id']))
    ok('T3 reprise notification', {'rendezvousId': pending_mail['id'], 'emailApresReprise': 1})

    command('docker', 'compose', 'stop', 'kafka')
    try:
        start = time.monotonic()
        lost, _, _ = creer(p1, doc, '12:30', 'perte-kafka-'+suffix)
        elapsed = round(time.monotonic()-start, 2)
        # Attendre effectivement l'erreur avant de relancer Kafka (regle T4).
        log = REPO/'logs/v8/service-rendezvous.log'
        attendre(lambda: any('Publication perdue' in line and RUN+'-perte-kafka-'+suffix in line
            for line in log.read_text(encoding='utf-8', errors='replace').splitlines()), timeout=20)
        assert http(8083, f"/api/rendezvous/{lost['id']}")[2]['statut'] == 'EN_ATTENTE_CLIENT'
    finally:
        command('docker', 'compose', 'start', 'kafka')
    attendre(lambda: 'healthy' == command('docker', 'inspect', '--format',
        '{{.State.Health.Status}}', 'medrdv-v7-kafka-1').strip(), timeout=90)
    time.sleep(7)
    assert http(8083, f"/api/rendezvous/{lost['id']}")[2]['statut'] == 'EN_ATTENTE_CLIENT'
    assert not emails(lost['id'])
    ok('T4 perte commit/envoi', {'rendezvousId': lost['id'], 'http': 202, 'secondes': elapsed,
        'statutApresRetourKafka': 'EN_ATTENTE_CLIENT', 'logERROR': True})


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('--faults', action='store_true')
    parser.add_argument('--output', default=str(REPO/'logs/v8/validation.json'))
    args = parser.parse_args()
    try:
        main(args.faults)
    finally:
        path = pathlib.Path(args.output)
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(json.dumps({'execution': RUN, 'tests': RESULTS}, ensure_ascii=False, indent=2), encoding='utf-8')
