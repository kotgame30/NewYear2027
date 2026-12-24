from geo import *
from zipfile import ZipFile,ZIP_DEFLATED
import shutil,subprocess as sp,os
root=P.cwd()
jdk=P('../jdk-21.0.13.1+2/bin')
base=world.parent
atlas='FrostNorthernAtlas.jar'
build=P('build');build.mkdir(exist_ok=True)
sp.run(['pwsh','-NoProfile','-File','../LastLight-Aurora/Nocturne-R5/Init.ps1'],check=True)
cp=P('build/cp.args');cp.write_text(cp.read_text().replace('-cp "','-cp "'+str((base/'mods'/atlas).resolve().as_posix())+';'))
classes=build/('v'+str(time.time_ns()));classes.mkdir()
sp.run([jdk/'javac.exe','--release','21','-encoding','UTF-8','-proc:none','@build/cp.args','-d',classes,*P('src').rglob('*.java')],check=True)
def patch(jar,folder,kind,old,assets):
 d=P('Campaign/mods');d.mkdir(exist_ok=True,parents=True)
 with ZipFile(folder/jar) as ip, ZipFile(d/jar,'w',ZIP_DEFLATED,compresslevel=5) as op:
  for k in ip.namelist():
   if k.startswith(old) or k.endswith('/') or (assets and P(k).is_file()):continue
   op.writestr(k,ip.read(k))
  for f in (classes/kind).rglob('*.class'):op.write(f,f.relative_to(classes))
  if assets:
   for f in P('assets',assets).rglob('*'):
    if f.is_file():op.write(f)
 print(jar,(d/jar).stat().st_size)
patch('Nocturne.jar',r5/'mods','fw/ll','fw/ll','fwnocturne')
patch('FrostLastLightDecor.jar',r5/'mods','fw/orangery','fw/north','fwlastlightdecor')
patch(atlas,base/'mods','northatlas','northatlas/AtlasScreen',None)
