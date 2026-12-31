"""The film's plan: 90 beats a minute at 30 pictures a second, a bar of four beats is 80 pictures."""
FPS=30; BEAT=20; BAR=80
_plan=[('open',3.5),('title',2),('home',3.5),('rail',2),('map',3.5),('call',2),('trip',2),('prayer',3),('quran',4),('library',2),('heart',2),('titan',3),('steps',7),('end',4.5)]
START={}; LONG={}; n=0
for name,bars in _plan: START[name]=n; LONG[name]=round(bars*BAR); n+=LONG[name]
TOTAL=n; ORDER=[p[0] for p in _plan]
def scene(i):
    for name in reversed(ORDER):
        if i>=START[name]: return name,i-START[name]
if __name__=='__main__':
    print(TOTAL,TOTAL/FPS); [print(k,START[k],LONG[k],round(START[k]/FPS,2)) for k in ORDER]
