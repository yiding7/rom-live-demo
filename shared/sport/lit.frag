#version 300 es
precision highp float;
in vec3 N,V,local;
in float depth;
uniform vec3 tint,mist;
uniform int material;
out vec4 color;

void main(){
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
    } else if(material==3){ // Pearl shell and a physical X-shaped well
        float inset=max(0.,1.-length(local));
        float wall=smoothstep(.004,.055,inset);
        float floorMask=1.-smoothstep(.30,.36,local.z);
        float r=length(local.xy);
        float bevel=exp(-abs(inset-.034)*62.);
        base=mix(tint*.93,vec3(.27,.066,.54),wall);
        shine=mix(.42,.24,wall);
        glow=vec3(.17,.22,.36)*fresnel+bevel*vec3(.29,.105,.51);
        glow+=vec3(.28,.16,.11)*max(-normal.y,0.)*(1.-wall);
        if(local.z>0. && inset>.004){
            // Perspective and occlusion come from the mesh. Stars sit behind the violet walls.
            float band=.5+.5*cos(39.*local.z);
            glow+=wall*vec3(.16,.025,.37)*(.3+.7*band)*smoothstep(.32,.8,local.z);
            vec2 cell=local.xy*31.;
            float seed=fract(sin(dot(floor(cell),vec2(12.9898,78.233)))*43758.5453);
            float dust=step(.83,seed)*(1.-smoothstep(.015,.10,length(fract(cell)-.5)));
            float star=exp(-r*19.)+exp(-r*10.-min(abs(local.x),abs(local.y))*155.);
            float swirl=sin(34.*r+sin(11.*local.x)*sin(12.*local.y));
            vec3 nebula=vec3(.048,.012,.16)+vec3(.18,.038,.39)*(.5+.5*swirl)*exp(-r*2.);
            nebula+=vec3(.87,.57,1.)*(dust*.87+star*2.);
            float deep=wall*floorMask;
            base*=1.-deep;
            shine*=1.-deep;
            glow=mix(glow,nebula,deep);
        }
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
