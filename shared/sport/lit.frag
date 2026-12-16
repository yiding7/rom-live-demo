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
        float curve=abs(abs(q.y)-.52-.23*q.x*q.x);
        float seam=min(min(abs(q.z),abs(q.x)),curve);
        base=mix(vec3(.12,.045,.036),base,smoothstep(.012,.028,seam));
        base*=.94+.06*sin(q.x*160.)*sin(q.y*160.);
        shine=.24;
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
