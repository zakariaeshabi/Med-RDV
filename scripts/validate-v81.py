"""Outbox/inbox : reprise Kafka, controle SQL et rejeu apres redemarrage."""
import importlib.util
import json
from pathlib import Path
import re
import time

ROOT=Path(__file__).resolve().parents[1]
def module(name,path):
    spec=importlib.util.spec_from_file_location(name,path);m=importlib.util.module_from_spec(spec);spec.loader.exec_module(m);return m
v=module('base',ROOT/'scripts/validate-v8.py')
db=module('db',ROOT/'scripts/db-query.py')
def main():
    for port in [8082,8081,8083,8084]:
        v.attendre(lambda port=port:v.http(port,'/api/ping')[0]==200,timeout=120)
    v.attendre(lambda:v.http(8080,'/service-rendezvous/api/ping')[0]==200,timeout=120)
    p,doc=v.patient(),v.praticien()
    rdv,_,_=v.creer(p,doc,'09:00','v81-nominal',gateway=True)
    v.statut(rdv['id'],'CONFIRMEE');reservation=v.reservation(rdv['id'],'ACQUISE')
    v.attendre(lambda:v.emails(rdv['id']))
    v.ok('V81 nominal',{'id':rdv['id'],'http':202,'reservation':reservation['id'],'email':1})
    bad,_,_=v.creer(v.patient(False),doc,'09:30','v81-patient-refuse')
    v.statut(bad['id'],'ANNULEE');assert not v.emails(bad['id'])
    bad2,_,_=v.creer(p,v.praticien(False),'10:00','v81-praticien-refuse')
    v.statut(bad2['id'],'ANNULEE');assert not v.emails(bad2['id'])
    v.ok('V81 refus',{'patient':bad['id'],'praticien':bad2['id'],'emails':0})
    event=next(e for e in v.messages('commande.confirmee') if e['correlationId']==v.RUN+'-v81-nominal')
    v.publier('commande.confirmee',event);time.sleep(2)
    assert len(v.emails(rdv['id']))==1
    v.ps('stop-v8.ps1','-Services','service-notifications')
    sql=db.query('service-notifications',"SELECT COUNT(*) FROM processed_event WHERE event_id='"+event['eventId']+"';")
    assert re.search(r'(?m)^1\s*$',sql),sql
    v.ps('start-v8.ps1','-SkipInfrastructure')
    v.publier('commande.confirmee',event);time.sleep(2)
    assert len(v.emails(rdv['id']))==1
    v.ok('V81 inbox persistante',{'eventId':event['eventId'],'processed_event':1,'emailsApresRejeuEtReprise':1})
    log=ROOT/'logs/v8/service-rendezvous.log';offset=log.stat().st_size
    v.command('docker','compose','stop','kafka')
    try:
        pending,_,_=v.creer(p,doc,'10:30','v81-reprise')
        v.attendre(lambda:'[Outbox] Envoi differe' in log.read_text(encoding='utf-8',errors='replace')[offset:],timeout=25)
        v.ps('stop-v8.ps1','-Services','service-rendezvous')
        sql=db.query('service-rendezvous',"SELECT statut FROM outbox_event WHERE payload LIKE '%"+v.RUN+"-v81-reprise%';")
        assert re.search(r'(?m)^0\s*$',sql),sql
        v.ok('V81 outbox en attente sur disque',{'id':pending['id'],'http':202,'statutOutbox':0})
    finally:
        v.command('docker','compose','start','kafka')
        v.ps('start-v8.ps1','-SkipInfrastructure')
    v.statut(pending['id'],'CONFIRMEE');v.reservation(pending['id'],'ACQUISE');v.attendre(lambda:v.emails(pending['id']))
    v.ps('stop-v8.ps1','-Services','service-rendezvous')
    sql=db.query('service-rendezvous',"SELECT statut FROM outbox_event WHERE payload LIKE '%"+v.RUN+"-v81-reprise%';")
    assert re.search(r'(?m)^1\s*$',sql),sql
    v.ps('start-v8.ps1','-SkipInfrastructure')
    v.ok('V81 reprise complete',{'id':pending['id'],'statut':'CONFIRMEE','statutOutbox':1,'email':1})
if __name__=='__main__':
    try:main()
    finally:
        out=ROOT/'docs/preuves-v81';out.mkdir(parents=True,exist_ok=True)
        (out/'integration.json').write_text(json.dumps({'execution':v.RUN,'tests':v.RESULTS},ensure_ascii=False,indent=2),encoding='utf-8')
