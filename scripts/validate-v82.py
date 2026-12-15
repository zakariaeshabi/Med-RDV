"""CQRS reel : lectures autonomes, ordre et reconstruction par offsets dedies."""
import importlib.util
import json
from pathlib import Path
import re
import time
import uuid

ROOT=Path(__file__).resolve().parents[1]
def module(name,path):
    spec=importlib.util.spec_from_file_location(name,path);m=importlib.util.module_from_spec(spec);spec.loader.exec_module(m);return m
v=module('base',ROOT/'scripts/validate-v8.py')
db=module('db',ROOT/'scripts/db-query.py')
def detail(rdv):
    status,_,d=v.http(8080,f'/service-rendezvous/api/rendezvous/{rdv}/detail')
    return d if status==200 and d['rendezvous']['statut']=='CONFIRMEE' and d['patient']['nom'] and d['praticien']['specialite'] else None
def scalar(sql):
    result=db.query('service-rendezvous',sql)
    rows=re.findall(r'(?m)^\s*(\d+)\s*$',result)
    assert rows,result
    return int(rows[0])
def main():
    for port in [8082,8081,8083,8084]:v.attendre(lambda port=port:v.http(port,'/api/ping')[0]==200,timeout=120)
    v.attendre(lambda:v.http(8080,'/service-rendezvous/api/ping')[0]==200,timeout=120)
    p,doc=v.patient(),v.praticien()
    r,_,_=v.creer(p,doc,'14:00','v82-nominal',gateway=True)
    full=v.attendre(lambda:detail(r['id']));v.reservation(r['id'],'ACQUISE');v.attendre(lambda:v.emails(r['id']))
    v.ok('V82 nominal et detail enrichi',{'id':r['id'],'patient':full['patient']['nom'],'specialite':full['praticien']['specialite'],'statut':'CONFIRMEE'})
    refused,_,_=v.creer(v.patient(False),doc,'14:30','v82-patient-refuse')
    v.statut(refused['id'],'ANNULEE')
    reason=v.attendre(lambda:v.http(8083,f"/api/rendezvous/{refused['id']}/detail")[2].get('motif'))
    assert 'Patient' in reason
    v.ok('V82 refus patient projete',{'id':refused['id'],'motif':reason})
    refused2,_,_=v.creer(p,v.praticien(False),'15:00','v82-praticien-refuse')
    v.statut(refused2['id'],'ANNULEE')
    reason2=v.attendre(lambda:v.http(8083,f"/api/rendezvous/{refused2['id']}/detail")[2].get('motif'))
    assert 'Praticien' in reason2
    v.ok('V82 refus praticien projete',{'id':refused2['id'],'motif':reason2})
    validated=next(e for e in v.messages('commande.client.validee') if e['correlationId']==v.RUN+'-v82-nominal')
    old=dict(validated,eventId=str(uuid.uuid4()))
    v.publier('commande.client.validee',old);time.sleep(2)
    assert detail(r['id'])==full
    v.ok('V82 ordre avec nouvel eventId',{'id':r['id'],'statut':'CONFIRMEE'})
    v.ps('stop-v8.ps1','-Services','service-patients')
    v.ps('stop-v8.ps1','-Services','service-praticiens')
    assert detail(r['id'])==full
    assert v.http(8080,f"/service-rendezvous/api/rendezvous/{r['id']}")[0]==200
    assert any(d['id']==r['id'] for d in v.http(8080,'/service-rendezvous/api/rendezvous')[2])
    v.ok('V82 trois lectures sans voisins',{'id':r['id'],'http':200,'patientComplet':True,'praticienComplet':True})
    # Seul le groupe de projection est remis au debut ; aucune table metier/inbox n'est effacee.
    v.ps('stop-v8.ps1','-Services','service-rendezvous')
    write_before=scalar('SELECT COUNT(*) FROM rendezvous;')
    inbox_before=scalar('SELECT COUNT(*) FROM processed_event;')
    db.query('service-rendezvous','DELETE FROM praticien_rendezvous_vue; DELETE FROM rendezvous_vue;')
    assert scalar('SELECT COUNT(*) FROM rendezvous_vue;')==0
    command=['docker','compose','exec','-T','kafka','/opt/kafka/bin/kafka-consumer-groups.sh','--bootstrap-server','localhost:9092','--group','service-rendezvous-projection']
    v.attendre(lambda:re.search(r'\b(Empty|Dead)\b',v.command(*command,'--describe','--state')),timeout=75)
    v.command(*command,'--reset-offsets','--to-earliest','--all-topics','--execute')
    v.ps('start-v8.ps1','-SkipInfrastructure')
    rebuilt=v.attendre(lambda:detail(r['id']),timeout=90)
    assert rebuilt==full
    v.ok('V82 reconstruction Kafka de la vue',{'id':r['id'],'detailReconstruit':True,'groupe':'service-rendezvous-projection','lignesMetierAvant':write_before,'marquesInboxAvant':inbox_before})
if __name__=='__main__':
    try:main()
    finally:
        output=ROOT/'docs/preuves-v82';output.mkdir(parents=True,exist_ok=True)
        (output/'integration.json').write_text(json.dumps({'execution':v.RUN,'tests':v.RESULTS},ensure_ascii=False,indent=2),encoding='utf-8')
