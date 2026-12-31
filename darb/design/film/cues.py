"""cues.py : what the pictures ask the sound for, from the touches as they were filmed. Writes cues.json."""
import json
from timeline import *
from where import folder
F=folder(); C=[]
def cue(scene,f,kind,**k): C.append(dict(frame=START[scene]+f,kind=kind,**k))
def filmed(scene,name,first,till=None,frm=0,kind=None):
    """The touches of the shot [name], whose picture [first] is the scene's first."""
    for t in json.load(open(f'{F}ui/{name}/touches.json')):
        f=t['frame']-first
        if not frm<=f<(till or LONG[scene]): continue
        if t.get('long'): cue(scene,f+t['long'],'whoosh',long=.45,gain=.5); cue(scene,f,'tap',gain=.45)
        else: cue(scene,f,'tap')
import scenes as S
cue('open',140,'glow'); cue('open',210,'wake')
filmed('rail','rail',S.AT['rail']); filmed('map','map',S.AT['map'],till=200); cue('call',360-S.AT['call'],'buzz'); filmed('call','map',S.AT['call']); filmed('trip','trip',S.AT['trip']); filmed('quran','quran',S.AT['quran']); filmed('library','library',S.AT['library']); filmed('heart','heart',S.AT['heart']); filmed('titan','titanium',S.AT['titan'])
for t in json.load(open(F+'ui/titanium/touches.json')): cue('titan',t['frame']-S.AT['titan']+4,'glow',gain=.7)
for f,k,g in S.STEP_CUES: cue('steps',f,k,gain=g)
json.dump(C,open(F+'cues.json','w')); print(len(C),[(scene(c['frame']),c['kind']) for c in C])
