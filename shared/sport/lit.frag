#version 300 es
precision highp float;
in vec3 N,V,local;
in float depth;
uniform vec3 tint,mist;
uniform highp int material;
out vec4 color;

void main(){
    if(material==8){
        // Project one soft contact patch on the road, including the lane markings.
        if(N.y<.9)discard;
        float radius=length(local.xz)*2.;
        color=vec4(.105,.04,.28,tint.r*(1.-smoothstep(.05,1.,radius)));
        return;
    }
    vec3 normal=normalize(N),viewDir=normalize(V);
    vec3 light=normalize(vec3(-.48,.78,.48));
    vec3 reflection=reflect(-viewDir,normal);
    float fresnel=pow(1.-clamp(dot(viewDir,normal),0.,1.),3.);
    float spec=max(0.,dot(normal,normalize(light+viewDir)));
    vec3 base=tint;
    float shine=.12;
    vec3 glow=vec3(0.);
    if(material==1){ // translucent-looking polished resin
        shine=.85;
        base+=.065*sin(17.*local.y+sin(local.x*6.)*3.+4.*local.z)*vec3(.55,.75,1.);
    } else if(material==2){ // pebbled leather with seams in ball space
        vec3 q=normalize(local);
        // Recessed channels, raised lips and a staggered leather grain, in object space.
        float seam=min(min(abs(q.x),abs(q.y)),abs(abs(q.z)-.58+.28*q.y*q.y));
        float aa=min(.025,fwidth(seam)*.65);
        float leather=smoothstep(.018-aa,.027+aa,seam);
        float edge=exp(-pow(abs(seam-.037)*77.,2.));
        vec2 uv=vec2(atan(q.z,q.x),asin(clamp(q.y,-1.,1.)))*vec2(29.92,32.);
        float detail=1.-smoothstep(.18,.7,max(fwidth(uv.x),fwidth(uv.y)));
        uv.x+=.5*mod(floor(uv.y),2.);
        vec2 cell=fract(uv)-.5;
        float bump=1.-smoothstep(.22,.52,length(cell));
        float grain=(bump-.55)*detail;
        float height=leather*.033+edge*.007+.004*grain*leather;
        vec3 tx=dFdx(normal),ty=dFdy(normal);
        vec3 slope=cross(ty,normal)*dFdx(height)+cross(normal,tx)*dFdy(height);
        float area=dot(tx,cross(ty,normal));
        vec3 relief=slope*sign(area)/max(abs(area),.000001);
        normal=normalize(normal-.48*relief);
        spec=max(0.,dot(normal,normalize(light+viewDir)));
        base=mix(vec3(.055,.028,.019),base*(.94+.22*grain+.12*edge),leather);
        base*=.9+.1*smoothstep(.024,.063,seam);
        shine=mix(.09,.26+.07*grain,leather);
    } else if(material==3){ // Little X: matte, softly lit skin around two inset materials
        float facing=max(dot(normal,viewDir),0.);
        float wrap=clamp(.50+.46*dot(normal,light)+.06*normal.y,0.,1.);
        vec3 skin=mix(vec3(.39,.30,.58),tint*.96,wrap);
        float rim=pow(1.-min(facing,1.),2.);
        skin+=vec3(.33,.19,.055)*max(0.,-normal.y);
        skin+=mix(vec3(.04,.37,.48),vec3(.50,.31,.19),normal.x*.5+.5)*rim;
        skin+=vec3(.06,.045,.035)*pow(spec,7.);
        // Fine flecks fade at a distance to keep the running silhouette quiet.
        vec3 grain=floor(local*112.);
        float fleck=fract(52.982*fract(dot(grain,vec3(.06711,.00584,.0371))));
        skin-=(.020*fleck+.082*step(.975,fleck))*(1.-smoothstep(2.,5.,depth));

        float port=length(local.yz-vec2(.035,0.));
        if(abs(local.x)>.82 && port<.36){
            float ring=exp(-abs(port-.185)*72.);
            vec3 iris=vec3(.14,.022,.31)+vec3(.42,.14,.69)*ring;
            iris+=vec3(.93,.55,1.)*exp(-port*13.)+vec3(.18,.04,.28)*smoothstep(.1,.24,port);
            skin=mix(skin,iris,1.-smoothstep(.230,.246,port));
            skin+=vec3(.14,.06,.21)*exp(-abs(port-.255)*42.);
        }
        float inset=1.-length(local);
        if(local.z>0. && inset>.003){
            float wall=smoothstep(.005,.045,inset);
            float r=length(local.xy);
            float bevel=exp(-abs(inset-.039)*58.);
            vec3 violet=vec3(.16,.025,.32)+vec3(.22,.045,.32)*(.5+.5*cos(36.*local.z));
            skin=mix(skin,violet,wall)+bevel*vec3(.33,.12,.52);
            vec2 cell=local.xy*31.;
            float seed=fract(sin(dot(floor(cell),vec2(12.9898,78.233)))*43758.5453);
            float dust=step(.83,seed)*(1.-smoothstep(.015,.10,length(fract(cell)-.5)));
            float star=exp(-r*15.)+exp(-r*9.-min(abs(local.x),abs(local.y))*110.);
            float swirl=sin(34.*r+sin(11.*local.x)*sin(12.*local.y));
            vec3 nebula=vec3(.055,.018,.19)+vec3(.33,.067,.55)*(.7+.5*swirl)*exp(-r*2.);
            nebula+=vec3(.96,.60,1.)*(dust*.82+star*2.3);
            skin=mix(skin,nebula,wall*(1.-smoothstep(.57,.63,local.z)));
        }
        color=vec4(skin,1.);
        return;
    } else if(material==4){
        shine=.88;
        glow=vec3(.36,.12,.55)*fresnel;
    } else if(material==5){
        glow=.55*tint;
    } else if(material==7){
        float stripe=abs(abs(local.y-.094)-.021);
        base=mix(vec3(.95,.025,.12),base,smoothstep(.010,.012,stripe));
        shine=.49;
    } else if(material==6){ // floor lacquer
        shine=.32;
        base*=.96+.04*sin(local.x*105.+sin(local.z*17.));
    }
    float diffuse=max(dot(normal,light),0.);
    vec3 lit=base*(vec3(.29,.26,.38)+vec3(.76,.71,.64)*diffuse+.13*normal.y);
    lit+=vec3(.22,.14,.42)*max(0.,dot(normal,normalize(vec3(.78,.25,-.65))));
    lit+=shine*(vec3(1.,.94,.85)*pow(spec,54.)+.24*pow(spec,8.));
    float strip=smoothstep(.85,.96,reflection.y+.19*reflection.x);
    lit+=shine*(strip*.36+fresnel*.76)*vec3(.63,.82,1.);
    color=vec4(mix(lit+glow,mist,smoothstep(24.,99.,depth)*.75),1.);
}
