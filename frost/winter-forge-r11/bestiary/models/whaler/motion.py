from rigging import *
FPS=30
LENGTHS={'hunt':78,'listen':83,'walk':65,'swim':110,'breach':74,'jab':46,'hurt':36,
         'aim':60,'cast':55,'haul':74,'recover':63,'sink':85,'rise':63}
LOOPS={'hunt','listen','walk','swim'}
RELEASE=.268
STRIKE=.66
CATCH=.747
def pose(model,key,t):
    f=setup(model)
    hip=(0,28.64,0)
    hiprot=(0,8,-2)
    torso=(8.61,10.421,-6.611)
    head=(2,-16,8.231)
    feet=[((-11.871,0,-16.247),(12,-22,0),0),((5.681,0,12.531),(0,18,0),0)]
    knees=[(-7.529,16.524,-4.71),(3.637,17.392,10.521)]
    elbows=[(-10.716,37.127,7.41),(16.271,34.49,-1.23)]
    left=(-13.017,37.713,20.172)
    lrot=(0,28,-22.31)
    right=(16.713,29.953,10.183)
    rrot=(7,5,-27.9)

    p=tau*t
    beat=sin(p)
    slow=sin(p/2)**2
    wave=swell=wind=0
    open_fist=taut=reel=slack=0
    flare=blink=0
    hook=hrot=None
    if key=='hunt':
        wave=.537*beat
        swell=.411*sin(2*p)
        torso=add(torso,(-1.57*beat,1.793*slow,.57*beat))
        hip=add(hip,(.582*slow,.568*beat,.343*beat))
        left=add(left,(.545*beat,.833*beat,.583*slow))
        lrot=add(lrot,(1.981*beat,-.94*slow,1.063*beat))
        head=add(head,(1.272*beat,-6.431*slow,1.71*slow))
        right=add(right,(-.567*slow,.613*sin(2*p),.5*beat))
        flare=.292*slow
        blink=.407*peak(t,.712,.764,.839)
    elif key=='listen':
        a=gate(t,.018,.204,.302,.611)
        b=gate(t,.367,.586,.774,.982)
        head=add(head,(-9.584*a+4.384*b,-22.146*a+28.416*b,4*a-7*b))
        torso=add(torso,(-2.872*a+1.714*b,-6.721*a+8.134*b,-1.67*a))
        hip=add(hip,(.52*beat,-1.023*b,-1.168*a))
        wave=.583*beat
        swell=.397*sin(2*p)
        left=add(left,(-.563*a+2.141*b,-3.681*slow,-2.713*a+.816*b))
        lrot=add(lrot,(-6*a,4.713*b,7.62*slow))
        right=add(right,(1.421*a-.627*b,1.925*b,2.32*a-2.117*b))
        flare=a+.332*b
        blink=peak(t,.301,.348,.396)
    elif key=='walk':
        # The gait begins on the forward boot. The heels clear one after
        # the other; the weight passes over the planted sole on each beat.
        stride=cos(p)
        w=(1-stride)/2
        lift1=max(0,beat)**1.56
        lift2=max(0,-beat)**1.56
        hip=add(hip,(-2.103*w+1.271*beat,1.239*beat**2-.752*sin(p*2),0))
        hiprot=add(hiprot,(0,-21.13*w,3.8*beat))
        torso=add(torso,(2.25*sin(2*p),-15.67*w,7.071*w-3.151*beat))
        head=add(head,(-1.3*sin(2*p),13.461*w,-6.93*w+2.941*beat))
        feet=[((-11.871+4.811*w,0,-16.247+28.747*w),(12*(1-w)+4.76*beat,-22+12*w,0),4.32*lift1),
              ((5.681+1.622*w,0,12.531-26.814*w),(14*w-3.8*beat,18,0),4.521*lift2)]
        knees[0]=add(knees[0],(.973*w,1.737*w+3.21*lift1,15.804*w+4.61*lift1))
        knees[1]=add(knees[1],(1.622*w,3.154*lift2-1.228*w,-14.584*w+4.92*lift2))
        left=add(left,(1.327*w,-6.381*w+1.371*beat,-4.146*w))
        lrot=add(lrot,(6.22*beat,-15.637*w,7.17*w))
        elbows[0]=add(elbows[0],(-1.811*w,-3.153*w,-4.183*w))
        right=add(right,(-3.615*w,1.852*beat+3.241*w,6.187*w))
        elbows[1]=add(elbows[1],(-2.19*w,2.84*w,7.47*w))
        rrot=add(rrot,(-9.713*w,8*beat,7*beat))
        wave=.847*beat
        swell=.719*sin(2*p)
        wind=.24*slow
    elif key=='swim':
        a=gate(t,.012,.293,.721,.994)
        kick=sin(2.5*p)*a
        hip=add(hip,(1.716*beat,7.12*a+kick*1.1,1.262*a))
        hiprot=add(hiprot,(36*a,2.56*kick,8*kick))
        torso=add(torso,(34*a+3.183*kick,-6.523*a,6.531*kick))
        head=add(head,(-31.71*a-3*kick,7.711*a,-4.61*kick))
        for i in [0,1]:
            sign=2*i-1
            q,r,h=feet[i]
            feet[i]=(lerp(q,(sign*7.42,0,-20.47-3*sign*kick),a),lerp(r,(54+11*kick*sign,17*sign,7*kick),a),a*(13.9+sign*kick*5.673))
            knees[i]=lerp(knees[i],(sign*5.348,26.857+2.977*sign*kick,-6.897-3.798*sign*kick),a)
        elbows[0]=add(elbows[0],(-1.298*a,1.431*a,9.421*a))
        elbows[1]=add(elbows[1],(1.693*a,-.868*kick,8.1*a))
        left=add(left,(1.974*a,1.941*a+1.196*kick,6.21*a))
        lrot=add(lrot,(11*kick,-5*a,18.251*a))
        right=add(right,(-1.663*a,3.942*a-1.273*kick,8.112*a))
        wind=1.19*a
        wave=.67*kick
        swell=.936*a*cos(p*2.5)
    elif key=='breach':
        # He notices movement through a crack, then looks back down the shaft.
        a=gate(t,.027,.41,.622,.984)
        b=gate(t,.083,.392,.786,.973)
        hip=add(hip,(-1.617*a,1.479*a,-2.239*a))
        torso=add(torso,(-14.61*a,-7.123*slow,4.29*a))
        head=add(head,(-29.331*b,8.561*beat,-3.69*slow))
        elbows[0]=add(elbows[0],(.813*a,1.732*b,-2.481*a))
        elbows[1]=add(elbows[1],(-.435*a,4.617*b,-.638*a))
        left=add(left,(1.821*a,1.578*a,-2.338*b))
        lrot=add(lrot,(5.872*b,-8.179*a,-11.573*a))
        right=add(right,(-3.711*b,8.347*b,2.521*b))
        rrot=add(rrot,(-5.116*b,13.713*a,12.798*b))
        wave=beat*.786
        swell=.514*sin(p*2)
        flare=b
    elif key=='jab':
        charge=peak(t,.011,.274,.427)
        hit=gate(t,.248,.42,.49,.963)
        hip=add(hip,(-1.321*hit,-2.933*hit-1.437*charge,2.649*hit-2.241*charge))
        torso=add(torso,(8.318*hit-4.1*charge,14.91*hit-11.828*charge,-6.371*charge))
        head=add(head,(-4.278*hit,-21.692*hit+9.468*charge,5.028*charge))
        left=add(left,(4.216*charge-4.399*hit,-3.07*charge-1.471*hit,-3.578*charge+5.681*hit))
        lrot=add(lrot,(-4.92*hit,-4.672*charge+3.243*hit,10.546*hit+6.531*charge))
        elbows[0]=add(elbows[0],(-1.676*charge-2.908*hit,1.472*charge,5.485*hit-4.675*charge))
        elbows[1]=add(elbows[1],(.72*charge,-3.113*hit,2.863*charge-1.392*hit))
        right=add(right,(1.123*charge,-2.141*hit,3.617*charge-1.384*hit))
        knees[1]=add(knees[1],(0,-.637*hit,2.146*hit))
        wave=1.083*sin(2*p)*slow
        swell=.91*beat
        wind=.341*hit-.453*charge
        flare=hit
    elif key=='hurt':
        a=peak(t,0,.195,.586)
        b=peak(t,.213,.477,.924)
        torso=add(torso,(-14.53*a+6.441*b,-12.731*a+4.71*b,7.61*a-2.813*b))
        hip=add(hip,(1.4*a,-1.58*a-2.321*b,-3.516*a))
        head=add(head,(-11.63*a+9.529*b,16.33*a,-12.93*a))
        left=add(left,(1.571*a,-2.27*a-2.98*b,-1.027*a))
        lrot=add(lrot,(-5.2*a,-2.58*a,15.369*b-4.306*a))
        elbows[0]=add(elbows[0],(1.73*a,-4.134*a,-5.22*a))
        elbows[1]=add(elbows[1],(2.412*a,-2.61*b,-4.761*a))
        right=add(right,(2.752*a,4.286*a-2.614*b,-4.717*a))
        wave=-.86*a+.873*b
        swell=1.18*beat
        blink=gate(t,.033,.098,.247,.552)
        wind=-.461*a
    elif key in ('aim','cast','haul','recover'):
        # Preparation, extension at release, taut line, second pull, catch.
        # All windows use the same end poses across the cuts.
        draw=reach=fly=pull=tug=arc=snap=0
        if key=='aim':
            draw=ease(t,.064,.874)
            wave=.541*sin(p*1.5)*slow
            swell=.42*beat
        elif key=='cast':
            draw=1-ease(t,.037,RELEASE)
            reach=ease(t,.01,RELEASE)
            v=clamp((t-RELEASE)/(STRIKE-RELEASE))
            fly=v*(1.3-.3*v)
            arc=4*v*(1-v)
            snap=peak(t,.632,.728,.927)
            open_fist=gate(t,.219,.31,.565,.918)*.64+.36*ease(t,.211,.292)
            reel=ease(t,.236,.713)
            wave=.93*sin(2*p)*slow
            swell=.816*beat
        elif key=='haul':
            pull=ease(t,.347,.791)
            reach=1-pull
            tug=peak(t,.078,.199,.394)*.551+peak(t,.493,.702,.964)
            fly=1
            open_fist=.36
            reel=1-.412*pull
            wave=-.716*sin(2*p)
            swell=.838*beat
        else:
            pull=1-ease(t,.041,.59)
            reach=ease(t,.04,.601)-ease(t,CATCH,.991)
            v=clamp((t-.124)/(CATCH-.124))
            fly=1-v*v*(2-v)
            arc=-4*v*(1-v)
            open_fist=.36*(1-ease(t,.66,.795))+.38*gate(t,.393,.608,.694,.803)
            reel=.588*(1-ease(t,.12,CATCH))
            wave=sin(2*p)*.617
            swell=-.713*beat
            snap=-.691*peak(t,.723,.791,.92)
        taut=ease(fly,.291,.869)
        hip=add(hip,(1.783*draw-2.417*reach+1.314*pull,
                -2.691*draw-1.752*reach-3.654*pull-.867*tug,
                -3.085*draw+1.815*reach-4.431*pull-1.67*tug))
        hiprot=add(hiprot,(0,-7.583*draw+12.129*reach-7.119*pull,-2.916*draw))
        torso=add(torso,(-6.962*draw+4.784*reach-16.713*pull-7.317*tug,
                    -22.788*draw+11.027*reach-6.731*pull,
                    -3.316*draw+8.611*reach+3.621*pull-3.711*tug))
        head=add(head,(-12.31*draw-13.51*reach+5.427*pull,-4.931*draw-25.561*reach-3.717*pull,
                    5.617*draw-6.181*reach))
        knees[1]=add(knees[1],(-.873*draw,-3.417*pull-2.671*draw-.787*reach,.94*reach+.617*draw))
        knees[0]=add(knees[0],(-1.413*pull,-1.731*pull,1.119*reach+1.527*pull))
        elbows[0]=add(elbows[0],(-4.032*draw-1.852*reach-2.417*pull,
                    -3.847*draw+.926*reach-5.73*pull,-7.711*draw+4.227*reach-6.621*pull))
        elbows[1]=add(elbows[1],(-2.919*draw-1.816*pull,
                    1.779*draw-1.732*reach-3.919*pull,-.68*reach+2.971*draw-3.811*pull))
        left=add(left,(1.733*draw-3.251*reach+2.912*pull,-.083*draw+2.613*reach-4.841*pull-1.494*tug,
                       -1.833*draw+4.581*reach-9.551*pull))
        lrot=add(lrot,(-6.28*draw+4.842*reach,-10.141*draw+1.49*reach,-4.817*draw+3.537*reach))
        right=add(right,(-3.913*draw-3.083*reach-4.128*pull-.712*tug,
                   4.812*draw+1.712*reach+1.828*pull+1.642*tug+1.762*snap,
                   4.766*draw+1.56*reach-3.362*pull-2.714*tug+2.417*snap))
        rrot=add(rrot,(-11.432*draw,-15.483*reach-9.762*pull,14*reach+16.991*pull))
        # Free flight starts exactly on the shaft centre in the throwing palm.
        hook=add(left,(-22.138*fly-2.913*tug+1.14*snap,
                       9.318*fly+3.444*arc+1.127*snap+2.431*pull,13.831*fly+.793*snap+6.46*pull))
        hrot=add(lrot,(-5.472*arc,2.846*fly+7.019*pull,5.384*fly-8.676*arc))
        lrot=add(lrot,(17.73*fly,-7.281*fly,16.371*fly))
        wind=reach*.273-pull*.571-draw*.261
        flare=draw+reach+pull
        blink=.693*max(snap,0)
    elif key in ('sink','rise'):
        # Settle down on one knee as the light goes out, then push clear.
        a=ease(t,.059,.84) if key=='sink' else 1-ease(t,.152,.889)
        b=ease(t,.062,.496) if key=='sink' else 1-ease(t,.026,.55)
        hit=peak(t,.548,.753,.994) if key=='sink' else -.639*peak(t,.579,.786,.978)
        hip=add(hip,(-2.164*a,-10.641*a-.552*hit,-3.514*a))
        hiprot=add(hiprot,(5.07*a,-8.773*a,5.716*a))
        torso=add(torso,(11.873*b+5.871*hit,-7.531*a,10.421*b))
        head=add(head,(23.315*b,-6.317*b,-11.127*b))
        feet[0]=((-11.871,0,-16.247-2.13*a),(12+27*a,-22+13*a,0),0)
        knees[0]=lerp(knees[0],(-8.66,6.574,-4.82),a)
        knees[1]=lerp(knees[1],(4.745,10.729,7.193),a)
        elbows[0]=add(elbows[0],(-1.861*a,-10.854*a,2.933*a))
        elbows[1]=add(elbows[1],(-1.653*a,-11.792*a,3.376*a))
        left=add(left,(-1.032*a,-15.476*a-1.227*hit,1.534*a))
        lrot=add(lrot,(6.871*b,-9.873*a,43.017*a+2.683*hit))
        right=add(right,(-3.417*a,-10.411*a,2.147*b))
        rrot=add(rrot,(-4.183*a,6.172*a,-8.811*a))
        wave=.587*beat
        wind=-.189*a
        swell=.643*sin(2*p)
        blink=ease(t,.615,.902) if key=='sink' else 1-ease(t,.051,.234)
        flare=0 if key=='sink' else peak(t,.149,.301,.699)
    for i,k in enumerate(['L','R']):
        put(f,'eye_'+k,s=(1+.09*flare,max(.018,1-.979*blink+.176*flare),1))
        put(f,'brow_'+k,r=(0,0,(i*2-1)*(6.263+6.134*flare-7.9*blink)))
    return rig(model,f,hip,hiprot,torso,head,feet,knees,elbows,left,lrot,right,rrot,
            left if hook is None else hook,lrot if hrot is None else hrot,open_fist,taut,wave,swell,wind,reel,slack)

def clips(rig):
    takes={}
    for k,n in LENGTHS.items():
        frames=[pose(rig,k,i/n) for i in range(n+1)]
        takes[k]=dict(fps=FPS,loop=k in LOOPS,frames=frames)
    # Unwrap the bearings across all cuts so that a linear interpolator
    # never turns a segment a full revolution at the -180/180 boundary.
    ordered=[fr for clip in takes.values() for fr in clip['frames']]
    for j in range(LEADR):
        name='line_'+str(j)
        angles=np.unwrap([fr[name][5] for fr in ordered],period=360)
        for fr,angle in zip(ordered,angles):fr[name][5]=round(float(angle),6)
    return takes
