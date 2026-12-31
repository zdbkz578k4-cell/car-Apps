"""Where the camera stands for each view of the cabin, and the lights that are drawn there, each by itself."""
from where import folder
G=folder()+'ui/start/0339.jpg'          # the home page by night: what the display lights the cabin with
P=folder()+'ui/phone/0000.jpg'
SHOTS={
 # behind the driver's shoulder: the start and the end
 'drive':lambda f:{'from':(.015,-.64,1.240),'to':(.015,.55,1.040),'lens':31,'stop':2.0,'ui':G,'phone':P,'sets':('fill','strip','screen','phone','left','right','cars')},
 # in front of the screen
 'front':lambda f:{'from':(.060,-.115,1.085),'to':(.075,.50,1.022),'lens':32,'stop':2.8,'ui':G,'layers':('dash',),'sets':('fill','strip','screen','left','right','day')},
 # from low on the driver's side, along it
 'low':lambda f:{'from':(-.235,.055,.985),'to':(.02,.50,1.012),'lens':33,'stop':2.0,'ui':G,'layers':('dash',),'sets':('fill','strip','screen','left','right')},
 # from the other seat
 'seat':lambda f:{'from':(.42,-.05,1.125),'to':(.105,.50,1.010),'lens':36,'stop':2.2,'ui':G,'layers':('dash',),'sets':('fill','strip','screen','left','right','day')},
 # the phone before the dashboard, joined to the car by its cable, and the screen beside it
 'both':lambda f:{'from':(.000,-.215,1.085),'to':(.000,.50,1.000),'lens':28,'stop':2.6,'focus':.64,'ui':G,'phone':P,'phone_at':((-.232,.375,1.004),(83,0,15)),'layers':('dash','wheel'),'sets':('fill','strip','screen','phone','left','right')},
 # the phone's foot from near, and the cable that comes to it
 'plug':lambda f:{'from':(-.150,.170,.957),'to':(-.215,.358,.915),'lens':36,'stop':2.6,'focus':.205,'ui':G,'phone':P,'phone_at':((-.232,.375,1.004),(83,0,15)),'layers':('dash','wheel'),'sets':('fill','strip','near','phone','left','right')},
 # the phone from near, and what's behind it to its left
 'near':lambda f:{'from':(-.050,.020,1.080),'to':(-.360,.600,.955),'lens':28,'stop':2.6,'focus':.50,'ui':G,'phone':P,'phone_at':((-.232,.375,1.004),(83,0,15)),'layers':('dash',),'sets':('fill','strip','phone','left','right')},
 # from the driver's window, along the screen
 'rail':lambda f:{'from':(-.350,.095,1.056),'to':(.110,.700,.995),'lens':28.5,'stop':2.4,'focus':.52,'ui':G,'layers':('dash',),'sets':('fill','strip','screen','left','right')},
}
