from pathlib import Path
import hashlib,io,json,sys,zipfile
base=Path(__file__).resolve().parent
with zipfile.ZipFile(sys.argv[1]) as pack:
 raw=pack.read('overrides/mods/FrostEye-1.0.0.jar')
assert hashlib.sha256(raw).hexdigest()==json.loads((base/'manifest.json').read_text())['client']['mods/FrostEye-1.0.0.jar']
with zipfile.ZipFile(io.BytesIO(raw)) as z:
 for name,digest in json.loads((base/'assets.json').read_text()).items():
  dest=base.parent/'44-awareness/res'/name
  data=z.read(name)
  assert hashlib.sha256(data).hexdigest()==digest
  if dest.exists():
   assert dest.read_bytes()==data,dest
  else:
   dest.parent.mkdir(parents=True,exist_ok=True)
   dest.write_bytes(data)
