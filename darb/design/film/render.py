"""render.py <from> <to> [again] : the film's pictures from..to-1 into out/, those that aren't there yet."""
import sys, os, time, cv2
import scenes as S
a,b=int(sys.argv[1]),int(sys.argv[2]); again=len(sys.argv)>3; O=S.F+'out/'; os.makedirs(O,exist_ok=True); t0=time.time(); k=0
for n in range(a,b):
    p=f'{O}{n:04d}.jpg'
    if os.path.exists(p) and not again: continue
    cv2.imwrite(f'{p}.{os.getpid()}.jpg',S.picture(n)[...,::-1],[cv2.IMWRITE_JPEG_QUALITY,97,cv2.IMWRITE_JPEG_SAMPLING_FACTOR,cv2.IMWRITE_JPEG_SAMPLING_FACTOR_444]); os.replace(f'{p}.{os.getpid()}.jpg',p); k+=1
    if k%50==0: print(n,f'{(time.time()-t0)/k:.2f}s each',flush=True)
print('done',a,b,k,f'{time.time()-t0:.0f}s',flush=True)
