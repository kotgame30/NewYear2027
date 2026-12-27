from lab import *
import arsenal
def revise(d):
    r=allowed(QA/d)
    must(QA in r.parents and (r/'.qa-allow').is_file(), 'QA only')
    check.check_root(r,r.name.startswith('ui-'))
    if (r/'server.properties').exists():
        for log in r.glob('*.log'):
            must('All dimensions are saved' in log.read_text('utf8',errors='ignore'),'Only on stopped copies')
    arsenal.configure(r)
    if r.name.startswith('ui-'):
        import guest
        guest.client_defaults(r/'config/tacz-client.toml')
    pack=r/'tacz/tacz_default_gun'
    cue=pack/arsenal.DRAW
    cue.write_bytes(arsenal.draw_sound(cue.read_bytes()))
    for k in arsenal.GUNS:
        f=pack/'data/tacz/data/guns'/(k+'_data.json')
        updated=arsenal.tune(json.loads(f.read_text('utf8')),k)
        f.write_text(arsenal.encode(updated),'utf8')
    print(d,'profile balance synced')
if __name__=='__main__':
    for folder in sys.argv[1:]:
        revise(folder)
