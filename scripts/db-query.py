"""Interroger une base H2 locale APRES arret du service proprietaire."""
import argparse
import os
from pathlib import Path
import subprocess
from zipfile import ZipFile

ROOT=Path(__file__).resolve().parents[1]
def query(service,sql):
    if service not in ['service-patients','service-praticiens','service-rendezvous','service-notifications']:
        raise ValueError('Service inconnu')
    tools=ROOT/'data/tools';tools.mkdir(parents=True,exist_ok=True)
    with ZipFile(ROOT/service/'target'/f'{service}-0.0.1-SNAPSHOT.jar') as archive:
        name=next(n for n in archive.namelist() if n.startswith('BOOT-INF/lib/h2-') and n.endswith('.jar'))
        jar=tools/Path(name).name
        if not jar.exists():jar.write_bytes(archive.read(name))
    java_home=os.environ.get('JAVA_HOME')
    if not java_home:
        candidates=sorted((Path.home()/'.jdks').glob('*17*'),key=lambda p:p.stat().st_mtime,reverse=True)
        java_home=str(candidates[0]) if candidates else None
    java=str(Path(java_home)/'bin/java.exe') if java_home else 'java'
    url='jdbc:h2:file:'+(ROOT/'data'/service).as_posix()+';IFEXISTS=TRUE'
    result=subprocess.run([java,'-cp',str(jar),'org.h2.tools.Shell','-url',url,'-user','sa','-password','','-sql',sql],text=True,encoding='utf-8',capture_output=True,timeout=30)
    if result.returncode or 'Error:' in result.stdout:raise RuntimeError(result.stdout+result.stderr)
    return result.stdout
if __name__=='__main__':
    parser=argparse.ArgumentParser();parser.add_argument('service');parser.add_argument('sql');args=parser.parse_args()
    print(query(args.service,args.sql))
