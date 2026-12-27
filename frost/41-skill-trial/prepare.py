"""Recreate a private playable pair from approved local roots in an empty location.
Profiles are never registered or selected implicitly. No downloaded material.
"""
from lab import ROOT, QA, USE, must, validate, sys, shutil, Path
from bench import prepare_fixed
import kit

def prepare(port):
    must(1024<port<65536,'Use a suitable unused TCP port')
    must(not ROOT.exists(),'Use a new empty FW041_ROOT')
    validate()
    kit.bindcheck(port)
    must(shutil.which('javac') and shutil.which('java'),'Install JDK 21 first')
    # Control copies alone carry the QA marker and optional test instrumentation.
    # The playable mod list is reconstructed from the baseline with vetted hashes.
    prepare_fixed('combined','srv','-fix')
    prepare_fixed('combined','ui')
    kit.build(port)
    guide=(Path(__file__).parent/'PLAY.md').read_text('utf8').replace('@@ROOT@@',str(ROOT))
    guide=guide.replace('127.0.0.1:39640','127.0.0.1:'+str(port))
    guide=guide.replace('[Открыть отчёт, скриншоты и команды для пробы](Index.html) · [Машинные измерения](results.json) · ','')
    guide=guide[:guide.index('На [локальной странице]')]+guide[guide.index('Для проверки с нуля'):]
    guide=guide.replace('В официальном Minecraft Launcher выбери **FROST WAR - 04.1 Skills Lab**.',
        'В официальном Minecraft Launcher создай отдельную установку для этого каталога.')
    (ROOT/'README.md').write_text(guide,'utf8')
    print('Play folder:',USE,flush=True)

if __name__=='__main__':
    must(len(sys.argv)==2 and sys.argv[1].isdigit(),'prepare.py PORT')
    prepare(int(sys.argv[1]))
